package org.confluence.music.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.client.sounds.Weighted;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent;
import org.confluence.music.ConfluenceMusic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.WeakHashMap;

/// 不经过资源包，直接把单声道唱片音频注入 Minecraft 的声音注册表。
///
/// 每张唱片的 `record_<曲目>` 音效在模组自带的 sounds.json 里已经有一份“原立体声”定义，
/// 所以生成期间（甚至注入失败时）仍然能按原样播放。每次 [SoundEngineLoadEvent] 之后，
/// 这里会把对应条目替换成一个会动态切换的 [Weighted]：
/// - 还没生成完：返回原来的立体声 [Sound]
/// - `<游戏目录>/confluence/music/<曲目>.ogg` 已经存在：返回单声道 [Sound]
///
/// 单声道文件通过向 [SoundManager] 的 soundCache 塞入一个指向游戏目录的 [Resource] 来加载，
/// 不需要额外资源包。声音完全重新加载（F3+T）后这些注入会被清掉，因此每次声音系统重载都要重新注入。
public final class MonoMusicInjector {
    /// 正在播放的唱片声音对应的开始时间，用于没有唱片机方块实体时也能按时间点续播。
    private static final Map<SoundInstance, Long> PLAYBACK_START = new WeakHashMap<>();

    private MonoMusicInjector() {}

