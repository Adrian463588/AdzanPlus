package com.adzannotif.desktop.platform.linux

import com.adzannotif.desktop.data.DesktopPreferencesStore
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

object GVariantCodec {
    fun escapeString(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\r", "")
        .replace("\n", " ")

    fun buildGdbusNotifyCommand(
        appName: String,
        iconPath: String,
        summary: String,
        body: String,
        isAlarm: Boolean,
        actionPairs: List<Pair<String, String>>,
    ): List<String> {
        val urgencyByte = if (isAlarm) 2 else 1
        val category = if (isAlarm) "alarm" else "reminder"
        val expireMs = if (isAlarm) 0 else 8000
        val actionsLiteral = if (actionPairs.isEmpty()) {
            "@as []"
        } else {
            "[" + actionPairs.joinToString(", ") { (k, v) ->
                "'${escapeString(k)}', '${escapeString(v)}'"
            } + "]"
        }
        val hintsLiteral = "{'urgency': <byte $urgencyByte>, 'category': <'$category'>}"
        return listOf(
            "gdbus",
            "call",
            "--session",
            "--dest",
            "org.freedesktop.Notifications",
            "--object-path",
            "/org/freedesktop/Notifications",
            "--method",
            "org.freedesktop.Notifications.Notify",
            appName,
            "uint32 0",
            iconPath,
            summary,
            body,
            actionsLiteral,
            hintsLiteral,
            expireMs.toString(),
        )
    }
}

object LinuxNotificationActionParser {
    private val ACTION_REGEX = Regex("""ActionInvoked\s*\(\s*(?:uint32\s+)?(\d+)\s*,\s*['"]([^'"]+)['"]""")
    private val ID_REGEX = Regex("""\(\s*(?:uint32\s+)?(\d+)\s*,?\s*\)""")

    fun parseActionInvoked(line: String): String? {
        val match = ACTION_REGEX.find(line) ?: return null
        return match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
    }

    fun parseNotificationId(line: String): Long? {
        val match = ID_REGEX.find(line) ?: return null
        return match.groupValues.getOrNull(1)?.toLongOrNull()
    }
}

object LinuxSleepSignalParser {
    fun isWakeFromSleepSignal(line: String): Boolean {
        if (!line.contains("PrepareForSleep")) return false
        return line.contains("(false") || line.contains(" false")
    }
}

object LinuxIconExtractor {
    fun ensureIconFile(dataDir: Path = DesktopPreferencesStore.defaultDataDir()): String {
        return runCatching {
            Files.createDirectories(dataDir)
            val target = dataDir.resolve("app_icon.png")
            if (!Files.exists(target)) {
                Thread.currentThread().contextClassLoader
                    .getResourceAsStream("icons/app_icon.png")
                    ?.use { Files.copy(it, target, StandardCopyOption.REPLACE_EXISTING) }
            }
            if (Files.exists(target)) target.toAbsolutePath().toString() else "appointment-soon"
        }.getOrElse { "appointment-soon" }
    }

    fun ensureWavTempForMp3(resourcePath: String): File? = runCatching {
        val clean = resourcePath.removePrefix("/")
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(clean) ?: return@runCatching null
        stream.use { decodeMp3StreamToTempWav(it, "adzanotif-adhan-") }
    }.getOrNull()

    fun ensureWavTempForMp3File(mp3File: File): File? = runCatching {
        mp3File.inputStream().use { decodeMp3StreamToTempWav(it, "adzanotif-custom-") }
    }.getOrNull()

    fun ensureChimeWav(): File? = runCatching {
        val tempWav = Files.createTempFile("adzanotif-chime-", ".wav").toFile().apply { deleteOnExit() }
        val sampleRate = 44100f
        val notes = listOf(523.25 to 0.22, 659.25 to 0.34)
        val totalSamples = notes.sumOf { (sampleRate * it.second).toInt() }
        val bytes = ByteArray(totalSamples * 2)
        val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        for ((freq, durationSec) in notes) {
            val samples = (sampleRate * durationSec).toInt()
            for (i in 0 until samples) {
                val t = i / sampleRate.toDouble()
                val env = kotlin.math.exp(-5.0 * t) * (1.0 - kotlin.math.exp(-90.0 * t))
                val sample = (kotlin.math.sin(2.0 * kotlin.math.PI * freq * t) * env * 14000.0).toInt().toShort()
                buf.putShort(sample)
            }
        }
        val format = javax.sound.sampled.AudioFormat(sampleRate, 16, 1, true, false)
        val ais = javax.sound.sampled.AudioInputStream(
            java.io.ByteArrayInputStream(bytes),
            format,
            totalSamples.toLong(),
        )
        javax.sound.sampled.AudioSystem.write(ais, javax.sound.sampled.AudioFileFormat.Type.WAVE, tempWav)
        tempWav
    }.getOrNull()

    private fun decodeMp3StreamToTempWav(input: java.io.InputStream, prefix: String): File {
        val tempWav = Files.createTempFile(prefix, ".wav").toFile().apply { deleteOnExit() }
        val bitstream = javazoom.jl.decoder.Bitstream(java.io.BufferedInputStream(input))
        val decoder = javazoom.jl.decoder.Decoder()
        val pcmChunks = mutableListOf<ByteArray>()
        var sampleRate = 44100f
        var channels = 2
        try {
            while (true) {
                val header = bitstream.readFrame() ?: break
                val buf = decoder.decodeFrame(header, bitstream) as javazoom.jl.decoder.SampleBuffer
                sampleRate = buf.sampleFrequency.toFloat()
                channels = buf.channelCount
                val len = buf.bufferLength
                val bytes = ByteArray(len * 2)
                val s = buf.buffer
                for (i in 0 until len) {
                    val v = s[i].toInt()
                    bytes[i * 2] = (v and 0xFF).toByte()
                    bytes[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
                }
                pcmChunks.add(bytes)
                bitstream.closeFrame()
            }
        } finally {
            runCatching { bitstream.close() }
        }
        val totalBytes = pcmChunks.sumOf { it.size }
        val merged = ByteArray(totalBytes)
        var offset = 0
        for (chunk in pcmChunks) {
            chunk.copyInto(merged, offset)
            offset += chunk.size
        }
        val format = javax.sound.sampled.AudioFormat(sampleRate, 16, channels, true, false)
        val bais = java.io.ByteArrayInputStream(merged)
        val ais = javax.sound.sampled.AudioInputStream(bais, format, (totalBytes / (2 * channels)).toLong())
        javax.sound.sampled.AudioSystem.write(ais, javax.sound.sampled.AudioFileFormat.Type.WAVE, tempWav)
        return tempWav
    }
}
