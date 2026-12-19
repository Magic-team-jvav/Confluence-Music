package org.confluence.music.client;

import net.minecraft.Util;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/// 唱片机正在播放的立体声版本被替换成单声道版本时使用的声音实例。
///
/// 它和 [SimpleSoundInstance#forJukeboxSong] 一样是 `RECORDS` 音源、4 倍音量、线性衰减，
/// 但会从单声道文件里跳过已经播放过的采样，这样换过去不会从头开始。
final class SeekableJukeboxSoundInstance extends SimpleSoundInstance {
    private final Path monoFile;
    private final long skipFrames;

    SeekableJukeboxSoundInstance(SoundEvent sound, Vec3 pos, Path monoFile, long skipFrames) {
        super(sound, SoundSource.RECORDS, 4.0F, 1.0F, SoundInstance.createUnseededRandom(), pos.x, pos.y, pos.z);
        this.monoFile = monoFile;
        this.skipFrames = Math.max(0L, skipFrames);
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new SkippingAudioStream(new JOrbisAudioStream(Files.newInputStream(this.monoFile)), this.skipFrames);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }, Util.nonCriticalIoPool());
    }

    /// 从开头丢掉指定帧数，然后再把剩余 PCM 交给 OpenAL。
    private static final class SkippingAudioStream implements AudioStream {
        private final AudioStream delegate;
        private long bytesToSkip;

        private SkippingAudioStream(JOrbisAudioStream delegate, long skipFrames) {
            this.delegate = delegate;
            AudioFormat format = delegate.getFormat();
            int bytesPerSample = Math.max(1, (format.getSampleSizeInBits() + 7) / 8);
            int frameSize = Math.max(1, format.getChannels() * bytesPerSample);
            this.bytesToSkip = skipFrames * frameSize;
        }

        @Override
        public AudioFormat getFormat() {
            return this.delegate.getFormat();
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            while (this.bytesToSkip > 0L) {
                int want = (int) Math.min(this.bytesToSkip, Math.max(size, 8192));
                ByteBuffer buffer = this.delegate.read(want);
                if (buffer == null) return null;

                int available = buffer.remaining();
                if (available <= this.bytesToSkip) {
                    this.bytesToSkip -= available;
                } else {
                    buffer.position(buffer.position() + (int) this.bytesToSkip);
                    this.bytesToSkip = 0L;
                    return buffer;
                }
            }
            return this.delegate.read(size);
        }

        @Override
        public void close() throws IOException {
            this.delegate.close();
        }
    }
}