    /// 由模组总线监听，在 SoundEngine 创建/重载后调用。
    public static void onSoundEngineLoad(SoundEngineLoadEvent event) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) return;
            SoundEngine soundEngine = event.getEngine();
            SoundManager soundManager = soundEngine.soundManager;
            ResourceManager resourceManager = minecraft.getResourceManager();
            Map<String, Resource> sources = MonoMusicGenerator.refreshSources(resourceManager);
            if (sources.isEmpty()) return;

            int injected = 0;
            for (Map.Entry<String, Resource> entry : sources.entrySet()) {
                if (inject(soundManager, entry.getKey(), entry.getValue())) {
                    injected++;
                }
            }
            if (injected > 0) {
                ConfluenceMusic.LOGGER.info("[MonoMusic] Injected {} mono-aware record sound(s)", injected);
            }
        } catch (Throwable throwable) {
            ConfluenceMusic.LOGGER.error("[MonoMusic] Failed to inject mono record sounds", throwable);
        }
    }

    /// 唱片音效开始播放前被调用：如果还没有单声道文件，就排队生成该曲目。
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getOriginalSound();
        ResourceLocation location = sound.getLocation();
        if (ConfluenceMusic.MODID.equals(location.getNamespace()) && location.getPath().startsWith("record_")) {
            PLAYBACK_START.put(sound, System.nanoTime());
        }
        MonoMusicGenerator.requestForSound(location);
    }

    /// {@return 听者附近是否有一张唱片正在播放}
    ///
    /// 只看 `playingJukeboxSongs` 里仍然活跃、而且按原版声音衰减公式在听者可听范围内的唱片。
    /// 远处的唱片机不应该把背景音乐关掉。
    public static boolean isRecordPlaying(Minecraft minecraft) {
        if (minecraft.level == null) return false;
        Map<BlockPos, SoundInstance> playing = minecraft.levelRenderer.playingJukeboxSongs;
        if (playing.isEmpty()) return false;

        SoundManager soundManager = minecraft.getSoundManager();
        Vec3 listener = soundManager.getListenerTransform().position();
        for (SoundInstance record : playing.values()) {
            if (record.getSource() != SoundSource.RECORDS) continue;
            if (!soundManager.isActive(record)) continue;
            if (record.getAttenuation() == SoundInstance.Attenuation.NONE) return true;

            Sound sound = record.getSound();
            if (sound == null || sound == SoundManager.EMPTY_SOUND || sound == SoundManager.INTENTIONALLY_EMPTY_SOUND) {
                continue;
            }
            // 和 SoundEngine 播放时使用的可听距离公式一致。
            double range = Math.max(record.getVolume(), 1.0F) * sound.getAttenuationDistance();
            double dx = record.getX() - listener.x;
            double dy = record.getY() - listener.y;
            double dz = record.getZ() - listener.z;
            if (dx * dx + dy * dy + dz * dz <= range * range) {
                return true;
            }
        }
        return false;
    }

    /// 某首曲目的单声道文件刚生成完时（主线程）调用。
    ///
    /// 如果它对应的唱片正在唱片机里播放，就把当前的立体声 [SoundInstance] 换成
    /// [SeekableJukeboxSoundInstance]。新实例会从单声道文件的同一时间点继续播放，
    /// 同时替换 `LevelRenderer#playingJukeboxSongs` 里的记录，之后取出唱片仍能正常停止声音。
    public static void replacePlayingRecord(String track) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null) return;

            ResourceLocation recordId = MonoMusicGenerator.recordSoundId(track);
            SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(recordId);
            if (soundEvent == null) return;

            LevelRenderer levelRenderer = minecraft.levelRenderer;
            Map<BlockPos, SoundInstance> playing = levelRenderer.playingJukeboxSongs;
            for (Map.Entry<BlockPos, SoundInstance> entry : playing.entrySet()) {
                SoundInstance old = entry.getValue();
                if (!recordId.equals(old.getLocation())) continue;

                Long startNanos = PLAYBACK_START.get(old);
                long ticks = 0L;
                boolean haveTicks = false;
                if (minecraft.level != null) {
                    BlockEntity blockEntity = minecraft.level.getBlockEntity(entry.getKey());
                    if (blockEntity instanceof JukeboxBlockEntity jukebox) {
                        JukeboxSongPlayer songPlayer = jukebox.getSongPlayer();
                        if (!songPlayer.isPlaying()) continue;
                        ticks = songPlayer.getTicksSinceSongStarted();
                        haveTicks = true;
                    }
                }
                if (!haveTicks) {
                    // 有些唱片声音不来自唱片机（或者测试环境没有世界），按实际经过了多久来续播。
                    if (startNanos == null) continue;
                    ticks = (System.nanoTime() - startNanos) / 50_000_000L;
                }

                long skipFrames = ticks * MonoOggEncoder.SAMPLE_RATE / 20L;
                SoundInstance replacement = new SeekableJukeboxSoundInstance(
                        soundEvent,
                        Vec3.atCenterOf(entry.getKey()),
                        MonoMusicGenerator.outputPath(track),
                        skipFrames);

                minecraft.getSoundManager().stop(old);
                entry.setValue(replacement);
                PLAYBACK_START.remove(old);
                minecraft.getSoundManager().play(replacement);
                ConfluenceMusic.LOGGER.info("[MonoMusic] Switched active jukebox playback to mono for {} at {} ({} ticks)",
                        track, entry.getKey(), ticks);
            }
        } catch (Throwable throwable) {
            ConfluenceMusic.LOGGER.error("[MonoMusic] Failed to replace active jukebox playback for {}", track, throwable);
        }
    }

    private static boolean inject(SoundManager soundManager, String track, Resource source) {
        ResourceLocation recordId = MonoMusicGenerator.recordSoundId(track);
        WeighedSoundEvents original = soundManager.getSoundEvent(recordId);
        Sound stereo = null;
        if (original != null) {
            Sound candidate = original.getSound(RandomSource.create());
            if (candidate != SoundManager.EMPTY_SOUND && candidate != SoundManager.INTENTIONALLY_EMPTY_SOUND) {
                stereo = candidate;
            }
        }
        if (stereo == null) {
            // 新加的曲目即使还没有补进模组自带的 sounds.json，也能在这里回退到原立体声文件。
            stereo = new Sound(
                    ConfluenceMusic.asResource(track),
                    ConstantFloat.of(0.4F),
                    ConstantFloat.of(1.0F),
                    1,
                    Sound.Type.FILE,
                    true,
                    false,
                    16);
        }

        Path monoFile = MonoMusicGenerator.outputPath(track);
        ResourceLocation monoLocation = ConfluenceMusic.asResource("music/" + track);
        ResourceLocation monoPath = Sound.SOUND_LISTER.idToFile(monoLocation);
        try {
            Resource monoResource = new Resource(source.source(), () -> {
                if (!Files.isRegularFile(monoFile)) {
                    throw new IOException("Mono record audio has not been generated yet: " + monoFile);
                }
                return Files.newInputStream(monoFile);
            });
            soundManager.soundCache.put(monoPath, monoResource);
        } catch (RuntimeException exception) {
            ConfluenceMusic.LOGGER.warn("[MonoMusic] Could not register mono resource for {}", track, exception);
            return false;
        }

        Sound mono = new Sound(
                monoLocation,
                stereo.getVolume(),
                stereo.getPitch(),
                stereo.getWeight(),
                stereo.getType(),
                stereo.shouldStream(),
                stereo.shouldPreload(),
                stereo.getAttenuationDistance());
        WeighedSoundEvents replacement = new WeighedSoundEvents(recordId, null);
        replacement.addSound(new MonoAwareSound(track, stereo, mono));
        soundManager.registry.put(recordId, replacement);
        return true;
    }

    /// 播放时按文件是否已经生成，在立体声和单声道之间动态选择。
    private static final class MonoAwareSound implements Weighted<Sound> {
        private final String track;
        private final Sound stereo;
        private final Sound mono;

        private MonoAwareSound(String track, Sound stereo, Sound mono) {
            this.track = track;
            this.stereo = stereo;
            this.mono = mono;
        }

        @Override
        public int getWeight() {
            return stereo.getWeight();
        }

        @Override
        public Sound getSound(RandomSource random) {
            return MonoMusicGenerator.isReady(track) ? mono : stereo;
        }

        @Override
        public void preloadIfRequired(SoundEngine engine) {
            // 单声道版本是在游玩过程中才生成的，预加载没有意义；这里也不预加载立体声版本。
        }
    }
}
