package org.confluence.music.client;

import com.mojang.blaze3d.audio.OggAudioStream;
import it.unimi.dsi.fastutil.floats.FloatConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.fml.loading.FMLPaths;
import org.confluence.music.ConfluenceMusic;
import org.jetbrains.annotations.Nullable;

import javax.sound.sampled.AudioFormat;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/// 按需把模组自带的立体声音乐转成单声道 Ogg Vorbis。
///
/// 不再在启动时批量转码，也不再生成资源包：只有唱片真正要播放某首曲目时，才为那一首
/// 在后台生成 `<游戏目录>/confluence/music/<曲目>.ogg`。生成完成前，唱片播放原有的
/// 立体声版本；生成完成后，由 {@link MonoMusicInjector} 注入到游戏声音注册表里的动态音效
/// 会自动切到单声道版本。
///
/// 音乐通过 [net.minecraft.client.Minecraft#getResourceManager()] 读取，资源包对源音乐的覆盖
/// 仍然有效。每首曲目只会有一个生成任务在跑，同一张唱片反复播放不会重复转码。
public final class MonoMusicGenerator {
    private static final String MOD_ID = ConfluenceMusic.MODID;
    private static final String RECORD_SOUND_PREFIX = "record_";
    private static final Path OUTPUT_DIR = FMLPaths.GAMEDIR.get().resolve("confluence").resolve("music");
    /// 当前资源管理器里可用的源音乐（曲目名 → 资源）。
    private static final Map<String, Resource> SOURCES = new ConcurrentHashMap<>();
    /// 正在排队或正在转码的曲目，避免同一首重复提交。
    private static final java.util.Set<String> PENDING = ConcurrentHashMap.newKeySet();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(new ThreadFactory() {
        private final AtomicInteger index = new AtomicInteger();

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "ConfluenceMusic-MonoMusic-" + index.incrementAndGet());
            thread.setDaemon(true);
            thread.setContextClassLoader(MonoMusicGenerator.class.getClassLoader());
            return thread;
        }
    });

    private MonoMusicGenerator() {}

    /// {@return 唱片音效路径，例如 `overworld_day` → `record_overworld_day`}
    public static String recordSoundPath(String track) {
        return RECORD_SOUND_PREFIX + track;
    }

    /// {@return 唱片音效的注册名，例如 `confluence_music:record_overworld_day`}
    public static ResourceLocation recordSoundId(String track) {
        return ConfluenceMusic.asResource(recordSoundPath(track));
    }

    /// 刷新当前资源管理器中的源音乐列表。由 [MonoMusicInjector] 在每次声音系统重载后调用。
    static Map<String, Resource> refreshSources(ResourceManager resourceManager) {
        Map<String, Resource> found = new TreeMap<>();
        Map<ResourceLocation, Resource> resources = resourceManager.listResources("sounds",
                location -> location.getNamespace().equals(MOD_ID) && location.getPath().endsWith(".ogg"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            String path = entry.getKey().getPath();
            if (!path.startsWith("sounds/") || !path.endsWith(".ogg")) continue;
            String track = path.substring("sounds/".length(), path.length() - ".ogg".length());
            if (track.isEmpty() || track.indexOf('/') >= 0) continue;
            // 只给真正注册了 record_ 音效的唱片生成，其他音效文件不碰。
            if (!BuiltInRegistries.SOUND_EVENT.containsKey(recordSoundId(track))) continue;
            found.put(track, entry.getValue());
        }
        SOURCES.clear();
        SOURCES.putAll(found);
        return Map.copyOf(found);
    }

    /// 唱片音效开始播放时调用。只根据 `record_` 音效名找到曲目，不阻塞当前播放。
    public static void requestForSound(ResourceLocation soundEvent) {
        if (!MOD_ID.equals(soundEvent.getNamespace())) return;
        String path = soundEvent.getPath();
        if (!path.startsWith(RECORD_SOUND_PREFIX)) return;
        request(path.substring(RECORD_SOUND_PREFIX.length()));
    }

    /// 请求后台生成某一首曲目的单声道版本；已经生成或正在生成时直接跳过。
    public static void request(String track) {
        if (track == null || track.isEmpty() || isReady(track)) return;
        Resource source = SOURCES.get(track);
        if (source == null) return;
        if (!PENDING.add(track)) return;
        ConfluenceMusic.LOGGER.info("[MonoMusic] Queued mono generation for record {}", track);
        EXECUTOR.execute(() -> {
            try {
                generate(track, source);
            } finally {
                PENDING.remove(track);
            }
        });
    }

    /// {@return 单声道文件是否已经完整写好}
    public static boolean isReady(String track) {
        try {
            return Files.size(outputPath(track)) > 0L;
        } catch (IOException exception) {
            return false;
        }
    }

    /// {@return 生成文件位置：`<游戏目录>/confluence/music/<曲目>.ogg`}
    public static Path outputPath(String track) {
        return OUTPUT_DIR.resolve(track + ".ogg");
    }

    private static void generate(String track, Resource source) {
        Path target = outputPath(track);
        Path temp = target.resolveSibling(target.getFileName() + ".part");
        try {
            Files.createDirectories(target.getParent());
            try (InputStream raw = source.open();
                 OutputStream output = new BufferedOutputStream(Files.newOutputStream(temp), 64 * 1024)) {
                try (InputStream input = new BufferedInputStream(raw, 64 * 1024)) {
                    transcodeToMono(input, output, track);
                }
            }
            long size = Files.size(temp);
            moveReplacing(temp, target);
            ConfluenceMusic.LOGGER.info("[MonoMusic] Generated mono record audio {} ({} bytes)", target, size);
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft != null) {
                minecraft.execute(() -> MonoMusicInjector.replacePlayingRecord(track));
            }
        } catch (Throwable throwable) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // 临时文件删不掉也不影响下次重试。
            }
            ConfluenceMusic.LOGGER.error("[MonoMusic] Failed to generate mono record audio for {}", track, throwable);
        }
    }

    /// 解码一个 Ogg Vorbis 文件，把所有声道平均成单声道，并在需要时重采样到 44.1 kHz，再重新编码。
    private static void transcodeToMono(InputStream input, OutputStream output, String trackName) throws IOException {
        try (OggAudioStream stream = new OggAudioStream(input)) {
            AudioFormat format = stream.getFormat();
            int channels = Math.max(1, format.getChannels());
            int sourceRate = Math.round(format.getSampleRate());
            if (sourceRate <= 0) {
                throw new IOException("Invalid sample rate " + format.getSampleRate());
            }
            MonoOggEncoder encoder = new MonoOggEncoder(output, trackName.hashCode());
            MonoAccumulator accumulator = new MonoAccumulator(channels);
            MonoResampler resampler = sourceRate == MonoOggEncoder.SAMPLE_RATE ? null : new MonoResampler(sourceRate);
            while (true) {
                ByteBuffer chunk = stream.read(8192);
                if (!chunk.hasRemaining()) break;
                chunk = chunk.order(ByteOrder.LITTLE_ENDIAN);
                while (chunk.remaining() >= 2) {
                    accumulator.accept(chunk.getShort() / 32768.0F);
                }
                accumulator.flush(encoder, resampler);
            }
            if (accumulator.hasPartialFrame()) {
                throw new IOException("Truncated audio frame in " + trackName);
            }
            if (resampler != null) {
                resampler.finish(encoder);
            }
            encoder.finish();
        }
    }

    private static void moveReplacing(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /// 把 Ogg 解码出的交错 16 位 PCM 累积成单声道帧。
    private static final class MonoAccumulator implements FloatConsumer {
        private final int channels;
        private final float[] frame;
        private int frameIndex;
        private float[] mono = new float[8192];
        private int count;

        MonoAccumulator(int channels) {
            this.channels = channels;
            this.frame = new float[channels];
        }

        @Override
        public void accept(float value) {
            frame[frameIndex++] = value;
            if (frameIndex != channels) return;
            frameIndex = 0;
            float sum = 0.0F;
            for (float sample : frame) {
                sum += sample;
            }
            if (count == mono.length) {
                mono = Arrays.copyOf(mono, mono.length * 2);
            }
            mono[count++] = sum / channels;
        }

        void flush(MonoOggEncoder encoder, @Nullable MonoResampler resampler) throws IOException {
            if (count == 0) return;
            if (resampler == null) {
                encoder.write(mono, count);
            } else {
                for (int i = 0; i < count; i++) {
                    resampler.accept(mono[i], encoder);
                }
            }
            count = 0;
        }

        boolean hasPartialFrame() {
            return frameIndex != 0;
        }
    }

    /// 线性重采样到 [#MonoOggEncoder.SAMPLE_RATE]。
    ///
    /// 原音乐有 44.1 kHz 和 48 kHz 两种，而当前使用的纯 Java Vorbis 编码器在 48 kHz
    /// 模板上的输出不对，所以统一转成 44.1 kHz 再编码；唱片里听不出这点差异。
    private static final class MonoResampler {
        private static final int OUTPUT_BUFFER_SIZE = 1024;
        private final float[] output = new float[OUTPUT_BUFFER_SIZE];
        private final double step;
        private int outputCount;
        private boolean started;
        private double nextPosition;
        private float previous;
        private long inputIndex;

        MonoResampler(int sourceRate) {
            this.step = (double) sourceRate / MonoOggEncoder.SAMPLE_RATE;
        }

        void accept(float sample, MonoOggEncoder encoder) throws IOException {
            if (!started) {
                started = true;
                previous = sample;
                emit(sample, encoder);
                nextPosition = step;
                return;
            }
            inputIndex++;
            while (nextPosition <= inputIndex) {
                float fraction = (float) (nextPosition - (inputIndex - 1));
                emit(previous + (sample - previous) * fraction, encoder);
                nextPosition += step;
            }
            previous = sample;
        }

        void finish(MonoOggEncoder encoder) throws IOException {
            if (outputCount > 0) {
                encoder.write(output, outputCount);
                outputCount = 0;
            }
        }

        private void emit(float sample, MonoOggEncoder encoder) throws IOException {
            output[outputCount++] = sample;
            if (outputCount == output.length) {
                encoder.write(output, outputCount);
                outputCount = 0;
            }
        }
    }
}
