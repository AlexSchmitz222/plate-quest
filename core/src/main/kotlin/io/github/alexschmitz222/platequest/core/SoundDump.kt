// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File

/** Writes [samples] (mono, 16 bit) as a WAV file. */
fun writeWav(file: File, samples: ShortArray, rate: Int = VehicleSynth.RATE) {
    val data = ByteArray(samples.size * 2) { i -> (if (i % 2 == 0) samples[i / 2].toInt() else samples[i / 2].toInt() shr 8).toByte() }
    val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(36 + data.size).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        .putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(data.size)
    file.writeBytes(header.array() + data)
}

/** Development tool: writes the vehicle sounds as WAV files (`tools/sounds.sh` plays them on the computer). */
fun main(args: Array<String>) {
    val dir = File(args.firstOrNull() ?: "build/sounds").also { it.mkdirs() }
    Vehicle.entries.forEach { writeWav(File(dir, it.name.lowercase() + ".wav"), VehicleSynth.synth(it)) }
    writeWav(File(dir, "bicycle_horn.wav"), VehicleSynth.synth(Vehicle.BICYCLE, rare = true))
    println("Wrote ${Vehicle.entries.size + 1} sounds to ${dir.absolutePath}")
}
