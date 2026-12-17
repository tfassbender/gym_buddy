package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** The average heart rate around [time] (epoch milliseconds). */
@Serializable
data class HeartRateSample(val time: Long, val bpm: Int)

/** The key figures of a workout's heart rate. */
data class HeartRateStats(val average: Int, val min: Int, val max: Int) {
    companion object {
        /** Null without samples. */
        fun of(samples: List<HeartRateSample>): HeartRateStats? {
            if (samples.isEmpty()) return null
            return HeartRateStats(
                average = samples.map { it.bpm }.average().roundToInt(),
                min = samples.minOf { it.bpm },
                max = samples.maxOf { it.bpm },
            )
        }
    }
}

/**
 * Collects the sensor's readings (about one per second) and averages them per [INTERVAL_MS], so an hour
 * of training is about 700 samples. Not thread-safe: used from one thread.
 */
class HeartRateBuffer {
    private class Bucket(var sum: Int = 0, var count: Int = 0)

    private val buckets = sortedMapOf<Long, Bucket>()

    fun add(time: Long, bpm: Int) {
        val bucket = buckets.getOrPut(time / INTERVAL_MS) { Bucket() }
        bucket.sum += bpm
        bucket.count++
    }

    /** Returns and removes the collected samples. The newest interval is still filling up and stays, unless [all]. */
    fun drain(all: Boolean = false): List<HeartRateSample> {
        val keys = buckets.keys.toList().let { if (all) it else it.dropLast(1) }
        return keys.map { key ->
            val bucket = buckets.getValue(key)
            buckets.remove(key)
            HeartRateSample(key * INTERVAL_MS, (bucket.sum.toDouble() / bucket.count).roundToInt())
        }
    }

    companion object {
        const val INTERVAL_MS = 5_000L
    }
}
