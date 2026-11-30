package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EventConfigEntity
import com.example.data.model.CountdownStyle
import com.example.service.CountdownSnapshot
import com.example.service.CountdownStatus
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.ui.theme.LuxuryChampagne
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.SovereignAnimatedDigit
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.StatusPill
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun EventCountdownCard(
    config: EventConfigEntity?,
    compactPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(
        config?.eventDate,
        config?.countdownTime,
        config?.startTime,
        config?.isDateTba,
        config?.eventTimezone,
        config?.isCountdownVisible,
        config?.use24HourTime,
        config?.dateFormatStyle
    ) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val snapshot = remember(config, nowMs) {
        DateTimeUtils.computeCountdownSnapshot(config, nowMs)
    }

    if (snapshot.status == CountdownStatus.HIDDEN) return

    val tzAbbr = DateTimeUtils.shortTimezoneAbbreviation(config?.eventTimezone)

    SovereignCard(
        modifier = modifier.testTag(if (compactPreview) "preview_countdown_card" else "dashboard_countdown_card"),
        containerColor = LuxuryPorcelain,
        borderColor = when (snapshot.status) {
            CountdownStatus.EVENT_DAY_LIVE -> LuxurySuccess.copy(alpha = 0.55f)
            else -> LuxuryHairline
        },
        contentPadding = PaddingValues(if (compactPreview) 14.dp else 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Event Countdown",
                    tint = LuxuryGoldInk,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = snapshot.title.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelMedium,
                    color = LuxuryGoldInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = when (snapshot.status) {
                    CountdownStatus.UPCOMING -> "LIVE · $tzAbbr"
                    CountdownStatus.EVENT_DAY_LIVE -> "EVENT DAY"
                    CountdownStatus.UNCONFIGURED -> "DATE TBA"
                    CountdownStatus.HIDDEN -> "HIDDEN"
                },
                color = when (snapshot.status) {
                    CountdownStatus.UPCOMING -> LuxuryMidnightNavy
                    CountdownStatus.EVENT_DAY_LIVE -> LuxurySuccess
                    else -> LuxuryWarning
                }
            )
        }

        if (snapshot.subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = snapshot.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LuxuryStoneGrey,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (snapshot.status) {
            CountdownStatus.UNCONFIGURED -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuxuryStoneSurface)
                        .border(1.dp, LuxuryHairline, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = LuxuryWarning, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Event Schedule Pending",
                            style = MaterialTheme.typography.titleMedium,
                            color = LuxuryCharcoalInk
                        )
                        Text(
                            text = snapshot.targetScheduleSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = LuxuryStoneGrey
                        )
                    }
                }
            }

            CountdownStatus.EVENT_DAY_LIVE -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuxurySuccess.copy(alpha = 0.08f))
                        .border(1.dp, LuxurySuccess.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${snapshot.title.ifBlank { "Your Event" }} Is Live",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LuxuryCharcoalInk
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "00d · 00h · 00m · 00s — ${snapshot.targetScheduleSummary} (${snapshot.timezoneLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = LuxurySuccess
                    )
                }
            }

            CountdownStatus.UPCOMING -> {
                CountdownDigitsView(snapshot = snapshot, compact = compactPreview)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${snapshot.targetScheduleSummary} · ${snapshot.timezoneLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LuxuryStoneGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            CountdownStatus.HIDDEN -> Unit
        }
    }
}

@Composable
private fun CountdownDigitsView(
    snapshot: CountdownSnapshot,
    compact: Boolean
) {
    val d = snapshot.days.toString().padStart(2, '0')
    val h = snapshot.hours.toString().padStart(2, '0')
    val m = snapshot.minutes.toString().padStart(2, '0')
    val s = snapshot.seconds.toString().padStart(2, '0')

    when (snapshot.style) {
        CountdownStyle.EXECUTIVE_GRID -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CountdownTile(value = d, label = "DAYS", compact = compact, modifier = Modifier.weight(1f))
                CountdownTile(value = h, label = "HOURS", compact = compact, modifier = Modifier.weight(1f))
                CountdownTile(value = m, label = "MIN", compact = compact, modifier = Modifier.weight(1f))
                CountdownTile(value = s, label = "SEC", compact = compact, isHighlight = true, modifier = Modifier.weight(1f))
            }
        }

        CountdownStyle.COMPACT_BAR -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuxuryMidnightNavy)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactUnit(d, "d")
                Text(":", style = MaterialTheme.typography.titleLarge, color = LuxuryChampagne)
                CompactUnit(h, "h")
                Text(":", style = MaterialTheme.typography.titleLarge, color = LuxuryChampagne)
                CompactUnit(m, "m")
                Text(":", style = MaterialTheme.typography.titleLarge, color = LuxuryChampagne)
                CompactUnit(s, "s", isAccent = true)
            }
        }

        CountdownStyle.MINIMAL_EDITORIAL -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LuxuryStoneSurface)
                    .border(1.dp, LuxuryHairline, RoundedCornerShape(10.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "${d}d  ${h}h  ${m}m  ${s}s",
                    style = if (compact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displayLarge,
                    color = LuxuryMidnightNavy
                )
            }
        }
    }
}

