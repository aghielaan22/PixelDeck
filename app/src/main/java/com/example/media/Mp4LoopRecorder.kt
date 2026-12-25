package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

/**
 * Pure on-device H.264/MP4 (+ optional AAC audio track) recorder using Android's
 * built-in MediaCodec + MediaMuxer — zero third-party dependencies.
 * Saves exported reels straight to Movies/PixelDeck/ via MediaStore.
 */
object Mp4LoopRecorder {

    suspend fun recordCanvasLoopToMovies(
        context: Context,
        title: String,
        width: Int = 512,
        height: Int = 512,
        fps: Int = 24,
        durationSeconds: Float = 4f,
        audioPcmMono: ShortArray? = null,
        audioSampleRate: Int = 44100,
        onProgress: ((Float) -> Unit)? = null,
        drawFrame: (canvas: Canvas, width: Int, height: Int, progress: Float, timeSec: Float) -> Unit
    ): Result<String> = withContext(Dispatchers.Default) {
        if (audioPcmMono != null && audioPcmMono.isNotEmpty()) {
            val muxed = recordWithOptionalAudio(
                context = context,
                title = title,
                width = width,
                height = height,
                fps = fps,
                durationSeconds = durationSeconds,
                audioPcmMono = audioPcmMono,
                audioSampleRate = audioSampleRate,
                onProgress = onProgress,
                drawFrame = drawFrame
            )
            if (muxed.isSuccess) return@withContext muxed
        }
        // Clean video-only fallback when audio is disabled or AAC encoder unavailable
        recordWithOptionalAudio(
            context = context,
            title = title,
            width = width,
            height = height,
            fps = fps,
            durationSeconds = durationSeconds,
            audioPcmMono = null,
            audioSampleRate = audioSampleRate,
            onProgress = onProgress,
            drawFrame = drawFrame
        )
    }

