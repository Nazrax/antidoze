package net.shadowspire.antidoze.shared

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

// ---------------------------------------------------------------------------
// Settings serialization (used in both START payload and standalone)
// ---------------------------------------------------------------------------

fun Settings.toBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    DataOutputStream(out).use { dos ->
        dos.writeLong(minIntervalMs)
        dos.writeLong(maxIntervalMs)
        val nameBytes = buzzPattern.name.toByteArray(Charsets.UTF_8)
        dos.writeInt(nameBytes.size)
        dos.write(nameBytes)
    }
    return out.toByteArray()
}

fun ByteArray.toSettings(): Settings {
    DataInputStream(ByteArrayInputStream(this)).use { dis ->
        val minInterval = dis.readLong()
        val maxInterval = dis.readLong()
        val nameLen = dis.readInt()
        val nameBytes = ByteArray(nameLen)
        dis.readFully(nameBytes)
        val patternName = String(nameBytes, Charsets.UTF_8)
        val pattern = BuzzPatterns.all.find { it.name == patternName } ?: BuzzPatterns.all.first()
        return Settings(minIntervalMs = minInterval, maxIntervalMs = maxInterval, buzzPattern = pattern)
    }
}

// ---------------------------------------------------------------------------
// StartPayload — settings + the authority's first nextVibrateAt epoch ms.
// Sent in PATH_START messages so the follower schedules the same alarm time.
// ---------------------------------------------------------------------------

data class StartPayload(val settings: Settings, val nextVibrateAt: Long)

fun StartPayload.toBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    DataOutputStream(out).use { dos ->
        dos.writeLong(nextVibrateAt)
        val settingsBytes = settings.toBytes()
        dos.writeInt(settingsBytes.size)
        dos.write(settingsBytes)
    }
    return out.toByteArray()
}

fun ByteArray.toStartPayload(): StartPayload {
    DataInputStream(ByteArrayInputStream(this)).use { dis ->
        val nextVibrateAt = dis.readLong()
        val settingsLen = dis.readInt()
        val settingsBytes = ByteArray(settingsLen)
        dis.readFully(settingsBytes)
        return StartPayload(settingsBytes.toSettings(), nextVibrateAt)
    }
}

// ---------------------------------------------------------------------------
// Next-alarm serialization — a plain Long (epoch ms) sent in PATH_NEXT
// messages so the follower reschedules its alarm to match the authority.
// ---------------------------------------------------------------------------

fun Long.toNextAlarmBytes(): ByteArray {
    val out = ByteArrayOutputStream(8)
    DataOutputStream(out).use { it.writeLong(this) }
    return out.toByteArray()
}

fun ByteArray.toNextAlarmTime(): Long =
    DataInputStream(ByteArrayInputStream(this)).readLong()
