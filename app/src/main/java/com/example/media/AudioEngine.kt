package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.MusicMood
import com.example.model.StoryLanguage
import com.example.model.VoiceStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

const val MASTER_SAMPLE_RATE = 44_100

data class TtsClipResult(
    val pcmSamples: ShortArray,
    val usedHindiVoice: Boolean,
    val ttsAvailable: Boolean,
)

/**
 * Generates real FREE on-device Hindi & English voice narration and dialogue WAV files
 * via Android TextToSpeech.synthesizeToFile().
 */
class TtsNarrationGenerator(private val context: Context) {
    private val tag = "TtsNarrationGenerator"

    suspend fun synthesizeLine(
        text: String,
        language: StoryLanguage,
        voiceStyle: VoiceStyle,
        pitchMultiplier: Float = 1.0f,
    ): TtsClipResult {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return TtsClipResult(ShortArray(0), usedHindiVoice = false, ttsAvailable = true)
        }

        val outFile = File(context.cacheDir, "tts_${UUID.randomUUID()}.wav")
        return try {
            val result = withTimeoutOrNull(18_000L) {
                synthesizeToWavInternal(cleaned, language, voiceStyle, pitchMultiplier, outFile)
            }
            if (result != null && result.first && outFile.exists() && outFile.length() > 44L) {
                val pcm = WavCodec.readWavToMono44100(outFile)
                TtsClipResult(
                    pcmSamples = pcm,
                    usedHindiVoice = result.second,
                    ttsAvailable = true,
                )
            } else {
                Log.w(tag, "TTS unavailable or timed out for line; continuing without voice clip")
                TtsClipResult(ShortArray(0), usedHindiVoice = false, ttsAvailable = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "TTS synthesis failed", e)
            TtsClipResult(ShortArray(0), usedHindiVoice = false, ttsAvailable = false)
        } finally {
            outFile.delete()
        }
    }

    private suspend fun synthesizeToWavInternal(
        text: String,
        language: StoryLanguage,
        voiceStyle: VoiceStyle,
        pitchMultiplier: Float,
        outFile: File,
    ): Pair<Boolean, Boolean> = suspendCancellableCoroutine { cont ->
        var ttsRef: TextToSpeech? = null
        val utteranceId = "momo_${UUID.randomUUID()}"

        fun finish(ok: Boolean, hindiUsed: Boolean) {
            runCatching { ttsRef?.stop() }
            runCatching { ttsRef?.shutdown() }
            if (cont.isActive) {
                cont.resume(ok to hindiUsed)
            }
        }

        cont.invokeOnCancellation {
            runCatching { ttsRef?.stop() }
            runCatching { ttsRef?.shutdown() }
        }

        ttsRef = TextToSpeech(context.applicationContext) { status ->
            val engine = ttsRef
            if (status != TextToSpeech.SUCCESS || engine == null) {
                finish(false, false)
                return@TextToSpeech
            }

            val wantsHindi = language == StoryLanguage.HINDI || language == StoryLanguage.BILINGUAL
            var hindiUsed = false
            if (wantsHindi) {
                val hiRes = engine.setLanguage(Locale.forLanguageTag("hi-IN"))
                if (hiRes != TextToSpeech.LANG_MISSING_DATA && hiRes != TextToSpeech.LANG_NOT_SUPPORTED) {
                    hindiUsed = true
                } else {
                    val enInRes = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                    if (enInRes == TextToSpeech.LANG_MISSING_DATA || enInRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                }
            } else {
                val enInRes = engine.setLanguage(Locale.forLanguageTag("en-IN"))
                if (enInRes == TextToSpeech.LANG_MISSING_DATA || enInRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
            }

            engine.setSpeechRate(voiceStyle.speechRate.coerceIn(0.65f, 1.35f))
            engine.setPitch((voiceStyle.basePitch * pitchMultiplier).coerceIn(0.6f, 1.6f))

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) {
                    if (id == utteranceId) finish(true, hindiUsed)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == utteranceId) finish(false, hindiUsed)
                }

                override fun onError(id: String?, errorCode: Int) {
                    if (id == utteranceId) finish(false, hindiUsed)
                }
            })

