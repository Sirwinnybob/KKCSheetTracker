package com.kkc.sheettracker.ui.effects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkc.sheettracker.ui.theme.KKCCountdownEffect
import com.kkc.sheettracker.ui.theme.KKCCountdownStyle
import com.kkc.sheettracker.ui.theme.LocalKKCThemeTokens
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month

/**
 * The countdown tag's text for [today], or null when it shouldn't show: "12 sleeps till Christmas"
 * (or "12 nights until Christmas" in the [KKCCountdownStyle.NIGHTS] style) from
 * [KKCCountdownEffect.fromDay] December to the 24th ("1 sleep" / "1 night" on Christmas Eve),
 * "Merry Christmas!" on the 25th, and nothing the rest of the year.
 */
fun christmasCountdownLabel(today: LocalDate, countdown: KKCCountdownEffect): String? {
    if (today.month != Month.DECEMBER) return null
    val day = today.dayOfMonth
    return when {
        day == 25 -> "Merry Christmas!"
        day in countdown.fromDay.coerceIn(1, 24)..24 -> {
            val left = 25 - day
            when (countdown.style) {
                KKCCountdownStyle.SLEEPS ->
                    if (left == 1) "1 sleep till Christmas" else "$left sleeps till Christmas"
                KKCCountdownStyle.NIGHTS ->
                    if (left == 1) "1 night until Christmas" else "$left nights until Christmas"
            }
        }
        else -> null
    }
}

/** Milliseconds from [now] until the next local midnight, so the tag changes over at the right time. */
internal fun msUntilNextMidnight(now: LocalDateTime): Long =
    Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis().coerceAtLeast(1_000L)

/**
 * The header's countdown tag, when the active theme asks for one. Re-reads the date at each
 * midnight; draws nothing outside the countdown days.
 */
@Composable
fun ChristmasCountdownTag(modifier: Modifier = Modifier) {
    val countdown = LocalKKCThemeTokens.current.effects.countdown ?: return
    val today by produceState(LocalDate.now()) {
        while (true) {
            delay(msUntilNextMidnight(LocalDateTime.now()))
            value = LocalDate.now()
        }
    }
    val label = christmasCountdownLabel(today, countdown) ?: return
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
