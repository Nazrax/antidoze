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
// StartPayload — settings, first alarm epoch ms, and the authority's send
// timestamp. The follower subtracts sentAt from its receive time to estimate
// the clock offset between the two devices, then shifts its alarm time so
// both devices fire at the same real-world instant.
// ---------------------------------------------------------------------------

data class StartPayload(
    val settings: Settings,
    /** Absolute epoch ms of the first alarm, in the authority's clock. */
    val nextVibrateAt: Long,
    /** Authority's System.currentTimeMillis() when the message was sent. */
    val sentAt: Long,
)

fun StartPayload.toBytes(): ByteArray {
    val out = ByteArrayOutputStream()
    DataOutputStream(out).use { dos ->
        dos.writeLong(nextVibrateAt)
        dos.writeLong(sentAt)
        val settingsBytes = settings.toBytes()
        dos.writeInt(settingsBytes.size)
        dos.write(settingsBytes)
    }
    return out.toByteArray()
}

fun ByteArray.toStartPayload(): StartPayload {
    DataInputStream(ByteArrayInputStream(this)).use { dis ->
        val nextVibrateAt = dis.readLong()
        val sentAt = dis.readLong()
        val settingsLen = dis.readInt()
        val settingsBytes = ByteArray(settingsLen)
        dis.readFully(settingsBytes)
        return StartPayload(settingsBytes.toSettings(), nextVibrateAt, sentAt)
    }
}
