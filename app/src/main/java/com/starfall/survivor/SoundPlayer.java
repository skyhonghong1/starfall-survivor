package com.starfall.survivor;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

import com.starfall.survivor.core.Synth;

/** 把 Synth 的 PCM 送进 AudioTrack。只在前台且有过用户操作后运行。 */
final class SoundPlayer {
    final Synth synth = new Synth();
    private volatile boolean running;
    private Thread thread;

    void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "starfall-audio");
        thread.start();
    }

    void stop() {
        running = false;
        if (thread == null) return;
        try {
            thread.join(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }

    private void loop() {
        int min = AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) return;
        AudioTrack track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(Synth.RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build())
                .setBufferSizeInBytes(Math.max(min, 2048 * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build();
        short[] buffer = new short[512];
        try {
            track.play();
            while (running) {
                synth.mix(buffer);
                if (track.write(buffer, 0, buffer.length) < 0) break;
            }
        } catch (RuntimeException e) {
            // 声音出错只静音，不拖垮整个游戏
            Log.e("starfall", "audio", e);
        } finally {
            track.release();
        }
    }
}