            val queued = engine.synthesizeToFile(text, Bundle(), outFile, utteranceId)
            if (queued != TextToSpeech.SUCCESS) {
                finish(false, hindiUsed)
            }
        }
    }
}

/**
 * Real WAV reader and 16-bit mono PCM audio mixer.
 */
object WavCodec {

    fun readWavToMono44100(file: File): ShortArray {
        val bytes = file.readBytes()
        if (bytes.size < 44) return ShortArray(0)

        var pos = 12
        var channels = 1
        var sampleRate = MASTER_SAMPLE_RATE
        var bitsPerSample = 16
        var dataStart = -1
        var dataSize = 0

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(pos + 4).coerceAtLeast(0)
            val bodyStart = pos + 8
            if (chunkId == "fmt " && chunkSize >= 16 && bodyStart + 16 <= bytes.size) {
                channels = buf.getShort(bodyStart + 2).toInt().coerceAtLeast(1)
                sampleRate = buf.getInt(bodyStart + 4).coerceAtLeast(8_000)
                bitsPerSample = buf.getShort(bodyStart + 14).toInt().coerceAtLeast(8)
            } else if (chunkId == "data") {
                dataStart = bodyStart
                dataSize = min(chunkSize, bytes.size - bodyStart)
                break
            }
            pos = bodyStart + chunkSize + (chunkSize and 1)
        }

        if (dataStart < 0 || dataSize <= 0 || bitsPerSample != 16) return ShortArray(0)

        val frameBytes = channels * 2
        val numFrames = dataSize / frameBytes
        if (numFrames <= 0) return ShortArray(0)

        val mono = ShortArray(numFrames)
        for (i in 0 until numFrames) {
            val frameOffset = dataStart + i * frameBytes
            var sum = 0
            for (c in 0 until channels) {
                sum += buf.getShort(frameOffset + c * 2).toInt()
            }
            mono[i] = (sum / channels).toShort()
        }

