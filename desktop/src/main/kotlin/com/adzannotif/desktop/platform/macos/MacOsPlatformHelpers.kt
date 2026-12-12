package com.adzannotif.desktop.platform.macos

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import java.nio.file.Files
import java.nio.file.Path

object MacOsLaunchAgent {
    fun buildPlist(
        label: String,
        executablePath: String,
        minimized: Boolean = false,
    ): String {
        val argsXml = buildString {
            append("    <string>").append(escapeXml(executablePath)).append("</string>")
            if (minimized) {
                append("\n    <string>--minimized</string>")
            }
        }
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            <plist version="1.0">
            <dict>
              <key>Label</key>
              <string>${escapeXml(label)}</string>
              <key>ProgramArguments</key>
              <array>
            $argsXml
              </array>
              <key>RunAtLoad</key>
              <true/>
              <key>ProcessType</key>
              <string>Interactive</string>
            </dict>
            </plist>
        """.trimIndent()
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}

object MacOsAppleScript {
    fun escape(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
        .replace("\r", "")

    fun buildNotificationScript(
        title: String,
        body: String,
        isAlarm: Boolean,
    ): String {
        val escapedTitle = escape(title)
        val escapedBody = escape(body)
        val soundClause = if (isAlarm) "" else " sound name \"Glass\""
        return "display notification \"$escapedBody\" with title \"AdzanNotif\" subtitle \"$escapedTitle\"$soundClause"
    }
}

@Serializable
data class MacOsHelperMenuSnapshot(
    val statusBarTitle: String,
    val summaryText: String,
    val scheduleLines: List<String> = emptyList(),
    val prayerWidgetVisible: Boolean = false,
    val compactMode: Boolean = false,
    val moonWidgetVisible: Boolean = false,
    val sunWidgetVisible: Boolean = false,
    val audioMuted: Boolean = false,
    val isPlayingAudio: Boolean = false,
    val alertsPaused: Boolean = false,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("type")
sealed interface MacOsHelperCommand {
    @Serializable
    @SerialName("update_menu")
    data class UpdateMenu(
        val snapshot: MacOsHelperMenuSnapshot,
    ) : MacOsHelperCommand

    @Serializable
    @SerialName("notify")
    data class Notify(
        val id: String,
        val title: String,
        val body: String,
        val isAlarm: Boolean,
        val snoozeMinutes: Int = 5,
    ) : MacOsHelperCommand

    @Serializable
    @SerialName("request_notification_auth")
    data object RequestNotificationAuth : MacOsHelperCommand

    @Serializable
    @SerialName("query_notification_auth")
    data object QueryNotificationAuth : MacOsHelperCommand

    @Serializable
    @SerialName("open_notification_settings")
    data object OpenNotificationSettings : MacOsHelperCommand

    @Serializable
    @SerialName("open_location_settings")
    data object OpenLocationSettings : MacOsHelperCommand

    @Serializable
    @SerialName("detect_location")
    data class DetectLocation(
        val timeoutSeconds: Long = 12L,
    ) : MacOsHelperCommand

    @Serializable
    @SerialName("pick_audio_file")
    data class PickAudioFile(
        val title: String = "Choose Custom Adhan Audio",
    ) : MacOsHelperCommand

    @Serializable
    @SerialName("shutdown")
    data object Shutdown : MacOsHelperCommand
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("type")
sealed interface MacOsHelperEvent {
    @Serializable
    @SerialName("notification_action")
    data class NotificationAction(
        val action: String,
    ) : MacOsHelperEvent

    @Serializable
    @SerialName("menu_action")
    data class MenuAction(
        val action: String,
    ) : MacOsHelperEvent

    @Serializable
    @SerialName("system_event")
    data class SystemEvent(
        val reason: String,
    ) : MacOsHelperEvent

    @Serializable
    @SerialName("notification_auth")
    data class NotificationAuth(
        val status: String,
    ) : MacOsHelperEvent

    @Serializable
    @SerialName("location_result")
    data class LocationResult(
        val line: String,
    ) : MacOsHelperEvent

    @Serializable
    @SerialName("audio_picked")
    data class AudioPicked(
        val path: String?,
    ) : MacOsHelperEvent
}

object MacOsResourceCache {
    fun materializeResource(
        resourcePath: String,
        cacheDir: Path,
        classLoader: ClassLoader = MacOsResourceCache::class.java.classLoader,
    ): Path? = runCatching {
        val normalized = resourcePath.trimStart('/')
        require(!normalized.contains("..")) { "Invalid resource path: $resourcePath" }
        val target = cacheDir.resolve(normalized).normalize()
        require(target.startsWith(cacheDir.normalize())) { "Resource escapes cache directory" }
        if (Files.exists(target) && Files.size(target) > 0L) {
            return@runCatching target
        }
        val bytes = classLoader.getResourceAsStream(normalized)?.use { it.readBytes() } ?: return@runCatching null
        if (bytes.isEmpty()) return@runCatching null
        Files.createDirectories(target.parent)
        Files.write(target, bytes)
        target
    }.getOrNull()
}
