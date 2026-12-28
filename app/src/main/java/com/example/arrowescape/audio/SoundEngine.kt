package com.example.arrowescape.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.arrowescape.game.model.ArrowType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * STING GAMES Procedural Monochrome Sound & Haptics Synthesizer.
 * Generates crisp synthesized audio cues for the studio motion-graphics intro,
 * arrow types, combo escalations, bomb blasts, unlock arpeggios, servo clicks,
 * and an atmospheric pulse soundtrack — zero external audio dependencies.
 */
class SoundEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile var musicVolume: Float = 0.35f
    @Volatile var sfxVolume: Float = 0.78f
    @Volatile var vibrationEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true

    private var ambientJob: Job? = null
    private var isResumed: Boolean = false
    private var inGameplay: Boolean = false

    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    fun setScreenMode(gameplay: Boolean) {
        inGameplay = gameplay
    }

    fun onResume() {
        isResumed = true
        startAmbientLoopIfNeeded()
    }

    fun onPause() {
        isResumed = false
        ambientJob?.cancel()
        ambientJob = null
    }

    fun updateSettings(music: Float, sfx: Float, vibration: Boolean, haptics: Boolean) {
        musicVolume = music.coerceIn(0f, 1f)
        sfxVolume = sfx.coerceIn(0f, 1f)
        vibrationEnabled = vibration
        hapticsEnabled = haptics
        if (musicVolume <= 0.01f) {
            ambientJob?.cancel()
            ambientJob = null
        } else if (isResumed) {
            startAmbientLoopIfNeeded()
        }
    }

    private fun startAmbientLoopIfNeeded() {
        if (ambientJob?.isActive == true || musicVolume <= 0.01f) return
        ambientJob = scope.launch {
            // Atmospheric minor progression: Cm -> Ab -> Bb -> Gm
            val chords = listOf(
                doubleArrayOf(130.81, 155.56, 196.00, 261.63),
                doubleArrayOf(103.83, 130.81, 155.56, 207.65),
                doubleArrayOf(116.54, 146.83, 174.61, 233.08),
                doubleArrayOf(98.00, 116.54, 146.83, 196.00)
            )
            var idx = 0
            while (isActive && isResumed && musicVolume > 0.01f) {
                val vol = musicVolume * (if (inGameplay) 0.14f else 0.18f)
                playAmbientPad(chords[idx % chords.size], durationMs = 3800, gain = vol)
                idx++
                delay(3550)
            }
        }
    }

    /** Subtle filtered anticipation swell as the intro shutter opens. Respects sfxVolume. */
    fun playStudioIntroSweep() {
        val master = sfxVolume
        if (master <= 0.01f) return
        scope.launch {
            try {
                val durationMs = 520
                val totalSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(totalSamples)
                var phase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / totalSamples.coerceAtLeast(1)
                    val freq = 92.0 + t * t * 240.0
                    phase += (2.0 * PI * freq) / sampleRate
                    val env = sin(t * PI) * t
                    val s = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.18) * env * 0.24 * master
                    buffer[i] = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
                }
                writePcm(buffer)
            } catch (_: Exception) {}
        }
    }

    /** Crisp mechanical frame-lock tick for kinetic bar slashes. Respects sfxVolume. */
    fun playStudioIntroLockTick(pitchScale: Double = 1.0) {
        playToneSequence(
            listOf(
                ToneStep(520.0 * pitchScale, 280.0 * pitchScale, 42, 0.22f, Wave.TRIANGLE)
            )
        )
    }

    /** Signature synthesized Sting Games studio chime synced to emblem lock-in. Respects sfxVolume. */
    fun playStudioIntroChime() {
        val master = sfxVolume
        if (master <= 0.01f) return
        scope.launch {
            try {
                // Sub impact + crystalline fifth/ninth chime chord (C3, G4, C5, D5, G5)
                val durationMs = 1350
                val totalSamples = (sampleRate * durationMs) / 1000
                val buffer = ShortArray(totalSamples)
                val freqs = doubleArrayOf(130.81, 392.00, 523.25, 587.33, 783.99)
                val weights = doubleArrayOf(0.32, 0.24, 0.26, 0.12, 0.18)
                val phases = DoubleArray(freqs.size)
                var subPhase = 0.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / totalSamples.coerceAtLeast(1)
                    val attack = (i / 140.0).coerceAtMost(1.0)
                    val chordDecay = exp(-t * 2.45)
                    var mix = 0.0
                    for (k in freqs.indices) {
                        val detune = 1.0 + (k - 2) * 0.0008
                        phases[k] += (2.0 * PI * freqs[k] * detune) / sampleRate
                        val harmonic = if (k == 0) sin(phases[k]) else sin(phases[k]) * 0.8 + sin(phases[k] * 2.0) * 0.2
                        mix += harmonic * weights[k]
                    }
                    // Tight sub-drop punch on the very first 140ms of emblem lock-in
                    val subFreq = 115.0 * exp(-t * 6.5) + 46.0
                    subPhase += (2.0 * PI * subFreq) / sampleRate
                    val subPunch = sin(subPhase) * exp(-t * 11.0) * 0.42

                    val sample = (mix * attack * chordDecay * 0.56 + subPunch) * master
                    buffer[i] = (sample.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
                }
                writePcm(buffer)
            } catch (_: Exception) {}
        }
        pulseHaptic(22L, 120)
    }

    fun playButtonClick() {
        playToneSequence(listOf(ToneStep(620.0, 480.0, 35, 0.25f, Wave.SINE)))
        pulseHaptic(10L, 42)
    }

    fun playArrowSelect() {
        playToneSequence(listOf(ToneStep(460.0, 660.0, 50, 0.28f, Wave.SINE)))
        pulseHaptic(12L, 52)
    }

    /**
     * Plays a distinct audio signature tailored to the specific [ArrowType] & combo multiplier!
     */
    fun playArrowEscape(type: ArrowType = ArrowType.NORMAL, comboIndex: Int = 1) {
        val pitch = 1.0 + (comboIndex.coerceIn(1, 10) - 1) * 0.055
        when (type) {
            ArrowType.NORMAL -> playToneSequence(
                listOf(
                    ToneStep(380.0 * pitch, 790.0 * pitch, 105, 0.36f, Wave.SINE),
                    ToneStep(790.0 * pitch, 1020.0 * pitch, 65, 0.20f, Wave.TRIANGLE)
                )
            )
            ArrowType.KEY -> playToneSequence(
                listOf(
                    ToneStep(659.25 * pitch, 659.25 * pitch, 75, 0.34f, Wave.SINE),
                    ToneStep(987.77 * pitch, 987.77 * pitch, 95, 0.36f, Wave.TRIANGLE),
                    ToneStep(1318.51 * pitch, 1567.98 * pitch, 140, 0.32f, Wave.SINE)
                )
            )
            ArrowType.LOCKED -> playToneSequence(
                listOf(
                    ToneStep(440.0 * pitch, 880.0 * pitch, 115, 0.38f, Wave.TRIANGLE)
                )
            )
            ArrowType.DOUBLE -> playToneSequence(
                listOf(
                    ToneStep(300.0 * pitch, 640.0 * pitch, 75, 0.36f, Wave.SQUARE_SOFT),
                    ToneStep(520.0 * pitch, 1060.0 * pitch, 95, 0.34f, Wave.SINE)
                )
            )
            ArrowType.GHOST -> playToneSequence(
                listOf(
                    ToneStep(740.0 * pitch, 440.0 * pitch, 90, 0.24f, Wave.SINE),
                    ToneStep(520.0 * pitch, 1280.0 * pitch, 145, 0.28f, Wave.SINE)
                )
            )
            ArrowType.ROTATING -> playToneSequence(
                listOf(
                    ToneStep(420.0 * pitch, 920.0 * pitch, 95, 0.34f, Wave.TRIANGLE)
                )
            )
            ArrowType.TIMER -> playToneSequence(
                listOf(
                    ToneStep(880.0, 1174.66, 70, 0.36f, Wave.TRIANGLE),
                    ToneStep(1174.66, 1760.0, 145, 0.34f, Wave.SINE)
                )
            )
            ArrowType.BOMB -> playBombBlast()
        }
        if (type == ArrowType.BOMB) {
            pulseVibration(longArrayOf(0, 45, 25, 65))
        } else {
            pulseHaptic(20L, (90 + comboIndex * 10).coerceAtMost(220))
        }
    }

    fun playDoubleStageCrack() {
        playToneSequence(
            listOf(
                ToneStep(520.0, 290.0, 70, 0.36f, Wave.SQUARE_SOFT),
                ToneStep(680.0, 920.0, 80, 0.28f, Wave.TRIANGLE)
            )
        )
        pulseHaptic(24L, 140)
    }

    fun playRotateClick() {
        playToneSequence(
            listOf(
                ToneStep(320.0, 490.0, 42, 0.30f, Wave.TRIANGLE),
                ToneStep(540.0, 420.0, 28, 0.18f, Wave.SINE)
            )
        )
        pulseHaptic(14L, 75)
    }

    fun playUnlockBurst() {
        playToneSequence(
            listOf(
                ToneStep(523.25, 659.25, 65, 0.30f, Wave.SINE),
                ToneStep(783.99, 1046.5, 110, 0.32f, Wave.TRIANGLE)
            )
        )
    }

    private fun playBombBlast() {
        playToneSequence(
            listOf(
                ToneStep(180.0, 48.0, 210, 0.56f, Wave.SQUARE_SOFT),
                ToneStep(420.0, 980.0, 120, 0.26f, Wave.SINE)
            )
        )
    }

    fun playInvalidMove() {
        playToneSequence(
            listOf(
                ToneStep(190.0, 125.0, 85, 0.40f, Wave.SQUARE_SOFT),
                ToneStep(140.0, 95.0, 85, 0.28f, Wave.SINE)
            )
        )
        pulseVibration(longArrayOf(0, 26, 34, 22))
    }

    fun playHint() {
        playToneSequence(
            listOf(
                ToneStep(587.33, 587.33, 65, 0.28f, Wave.SINE),
                ToneStep(880.0, 1174.66, 140, 0.32f, Wave.TRIANGLE)
            )
        )
        pulseHaptic(15L, 65)
    }

    fun playCoinCollect() {
        playToneSequence(
            listOf(
                ToneStep(987.77, 987.77, 60, 0.30f, Wave.SINE),
                ToneStep(1318.51, 1567.98, 125, 0.34f, Wave.TRIANGLE)
            )
        )
    }

    fun playStarPop(starNumber: Int) {
        val base = when (starNumber) {
            1 -> 523.25
            2 -> 659.25
            else -> 783.99
        }
        playToneSequence(listOf(ToneStep(base, base * 1.15, 115, 0.34f, Wave.TRIANGLE)))
        pulseHaptic(18L, 85)
    }

    fun playVictory(isBoss: Boolean = false) {
        val steps = if (isBoss) {
            listOf(
                ToneStep(392.0, 392.0, 90, 0.38f, Wave.TRIANGLE),
                ToneStep(523.25, 523.25, 90, 0.38f, Wave.TRIANGLE),
                ToneStep(659.25, 659.25, 100, 0.40f, Wave.TRIANGLE),
                ToneStep(783.99, 783.99, 110, 0.42f, Wave.SINE),
                ToneStep(1046.50, 1318.51, 320, 0.46f, Wave.SINE)
            )
        } else {
            listOf(
                ToneStep(523.25, 523.25, 85, 0.36f, Wave.SINE),
                ToneStep(659.25, 659.25, 85, 0.36f, Wave.SINE),
                ToneStep(783.99, 783.99, 105, 0.38f, Wave.TRIANGLE),
                ToneStep(1046.50, 1046.50, 260, 0.42f, Wave.SINE)
            )
        }
        playToneSequence(steps)
        pulseVibration(longArrayOf(0, 35, 45, 55))
    }

    fun playMenuTransition() {
        playToneSequence(listOf(ToneStep(340.0, 560.0, 60, 0.16f, Wave.SINE)))
    }

    private fun pulseHaptic(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        } catch (_: Exception) {}
    }

    private fun pulseVibration(pattern: LongArray) {
        if (!vibrationEnabled) return
        try {
            val v = vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, -1)
            }
        } catch (_: Exception) {}
    }

    private enum class Wave { SINE, TRIANGLE, SQUARE_SOFT }

    private data class ToneStep(
        val startFreq: Double,
        val endFreq: Double,
        val durationMs: Int,
        val gain: Float,
        val wave: Wave
    )

    private fun sampleWave(phase: Double, wave: Wave): Double = when (wave) {
        Wave.SINE -> sin(phase)
        Wave.TRIANGLE -> (2.0 / PI) * kotlin.math.asin(sin(phase))
        Wave.SQUARE_SOFT -> sin(phase) * 0.72 + sin(phase * 3.0) * 0.22
    }

    private fun playToneSequence(steps: List<ToneStep>) {
        val master = sfxVolume
        if (master <= 0.01f) return
        scope.launch {
            try {
                val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
                if (totalSamples <= 0) return@launch
                val buffer = ShortArray(totalSamples)
                var cursor = 0
                var phase = 0.0
                for (step in steps) {
                    val count = (sampleRate * step.durationMs) / 1000
                    for (i in 0 until count) {
                        val t = i.toDouble() / count.coerceAtLeast(1)
                        val freq = step.startFreq + (step.endFreq - step.startFreq) * t
                        phase += (2.0 * PI * freq) / sampleRate
                        val attack = (i / 80.0).coerceAtMost(1.0)
                        val decay = exp(-t * 3.1)
                        val s = sampleWave(phase, step.wave) * attack * decay * step.gain * master
                        if (cursor < buffer.size) {
                            buffer[cursor++] = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
                        }
                    }
                }
                writePcm(buffer)
            } catch (_: Exception) {}
        }
    }

    private suspend fun playAmbientPad(freqs: DoubleArray, durationMs: Int, gain: Float) {
        if (gain <= 0.002f) return
        try {
            val totalSamples = (sampleRate * durationMs) / 1000
            val buffer = ShortArray(totalSamples)
            val phases = DoubleArray(freqs.size)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / totalSamples
                val env = sin(t * PI)
                var mix = 0.0
                for (k in freqs.indices) {
                    phases[k] += (2.0 * PI * freqs[k]) / sampleRate
                    mix += (sin(phases[k]) * 0.8 + sin(phases[k] * 2.0) * 0.12) / freqs.size
                }
                buffer[i] = ((mix * env * gain).coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            }
            writePcm(buffer)
        } catch (_: Exception) {}
    }

    private suspend fun writePcm(samples: ShortArray) {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return
            val bufSize = minBuf.coerceAtLeast(samples.size * 2)
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.write(samples, 0, samples.size)
            track.play()
            delay((samples.size * 1000L) / sampleRate + 60L)
        } catch (_: Exception) {
        } finally {
            try { track?.stop() } catch (_: Exception) {}
            try { track?.release() } catch (_: Exception) {}
        }
    }
}
