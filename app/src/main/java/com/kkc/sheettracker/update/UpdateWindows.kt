package com.kkc.sheettracker.update

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** One daily update window, local time: [start] inclusive, [end] exclusive. */
internal data class UpdateWindow(val start: LocalTime, val end: LocalTime)

private fun window(startH: Int, startM: Int, endH: Int, endM: Int) =
    UpdateWindow(LocalTime.of(startH, startM), LocalTime.of(endH, endM))

private val MON_THU = listOf(
    window(9, 35, 9, 45),
    window(12, 5, 12, 30),
    window(14, 35, 14, 45),
    window(16, 35, 16, 45),
)

/**
 * When a General Sheet Tracker update may install: during the shop's breaks, so it never replaces the
 * app while someone is working. Emergency updates ignore this. Weekends have none.
 */
internal val UPDATE_WINDOWS: Map<DayOfWeek, List<UpdateWindow>> = mapOf(
    DayOfWeek.MONDAY to MON_THU,
    DayOfWeek.TUESDAY to MON_THU,
    DayOfWeek.WEDNESDAY to MON_THU,
    DayOfWeek.THURSDAY to MON_THU,
    DayOfWeek.FRIDAY to listOf(window(9, 5, 9, 15), window(11, 5, 11, 15)),
)

/** A concrete window occurrence. */
internal data class WindowSpan(val start: ZonedDateTime, val end: ZonedDateTime)

/** The windows of [now]'s local day as concrete times in [now]'s zone, earliest first. */
private fun spansOn(day: ZonedDateTime): List<WindowSpan> {
    val date = day.toLocalDate()
    return UPDATE_WINDOWS[date.dayOfWeek].orEmpty().map {
        WindowSpan(ZonedDateTime.of(date, it.start, day.zone), ZonedDateTime.of(date, it.end, day.zone))
    }
}

private fun currentSpan(now: ZonedDateTime): WindowSpan? =
    spansOn(now).firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }

internal fun isInUpdateWindow(now: ZonedDateTime): Boolean = currentSpan(now) != null

/** Start of the window [now] is in, or null outside every window. */
internal fun currentUpdateWindowStart(now: ZonedDateTime): ZonedDateTime? = currentSpan(now)?.start

/**
 * At process start (app open, boot, the worker's own process, the restart after an update): arm the rest
 * of the current window only if no alarm or worker already handled it ([handledWindowStartMs] = start of
 * the last handled window). Otherwise every process start inside a window would run the worker again.
 */
internal fun includeCurrentWindowOnStart(now: ZonedDateTime, handledWindowStartMs: Long?): Boolean {
    val start = currentUpdateWindowStart(now) ?: return false
    return start.toInstant().toEpochMilli() != handledWindowStartMs
}

/** End of the window [now] is in, or null outside every window. */
internal fun currentUpdateWindowEnd(now: ZonedDateTime): ZonedDateTime? = currentSpan(now)?.end

/**
 * With [includeCurrent] and [now] inside a window: the rest of that window. Otherwise the next window
 * that starts strictly after [now] (an alarm firing inside a window must not schedule the same one again).
 */
internal fun upcomingUpdateWindow(now: ZonedDateTime, includeCurrent: Boolean): WindowSpan {
    if (includeCurrent) currentSpan(now)?.let { return WindowSpan(now, it.end) }
    for (offset in 0L..8L) {
        spansOn(now.plusDays(offset)).firstOrNull { it.start.isAfter(now) }?.let { return it }
    }
    error("No update window within 8 days")
}
