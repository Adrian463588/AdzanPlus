package com.adzannotif.desktop.platform

import javazoom.jl.decoder.Bitstream
import javazoom.jl.decoder.Decoder
import javazoom.jl.decoder.SampleBuffer
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.FloatControl
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.sin

/**
 * Offline cross-platform JVM audio player supporting bundled Adhan MP3 streams,
 * user-selected WAV/MP3 files, and synthesized pre-Adhan chimes via javax.sound.sampled.
 */
class JvmAudioPlayer : DesktopAudioPlayer {
    private val activeToken = AtomicReference<PlaybackToken?>(null)

    private class PlaybackToken {
        val cancelled = AtomicBoolean(false)
        @Volatile
        var line: SourceDataLine? = null
    }

    override fun playBundledResource(
        resourcePath: String,
        volumePercent: Int,
        onCompleted: () -> Unit,
    ): Result<Unit> {
        val cleanPath = resourcePath.removePrefix("/")
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(cleanPath)
            ?: return Result.failure(IllegalArgumentException("Bundled audio resource not found: $cleanPath"))
        return playMp3Stream(stream, volumePercent, onCompleted)
    }

    override fun playCustomFile(
        filePath: String,
        volumePercent: Int,
        onCompleted: () -> Unit,
    ): Result<Unit> {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            return Result.failure(IllegalArgumentException("Selected audio file is unavailable"))
        }
        return if (file.extension.equals("wav", ignoreCase = true)) {
            playWavFile(file, volumePercent, onCompleted)
        } else {
            playMp3Stream(BufferedInputStream(file.inputStream()), volumePercent, onCompleted)
        }
    }

    fun isOutputSupported(format: AudioFormat = AudioFormat(44100f, 16, 1, true, false)): Boolean =
        runCatching {
            AudioSystem.isLineSupported(DataLine.Info(SourceDataLine::class.java, format))
        }.getOrDefault(false)

    override fun playChime(volumePercent: Int): Result<Unit> {
        val format = AudioFormat(44100f, 16, 1, true, false)
        if (!isOutputSupported(format)) {
            return Result.failure(IllegalStateException("JavaSound SourceDataLine unavailable"))
        }
        stop()
        val token = PlaybackToken()
        activeToken.set(token)
        return runCatching {
            thread(isDaemon = true, name = "adzan-chime") {
                runCatching {
                    val sampleRate = 44100f
                    val line = openLine(format, volumePercent)
                    token.line = line
                    line.start()

                    val notes = listOf(523.25 to 0.22, 659.25 to 0.34)
                    for ((freq, durationSec) in notes) {
                        if (token.cancelled.get()) break
                        val samples = (sampleRate * durationSec).toInt()
                        val bytes = ByteArray(samples * 2)
                        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until samples) {
                            val t = i / sampleRate.toDouble()
                            val env = exp(-5.0 * t) * (1.0 - exp(-90.0 * t))
                            val sample = (sin(2.0 * PI * freq * t) * env * 14000.0).toInt().toShort()
                            buf.putShort(sample)
                        }
                        line.write(bytes, 0, bytes.size)
                    }
                    if (!token.cancelled.get()) {
                        line.drain()
                    }
                    line.stop()
                    line.close()
                }
                activeToken.compareAndSet(token, null)
            }
        }
    }

    override fun stop() {
        val prev = activeToken.getAndSet(null) ?: return
        prev.cancelled.set(true)
        runCatching {
            prev.line?.stop()
            prev.line?.flush()
            prev.line?.close()
        }
    }

    override fun isPlaying(): Boolean {
        val tok = activeToken.get() ?: return false
        return !tok.cancelled.get()
    }

    private fun playMp3Stream(
        inputStream: InputStream,
        volumePercent: Int,
        onCompleted: () -> Unit,
    ): Result<Unit> {
        if (!isOutputSupported()) {
            runCatching { inputStream.close() }
            return Result.failure(IllegalStateException("JavaSound SourceDataLine unavailable"))
        }
        stop()
        val token = PlaybackToken()
        activeToken.set(token)
        return runCatching {
            thread(isDaemon = true, name = "adzan-mp3-player") {
                val bitstream = Bitstream(BufferedInputStream(inputStream))
                var line: SourceDataLine? = null
                try {
                    val decoder = Decoder()
                    while (!token.cancelled.get()) {
                        val header = bitstream.readFrame() ?: break
                        val output = decoder.decodeFrame(header, bitstream) as SampleBuffer
                        if (line == null) {
                            val format = AudioFormat(
                                output.sampleFrequency.toFloat(),
                                16,
                                output.channelCount,
                                true,
                                false,
                            )
                            line = openLine(format, volumePercent).also {
                                token.line = it
                                it.start()
                            }
                        }
                        val pcm = shortsToLittleEndianBytes(output.buffer, output.bufferLength)
                        if (!token.cancelled.get()) {
                            line.write(pcm, 0, pcm.size)
                        }
                        bitstream.closeFrame()
                    }
                    if (!token.cancelled.get()) {
                        line?.drain()
                    }
                } finally {
                    runCatching { line?.stop(); line?.close() }
                    runCatching { bitstream.close() }
                    runCatching { inputStream.close() }
                    activeToken.compareAndSet(token, null)
                    onCompleted()
                }
            }
        }
    }

    private fun playWavFile(
        file: File,
        volumePercent: Int,
        onCompleted: () -> Unit,
    ): Result<Unit> {
        if (!isOutputSupported()) {
            return Result.failure(IllegalStateException("JavaSound SourceDataLine unavailable"))
        }
        stop()
        val token = PlaybackToken()
        activeToken.set(token)
        return runCatching {
            thread(isDaemon = true, name = "adzan-wav-player") {
                val audioIn = AudioSystem.getAudioInputStream(file)
                var line: SourceDataLine? = null
                try {
                    val format = audioIn.format
                    line = openLine(format, volumePercent).also {
                        token.line = it
                        it.start()
                    }
                    val buffer = ByteArray(8192)
                    while (!token.cancelled.get()) {
                        val read = audioIn.read(buffer, 0, buffer.size)
                        if (read <= 0) break
                        line.write(buffer, 0, read)
                    }
                    if (!token.cancelled.get()) {
                        line.drain()
                    }
                } finally {
                    runCatching { line?.stop(); line?.close() }
                    runCatching { audioIn.close() }
                    activeToken.compareAndSet(token, null)
                    onCompleted()
                }
            }
        }
    }

    private fun openLine(format: AudioFormat, volumePercent: Int): SourceDataLine {
        val info = DataLine.Info(SourceDataLine::class.java, format)
        val line = AudioSystem.getLine(info) as SourceDataLine
        line.open(format)
        applyGain(line, volumePercent)
        return line
    }

    private fun applyGain(line: SourceDataLine, volumePercent: Int) {
        if (!line.isControlSupported(FloatControl.Type.MASTER_GAIN)) return
        val gain = line.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
        val clamped = volumePercent.coerceIn(0, 100)
        if (clamped == 0) {
            gain.value = gain.minimum
        } else {
            val dB = (20.0 * log10(clamped / 100.0)).toFloat()
            gain.value = dB.coerceIn(gain.minimum, gain.maximum)
        }
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray, length: Int): ByteArray {
        val out = ByteArray(length * 2)
        for (i in 0 until length) {
            val s = samples[i].toInt()
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        return out
    }
}