@Composable
private fun CountdownTile(
    value: String,
    label: String,
    compact: Boolean,
    isHighlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (isHighlight) LuxuryMidnightNavy else LuxuryStoneSurface,
        border = BorderStroke(1.dp, if (isHighlight) LuxuryMidnightNavy else LuxuryHairline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = if (compact) 8.dp else 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SovereignAnimatedDigit(valueText = value) { text ->
                Text(
                    text = text,
                    style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                    color = if (isHighlight) LuxuryChampagne else LuxuryCharcoalInk,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isHighlight) LuxuryOnNavyIvory else LuxuryStoneGrey
            )
        }
    }
}

@Composable
private fun CompactUnit(value: String, suffix: String, isAccent: Boolean = false) {
    Row(verticalAlignment = Alignment.Bottom) {
        SovereignAnimatedDigit(valueText = value) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.headlineMedium,
                color = if (isAccent) LuxuryChampagne else LuxuryOnNavyIvory,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = suffix,
            style = MaterialTheme.typography.labelSmall,
            color = LuxuryOnNavyIvory.copy(alpha = 0.72f),
            modifier = Modifier.padding(bottom = 3.dp)
        )
    }
}

@Composable
fun EventDetailsOverviewCard(
    config: EventConfigEntity?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hasSchedule = config != null && !config.isDateTba && config.eventDate.isNotBlank()
    val hasVenue = config != null && config.venue.isNotBlank()
    val fullLocation = listOfNotNull(
        config?.venueAddress?.takeIf { it.isNotBlank() },
        listOfNotNull(
            config?.venueCity?.takeIf { it.isNotBlank() },
            config?.venueCountry?.takeIf { it.isNotBlank() }
        ).joinToString(", ").takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val hasMaps = config != null && config.mapsUrl.isNotBlank()
    val hasDesc = config != null && config.eventDescription.isNotBlank()
    val orgLine = listOfNotNull(
        config?.organizingOrg?.takeIf { it.isNotBlank() },
        config?.organizingTeam?.takeIf { it.isNotBlank() },
        config?.organizerAttribution?.takeIf { it.isNotBlank() }
    ).distinct().joinToString(" · ")
    val feeLabel = when {
        config == null || config.isFreeEvent || config.registrationFeeMinor <= 0L -> "Free Admission"
        else -> "Registration Fee: ${CurrencyUtils.formatMinorUnits(config.registrationFeeMinor, config.currencyCode)}"
    }

    SovereignCard(modifier = modifier, borderColor = LuxuryHairline) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("EVENT BRIEFING & VENUE", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            StatusPill(text = config?.currencyCode ?: CurrencyUtils.DEFAULT_CURRENCY_CODE, color = LuxuryMidnightNavy)
        }
        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CalendarMonth, null, tint = LuxuryGoldInk, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (hasSchedule) DateTimeUtils.formatScheduleSummary(config) else "Date & Time: TBA",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasSchedule) LuxuryCharcoalInk else LuxuryStoneGrey
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.LocationOn, null, tint = LuxuryGoldInk, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = if (hasVenue) config!!.venue else "Venue: TBA",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasVenue) LuxuryCharcoalInk else LuxuryStoneGrey
                )
                if (fullLocation.isNotBlank()) {
                    Text(
                        text = fullLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Payments, null, tint = LuxuryGoldInk, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = feeLabel, style = MaterialTheme.typography.bodySmall, color = LuxuryCharcoalInk)
        }

        if (orgLine.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Groups, null, tint = LuxuryGoldInk, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = orgLine, style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
            }
        }

        if (hasDesc) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = config!!.eventDescription,
                style = MaterialTheme.typography.bodySmall,
                color = LuxuryStoneGrey
            )
        }

        if (hasMaps) {
            Spacer(modifier = Modifier.height(10.dp))
            SovereignSecondaryButton(
                text = "Open Venue in Maps",
                icon = Icons.Default.LocationOn,
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(config!!.mapsUrl)))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