    private suspend fun recordWithOptionalAudio(
        context: Context,
        title: String,
        width: Int,
        height: Int,
        fps: Int,
        durationSeconds: Float,
        audioPcmMono: ShortArray?,
        audioSampleRate: Int,
        onProgress: ((Float) -> Unit)?,
        drawFrame: (canvas: Canvas, width: Int, height: Int, progress: Float, timeSec: Float) -> Unit
    ): Result<String> = withContext(Dispatchers.Default) {
        val safeW = max(128, (width / 16) * 16)
        val safeH = max(128, (height / 16) * 16)
        val safeFps = fps.coerceIn(15, 30)
        val totalFrames = max(24, (safeFps * durationSeconds).toInt())
        val tempFile = File(context.cacheDir, "reel_${System.currentTimeMillis()}.mp4")
        val wantAudio = audioPcmMono != null && audioPcmMono.isNotEmpty()

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var muxerStarted = false
        var videoTrack = -1
        var audioTrack = -1

        try {
            val vFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_400_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, safeFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }

            if (wantAudio) {
                val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, audioSampleRate, 1).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
                }
                audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            }

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val vBufInfo = MediaCodec.BufferInfo()
            val aBufInfo = MediaCodec.BufferInfo()
            val pendingVideo = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
            val pendingAudio = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

            fun tryStartMuxer() {
                if (muxerStarted) return
                val mx = muxer ?: return
                val ready = videoTrack >= 0 && (!wantAudio || audioTrack >= 0)
                if (ready) {
                    mx.start()
                    muxerStarted = true
                    pendingVideo.forEach { (data, info) -> mx.writeSampleData(videoTrack, ByteBuffer.wrap(data), info) }
                    pendingAudio.forEach { (data, info) -> mx.writeSampleData(audioTrack, ByteBuffer.wrap(data), info) }
                    pendingVideo.clear()
                    pendingAudio.clear()
                }
            }

            fun drainVideo(endOfStream: Boolean) {
                val enc = videoEncoder ?: return
                if (endOfStream) runCatching { enc.signalEndOfInputStream() }
                var guard = 0
                while (guard++ < 350) {
                    val idx = enc.dequeueOutputBuffer(vBufInfo, if (endOfStream) 8_000L else 1_500L)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || guard > 50) break
                        }
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (videoTrack < 0) {
                                videoTrack = muxer?.addTrack(enc.outputFormat) ?: -1
                                tryStartMuxer()
                            }
                        }
                        idx >= 0 -> {
                            val out = enc.getOutputBuffer(idx)
                            if (out != null && vBufInfo.size > 0 && (vBufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                out.position(vBufInfo.offset)
                                out.limit(vBufInfo.offset + vBufInfo.size)
                                if (muxerStarted) {
                                    muxer?.writeSampleData(videoTrack, out, vBufInfo)
                                } else {
                                    val copy = ByteArray(vBufInfo.size)
                                    out.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply { set(0, vBufInfo.size, vBufInfo.presentationTimeUs, vBufInfo.flags) }
                                    pendingVideo.add(copy to infoCopy)
                                }
                            }
                            enc.releaseOutputBuffer(idx, false)
                            if ((vBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun drainAudio(endOfStream: Boolean) {
                val enc = audioEncoder ?: return
                var guard = 0
                while (guard++ < 350) {
                    val idx = enc.dequeueOutputBuffer(aBufInfo, if (endOfStream) 8_000L else 1_000L)
                    when {
                        idx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream || guard > 40) break
                        }
                        idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (audioTrack < 0) {
                                audioTrack = muxer?.addTrack(enc.outputFormat) ?: -1
                                tryStartMuxer()
                            }
                        }
                        idx >= 0 -> {
                            val out = enc.getOutputBuffer(idx)
                            if (out != null && aBufInfo.size > 0 && (aBufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                out.position(aBufInfo.offset)
                                out.limit(aBufInfo.offset + aBufInfo.size)
                                if (muxerStarted) {
                                    muxer?.writeSampleData(audioTrack, out, aBufInfo)
                                } else {
                                    val copy = ByteArray(aBufInfo.size)
                                    out.get(copy)
                                    val infoCopy = MediaCodec.BufferInfo().apply { set(0, aBufInfo.size, aBufInfo.presentationTimeUs, aBufInfo.flags) }
                                    pendingAudio.add(copy to infoCopy)
                                }
                            }
                            enc.releaseOutputBuffer(idx, false)
                            if ((aBufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            val pcm = audioPcmMono
            var pcmCursor = 0
            val totalAudioSamples = pcm?.size ?: 0
            val targetDurationUs = (durationSeconds * 1_000_000L).toLong()

            fun feedAudioUpTo(limitSamples: Int) {
                val enc = audioEncoder ?: return
                if (pcm == null) return
                while (pcmCursor < min(limitSamples, totalAudioSamples)) {
                    val inIdx = enc.dequeueInputBuffer(5_000L)
                    if (inIdx < 0) break
                    val inBuf = enc.getInputBuffer(inIdx) ?: break
                    inBuf.clear()
                    val maxShorts = inBuf.remaining() / 2
                    val count = min(min(maxShorts, 2048), totalAudioSamples - pcmCursor)
                    val ptsUs = (pcmCursor.toLong() * 1_000_000L) / audioSampleRate
                    val shortBuf = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until count) shortBuf.putShort(pcm[pcmCursor + i])
                    inBuf.put(shortBuf.array())
                    pcmCursor += count
                    enc.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                    drainAudio(endOfStream = false)
                }
            }

            val surface = inputSurface ?: error("Could not create encoder surface.")
            for (frame in 0 until totalFrames) {
                val progress = if (totalFrames <= 1) 1f else frame.toFloat() / (totalFrames - 1).toFloat()
                val timeSec = frame.toFloat() / safeFps.toFloat()
                val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    surface.lockHardwareCanvas()
                } else {
                    surface.lockCanvas(null)
                }
                try {
                    drawFrame(canvas, safeW, safeH, progress, timeSec)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drainVideo(endOfStream = false)
                if (wantAudio && totalAudioSamples > 0) {
                    val desiredSamples = (((frame + 1).toFloat() / totalFrames.toFloat()) * totalAudioSamples).toInt()
                    feedAudioUpTo(desiredSamples)
                }
                onProgress?.invoke(progress * 0.94f)
                if (frame % 4 == 0) Thread.yield()
            }

            // Finish remaining audio samples + EOS
            if (wantAudio && audioEncoder != null) {
                feedAudioUpTo(totalAudioSamples)
                val inIdx = audioEncoder.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    audioEncoder.queueInputBuffer(inIdx, 0, 0, targetDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                }
                drainAudio(endOfStream = true)
            }
            drainVideo(endOfStream = true)

            runCatching { videoEncoder.stop() }
            runCatching { videoEncoder.release() }
            videoEncoder = null
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            audioEncoder = null
            runCatching { inputSurface?.release() }
            inputSurface = null
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
            muxer = null

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                error("Video encoder produced an empty clip.")
            }

            val fileName = saveTempMp4ToMediaStore(context, tempFile, title)
            onProgress?.invoke(1f)
            Result.success(fileName)
        } catch (e: Throwable) {
            Result.failure(e)
        } finally {
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            runCatching { audioEncoder?.stop() }
            runCatching { audioEncoder?.release() }
            runCatching { inputSurface?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { tempFile.delete() }
        }
    }

    private suspend fun saveTempMp4ToMediaStore(
        context: Context,
        tempFile: File,
        title: String
    ): String = withContext(Dispatchers.IO) {
        val safe = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "pixeldeck_reel" }
        val fileName = "${safe}_${System.currentTimeMillis()}.mp4"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/PixelDeck")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values)
            ?: error("Could not create MediaStore MP4 entry.")
        resolver.openOutputStream(uri)?.use { out ->
            FileInputStream(tempFile).use { input ->
                input.copyTo(out)
            }
        } ?: error("Could not write MP4 stream.")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        fileName
    }
}
