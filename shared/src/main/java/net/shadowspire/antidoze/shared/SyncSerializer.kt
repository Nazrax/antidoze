package net.shadowspire.antidoze.shared

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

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
