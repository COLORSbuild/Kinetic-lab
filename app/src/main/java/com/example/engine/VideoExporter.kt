package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import com.example.model.StudioProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

enum class ExportFormat(val ext: String, val mime: String, val label: String) {
    WEBM("webm", "video/x-vnd.on2.vp8", ".WEBM (VP8)"),
    MP4("mp4", "video/avc", ".MP4 (H.264)")
}

data class ExportResult(
    val file: File,
    val formatUsed: ExportFormat,
    val frameCount: Int,
    val fallbackNote: String? = null
)

object VideoExporter {

    suspend fun exportVideo(
        context: Context,
        project: StudioProject,
        requestedFormat: ExportFormat,
        fps: Int = 24,
        scaleFactor: Float = 1f,
        onProgress: (frame: Int, total: Int, sceneName: String) -> Unit
    ): ExportResult = withContext(Dispatchers.Default) {
        val outDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "kineticlab" }
        val width = alignEven((project.canvasWidth * scaleFactor).toInt().coerceIn(320, 1280))
        val height = alignEven((project.canvasHeight * scaleFactor).toInt().coerceIn(320, 1280))

        // Try requested format first; if VP8 WebM is unsupported on device hardware/emulator, gracefully retry MP4 H.264
        try {
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.${requestedFormat.ext}")
            val count = encodeFrames(project, outFile, requestedFormat, width, height, fps, onProgress)
            ExportResult(outFile, requestedFormat, count)
        } catch (ce: CancellationException) {
            throw ce
        } catch (primaryErr: Exception) {
            if (requestedFormat == ExportFormat.WEBM) {
                val fallbackFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.mp4")
                val count = encodeFrames(project, fallbackFile, ExportFormat.MP4, width, height, fps, onProgress)
                ExportResult(
                    file = fallbackFile,
                    formatUsed = ExportFormat.MP4,
                    frameCount = count,
                    fallbackNote = "Device encoder lacked VP8 WebM support — exported H.264 .mp4 instead."
                )
            } else {
                throw primaryErr
            }
        }
    }

    private suspend fun encodeFrames(
        project: StudioProject,
        outputFile: File,
        format: ExportFormat,
        width: Int,
        height: Int,
        fps: Int,
        onProgress: (Int, Int, String) -> Unit
    ): Int {
        val totalDuration = project.totalDurationSec.coerceAtLeast(0.5f)
        val totalFrames = (totalDuration * fps).toInt().coerceAtLeast(1)
        val bitrate = (width * height * fps * 0.14f).toInt().coerceIn(1_200_000, 6_000_000)

        val mediaFormat = MediaFormat.createVideoFormat(format.mime, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(format.mime)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var inputSurface: android.view.Surface? = null

        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val bitmapCanvas = Canvas(frameBitmap)

        try {
            codec.configure(mediaFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            val muxerFormat = if (format == ExportFormat.WEBM) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            } else {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            }
            muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
            val bufferInfo = MediaCodec.BufferInfo()
            val frameDurationUs = 1_000_000L / fps.coerceAtLeast(1)
            var encodedFrameIndex = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) codec.signalEndOfInputStream()
                var tries = 0
                while (true) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 12_000)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                            tries++
                            if (tries > 40) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) throw IllegalStateException("Format changed twice")
                            trackIndex = muxer!!.addTrack(codec.outputFormat)
                            muxer!!.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val encodedData: ByteBuffer? = codec.getOutputBuffer(outIdx)
                            if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    bufferInfo.presentationTimeUs = encodedFrameIndex * frameDurationUs
                                    encodedFrameIndex++
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer!!.writeSampleData(trackIndex, encodedData, bufferInfo)
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            for (i in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val timeSec = (i.toFloat() / fps.toFloat()).coerceAtMost(totalDuration)
                val sceneName = project.sceneAt(timeSec)?.scene?.name ?: "Scene"

                StudioRenderer.renderProjectFrame(
                    canvas = bitmapCanvas,
                    width = width.toFloat(),
                    height = height.toFloat(),
                    project = project,
                    globalTimeSec = timeSec,
                    selectedLayerId = null,
                    showSelectionBox = false
                )

                val surfaceCanvas = inputSurface.lockCanvas(null)
                try {
                    surfaceCanvas.drawBitmap(frameBitmap, 0f, 0f, null)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfaceCanvas)
                }

                drainEncoder(endOfStream = false)
                onProgress(i + 1, totalFrames, sceneName)
            }

            drainEncoder(endOfStream = true)
            return totalFrames
        } catch (e: Exception) {
            if (outputFile.exists()) outputFile.delete()
            throw e
        } finally {
            frameBitmap.recycle()
            runCatching { inputSurface?.release() }
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
        }
    }

    private fun alignEven(value: Int): Int = if (value % 2 == 0) value else value - 1
}
