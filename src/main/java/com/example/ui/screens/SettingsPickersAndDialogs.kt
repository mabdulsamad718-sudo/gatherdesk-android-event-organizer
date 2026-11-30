package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.service.DateTimeUtils
import com.example.service.GatherDeskBrandAssets
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryLogoSurface
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryMutedGold
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignExpandableContent
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import java.util.Calendar
import java.util.Locale

@Composable
fun SettingsAccordionSection(
    sectionNumber: Int,
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    SovereignCard(
        borderColor = if (expanded) LuxuryMutedGold.copy(alpha = 0.7f) else LuxuryHairline,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(LuxuryStoneSurface)
                        .border(0.9.dp, LuxuryHairline, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = LuxuryMidnightNavy, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "$sectionNumber. ${title.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = LuxuryCharcoalInk,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = LuxuryMidnightNavy
            )
        }

        SovereignExpandableContent(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = LuxuryHairline)
                content()
            }
        }
    }
}

@Composable
fun SovereignTimeField(
    label: String,
    valueRaw: String,
    use24Hour: Boolean = false,
    tzAbbr: String = "",
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    var showPicker by remember { mutableStateOf(false) }
    val normalized = remember(valueRaw, use24Hour) {
        if (valueRaw.isBlank()) "" else DateTimeUtils.formatTimeForConfig(valueRaw, use24Hour)
    }

    Surface(
        onClick = { showPicker = true },
        shape = RoundedCornerShape(10.dp),
        color = LuxuryStoneSurface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, if (normalized.isNotBlank()) LuxuryMidnightNavy.copy(alpha = 0.45f) else LuxuryHairline),
        modifier = modifier.then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = normalized.ifBlank { if (use24Hour) "Tap to set (24h)" else "Tap to set (12h)" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (normalized.isNotBlank()) LuxuryCharcoalInk else LuxuryStoneGrey,
                    fontWeight = if (normalized.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (normalized.isNotBlank()) {
                    IconButton(onClick = { onValueSelected("") }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear $label", tint = LuxuryStoneGrey, modifier = Modifier.size(16.dp))
                    }
                }
                Icon(Icons.Default.AccessTime, contentDescription = "Pick $label", tint = LuxuryMidnightNavy, modifier = Modifier.size(18.dp))
            }
        }
    }

    if (showPicker) {
        UniversalTimePickerDialog(
            title = if (tzAbbr.isNotBlank()) "$label ($tzAbbr)" else label,
            initialRawTime = normalized.ifBlank { if (use24Hour) "14:00" else "02:00 PM" },
            use24Hour = use24Hour,
            onDismiss = { showPicker = false },
            onConfirm = { formatted ->
                onValueSelected(formatted)
                showPicker = false
            }
        )
    }
}

