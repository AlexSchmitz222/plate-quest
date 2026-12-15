// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** A party-horn style pop and a rising little fanfare, synthesised here (no sound file, no licence to track). */
object CelebrationSound {
    private const val RATE = 22050

    private val samples: ShortArray by lazy {
        val seconds = 1.1f
        val out = FloatArray((RATE * seconds).toInt())
        val random = Random(7)
        // The pop: a short burst of noise that dies away at once.
        for (i in 0 until (RATE * 0.12f).toInt()) out[i] += (random.nextFloat() * 2f - 1f) * exp(-i / (RATE * 0.02f)) * 0.7f
        // The horn: C5 E5 G5 C6, each note a little longer than the last.
        val notes = listOf(523.25f to 0.0f, 659.25f to 0.11f, 783.99f to 0.22f, 1046.5f to 0.33f)
        notes.forEach { (freq, start) ->
            val from = (start * RATE).toInt()
            val length = ((if (freq > 1000f) 0.7f else 0.22f) * RATE).toInt()
            for (i in 0 until length) {
                val index = from + i
                if (index >= out.size) break
                val t = i.toFloat() / RATE
                val envelope = minOf(1f, i / (RATE * 0.01f)) * exp(-t * if (freq > 1000f) 3.5f else 9f)
                val tone = sin(2 * PI * freq * t).toFloat() + 0.35f * sin(4 * PI * freq * t).toFloat()
                out[index] += tone * envelope * 0.3f
            }
        }
        ShortArray(out.size) { (out[it].coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.6f).toInt().toShort() }
    }

    /** Plays the sound once, unless the phone is silent or on vibrate. */
    fun play(context: Context) = playSamples(context, samples, RATE)

    /** Plays [data] (16-bit mono at [rate]) once, with the same rules. */
    fun playSamples(context: Context, data: ShortArray, rate: Int, volume: Float = 1f): AudioTrack? {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return null
        return runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        // The media stream, so that the volume keys of the phone change it (the notification stream was not what they control).
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(data.size * 2)
                .build()
            track.write(data, 0, data.size)
            track.setNotificationMarkerPosition(data.size - 1)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) { t.release() }
                override fun onPeriodicNotification(t: AudioTrack) = Unit
            })
            track.setVolume(volume)
            track.play()
            // Release when done; the marker alone is not reliable, so a timer does the same.
            val release = Runnable { runCatching { track.release() } }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(release, data.size * 1000L / rate + 500)
            track
        }.getOrNull()
    }
}
