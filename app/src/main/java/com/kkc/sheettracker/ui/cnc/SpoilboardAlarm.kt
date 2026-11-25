package com.kkc.sheettracker.ui.cnc

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

private const val AlarmSampleRate = 48_000
private val alarmPcm by lazy { buildSpoilboardAlarmPcm(AlarmSampleRate) }

/** Three near-full-scale alternating pulses, with a short pause between groups. */
internal fun buildSpoilboardAlarmPcm(sampleRate: Int): ShortArray {
    val cycle = ShortArray(sampleRate * 1440 / 1000)
    val pulseFrames = sampleRate * 360 / 1000
    val stepFrames = sampleRate * 400 / 1000
    val fadeFrames = sampleRate * 6 / 1000
    for ((pulseIndex, frequency) in listOf(1300, 1840, 1300).withIndex()) {
        val radiansPerFrame = 2 * PI * frequency / sampleRate
        for (frame in 0 until pulseFrames) {
            val edge = minOf(frame, pulseFrames - 1 - frame, fadeFrames)
            val envelope = edge.toDouble() / fadeFrames
            val sample = Short.MAX_VALUE * 0.98 * envelope * sin(radiansPerFrame * frame)
            cycle[pulseIndex * stepFrames + frame] = sample.roundToInt().toShort()
        }
    }
    return cycle
}

/** Plays on the device alarm stream until the warning leaves the foreground or is resolved. */
internal suspend fun playSpoilboardAlarm() = withContext(Dispatchers.IO) {
    val samples = alarmPcm
    val track = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AlarmSampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .build()
    } catch (error: IllegalArgumentException) {
        Log.w("SpoilboardAlarm", "Could not open the alarm output", error)
        return@withContext
    } catch (error: UnsupportedOperationException) {
        Log.w("SpoilboardAlarm", "Could not open the alarm output", error)
        return@withContext
    }
    try {
        if (track.write(samples, 0, samples.size) != samples.size ||
            track.setLoopPoints(0, samples.size, -1) != AudioTrack.SUCCESS
        ) {
            Log.w("SpoilboardAlarm", "Could not load the repeating alarm")
            return@withContext
        }
        try {
            track.play()
        } catch (error: IllegalStateException) {
            Log.w("SpoilboardAlarm", "Could not start the alarm output", error)
            return@withContext
        }
        awaitCancellation()
    } finally {
        track.release()
    }
}
