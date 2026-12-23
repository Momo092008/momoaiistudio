package com.example.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.example.model.CartoonStory
import com.example.model.RenderProgress
import com.example.model.SubtitleCue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

data class RenderedVideoResult(
    val file: File,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val usedHindiVoice: Boolean,
    val ttsAvailable: Boolean,
    val cues: List<SubtitleCue>,
)

/**
 * Real on-device H.264 + AAC MP4 video generator using Android MediaCodec + MediaMuxer.
 * Zero paid APIs, zero fake previews, zero fake downloads!
 */
class Mp4VideoRenderer(private val context: Context) {
    private val tag = "Mp4VideoRenderer"

    companion object {
        const val VIDEO_WIDTH = 720
        const val VIDEO_HEIGHT = 406 // even dimensions required by H.264 encoders (16:9)
        const val VIDEO_FPS = 15
        const val VIDEO_BITRATE = 1_600_000
        const val AUDIO_BITRATE = 96_000
    }

    suspend fun renderStoryToMp4(
        story: CartoonStory,
        onProgress: (RenderProgress) -> Unit,
    ): RenderedVideoResult = withContext(Dispatchers.Default) {
        val videoDir = File(context.filesDir, "videos").apply { mkdirs() }
        val outputFile = File(videoDir, "momo_${story.id.take(12)}_${System.currentTimeMillis()}.mp4")

        val tts = TtsNarrationGenerator(context)
        val segments = mutableListOf<SceneTimelineSegment>()
        val allCues = mutableListOf<SubtitleCue>()
        val voiceEvents = mutableListOf<Pair<Int, ShortArray>>()
        val sfxEvents = mutableListOf<Pair<Int, ShortArray>>()

        var usedHindiVoice = false
        var ttsAvailable = true
        var cursorMs = 0L

        val totalScenes = story.scenes.size.coerceAtLeast(1)
        story.scenes.forEachIndexed { idx, scene ->
            coroutineContext.ensureActive()
            onProgress(
                RenderProgress(
                    isActive = true,
                    stageLabel = "Recording voice for Scene ${idx + 1}/$totalScenes",
                    fraction = 0.06f + (idx.toFloat() / totalScenes) * 0.28f,
                    detailText = if (story.language.localeTag == "hi-IN") {
                        "Synthesizing Hindi/English voice on-device…"
                    } else {
                        "Synthesizing narration & character dialogue…"
                    },
                )
            )

            val narrResult = tts.synthesizeLine(
                text = scene.narration,
                language = story.language,
                voiceStyle = story.voiceStyle,
                pitchMultiplier = 1.0f,
            )
            if (narrResult.usedHindiVoice) usedHindiVoice = true
            if (!narrResult.ttsAvailable) ttsAvailable = false

            val dialResult = if (scene.dialogueLine.isNotBlank()) {
                tts.synthesizeLine(
                    text = scene.dialogueLine,
                    language = story.language,
                    voiceStyle = story.voiceStyle,
                    pitchMultiplier = scene.primaryCharacter.pitchMultiplier,
                )
            } else {
                TtsClipResult(ShortArray(0), usedHindiVoice = false, ttsAvailable = ttsAvailable)
            }
            if (dialResult.usedHindiVoice) usedHindiVoice = true

            val leadPadMs = 300L
            val midGapMs = 260L
            val tailPadMs = 500L

            val narrDurMs = if (narrResult.pcmSamples.isNotEmpty()) {
                (narrResult.pcmSamples.size * 1000L) / MASTER_SAMPLE_RATE
            } else {
                3200L
            }

            val dialDurMs = if (dialResult.pcmSamples.isNotEmpty()) {
                (dialResult.pcmSamples.size * 1000L) / MASTER_SAMPLE_RATE
            } else if (scene.dialogueLine.isNotBlank()) {
                2400L
            } else {
                0L
            }

            val narrStartMs = cursorMs + leadPadMs
            val dialStartMs = narrStartMs + narrDurMs + midGapMs
            val sceneDurationMs = (leadPadMs + narrDurMs + midGapMs + dialDurMs + tailPadMs)
                .coerceAtLeast(4500L)
            val sceneEndMs = cursorMs + sceneDurationMs

            if (narrResult.pcmSamples.isNotEmpty()) {
                val sampleOffset = ((narrStartMs * MASTER_SAMPLE_RATE) / 1000L).toInt()
                voiceEvents.add(sampleOffset to narrResult.pcmSamples)
            }
            if (dialResult.pcmSamples.isNotEmpty()) {
                val sampleOffset = ((dialStartMs * MASTER_SAMPLE_RATE) / 1000L).toInt()
                voiceEvents.add(sampleOffset to dialResult.pcmSamples)
            }
            if (story.enableSfx) {
                val sfxClip = PcmAudioSynthesizer.generateSfx(scene.sfxCue)
                val sfxOffset = (((cursorMs + 120L) * MASTER_SAMPLE_RATE) / 1000L).toInt()
                sfxEvents.add(sfxOffset to sfxClip)
            }

            segments.add(
                SceneTimelineSegment(
                    scene = scene,
                    startMs = cursorMs,
                    endMs = sceneEndMs,
                    narrationEndMs = narrStartMs + narrDurMs,
                    dialogueStartMs = dialStartMs,
                    dialogueEndMs = dialStartMs + dialDurMs,
                )
            )

            allCues.addAll(
                SubtitleEngine.buildSceneCues(
                    scene = scene,
                    sceneStartMs = narrStartMs,
                    narrationDurationMs = narrDurMs,
                    dialogueStartOffsetMs = dialStartMs - narrStartMs,
                    dialogueDurationMs = dialDurMs,
                )
            )

            cursorMs = sceneEndMs
        }

        val totalDurationMs = cursorMs.coerceAtLeast(4500L)
        val totalSamples = ((totalDurationMs * MASTER_SAMPLE_RATE) / 1000L).toInt()

        // Synthesize music & mix master PCM track
        onProgress(
            RenderProgress(
                isActive = true,
                stageLabel = "Mixing music, SFX & narration",
                fraction = 0.38f,
                detailText = if (story.enableMusic) "${story.musicMood.label} background track" else "Narration & SFX",
            )
        )
        val musicTrack = if (story.enableMusic) {
            PcmAudioSynthesizer.generateBackgroundMusic(story.musicMood, totalDurationMs)
        } else {
            null
        }
        val masterPcm = WavCodec.mixMasterTrack(
            totalSamples = totalSamples,
            voiceEvents = voiceEvents,
            musicTrack = musicTrack,
            sfxEvents = sfxEvents,
        )

        // Pre-encode AAC audio buffers cleanly so MediaMuxer starts reliably with both tracks
        coroutineContext.ensureActive()
        onProgress(
            RenderProgress(
                isActive = true,
                stageLabel = "Encoding AAC audio track",
                fraction = 0.45f,
                detailText = "Preparing audio stream for MP4…",
            )
        )
        val encodedAudio = encodeAacAudio(masterPcm)

        // Render frames into H.264 encoder surface & mux into real .mp4 file
        val renderer = CartoonCanvasRenderer(context)
        val totalFrames = ((totalDurationMs * VIDEO_FPS) / 1000L).toInt().coerceAtLeast(15)

        var videoEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                VIDEO_WIDTH,
                VIDEO_HEIGHT,
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
                )
                setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainVideo(endOfStream: Boolean) {
                if (endOfStream) {
                    videoEncoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = videoEncoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) return
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) {
                                error("Video output format changed twice")
                            }
                            videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                            if (encodedAudio != null) {
                                audioTrackIndex = muxer.addTrack(encodedAudio.format)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encodedData = videoEncoder.getOutputBuffer(outIdx)
                            if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                }
                            }
                            videoEncoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                return
                            }
                        }
                    }
                }
            }

            for (frame in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val timeMs = (frame * 1000L) / VIDEO_FPS
                val canvas = inputSurface.lockCanvas(null)
                try {
                    renderer.drawFrame(canvas, VIDEO_WIDTH, VIDEO_HEIGHT, story, segments, allCues, timeMs)
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainVideo(endOfStream = false)

                if (frame % 4 == 0 || frame == totalFrames - 1) {
                    val frac = 0.48f + (frame.toFloat() / totalFrames) * 0.44f
                    onProgress(
                        RenderProgress(
                            isActive = true,
                            stageLabel = "Rendering cartoon video",
                            fraction = frac,
                            detailText = "Frame ${frame + 1}/$totalFrames • H.264 MP4",
                        )
                    )
                }
            }

            drainVideo(endOfStream = true)

            if (muxerStarted && audioTrackIndex >= 0 && encodedAudio != null) {
                onProgress(
                    RenderProgress(
                        isActive = true,
                        stageLabel = "Combining audio & captions",
                        fraction = 0.95f,
                        detailText = "Finalizing playable MP4…",
                    )
                )
                for (packet in encodedAudio.packets) {
                    val buf = ByteBuffer.wrap(packet.data)
                    val info = MediaCodec.BufferInfo().apply {
                        set(0, packet.data.size, packet.presentationTimeUs, packet.flags)
                    }
                    muxer.writeSampleData(audioTrackIndex, buf, info)
                }
            }

            inputSurface.release()
        } catch (e: CancellationException) {
            outputFile.delete()
            throw e
        } catch (e: Exception) {
            outputFile.delete()
            Log.e(tag, "MP4 encoding failed", e)
            throw IllegalStateException("Video encoder failed: ${e.localizedMessage ?: e.javaClass.simpleName}", e)
        } finally {
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }

        if (!outputFile.exists() || outputFile.length() < 1024L) {
            outputFile.delete()
            throw IllegalStateException("Rendered MP4 file was empty. Please try again.")
        }

        onProgress(
            RenderProgress(
                isActive = false,
                stageLabel = "MP4 Ready!",
                fraction = 1f,
                detailText = "Saved locally (${formatBytes(outputFile.length())})",
            )
        )

        RenderedVideoResult(
            file = outputFile,
            durationMs = totalDurationMs,
            fileSizeBytes = outputFile.length(),
            usedHindiVoice = usedHindiVoice,
            ttsAvailable = ttsAvailable,
            cues = allCues,
        )
    }

    private data class EncodedPacket(
        val data: ByteArray,
        val presentationTimeUs: Long,
        val flags: Int,
    )

    private data class EncodedAudioTrack(
        val format: MediaFormat,
        val packets: List<EncodedPacket>,
    )

    private fun encodeAacAudio(pcmSamples: ShortArray): EncodedAudioTrack? {
        if (pcmSamples.isEmpty()) return null
        val encoder = try {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        } catch (e: Exception) {
            Log.w(tag, "AAC encoder unavailable; exporting video without audio track", e)
            return null
        }

        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            MASTER_SAMPLE_RATE,
            1,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }

        val packets = mutableListOf<EncodedPacket>()
        var outputFormat: MediaFormat = format
        val bufferInfo = MediaCodec.BufferInfo()
        val byteData = ByteArray(pcmSamples.size * 2)
        for (i in pcmSamples.indices) {
            val s = pcmSamples[i].toInt()
            byteData[i * 2] = (s and 0xFF).toByte()
            byteData[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }

        return try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            var offset = 0
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            if (offset >= byteData.size) {
                                val ptsUs = ((offset / 2).toLong() * 1_000_000L) / MASTER_SAMPLE_RATE
                                encoder.queueInputBuffer(
                                    inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val chunk = minOf(inBuf.remaining(), byteData.size - offset)
                                inBuf.put(byteData, offset, chunk)
                                val ptsUs = ((offset / 2).toLong() * 1_000_000L) / MASTER_SAMPLE_RATE
                                encoder.queueInputBuffer(inIdx, 0, chunk, ptsUs, 0)
                                offset += chunk
                            }
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputFormat = encoder.outputFormat
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val bytes = ByteArray(bufferInfo.size)
                                outBuf.get(bytes)
                                packets.add(EncodedPacket(bytes, bufferInfo.presentationTimeUs, bufferInfo.flags))
                            }
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            EncodedAudioTrack(outputFormat, packets)
        } catch (e: Exception) {
            Log.e(tag, "AAC encoding failed", e)
            null
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
        }
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    return String.format("%.2f MB", kb / 1024.0)
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%d:%02d", min, sec)
}
