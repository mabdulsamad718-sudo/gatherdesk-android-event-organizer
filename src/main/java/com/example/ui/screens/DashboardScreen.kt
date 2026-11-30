package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppModule
import com.example.data.model.EventCategory
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.StatusPill
import com.example.ui.theme.rememberAnimatedMetricInt
import com.example.ui.viewmodel.GatherDeskUiState

@Composable
fun DashboardScreen(
    state: GatherDeskUiState,
    onNavigate: (AppModule) -> Unit = {},
    onAddStudentQuickAction: () -> Unit = {},
    onOpenEventSetup: () -> Unit = {},
    onSwitchEvent: (String) -> Unit = {}
) {
    val metrics = state.dashboardMetrics
    val totalRegistered = rememberAnimatedMetricInt(metrics.totalStudents, "total_registered")
    val successfulCheckIns = rememberAnimatedMetricInt(metrics.presentCount, "successful_checkins")
    val pendingCheckIns = rememberAnimatedMetricInt(
        (metrics.totalStudents - metrics.presentCount).coerceAtLeast(0),
        "pending_checkins"
    )
    val config = state.eventConfig
    val category = EventCategory.fromStored(config?.eventCategory)
    val venueLocation = listOfNotNull(
        config?.venue?.takeIf { it.isNotBlank() },
        config?.venueCity?.takeIf { it.isNotBlank() },
        config?.venueCountry?.takeIf { it.isNotBlank() }
    ).joinToString(" · ").ifBlank { "Venue TBA" }
    val organizerLine = listOfNotNull(
        config?.organizingOrg?.takeIf { it.isNotBlank() },
        config?.organizerAttribution?.takeIf { it.isNotBlank() },
        config?.organizingTeam?.takeIf { it.isNotBlank() }
    ).distinct().joinToString(" · ")
    val feeTag = when {
        config == null || config.isFreeEvent || config.registrationFeeMinor <= 0L -> "FREE"
        else -> CurrencyUtils.formatMinorUnits(config.registrationFeeMinor, state.currencyCode)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("minimal_dashboard_list"),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (state.events.size > 1) {
            item(key = "event_switcher_strip") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.events.forEach { ev ->
                        val selected = ev.id == state.activeEventId
                        FilterChip(
                            selected = selected,
                            onClick = { if (!selected) onSwitchEvent(ev.id) },
                            label = { Text(ev.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(selected),
                            modifier = Modifier.testTag("dashboard_event_chip_${ev.id}")
                        )
                    }
                }
            }
        }

        // 1. Active Event Overview Card
        item(key = "event_identity") {
            SovereignCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = config?.eventIdKey?.ifBlank { "EVENT-001" } ?: "EVENT-001",
                            color = LuxuryMidnightNavy
                        )
                        StatusPill(
                            text = category.displayName.uppercase(),
                            color = LuxuryGoldInk
                        )
                    }
                    StatusPill(
                        text = feeTag,
                        color = LuxurySuccess
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CustomEventLogoBox(logoPath = config?.customLogoPath, size = 54.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = config?.eventTitle?.ifBlank { "Your Event Name" } ?: "Your Event Name",
                            style = MaterialTheme.typography.headlineLarge,
                            color = LuxuryCharcoalInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${DateTimeUtils.formatScheduleSummary(config)} · $venueLocation",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuxuryStoneGrey,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (organizerLine.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = organizerLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = LuxuryGoldInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SovereignPrimaryButton(
                        text = "Customize Event",
                        icon = Icons.Default.Tune,
                        onClick = onOpenEventSetup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_customize_event_btn")
                    )
                    SovereignSecondaryButton(
                        text = "Design Pass",
                        icon = Icons.Default.Badge,
                        onClick = { onNavigate(AppModule.PASS_STUDIO) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dash_design_pass_btn")
                    )
                }
            }
        }

        // 2. Live Countdown Card (respects visibility toggle)
        item(key = "event_countdown") {
            EventCountdownCard(config = config)
        }

        // 3. Clean 3-Stat Event Check-In Summary
        item(key = "core_stats") {
            SovereignCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE EVENT ATTENDANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryGoldInk
                    )
                    SovereignSecondaryButton(
                        text = "Add Attendee",
                        icon = Icons.Default.PersonAdd,
                        onClick = onAddStudentQuickAction,
                        modifier = Modifier.testTag("dash_add_attendee_btn")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                DashboardStatRow(
                    label = "Total Registered Attendees",
                    subtitle = "Authorized guest roster",
                    value = totalRegistered.toString(),
                    valueColor = LuxuryMidnightNavy,
                    testTag = "dash_stat_total_registered"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = LuxuryHairline)
                DashboardStatRow(
                    label = "Checked In",
                    subtitle = "Valid passes admitted at entrance",
                    value = successfulCheckIns.toString(),
                    valueColor = LuxurySuccess,
                    testTag = "dash_stat_successful_checkins"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = LuxuryHairline)
                DashboardStatRow(
                    label = "Pending Arrival",
                    subtitle = "Registered attendees yet to arrive",
                    value = pendingCheckIns.toString(),
                    valueColor = if (pendingCheckIns > 0) LuxuryWarning else LuxurySuccess,
                    testTag = "dash_stat_pending_checkins"
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DashboardStatRow(
    label: String,
    subtitle: String,
    value: String,
    valueColor: Color,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = LuxuryCharcoalInk,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LuxuryStoneGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displayMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}
