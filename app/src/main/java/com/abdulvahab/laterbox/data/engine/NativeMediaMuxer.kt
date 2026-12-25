package com.abdulvahab.laterbox.data.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/**
 * Losslessly muxes a video-only MP4 (H.264/AVC) and an audio-only M4A (AAC) stream
 * into a single playable MP4 using Android's built-in MediaExtractor and MediaMuxer.
 *
 * Avoids bundling the ~35 MB FFmpeg native binary (and sidesteps the missing
 * libc++_shared.so defect in youtubedl-android:ffmpeg:0.18.1).
 */
object NativeMediaMuxer {
    private const val INITIAL_BUFFER_SIZE = 1024 * 1024 * 2 // 2 MB

    fun mux(videoFile: File, audioFile: File, outputFile: File): Result<File> = runCatching {
        require(videoFile.exists() && videoFile.length() > 0L) { "Video temp file is missing or empty" }
        require(audioFile.exists() && audioFile.length() > 0L) { "Audio temp file is missing or empty" }

        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIndex = findTrack(videoExtractor, "video/")
            val audioTrackIndex = findTrack(audioExtractor, "audio/")

            require(videoTrackIndex >= 0) { "No video track found in downloaded stream" }
            require(audioTrackIndex >= 0) { "No audio track found in downloaded stream" }

            videoExtractor.selectTrack(videoTrackIndex)
            audioExtractor.selectTrack(audioTrackIndex)

            val videoFormat = videoExtractor.getTrackFormat(videoTrackIndex)
            val audioFormat = audioExtractor.getTrackFormat(audioTrackIndex)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(videoFormat)
            val muxAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val maxSize = maxOf(
                INITIAL_BUFFER_SIZE,
                videoFormat.getIntegerSafe(MediaFormat.KEY_MAX_INPUT_SIZE),
                audioFormat.getIntegerSafe(MediaFormat.KEY_MAX_INPUT_SIZE)
            )
            val buffer = ByteBuffer.allocateDirect(maxSize)
            val bufferInfo = MediaCodec.BufferInfo()

            copyTrack(videoExtractor, muxer, muxVideoTrack, buffer, bufferInfo)
            copyTrack(audioExtractor, muxer, muxAudioTrack, buffer, bufferInfo)

            muxer.stop()
            outputFile
        } catch (t: Throwable) {
            if (outputFile.exists()) outputFile.delete()
            throw t
        } finally {
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(mimePrefix)) return i
        }
        return -1
    }

    private fun copyTrack(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        muxTrackIndex: Int,
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo
    ) {
        var lastPts = -1L
        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val sampleTime = extractor.sampleTime
            if (sampleTime < 0L) {
                extractor.advance()
                continue
            }

            // Guarantee strictly non-decreasing timestamps for strict MP4 players.
            val safePts = if (sampleTime < lastPts) lastPts else sampleTime
            lastPts = safePts

            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = safePts
            bufferInfo.flags = extractor.sampleFlags

            muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
            extractor.advance()
        }
    }

    private fun MediaFormat.getIntegerSafe(key: String): Int {
        return try {
            if (containsKey(key)) getInteger(key) else 0
        } catch (_: Throwable) {
            0
        }
    }
}
