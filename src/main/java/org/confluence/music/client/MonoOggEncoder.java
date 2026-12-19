package org.confluence.music.client;

import biniu.ogg.Packet;
import biniu.ogg.Page;
import biniu.ogg.StreamState;
import biniu.vorbis.*;

import java.io.IOException;
import java.io.OutputStream;

/// 把已混成单声道的 PCM 重新编码成 Ogg Vorbis。
///
/// 只负责编码，不负责解码和采样率转换，见 {@link MonoMusicGenerator}。
/// 输出固定为 44.1 kHz、单声道：既是 Minecraft 能直接播放的 Ogg Vorbis，
/// 也避开了当前纯 Java 编码器在 48 kHz 模板下的几个问题。
final class MonoOggEncoder {
    /// 唱片音频统一使用的采样率。
    static final int SAMPLE_RATE = 44100;
    /// VBR 质量。0.6 大约是 100 kbps 左右的单声道码率，足够游戏内播放。
    private static final float VBR_QUALITY = 0.6F;
    private static final int BUFFER_SIZE = 1024;

    private final OutputStream out;
    private final DspState dsp = new DspState();
    private final Block block;
    private final StreamState stream = new StreamState();
    private final Page page = new Page();
    private final Packet packet = new Packet();
    private final float[] buffer = new float[BUFFER_SIZE];
    private int buffered;
    private boolean finished;

    MonoOggEncoder(OutputStream out, int serial) throws IOException {
        this.out = out;

        Info info = new Info();
        info.init();
        int result = new VorbisEnc().initVBR(info, 1, SAMPLE_RATE, VBR_QUALITY);
        if (result != 0) {
            throw new IOException("Vorbis encoder init failed: " + result);
        }
        result = dsp.analysisInit(info);
        if (result != 0) {
            throw new IOException("Vorbis analysis init failed: " + result);
        }
        block = new Block(dsp);
        result = block.blockInit(dsp);
        if (result != 0) {
            throw new IOException("Vorbis block init failed: " + result);
        }

        Comment comment = new Comment();
        comment.init();
        comment.addTag("ENCODER", "ConfluenceMusic");

        Packet identification = new Packet();
        Packet commentHeader = new Packet();
        Packet setupHeader = new Packet();
        result = dsp.analysisHeaderOut(comment, identification, commentHeader, setupHeader);
        if (result != 0) {
            throw new IOException("Vorbis header generation failed: " + result);
        }

        stream.init(serial);
        stream.packetIn(identification);
        stream.packetIn(commentHeader);
        stream.packetIn(setupHeader);
        while (stream.pageOut(page)) {
            writePage();
        }
    }

    /// 写入任意长度的单声道 PCM（采样率必须为 [#SAMPLE_RATE]）。
    void write(float[] samples, int count) throws IOException {
        if (finished) throw new IllegalStateException("Encoder already finished");
        int offset = 0;
        while (count > 0) {
            int take = Math.min(BUFFER_SIZE - buffered, count);
            System.arraycopy(samples, offset, buffer, buffered, take);
            buffered += take;
            offset += take;
            count -= take;
            if (buffered == BUFFER_SIZE) {
                encodeBufferedBlock();
            }
        }
    }

    /// 结束编码并写出尾页。之后不能再调用 [#write]。
    void finish() throws IOException {
        if (finished) return;
        if (buffered > 0) {
            encodeBufferedBlock();
        }
        int result = dsp.analysisWrote(0);
        if (result != 0) {
            throw new IOException("Vorbis end-of-stream failed: " + result);
        }
        drainBlocks();
        while (stream.flush(page)) {
            writePage();
        }
        out.flush();
        finished = true;
    }

    private void encodeBufferedBlock() throws IOException {
        float[][] pcm = dsp.analysisBuffer(buffered);
        System.arraycopy(buffer, 0, pcm[0], dsp.pcm_current, buffered);
        int result = dsp.analysisWrote(buffered);
        if (result != 0) {
            throw new IOException("Vorbis analysis failed: " + result);
        }
        buffered = 0;
        drainBlocks();
    }

    private void drainBlocks() throws IOException {
        while (block.analysisBlockOut()) {
            int result = block.analysis(null);
            if (result != 0) {
                throw new IOException("Vorbis analysis block failed: " + result);
            }
            result = block.bitrateAddBlock();
            if (result != 0) {
                throw new IOException("Vorbis bitrate pass failed: " + result);
            }
            while (dsp.bitrateFlushPacket(packet)) {
                stream.packetIn(packet);
                while (stream.pageOut(page)) {
                    writePage();
                }
            }
        }
    }

    private void writePage() throws IOException {
        out.write(page.header_base, page.header, page.header_len);
        out.write(page.body_base, page.body, page.body_len);
    }
}
