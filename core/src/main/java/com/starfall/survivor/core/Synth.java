package com.starfall.survivor.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 实时合成音效与背景音乐，输出 16 位单声道 PCM。 */
public final class Synth {
    public static final int RATE = 22050;
    private static final int MAX_VOICES = 24;
    private static final float[] SCALE = {220f, 261.63f, 293.66f, 329.63f, 392f};
    private static final int[] ARP = {0, 2, 4, 3, 1, 3, 4, 2};

    private static final class Voice {
        int wave, at, length;
        float from, to, volume, phase;
        boolean music;
    }

    private final List<Voice> voices = new ArrayList<>();
    private final float[] lastPlayed = new float[Sfx.values().length];
    private final Random noise = new Random(7);
    private float clock, sfxGain, musicGain, fade, untilStep;
    private int step, wave = 1;
    private boolean music, boss;

    public synchronized void volumes(float sfx, float mus) {
        sfxGain = sfx;
        musicGain = mus;
    }

    public synchronized void music(boolean on, int currentWave, boolean bossAlive) {
        music = on;
        wave = currentWave;
        boss = bossAlive;
    }

    public synchronized void play(Sfx s) {
        int i = s.ordinal();
        if (lastPlayed[i] > 0 && clock - lastPlayed[i] < s.gap) return;
        lastPlayed[i] = clock + 1e-3f;
        add(s.wave, s.from, s.to, s.duration, s.volume, false);
    }

    public synchronized int activeVoices() {
        return voices.size();
    }

    public static float tempo(int wave, boolean boss) {
        return 92 + Math.min(wave, 30) * 1.6f + (boss ? 24 : 0);
    }

    private void add(int type, float from, float to, float duration, float volume, boolean isMusic) {
        if (voices.size() >= MAX_VOICES) voices.remove(0);
        Voice v = new Voice();
        v.wave = type;
        v.from = from;
        v.to = to;
        v.length = Math.max(1, (int) (duration * RATE));
        v.volume = volume;
        v.music = isMusic;
        voices.add(v);
    }

    private void sequence() {
        float beat = 60 / tempo(wave, boss) / 2;
        int s = step++ % 16;
        add(0, SCALE[ARP[s % 8]] * 2, SCALE[ARP[s % 8]] * 2, beat * .9f, .10f, true);
        if (s % 4 == 0) {
            float root = SCALE[(s / 4 * 3) % 5] / 2;
            add(2, root, root, beat * 2, .16f, true);
        }
        if (s % 8 == 0) add(0, SCALE[(s / 8) * 2] , SCALE[(s / 8) * 2], beat * 7, .07f, true);
        if (boss && s % 2 == 1) add(1, SCALE[ARP[(s + 3) % 8]] * 4, SCALE[ARP[(s + 3) % 8]] * 4, beat * .3f, .05f, true);
        untilStep += beat;
    }

    public synchronized void mix(short[] out) {
        for (int n = 0; n < out.length; n++) {
            // 约 1.2 秒淡入淡出
            fade += ((music ? 1 : 0) - fade) * (1f / (RATE * .4f));
            if (music) {
                untilStep -= 1f / RATE;
                if (untilStep <= 0) sequence();
            }
            float sum = 0;
            for (int i = voices.size() - 1; i >= 0; i--) {
                Voice v = voices.get(i);
                float t = (float) v.at / v.length;
                v.phase += (v.from + (v.to - v.from) * t) / RATE;
                v.phase -= (float) Math.floor(v.phase);
                float sample;
                if (v.wave == 0) sample = (float) Math.sin(v.phase * Math.PI * 2);
                else if (v.wave == 1) sample = Math.abs(v.phase * 4 - 2) - 1;
                else if (v.wave == 2) sample = v.phase < .5f ? .6f : -.6f;
                else if (v.wave == 3) sample = v.phase * 2 - 1;
                else sample = noise.nextFloat() * 2 - 1;
                float envelope = Math.min(1, v.at / (RATE * .005f)) * (1 - t);
                sum += sample * envelope * v.volume * (v.music ? musicGain * fade : sfxGain);
                if (++v.at >= v.length) voices.remove(i);
            }
            out[n] = (short) (Math.max(-1, Math.min(1, sum)) * 32000);
            clock += 1f / RATE;
        }
    }
}