@Composable
fun UniversalTimePickerDialog(
    title: String,
    initialRawTime: String,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parsed = remember(initialRawTime) {
        DateTimeUtils.parseTimeToHour24Minute(initialRawTime) ?: (14 to 0)
    }
    var hour24 by remember { mutableIntStateOf(parsed.first.coerceIn(0, 23)) }
    var minute by remember { mutableIntStateOf(parsed.second.coerceIn(0, 59)) }

    val formattedPreview = remember(hour24, minute, use24Hour) {
        if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour24, minute)
        } else {
            val h12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val amPm = if (hour24 >= 12) "PM" else "AM"
            String.format(Locale.US, "%02d:%02d %s", h12, minute, amPm)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text(title, color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LuxuryMidnightNavy)
                        .border(1.dp, LuxuryMutedGold.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formattedPreview,
                        style = MaterialTheme.typography.headlineLarge,
                        color = LuxuryOnNavyIvory,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (use24Hour) "HOUR (0–23)" else "HOUR (1–12)", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { hour24 = (hour24 + 23) % 24 }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease hour", tint = LuxuryCharcoalInk)
                            }
                            val displayHour = if (use24Hour) hour24 else when {
                                hour24 == 0 -> 12
                                hour24 > 12 -> hour24 - 12
                                else -> hour24
                            }
                            Text(
                                text = displayHour.toString().padStart(2, '0'),
                                style = MaterialTheme.typography.titleLarge,
                                color = LuxuryCharcoalInk
                            )
                            IconButton(onClick = { hour24 = (hour24 + 1) % 24 }) {
                                Icon(Icons.Default.Add, contentDescription = "Increase hour", tint = LuxuryCharcoalInk)
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("MINUTE", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { minute = if (minute <= 0) 55 else (minute - 5).coerceAtLeast(0) }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease minute", tint = LuxuryCharcoalInk)
                            }
                            Text(
                                text = minute.toString().padStart(2, '0'),
                                style = MaterialTheme.typography.titleLarge,
                                color = LuxuryCharcoalInk
                            )
                            IconButton(onClick = { minute = (minute + 5) % 60 }) {
                                Icon(Icons.Default.Add, contentDescription = "Increase minute", tint = LuxuryCharcoalInk)
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        val sel = minute == m
                        FilterChip(
                            selected = sel,
                            onClick = { minute = m },
                            label = { Text(":${m.toString().padStart(2, '0')}") },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (!use24Hour) {
                    val isPm = hour24 >= 12
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = !isPm,
                            onClick = { if (hour24 >= 12) hour24 -= 12 },
                            label = { Text("AM") },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(!isPm),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isPm,
                            onClick = { if (hour24 < 12) hour24 += 12 },
                            label = { Text("PM") },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(isPm),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            SovereignPrimaryButton(text = "Apply $formattedPreview", onClick = { onConfirm(formattedPreview) })
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}

fun launchPlatformDatePicker(
    context: Context,
    currentYyyyMmDd: String,
    tzId: String?,
    onDatePicked: (String) -> Unit
) {
    val parsed = DateTimeUtils.parseDateYyyyMmDd(currentYyyyMmDd)
    val cal = Calendar.getInstance(DateTimeUtils.resolveTimeZone(tzId))
    val initYear = parsed?.first ?: cal.get(Calendar.YEAR)
    val initMonthZero = (parsed?.second ?: (cal.get(Calendar.MONTH) + 1)) - 1
    val initDay = parsed?.third ?: cal.get(Calendar.DAY_OF_MONTH)

    DatePickerDialog(
        context,
        { _, year, monthZero, dayOfMonth ->
            val formatted = String.format(Locale.US, "%04d-%02d-%02d", year, monthZero + 1, dayOfMonth)
            onDatePicked(formatted)
        },
        initYear,
        initMonthZero,
        initDay
    ).show()
}

@Composable
fun SovereignDateFieldWithPicker(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SovereignTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            placeholder = "YYYY-MM-DD",
            modifier = Modifier
                .weight(1f)
                .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier)
        )
        SovereignSecondaryButton(
            text = "Pick",
            icon = Icons.Default.CalendarToday,
            onClick = onOpenCalendar
        )
    }
}

@Composable
fun PermissionSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LuxuryPorcelain,
                checkedTrackColor = LuxuryMidnightNavy,
                uncheckedThumbColor = LuxuryStoneGrey,
                uncheckedTrackColor = LuxuryStoneSurface
            )
        )
    }
}

@Composable
fun CustomEventLogoBox(
    logoPath: String?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val bmp = remember(logoPath) {
        GatherDeskBrandAssets.loadCustomLogoBitmap(logoPath)
    }
    if (bmp != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(LuxuryPorcelain)
                .border(1.dp, LuxuryHairline, RoundedCornerShape(10.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Custom Event Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun AboutGatherDeskContent(coldStartMs: Long) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LuxuryLogoSurface)
            .padding(vertical = 12.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.gatherdesk_logo),
            contentDescription = "Official GatherDesk Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(88.dp)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("GatherDesk · v3.0", style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.Bold)
        Text("Universal Event Operations & Pass Studio", style = MaterialTheme.typography.bodySmall, color = LuxuryGoldInk)
        Text("Customizable multi-event management, visual pass designer, QR check-in, and treasury suite", style = MaterialTheme.typography.labelSmall, color = LuxuryStoneGrey)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(LuxuryStoneSurface)
            .border(0.9.dp, LuxuryHairline, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StatusPill(text = "STANDALONE OFFLINE-FIRST STORAGE", color = LuxurySuccess)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "All attendee registries, multi-event configurations, visual pass templates, custom logos, QR gate check-ins, financial ledgers, XLSX/CSV imports, PDF/PNG exports, native printing, and SHA-256 backups run locally on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = LuxurySecondaryInk
        )
        if (coldStartMs > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Measured Cold-Start Initialization: ${coldStartMs} ms",
                style = MaterialTheme.typography.labelSmall,
                color = LuxuryGoldInk
            )
        }
    }
}