        return if (sampleRate == MASTER_SAMPLE_RATE) {
            mono
        } else {
            resampleLinear(mono, sampleRate, MASTER_SAMPLE_RATE)
        }
    }

    fun resampleLinear(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (input.isEmpty() || srcRate <= 0 || dstRate <= 0) return ShortArray(0)
        if (srcRate == dstRate) return input
        val outLen = ((input.size.toLong() * dstRate) / srcRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = srcPos - idx0
            val sample = input[idx0] * (1.0 - frac) + input[idx1] * frac
            out[i] = sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Mixes voice PCM (at exact sample offsets), soft ducked background music, and SFX cues
     * into one clean 44.1kHz mono 16-bit PCM array with soft clipping protection.
     */
    fun mixMasterTrack(
        totalSamples: Int,
        voiceEvents: List<Pair<Int, ShortArray>>,
        musicTrack: ShortArray?,
        sfxEvents: List<Pair<Int, ShortArray>>,
    ): ShortArray {
        if (totalSamples <= 0) return ShortArray(0)

        val voiceBus = FloatArray(totalSamples)
        for ((offset, clip) in voiceEvents) {
            val start = offset.coerceAtLeast(0)
            val count = min(clip.size, totalSamples - start)
            for (i in 0 until count) {
                voiceBus[start + i] += clip[i] / 32768f
            }
        }

        val sfxBus = FloatArray(totalSamples)
        for ((offset, clip) in sfxEvents) {
            val start = offset.coerceAtLeast(0)
            val count = min(clip.size, totalSamples - start)
            for (i in 0 until count) {
                sfxBus[start + i] += clip[i] / 32768f
            }
        }

        val out = ShortArray(totalSamples)
        var duckGain = 1.0f
        val fadeSamples = min(MASTER_SAMPLE_RATE, totalSamples / 6).coerceAtLeast(1)

        for (i in 0 until totalSamples) {
            val v = voiceBus[i]
            val targetDuck = if (kotlin.math.abs(v) > 0.025f) 0.28f else 0.72f
            duckGain += (targetDuck - duckGain) * 0.0025f

            val musicSample = if (musicTrack != null && i < musicTrack.size) {
                (musicTrack[i] / 32768f) * 0.36f * duckGain
            } else {
                0f
            }

            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i > totalSamples - fadeSamples -> (totalSamples - i).toFloat() / fadeSamples
                else -> 1f
            }

            val mixed = v * 0.95f + sfxBus[i] * 0.45f + musicSample * env
            val limited = kotlin.math.tanh(mixed.toDouble() * 1.15).toFloat()
            out[i] = (limited * 32000f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}

/**
 * Pure procedural PCM synthesizer for cartoon background music and transition SFX.
 * 100% free, offline, and royalty-free!
 */
object PcmAudioSynthesizer {

    fun generateBackgroundMusic(
        mood: MusicMood,
        durationMs: Long,
        sampleRate: Int = MASTER_SAMPLE_RATE,
    ): ShortArray {
        val totalSamples = ((durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(1)
        val out = ShortArray(totalSamples)

        val scaleFreqs = when (mood) {
            MusicMood.PLAYFUL -> doubleArrayOf(261.63, 293.66, 329.63, 392.00, 440.00, 523.25, 659.25)
            MusicMood.DREAMY -> doubleArrayOf(220.00, 261.63, 293.66, 329.63, 392.00, 440.00)
            MusicMood.ADVENTURE -> doubleArrayOf(293.66, 329.63, 392.00, 440.00, 493.88, 587.33)
            MusicMood.MAGICAL -> doubleArrayOf(329.63, 392.00, 440.00, 523.25, 587.33, 659.25, 783.99)
        }
        val melodyPattern = when (mood) {
            MusicMood.PLAYFUL -> intArrayOf(0, 2, 4, 5, 4, 2, 3, 1, 0, 3, 4, 6, 5, 4, 2, 0)
            MusicMood.DREAMY -> intArrayOf(0, 2, 4, 5, 4, 2, 3, 2, 1, 3, 4, 2, 0, 2, 1, 0)
            MusicMood.ADVENTURE -> intArrayOf(0, 0, 2, 3, 5, 4, 2, 3, 0, 2, 4, 5, 4, 3, 2, 0)
            MusicMood.MAGICAL -> intArrayOf(0, 4, 2, 5, 6, 4, 3, 5, 1, 4, 2, 6, 5, 3, 2, 0)
        }

        val stepSeconds = when (mood) {
            MusicMood.DREAMY -> 0.56
            MusicMood.MAGICAL -> 0.44
            MusicMood.PLAYFUL -> 0.38
            MusicMood.ADVENTURE -> 0.33
        }
        val stepSamples = max(1, (stepSeconds * sampleRate).toInt())

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val stepIdx = i / stepSamples
            val localPos = (i % stepSamples).toDouble() / stepSamples
            val localSec = localPos * stepSeconds

            val noteFreq = scaleFreqs[melodyPattern[stepIdx % melodyPattern.size] % scaleFreqs.size]
            val bassFreq = scaleFreqs[melodyPattern[(stepIdx / 4) % melodyPattern.size] % scaleFreqs.size] * 0.5

            val pluckEnv = (1.0 - exp(-localSec * 55.0)) * exp(-localSec * 4.8)
            val melody = (sin(2.0 * PI * noteFreq * t) + 0.25 * sin(4.0 * PI * noteFreq * t)) * pluckEnv * 0.46

            val padEnv = 0.5 + 0.5 * sin(2.0 * PI * (localPos - 0.25))
            val pad = sin(2.0 * PI * bassFreq * t) * (0.14 + 0.08 * padEnv)

            val sparkle = if (mood == MusicMood.MAGICAL && stepIdx % 2 == 0) {
                sin(2.0 * PI * (noteFreq * 2.0) * t) * exp(-localSec * 8.0) * 0.14
            } else 0.0

            val sample = (melody + pad + sparkle).coerceIn(-0.95, 0.95)
            out[i] = (sample * 24000.0).roundToInt().toShort()
        }
        return out
    }

    fun generateSfx(cue: String, sampleRate: Int = MASTER_SAMPLE_RATE): ShortArray {
        val durationSec = when (cue) {
            "celebrate" -> 0.95
            "sparkle" -> 0.72
            "chime" -> 0.65
            else -> 0.42
        }
        val count = (durationSec * sampleRate).toInt()
        val out = ShortArray(count)

        val freqs = when (cue) {
            "celebrate" -> doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            "sparkle" -> doubleArrayOf(880.0, 1174.66, 1318.51, 1567.98)
            "chime" -> doubleArrayOf(659.25, 783.99, 987.77)
            else -> doubleArrayOf(420.0, 680.0)
        }

        val segLen = max(1, count / freqs.size)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val seg = (i / segLen).coerceAtMost(freqs.lastIndex)
            val localT = (i - seg * segLen).toDouble() / sampleRate
            val f = freqs[seg]
            val env = (1.0 - exp(-localT * 80.0)) * exp(-localT * 7.0)
            val wave = if (cue == "pop") {
                val sweep = f * (1.0 + localT * 2.5)
                sin(2.0 * PI * sweep * localT) * exp(-localT * 14.0)
            } else {
                (sin(2.0 * PI * f * t) + 0.35 * sin(4.0 * PI * f * t)) * env
            }
            out[i] = (wave.coerceIn(-1.0, 1.0) * 26000.0).roundToInt().toShort()
        }
        return out
    }
}

enum class HindiVoiceStatus {
    CHECKING,
    INSTALLED,
    MISSING_PACK,
    TTS_UNAVAILABLE,
}

object VoiceAvailabilityChecker {
    suspend fun checkHindiVoice(context: Context): HindiVoiceStatus =
        withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { cont ->
                var ttsRef: TextToSpeech? = null
                fun finish(status: HindiVoiceStatus) {
                    runCatching { ttsRef?.shutdown() }
                    if (cont.isActive) cont.resume(status)
                }
                cont.invokeOnCancellation { runCatching { ttsRef?.shutdown() } }

                ttsRef = TextToSpeech(context.applicationContext) { initStatus ->
                    val engine = ttsRef
                    if (initStatus != TextToSpeech.SUCCESS || engine == null) {
                        finish(HindiVoiceStatus.TTS_UNAVAILABLE)
                        return@TextToSpeech
                    }
                    val availability = engine.isLanguageAvailable(Locale.forLanguageTag("hi-IN"))
                    val result = when {
                        availability >= TextToSpeech.LANG_AVAILABLE -> HindiVoiceStatus.INSTALLED
                        availability == TextToSpeech.LANG_MISSING_DATA -> HindiVoiceStatus.MISSING_PACK
                        else -> HindiVoiceStatus.MISSING_PACK
                    }
                    finish(result)
                }
            }
        } ?: HindiVoiceStatus.TTS_UNAVAILABLE
}

object MusicPreviewPlayer {
    private var activeTrack: AudioTrack? = null

    suspend fun playPreview(mood: MusicMood, durationMs: Long = 2200L) = withContext(Dispatchers.Default) {
        stop()
        val samples = PcmAudioSynthesizer.generateBackgroundMusic(mood, durationMs)
        val byteSize = samples.size * 2
        if (byteSize <= 0) return@withContext

        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(MASTER_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            activeTrack = track
            track.write(samples, 0, samples.size)
            track.play()
        } catch (e: Exception) {
            Log.w("MusicPreviewPlayer", "AudioTrack preview failed", e)
        }
    }

    fun stop() {
        runCatching {
            activeTrack?.stop()
            activeTrack?.release()
        }
        activeTrack = null
    }
}

