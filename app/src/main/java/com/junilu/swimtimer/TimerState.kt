package com.junilu.swimtimer

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One completed swim lap and the rest that followed it (null until a rest finishes). */
data class Lap(val number: Int, val swimMs: Long, val restMs: Long? = null)

class TimerState {
    var running by mutableStateOf(false)
        private set
    var resting by mutableStateOf(false)
        private set
    /** True once the workout has been started and not reset. */
    var started by mutableStateOf(false)
        private set

    val laps = mutableStateListOf<Lap>()

    // The CSV last written successfully, used to tell whether anything is unsaved.
    private var savedCsv by mutableStateOf<String?>(null)

    // Clock reading, refreshed by tick() while running.
    private var now by mutableLongStateOf(SystemClock.elapsedRealtime())
    private var runStartedAt = 0L
    private var totalBase = 0L      // ms banked from earlier run periods
    private var segmentBase = 0L    // ms banked in the current swim/rest segment

    val totalMs: Long
        get() = totalBase + if (running) now - runStartedAt else 0L
    val segmentMs: Long
        get() = segmentBase + if (running) now - runStartedAt else 0L

    fun tick() { now = SystemClock.elapsedRealtime() }

    /**
     * Laps as they stand right now, including a swim or rest that is still in
     * progress when the clock is paused, so stopping mid-lap doesn't lose it.
     */
    fun sessionLaps(): List<Lap> {
        val result = laps.toMutableList()
        val segment = segmentMs
        if (started && segment > 0) {
            if (resting) {
                val i = result.lastIndex
                if (i >= 0 && result[i].restMs == null) result[i] = result[i].copy(restMs = segment)
            } else {
                result.add(Lap(number = result.size + 1, swimMs = segment))
            }
        }
        return result
    }

    /** Saving is offered once the clock is stopped and there is something to save. */
    val canSave: Boolean
        get() = started && !running && sessionLaps().isNotEmpty()

    fun markSaved(csv: String) { savedCsv = csv }

    /** True when there is session data that hasn't been saved in its current form. */
    val hasUnsavedSession: Boolean
        get() = sessionLaps().isNotEmpty() && toCsv() != savedCsv

    /** The session as CSV: lap, swim and rest as mm:ss.t and as plain seconds. */
    fun toCsv(): String {
        val sb = StringBuilder("Lap,Swim,Rest,Swim (s),Rest (s)\n")
        for (lap in sessionLaps()) {
            sb.append(lap.number).append(',')
                .append(formatTime(lap.swimMs)).append(',')
                .append(lap.restMs?.let { formatTime(it) } ?: "").append(',')
                .append(seconds(lap.swimMs)).append(',')
                .append(lap.restMs?.let { seconds(it) } ?: "").append('\n')
        }
        sb.append("Total,").append(formatTime(totalMs)).append(",,").append(seconds(totalMs)).append(",\n")
        return sb.toString()
    }

    fun toggleRunning() {
        now = SystemClock.elapsedRealtime()
        if (running) {
            val delta = now - runStartedAt
            totalBase += delta
            segmentBase += delta
            running = false
        } else {
            runStartedAt = now
            running = true
            started = true
        }
    }

    /** Swim -> rest closes a lap; rest -> swim closes that lap's rest. */
    fun toggleSwimRest() {
        if (!running) return
        now = SystemClock.elapsedRealtime()
        val segment = segmentMs
        if (!resting) {
            laps.add(Lap(number = laps.size + 1, swimMs = segment))
            resting = true
        } else {
            val i = laps.lastIndex
            if (i >= 0) laps[i] = laps[i].copy(restMs = segment)
            resting = false
        }
        segmentBase = 0L
        runStartedAt = now
    }

    fun reset() {
        running = false
        resting = false
        started = false
        savedCsv = null
        totalBase = 0L
        segmentBase = 0L
        laps.clear()
    }
}

fun formatTime(ms: Long): String {
    val tenths = (ms / 100) % 10
    val sec = (ms / 1000) % 60
    val min = ms / 60000
    return "%02d:%02d.%d".format(min, sec, tenths)
}

private fun seconds(ms: Long): String = String.format(java.util.Locale.US, "%.1f", ms / 1000.0)
