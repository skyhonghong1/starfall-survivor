package com.starfall.survivor.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Fully synthesized audio: sfx tones + adaptive pentatonic background music, mixed into one AudioTrack.
 * No external audio assets are used.
 */
class AudioEngine {
    private val sampleRate = 22050
    private val tau = Math.PI * 2

    private class Voice(
        val wave: Int, var freq0: Double, val freq1: Double, val dur: Double,
        val amp: Double, val music: Boolean, val attack: Double
    ) {
        var t = 0.0
        var phase = 0.0
    }

    private val pending = ConcurrentLinkedQueue<Voice>()
    private val voices = ArrayList<Voice>()
    private val lastSound = HashMap<String, Long>()

    @Volatile private var running = false
    @Volatile private var sfxGain = 0.0
    @Volatile private var musicGain = 0.0
    @Volatile private var musicActive = false
    @Volatile private var musicWave = 1
    @Volatile private var musicBoss = false

    private var track: AudioTrack? = null
    private var thread: Thread? = null

    // music sequencer state (audio thread only)
    private var fade = 0.0
    private var wasActive = false
    private var step = 0
    private var nextNoteSample = 0L
    private var samplePos = 0L
    private var lastBpm = 0.0
    private val pent = intArrayOf(0, 2, 4, 7, 9, 12, 14, 16)
    private val shifts = intArrayOf(0, -3, 2, -5)

    fun start() {
        if (running) return
        running = true
        try {
            val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val bufBytes = max(minBuf, sampleRate / 4) * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val fmt = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(fmt)
                .setBufferSizeInBytes(bufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track?.play()
            thread = Thread({ loop() }, "starfall-audio").also { it.start() }
        } catch (_: Throwable) {
            running = false
        }
    }

    fun release() {
        running = false
        try { track?.stop() } catch (_: Throwable) {}
        try { track?.release() } catch (_: Throwable) {}
        track = null
        thread = null
    }

    fun configure(mute: Boolean, volume: Double, musicMute: Boolean, music: Double) {
        sfxGain = if (mute) 0.0 else volume * 2.0
        musicGain = if (musicMute) 0.0 else music * 2.2
    }

    fun setMusic(active: Boolean, wave: Int, bossAlive: Boolean) {
        musicActive = active
        musicWave = wave
        musicBoss = bossAlive
    }

    fun tone(freq: Double, duration: Double, type: String, volume: Double, slide: Double, channel: String) {
        if (sfxGain <= 0.0) return
        val now = System.nanoTime() / 1_000_000L
        val last = lastSound[channel]
        if (last != null && now - last < 25) return
        lastSound[channel] = now
        if (pending.size > 40) return
        val wave = when (type) {
            "square" -> 1
            "sawtooth" -> 2
            "triangle" -> 3
            else -> 0
        }
        val endFreq = if (slide != 0.0) max(30.0, freq + slide) else freq
        val dur = max(0.01, duration)
        pending.offer(Voice(wave, freq, endFreq, dur, volume, false, 0.0))
    }

    private fun loop() {
        val chunk = 512
        val out = ShortArray(chunk)
        try {
            while (running) {
                // pull new sfx voices
                while (true) {
                    val v = pending.poll() ?: break
                    if (voices.size < 64) voices.add(v)
                }
                // music scheduling
                val target = if (musicActive) 1.0 else 0.0
                fade += (target - fade) * 0.10
                if (musicActive && !wasActive) {
                    nextNoteSample = samplePos + (sampleRate * 0.05).toLong()
                    step = 0
                }
                wasActive = musicActive
                if (fade > 0.02) scheduleMusic(chunk)
                // mix
                for (i in 0 until chunk) {
                    var acc = 0.0
                    var vi = 0
                    while (vi < voices.size) {
                        val v = voices[vi]
                        val g = if (v.music) musicGain * fade else sfxGain
                        acc += v.sample() * g
                        if (v.done()) voices.removeAt(vi) else vi++
                    }
                    val s = (acc * 32767.0).toInt().coerceIn(-32768, 32767)
                    out[i] = s.toShort()
                }
                samplePos += chunk
                val w = track?.write(out, 0, chunk) ?: break
                if (w < 0) break
            }
        } catch (_: Throwable) { }
    }

    private fun Voice.done(): Boolean = t >= dur

    private fun Voice.sample(): Double {
        val p = if (dur <= 0) 1.0 else (t / dur).coerceIn(0.0, 1.0)
        val f = freq0 * (freq1 / freq0).pow(p)
        phase += tau * f / sampleRate
        if (phase > tau) phase -= tau
        val env: Double = if (attack > 0 && t < attack) t / attack
        else 0.001.pow(max(0.0, (t - attack) / max(1e-4, dur - attack)))
        t += 1.0 / sampleRate
        val w = when (wave) {
            1 -> if (sin(phase) >= 0) 1.0 else -1.0
            2 -> 2.0 * (phase / tau) - 1.0
            3 -> 1.0 - 4.0 * abs((phase / tau) - 0.5)
            else -> sin(phase)
        }
        return w * amp * env
    }

    private fun scheduleMusic(chunk: Int) {
        val wave = musicWave
        val boss = musicBoss
        val bpm = 76.0 + min(28.0, wave * 1.3) + if (boss) 18.0 else 0.0
        val beat = 60.0 / bpm
        val stepSamples = beat / 2.0 * sampleRate
        var guard = 0
        while (nextNoteSample <= samplePos + chunk && guard < 4) {
            val s = step % 16
            val bar = (step / 16) % 4
            val shift = shifts[bar]
            if (s % 8 == 0) for (c in intArrayOf(0, 7, 12, 16)) mnote(freqOf(shift + c, -12), beat * 3.4, 3, 0.03, nextNoteSample)
            if (s % 2 == 0) {
                val n = pent[(step * 3 + s) % pent.size]
                mnote(freqOf(shift + n, 0), beat * 1.5, 0, 0.042, nextNoteSample)
            }
            if (s % 4 == 0) mnote(freqOf(shift, -24), beat * 2.6, 3, 0.05, nextNoteSample)
            if (boss && s % 2 == 1) mnote(freqOf(shift + 19, 0), beat * 0.9, 2, 0.02, nextNoteSample)
            step++
            nextNoteSample += stepSamples.toLong()
            guard++
        }
        if (nextNoteSample < samplePos) nextNoteSample = samplePos + 200
    }

    private fun freqOf(semi: Int, oct: Int): Double = 196.0 * 2.0.pow((semi + oct) / 12.0)

    private fun mnote(freq: Double, dur: Double, wave: Int, vol: Double, atSample: Long) {
        if (voices.size > 40) return
        // Voices start immediately at the next chunk boundary; step durations are much longer than a chunk.
        voices.add(Voice(wave, freq, freq, max(0.05, dur), vol, true, 0.03))
    }
}
