package com.example.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.AlarmSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class AlarmSoundPlayer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var targetGain: Float = 1.0f

    @Volatile
    private var isDucked: Boolean = false

    @Volatile
    private var isPlayingInternal: Boolean = false

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun start(
        sound: AlarmSound,
        vibrate: Boolean,
        volumePercent: Float = 1.0f,
    ) {
        stop()
        targetGain = volumePercent.coerceIn(0.2f, 1.0f)
        isDucked = false
        isPlayingInternal = true

        if (vibrate) {
            startVibration()
        }

        playJob = scope.launch {
            val sampleRate = 22050
            val pcm = synthesizeLoopBuffer(sound, sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(pcm.size * 2)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }.getOrNull()

            audioTrack = track
            track?.let {
                applyVolume(it)
                runCatching { it.play() }
                while (isActive && isPlayingInternal) {
                    applyVolume(it)
                    val written = runCatching {
                        it.write(pcm, 0, pcm.size)
                    }.getOrDefault(-1)
                    if (written <= 0) {
                        delay(50)
                    }
                }
            }
        }
    }

    fun previewBriefly(sound: AlarmSound, durationMs: Long = 2200L) {
        stop()
        targetGain = 0.72f
        isDucked = false
        isPlayingInternal = true
        playJob = scope.launch {
            val sampleRate = 22050
            val pcm = synthesizeLoopBuffer(sound, sampleRate)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(pcm.size * 2)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }.getOrNull()

            audioTrack = track
            val start = System.currentTimeMillis()
            track?.let {
                it.setVolume(targetGain)
                runCatching { it.play() }
                while (isActive && isPlayingInternal && System.currentTimeMillis() - start < durationMs) {
                    runCatching { it.write(pcm, 0, pcm.size) }
                }
            }
            stop()
        }
    }

    /** Lowers alarm volume while user is framing a live proof photo; resumes full volume on fail. */
    fun setDucked(ducked: Boolean) {
        isDucked = ducked
        audioTrack?.let { applyVolume(it) }
    }

    fun playAlertBurst() {
        // Brief haptic pulse for failed verification
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 180), -1),
                )
            }
        }
    }

    private fun applyVolume(track: AudioTrack) {
        val effective = if (isDucked) (targetGain * 0.22f).coerceAtLeast(0.12f) else targetGain
        runCatching { track.setVolume(effective) }
    }

    private fun startVibration() {
        runCatching {
            val pattern = longArrayOf(0, 500, 260, 500, 260)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    fun stop() {
        isPlayingInternal = false
        playJob?.cancel()
        playJob = null
        audioTrack?.let {
            runCatching {
                it.pause()
                it.flush()
                it.stop()
                it.release()
            }
        }
        audioTrack = null
        runCatching { vibrator?.cancel() }
    }

    private fun synthesizeLoopBuffer(sound: AlarmSound, sampleRate: Int): ShortArray {
        val durationSec = 1.6
        val count = (sampleRate * durationSec).toInt()
        val buf = ShortArray(count)
        var phase = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val sample: Double = when (sound) {
                AlarmSound.SIREN -> {
                    val cycle = (t % 0.8) / 0.8
                    val freq = sound.baseFreqHz + (sound.altFreqHz - sound.baseFreqHz) * cycle
                    phase += 2.0 * PI * freq / sampleRate
                    (sin(phase) * 0.8 + sin(phase * 2.0) * 0.2).coerceIn(-1.0, 1.0)
                }

                AlarmSound.PULSE -> {
                    val slot = ((t * 1000.0) % 800.0)
                    val active = slot in 0.0..120.0 || slot in 200.0..320.0 || slot in 400.0..520.0
                    if (active) {
                        phase += 2.0 * PI * sound.baseFreqHz / sampleRate
                        val raw = sin(phase)
                        if (raw >= 0) 0.88 else -0.88
                    } else {
                        0.0
                    }
                }

                AlarmSound.RADAR -> {
                    val freq = if ((t % 0.8) < 0.4) sound.baseFreqHz else sound.altFreqHz
                    val env = if ((t % 0.4) < 0.34) 1.0 else 0.0
                    phase += 2.0 * PI * freq / sampleRate
                    sin(phase) * env * 0.9
                }

                AlarmSound.CHIME -> {
                    val noteIdx = ((t * 4.0).toInt()) % 4
                    val freq = when (noteIdx) {
                        0 -> 784.0
                        1 -> 987.77
                        2 -> 1174.66
                        else -> 1567.98
                    }
                    val localT = (t * 4.0) % 1.0
                    val env = (1.0 - localT).coerceIn(0.0, 1.0)
                    phase += 2.0 * PI * freq / sampleRate
                    (sin(phase) * 0.75 + sin(phase * 2.0) * 0.25) * env * 0.9
                }

                AlarmSound.OVERDRIVE -> {
                    val slot = (t % 0.32)
                    val freq = if (slot < 0.16) sound.baseFreqHz else sound.altFreqHz
                    phase += 2.0 * PI * freq / sampleRate
                    val s1 = sin(phase)
                    val s2 = sin(phase * 1.5)
                    ((s1 * 0.7 + s2 * 0.3) * 1.35).coerceIn(-0.98, 0.98)
                }
            }
            buf[i] = (sample * Short.MAX_VALUE * 0.92).toInt().toShort()
        }
        return buf
    }
}
