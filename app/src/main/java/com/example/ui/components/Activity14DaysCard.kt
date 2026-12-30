package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.example.data.db.ActivityLogEntity
import com.example.data.prefs.todayDateKey
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class DayActivityBar(
    val dateKey: String,
    val dayLabel: String,
    val words: Int,
    val snapshots: Int
) {
    val isActive: Boolean get() = words > 0 || snapshots > 0
}

@Composable
fun Activity14DaysCard(
    logs: List<ActivityLogEntity>,
    todayFallbackWords: Int,
    modifier: Modifier = Modifier
) {
    val days = remember(logs, todayFallbackWords) {
        val logByDate = logs.associateBy { it.dateKey }
        val today = todayDateKey()
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lblFmt = SimpleDateFormat("dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -13)
        buildList {
            repeat(14) {
                val key = keyFmt.format(cal.time)
                val log = logByDate[key]
                val words = if (key == today) maxOf(log?.wordsAdded ?: 0, todayFallbackWords) else (log?.wordsAdded ?: 0)
                val snaps = log?.snapshotsCount ?: 0
                add(
                    DayActivityBar(
                        dateKey = key,
                        dayLabel = lblFmt.format(cal.time),
                        words = words,
                        snapshots = snaps
                    )
                )
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    val total14Words = remember(days) { days.sumOf { it.words } }
    val total14Snaps = remember(days) { days.sumOf { it.snapshots } }
    val maxWords = remember(days) { days.maxOfOrNull { it.words }?.coerceAtLeast(1) ?: 1 }
    val streak = remember(days) {
        var count = 0
        for (i in days.lastIndex downTo 0) {
            if (days[i].isActive) {
                count++
            } else if (i == days.lastIndex) {
                // Allow streak to continue if user hasn't written yet today
                continue
            } else {
                break
            }
        }
        count
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val snapColor = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Seria i aktywność (14 dni)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$total14Words sł. • $total14Snaps migawek w ostatnich 14 dniach",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (streak > 0) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (streak > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$streak dni",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (streak > 0) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                val barCount = days.size
                val gap = 4.dp.toPx()
                val barWidth = (size.width - gap * (barCount - 1)) / barCount
                val chartHeight = size.height
                days.forEachIndexed { idx, day ->
                    val left = idx * (barWidth + gap)
                    // Background track bar
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    val filledHeight = when {
                        day.words > 0 -> (day.words.toFloat() / maxWords * chartHeight).coerceAtLeast(8.dp.toPx())
                        day.snapshots > 0 -> 10.dp.toPx()
                        else -> 0f
                    }
                    if (filledHeight > 0f) {
                        drawRoundRect(
                            color = if (day.words > 0) primaryColor else snapColor,
                            topLeft = Offset(left, chartHeight - filledHeight),
                            size = Size(barWidth, filledHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = days.firstOrNull()?.dayLabel.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "7 dni temu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Dziś",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
