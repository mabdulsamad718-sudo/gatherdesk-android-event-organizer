package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.DefaultEventConstants
import com.example.data.local.EventConfigEntity
import com.example.data.model.CountdownStyle
import com.example.data.model.EventCategory
import com.example.service.CurrencyUtils
import com.example.service.DateFormatPreference
import com.example.service.DateTimeUtils
import com.example.service.SupportedCurrency
import com.example.ui.theme.ConfirmActionDialog
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState

private enum class SettingsGroupFilter(val label: String, val sections: Set<Int>) {
    ALL("All", setOf(1, 2, 3, 4, 5, 6, 7, 8)),
    EVENT_COUNTDOWN("Event & Countdown", setOf(1, 2, 3, 4, 8)),
    PREFS_BACKUP("Preferences & Backup", setOf(5, 6, 7))
}

private val INTERNATIONAL_TIMEZONES = listOf(
    "UTC" to "UTC",
    "America/New_York" to "New York (ET)",
    "America/Los_Angeles" to "Los Angeles (PT)",
    "Europe/London" to "London (GMT/BST)",
    "Europe/Berlin" to "Berlin (CET)",
    "Asia/Dubai" to "Dubai (GST)",
    "Asia/Singapore" to "Singapore (SGT)",
    "Asia/Tokyo" to "Tokyo (JST)"
)

@Composable
fun SettingsScreen(
    state: GatherDeskUiState,
    onSaveConfig: (EventConfigEntity) -> Unit,
    onExportBackupUri: (Uri) -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onRefreshSafetyBackups: () -> Unit = {},
    onOpenEventSetup: () -> Unit = {},
    onCreateEvent: (
        title: String,
        category: EventCategory,
        currencyCode: String,
        isFreeEvent: Boolean,
        registrationFeeMinor: Long,
        eventTimezone: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSwitchEvent: (String) -> Unit = {},
    onDeleteEvent: (String) -> Unit = {}
) {
    LaunchedEffect(Unit) {
        onRefreshSafetyBackups()
    }

    val context = LocalContext.current
    val config = state.eventConfig

    var eventTitle by remember(config) { mutableStateOf(config?.eventTitle ?: "Your Event Name") }
    var eventIdKey by remember(config) { mutableStateOf(config?.eventIdKey ?: DefaultEventConstants.DEFAULT_EVENT_KEY) }
    var eventDescription by remember(config) { mutableStateOf(config?.eventDescription.orEmpty()) }
    var organizerAttribution by remember(config) { mutableStateOf(config?.organizerAttribution.orEmpty()) }
    var minAtt by remember(config) { mutableStateOf(config?.expectedMinAttendance?.toString().orEmpty()) }
    var maxAtt by remember(config) { mutableStateOf(config?.expectedMaxAttendance?.toString().orEmpty()) }

    var venue by remember(config) { mutableStateOf(config?.venue.orEmpty()) }
    var venueAddress by remember(config) { mutableStateOf(config?.venueAddress.orEmpty()) }
    var mapsUrl by remember(config) { mutableStateOf(config?.mapsUrl.orEmpty()) }

    var isDateTba by remember(config) { mutableStateOf(config?.isDateTba ?: true) }
    var eventDate by remember(config) { mutableStateOf(config?.eventDate.orEmpty()) }
    var use24HourTime by remember(config) { mutableStateOf(config?.use24HourTime ?: false) }
    var dateFormatPref by remember(config) {
        mutableStateOf(DateFormatPreference.fromStored(config?.dateFormatStyle))
    }
    var startTime by remember(config) {
        mutableStateOf(
            config?.startTime?.takeIf { it.isNotBlank() }?.let { DateTimeUtils.formatTimeForConfig(it, config.use24HourTime) }.orEmpty()
        )
    }
    var endTime by remember(config) {
        mutableStateOf(
            config?.endTime?.takeIf { it.isNotBlank() }?.let { DateTimeUtils.formatTimeForConfig(it, config.use24HourTime) }.orEmpty()
        )
    }
    var eventTimezone by remember(config) { mutableStateOf(config?.eventTimezone ?: DateTimeUtils.DEFAULT_TIMEZONE_ID) }
    var customTzInput by remember(config) { mutableStateOf(config?.eventTimezone ?: DateTimeUtils.DEFAULT_TIMEZONE_ID) }

    var isCountdownVisible by remember(config) { mutableStateOf(config?.isCountdownVisible ?: true) }
    var countdownTitle by remember(config) { mutableStateOf(config?.countdownTitle ?: "Your Event Name") }
    var countdownSubtitle by remember(config) { mutableStateOf(config?.countdownSubtitle.orEmpty()) }
    var countdownTime by remember(config) {
        mutableStateOf(
            (config?.countdownTime?.takeIf { it.isNotBlank() } ?: config?.startTime)
                ?.takeIf { it.isNotBlank() }
                ?.let { DateTimeUtils.formatTimeForConfig(it, config?.use24HourTime ?: false) }
                .orEmpty()
        )
    }
    var countdownStyle by remember(config) {
        mutableStateOf(
            CountdownStyle.entries.firstOrNull { it.name == config?.countdownStyle } ?: CountdownStyle.EXECUTIVE_GRID
        )
    }

    var animationsEnabled by remember(config) { mutableStateOf(config?.animationsEnabled ?: true) }
    var zeroKnowledgePrivacy by remember(config) { mutableStateOf(config?.zeroKnowledgePrivacy ?: false) }
    var antiPassbackMinutesStr by remember(config) { mutableStateOf((config?.antiPassbackMinutes ?: 15).toString()) }

    val draftConfig = remember(
        config, eventTitle, eventIdKey, eventDescription, organizerAttribution, minAtt, maxAtt,
        venue, venueAddress, mapsUrl, isDateTba, eventDate, startTime, endTime, eventTimezone,
        use24HourTime, dateFormatPref, isCountdownVisible, countdownTitle, countdownSubtitle,
        countdownTime, countdownStyle, animationsEnabled, zeroKnowledgePrivacy, antiPassbackMinutesStr
    ) {
        val cleanEventKey = eventIdKey.trim().ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
        (config ?: EventConfigEntity(
            id = 1,
            eventTitle = eventTitle,
            eventDescription = eventDescription,
            eventDate = if (isDateTba) "" else eventDate,
            isDateTba = isDateTba,
            startTime = startTime,
            endTime = endTime,
            venue = venue,
            venueAddress = venueAddress,
            mapsUrl = mapsUrl,
            eventTimezone = eventTimezone,
            organizerAttribution = organizerAttribution,
            expectedMinAttendance = minAtt.toIntOrNull(),
            expectedMaxAttendance = maxAtt.toIntOrNull(),
            antiPassbackMinutes = antiPassbackMinutesStr.toIntOrNull() ?: 15,
            zeroKnowledgePrivacy = zeroKnowledgePrivacy,
            countdownTitle = countdownTitle,
            countdownSubtitle = countdownSubtitle,
            countdownTime = countdownTime.ifBlank { startTime },
            isCountdownVisible = isCountdownVisible,
            countdownStyle = countdownStyle.name,
            animationsEnabled = animationsEnabled,
            updatedBy = "",
            updatedAt = System.currentTimeMillis(),
            eventIdKey = cleanEventKey
        )).copy(
            eventTitle = eventTitle,
            eventIdKey = cleanEventKey,
            eventDescription = eventDescription,
            isDateTba = isDateTba,
            eventDate = if (isDateTba) "" else eventDate,
            startTime = startTime,
            endTime = endTime,
            venue = venue,
            venueAddress = venueAddress,
            mapsUrl = mapsUrl,
            eventTimezone = eventTimezone,
            use24HourTime = use24HourTime,
            dateFormatStyle = dateFormatPref.name,
            organizerAttribution = organizerAttribution,
            expectedMinAttendance = minAtt.toIntOrNull(),
            expectedMaxAttendance = maxAtt.toIntOrNull(),
            antiPassbackMinutes = (antiPassbackMinutesStr.toIntOrNull() ?: 15).coerceIn(1, 1440),
            zeroKnowledgePrivacy = zeroKnowledgePrivacy,
            countdownTitle = countdownTitle,
            countdownSubtitle = countdownSubtitle,
            countdownTime = countdownTime.ifBlank { startTime },
            isCountdownVisible = isCountdownVisible,
            countdownStyle = countdownStyle.name,
            animationsEnabled = animationsEnabled
        )
    }

    var waCountryCode by remember(config?.waCountryCode) { mutableStateOf(config?.waCountryCode ?: "+1") }
    var waOrganizerName by remember(config?.waOrganizerName) { mutableStateOf(config?.waOrganizerName.orEmpty()) }
    var waOrganizerPhone by remember(config?.waOrganizerPhone) { mutableStateOf(config?.waOrganizerPhone.orEmpty()) }
    var waPassTpl by remember(config?.waPassTemplate) { mutableStateOf(config?.waPassTemplate.orEmpty()) }
    var waInviteTpl by remember(config?.waInviteTemplate) { mutableStateOf(config?.waInviteTemplate.orEmpty()) }
    var waReminderTpl by remember(config?.waReminderTemplate) { mutableStateOf(config?.waReminderTemplate.orEmpty()) }

    var showNewEventDialog by remember { mutableStateOf(false) }
    var showDeleteEventConfirm by remember { mutableStateOf(false) }

    var groupFilter by remember { mutableStateOf(SettingsGroupFilter.ALL) }
    val expandedSections = remember {
        mutableStateMapOf(1 to true, 2 to false, 3 to false, 4 to false, 5 to false, 6 to false, 7 to false, 8 to false)
    }

    val backupExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) onExportBackupUri(uri)
    }

    val backupRestorer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    fun isSectionShown(num: Int) = num in groupFilter.sections
    fun isExpanded(num: Int) = expandedSections[num] == true
    fun toggleSection(num: Int) { expandedSections[num] = !(expandedSections[num] ?: false) }

    val tzAbbr = DateTimeUtils.shortTimezoneAbbreviation(eventTimezone)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "settings_header") {
            SovereignCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "SETTINGS & EVENT CONFIG", color = LuxuryGoldInk)
                    StatusPill(text = "${if (use24HourTime) "24H" else "12H"} · $tzAbbr", color = LuxurySuccess)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("GatherDesk Settings", style = MaterialTheme.typography.headlineLarge, color = LuxuryCharcoalInk)
                Text(
                    text = "Manage multiple events, custom logos, pass guidelines, regional time & currency formats, and backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )
                Spacer(modifier = Modifier.height(10.dp))
                SovereignPrimaryButton(
                    text = "Open Event Setup, Logo & Guidelines Studio",
                    icon = Icons.Default.Tune,
                    onClick = onOpenEventSetup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_event_setup_btn")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.events.forEach { ev ->
                        val sel = ev.id == state.activeEventId
                        FilterChip(
                            selected = sel,
                            onClick = { if (!sel) onSwitchEvent(ev.id) },
                            label = { Text(ev.title) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showNewEventDialog = true },
                        label = { Text("+ New Event") },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(false)
                    )
                    if (state.events.size > 1) {
                        FilterChip(
                            selected = false,
                            onClick = { showDeleteEventConfirm = true },
                            label = { Text("Delete Active", color = LuxuryCritical) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(false)
                        )
                    }
                }

                if (state.configPassesOutOfSyncCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(
                        text = "${state.configPassesOutOfSyncCount} ACTIVE PASS(ES) MINTED PRIOR TO LATEST CONFIG",
                        color = LuxuryWarning
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SettingsGroupFilter.entries.forEach { grp ->
                        val sel = groupFilter == grp
                        FilterChip(
                            selected = sel,
                            onClick = {
                                groupFilter = grp
                                if (grp != SettingsGroupFilter.ALL) {
                                    grp.sections.forEach { expandedSections[it] = true }
                                }
                            },
                            label = { Text(grp.label) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel),
                            modifier = Modifier.testTag("settings_filter_${grp.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (isSectionShown(1)) {
            item(key = "section_1") {
                SettingsAccordionSection(
                    sectionNumber = 1,
                    title = "Event Information",
                    subtitle = eventTitle.ifBlank { "Your Event Name" },
                    icon = Icons.Default.Event,
                    expanded = isExpanded(1),
                    onToggle = { toggleSection(1) },
                    testTag = "settings_section_event_info"
                ) {
                    SovereignTextField(
                        value = eventTitle,
                        onValueChange = { eventTitle = it },
                        label = "Event Name *",
                        modifier = Modifier.testTag("settings_event_title_input")
                    )
                    SovereignTextField(
                        value = eventIdKey,
                        onValueChange = { eventIdKey = it.uppercase().replace(" ", "-") },
                        label = "Event Scope Key (Pass QR Binding) *",
                        supportingText = "Embedded inside newly minted QR tokens to block wrong-event passes.",
                        modifier = Modifier.testTag("settings_event_id_key_input")
                    )
                    SovereignTextField(
                        value = eventDescription,
                        onValueChange = { eventDescription = it },
                        label = "Optional Description",
                        singleLine = false
                    )
                    SovereignTextField(
                        value = organizerAttribution,
                        onValueChange = { organizerAttribution = it },
                        label = "Organizer / Host Attribution"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SovereignTextField(
                            value = minAtt,
                            onValueChange = { minAtt = it },
                            label = "Expected Min",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        SovereignTextField(
                            value = maxAtt,
                            onValueChange = { maxAtt = it },
                            label = "Expected Max",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SovereignPrimaryButton(
                        text = "Save Event Details",
                        icon = Icons.Default.Save,
                        onClick = { onSaveConfig(draftConfig) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (isSectionShown(2)) {
            item(key = "section_2") {
                SettingsAccordionSection(
                    sectionNumber = 2,
                    title = "Venue & Location",
                    subtitle = venue.ifBlank { "Set venue name, full address & Maps URL" },
                    icon = Icons.Default.LocationOn,
                    expanded = isExpanded(2),
                    onToggle = { toggleSection(2) },
                    testTag = "settings_section_venue"
                ) {
                    SovereignTextField(
                        value = venue,
                        onValueChange = { venue = it },
                        label = "Venue Name (e.g., Convention Center / Hall A)",
                        modifier = Modifier.testTag("settings_venue_name_input")
                    )
                    SovereignTextField(
                        value = venueAddress,
                        onValueChange = { venueAddress = it },
                        label = "Complete Venue Address",
                        singleLine = false,
                        modifier = Modifier.testTag("settings_venue_address_input")
                    )
                    SovereignTextField(
                        value = mapsUrl,
                        onValueChange = { mapsUrl = it },
                        label = "Maps Location URL (https://...)",
                        modifier = Modifier.testTag("settings_maps_url_input")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (mapsUrl.isNotBlank()) {
                            SovereignSecondaryButton(
                                text = "Test Link",
                                icon = Icons.Default.LocationOn,
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl.trim())))
                                    }
                                },
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                        SovereignPrimaryButton(
                            text = "Save Venue",
                            icon = Icons.Default.Save,
                            onClick = { onSaveConfig(draftConfig) },
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
            }
        }

        if (isSectionShown(3)) {
            item(key = "section_3") {
                SettingsAccordionSection(
                    sectionNumber = 3,
                    title = "Date, Time & Timezone",
                    subtitle = if (isDateTba) "TBA · ${DateTimeUtils.formatTimezoneBadge(eventTimezone)}" else "${DateTimeUtils.formatDatePretty(eventDate, eventTimezone, dateFormatPref)} · ${startTime.ifBlank { "Set start time" }}",
                    icon = Icons.Default.CalendarMonth,
                    expanded = isExpanded(3),
                    onToggle = { toggleSection(3) },
                    testTag = "settings_section_datetime"
                ) {
                    PermissionSwitchRow(
                        label = "Date To Be Announced (TBA)",
                        checked = isDateTba,
                        onCheckedChange = { isDateTba = it }
                    )
                    PermissionSwitchRow(
                        label = "Use 24-Hour Clock Format",
                        checked = use24HourTime,
                        onCheckedChange = { use24HourTime = it }
                    )

                    if (!isDateTba) {
                        SovereignDateFieldWithPicker(
                            label = "Event Date (YYYY-MM-DD)",
                            value = eventDate,
                            onValueChange = { eventDate = it },
                            onOpenCalendar = {
                                launchPlatformDatePicker(context, eventDate, eventTimezone) { picked ->
                                    eventDate = picked
                                }
                            },
                            testTag = "settings_event_date_input"
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SovereignTimeField(
                            label = "Start Time",
                            valueRaw = startTime,
                            use24Hour = use24HourTime,
                            tzAbbr = tzAbbr,
                            onValueSelected = { picked ->
                                startTime = picked
                                if (countdownTime.isBlank()) countdownTime = picked
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_start_time_picker"
                        )
                        SovereignTimeField(
                            label = "End Time",
                            valueRaw = endTime,
                            use24Hour = use24HourTime,
                            tzAbbr = tzAbbr,
                            onValueSelected = { endTime = it },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_end_time_picker"
                        )
                    }

                    Text("Date Display Format", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DateFormatPreference.entries.forEach { pref ->
                            val sel = dateFormatPref == pref
                            FilterChip(
                                selected = sel,
                                onClick = { dateFormatPref = pref },
                                label = { Text(pref.displayName, style = MaterialTheme.typography.labelSmall) },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                    }

                    Text("Event Timezone", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        INTERNATIONAL_TIMEZONES.forEach { (id, label) ->
                            val sel = eventTimezone == id
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    eventTimezone = id
                                    customTzInput = id
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                    }
                    SovereignTextField(
                        value = customTzInput,
                        onValueChange = {
                            customTzInput = it
                            if (it.isNotBlank()) eventTimezone = it.trim()
                        },
                        label = "Custom IANA Timezone (e.g., Europe/Paris, Asia/Tokyo)"
                    )

                    SovereignPrimaryButton(
                        text = "Save Schedule & Timezone",
                        icon = Icons.Default.Save,
                        onClick = { onSaveConfig(draftConfig) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_event_config_btn")
                    )
                }
            }
        }

        if (isSectionShown(4)) {
            item(key = "section_4") {
                SettingsAccordionSection(
                    sectionNumber = 4,
                    title = "Countdown Configuration",
                    subtitle = if (isCountdownVisible) "Visible on Dashboard · ${countdownStyle.displayName}" else "Hidden",
                    icon = Icons.Default.Timer,
                    expanded = isExpanded(4),
                    onToggle = { toggleSection(4) },
                    testTag = "settings_section_countdown"
                ) {
                    PermissionSwitchRow(
                        label = "Show Countdown on Dashboard",
                        checked = isCountdownVisible,
                        onCheckedChange = { isCountdownVisible = it }
                    )
                    SovereignTextField(
                        value = countdownTitle,
                        onValueChange = { countdownTitle = it },
                        label = "Countdown Title",
                        modifier = Modifier.testTag("settings_countdown_title_input")
                    )
                    SovereignTextField(
                        value = countdownSubtitle,
                        onValueChange = { countdownSubtitle = it },
                        label = "Optional Countdown Subtitle"
                    )
                    SovereignTimeField(
                        label = "Countdown Target Time",
                        valueRaw = countdownTime,
                        use24Hour = use24HourTime,
                        tzAbbr = tzAbbr,
                        onValueSelected = { countdownTime = it },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_countdown_time_picker"
                    )

                    Text("Countdown Display Style", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CountdownStyle.entries.forEach { st ->
                            val sel = countdownStyle == st
                            FilterChip(
                                selected = sel,
                                onClick = { countdownStyle = st },
                                label = { Text(st.displayName) },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel),
                                modifier = Modifier.testTag("countdown_style_${st.name.lowercase()}")
                            )
                        }
                    }

                    Text("Live Preview", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                    EventCountdownCard(config = draftConfig, compactPreview = true)

                    SovereignPrimaryButton(
                        text = "Save Countdown Settings",
                        icon = Icons.Default.Save,
                        onClick = { onSaveConfig(draftConfig) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_countdown_config_btn")
                    )
                }
            }
        }

        if (isSectionShown(5)) {
            item(key = "section_5") {
                SettingsAccordionSection(
                    sectionNumber = 5,
                    title = "Application Preferences",
                    subtitle = if (animationsEnabled) "Smooth transitions active · Zero-knowledge: $zeroKnowledgePrivacy" else "Reduced motion mode",
                    icon = Icons.Default.Tune,
                    expanded = isExpanded(5),
                    onToggle = { toggleSection(5) },
                    testTag = "settings_section_preferences"
                ) {
                    PermissionSwitchRow(
                        label = "Smooth UI Animations & Motion",
                        checked = animationsEnabled,
                        onCheckedChange = { animationsEnabled = it }
                    )
                    PermissionSwitchRow(
                        label = "Zero-Knowledge Terminal Privacy Mode",
                        checked = zeroKnowledgePrivacy,
                        onCheckedChange = { zeroKnowledgePrivacy = it }
                    )
                    SovereignTextField(
                        value = antiPassbackMinutesStr,
                        onValueChange = { antiPassbackMinutesStr = it.filter { ch -> ch.isDigit() } },
                        label = "QR Anti-Passback Lockout Window (minutes)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 60, 180, 360).forEach { mins ->
                            val sel = antiPassbackMinutesStr.toIntOrNull() == mins
                            FilterChip(
                                selected = sel,
                                onClick = { antiPassbackMinutesStr = mins.toString() },
                                label = { Text("${mins}m") },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                    }
                    SovereignPrimaryButton(
                        text = "Save Application Preferences",
                        icon = Icons.Default.Save,
                        onClick = { onSaveConfig(draftConfig) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_app_prefs_btn")
                    )
                }
            }
        }

        if (isSectionShown(6)) {
            item(key = "section_6") {
                SettingsAccordionSection(
                    sectionNumber = 6,
                    title = "Data Backup & Restore",
                    subtitle = "${state.safetyBackups.size} local pre-restore safety snapshot(s)",
                    icon = Icons.Default.Backup,
                    expanded = isExpanded(6),
                    onToggle = { toggleSection(6) },
                    testTag = "settings_section_backup"
                ) {
                    Text(
                        text = "Exports a SHA-256 checksum-signed JSON snapshot to a user-selected SAF folder. Restoring verifies schema & checksum and creates a safety snapshot first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SovereignPrimaryButton(
                            text = "Export Backup",
                            icon = Icons.Default.Backup,
                            onClick = { backupExporter.launch("GatherDesk_Backup_${System.currentTimeMillis()}.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_btn")
                        )
                        SovereignSecondaryButton(
                            text = "Restore JSON",
                            icon = Icons.Default.Restore,
                            onClick = { backupRestorer.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_btn")
                        )
                    }
                    if (state.safetyBackups.isNotEmpty()) {
                        Text(
                            text = "Safety backups on device: ${state.safetyBackups.size} (latest: ${state.safetyBackups.first().name})",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuxurySuccess
                        )
                    }
                }
            }
        }

        if (isSectionShown(7)) {
            item(key = "section_7") {
                SettingsAccordionSection(
                    sectionNumber = 7,
                    title = "About GatherDesk",
                    subtitle = "v3.0 · Customizable Event Operations Suite",
                    icon = Icons.Default.Info,
                    expanded = isExpanded(7),
                    onToggle = { toggleSection(7) },
                    testTag = "settings_section_about"
                ) {
                    AboutGatherDeskContent(coldStartMs = state.coldStartMs)
                }
            }
        }

        if (isSectionShown(8)) {
            item(key = "section_8") {
                SettingsAccordionSection(
                    sectionNumber = 8,
                    title = "Messaging & Country Prefix",
                    subtitle = "Default CC ${config?.waCountryCode ?: "+1"} · Cloud API: ${if (config?.waCloudApiEnabled == true) "Enabled" else "Off"}",
                    icon = Icons.Default.Chat,
                    expanded = isExpanded(8),
                    onToggle = { toggleSection(8) },
                    testTag = "settings_section_whatsapp"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SovereignTextField(
                            value = waCountryCode,
                            onValueChange = { waCountryCode = it },
                            label = "Default Country Code",
                            placeholder = "+1",
                            modifier = Modifier.weight(0.35f)
                        )
                        SovereignTextField(
                            value = waOrganizerPhone,
                            onValueChange = { waOrganizerPhone = it },
                            label = "Organizer Contact Phone",
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                    SovereignTextField(
                        value = waOrganizerName,
                        onValueChange = { waOrganizerName = it },
                        label = "Organizer Signature Name"
                    )
                    SovereignTextField(
                        value = waPassTpl,
                        onValueChange = { waPassTpl = it },
                        label = "Pass Delivery Template",
                        singleLine = false
                    )
                    SovereignTextField(
                        value = waInviteTpl,
                        onValueChange = { waInviteTpl = it },
                        label = "Event Invitation Template",
                        singleLine = false
                    )
                    SovereignTextField(
                        value = waReminderTpl,
                        onValueChange = { waReminderTpl = it },
                        label = "Payment Reminder Template",
                        singleLine = false
                    )
                    SovereignPrimaryButton(
                        text = "Save Messaging Configuration",
                        icon = Icons.Default.Save,
                        onClick = {
                            onSaveConfig(
                                draftConfig.copy(
                                    waCountryCode = waCountryCode,
                                    waOrganizerName = waOrganizerName,
                                    waOrganizerPhone = waOrganizerPhone,
                                    waPassTemplate = waPassTpl,
                                    waInviteTemplate = waInviteTpl,
                                    waReminderTemplate = waReminderTpl
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_whatsapp_config_btn")
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNewEventDialog) {
        NewEventDialog(
            defaultTimezone = eventTimezone,
            defaultCurrency = state.currencyCode,
            onDismiss = { showNewEventDialog = false },
            onCreate = { title, cat, curr, free, fee ->
                onCreateEvent(title, cat, curr, free, fee, eventTimezone)
                showNewEventDialog = false
            }
        )
    }

    if (showDeleteEventConfirm && config != null) {
        ConfirmActionDialog(
            title = "Delete Active Event",
            message = "Delete '${config.eventTitle}' and switch to another event?",
            confirmText = "Delete Event",
            isDestructive = true,
            onConfirm = {
                onDeleteEvent(config.eventUuid)
                showDeleteEventConfirm = false
            },
            onDismiss = { showDeleteEventConfirm = false }
        )
    }
}

@Composable
fun NewEventDialog(
    defaultTimezone: String,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, category: EventCategory, currencyCode: String, isFreeEvent: Boolean, registrationFeeMinor: Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(EventCategory.CONFERENCE) }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var isFree by remember { mutableStateOf(true) }
    var feeText by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text("Create New Event", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SovereignTextField(
                    value = title,
                    onValueChange = { title = it; err = null },
                    label = "Event Title *",
                    placeholder = "Annual Tech Summit",
                    modifier = Modifier.testTag("new_event_title_input")
                )
                Text("Category", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EventCategory.entries.forEach { cat ->
                        val sel = category == cat
                        FilterChip(
                            selected = sel,
                            onClick = { category = cat },
                            label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                PermissionSwitchRow(
                    label = "Free Event (No Registration Fee)",
                    checked = isFree,
                    onCheckedChange = { isFree = it }
                )
                Text("Currency (${CurrencyUtils.resolveCurrency(currency).symbol})", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SupportedCurrency.entries.forEach { cur ->
                        val sel = currency == cur.code
                        FilterChip(
                            selected = sel,
                            onClick = { currency = cur.code },
                            label = { Text("${cur.code} (${cur.symbol})", style = MaterialTheme.typography.labelSmall) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                if (!isFree) {
                    SovereignTextField(
                        value = feeText,
                        onValueChange = { feeText = it; err = null },
                        label = "Registration Fee ($currency)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                Text("Timezone: $defaultTimezone", style = MaterialTheme.typography.labelSmall, color = LuxuryStoneGrey)
                if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Create Event",
                icon = Icons.Default.Add,
                onClick = {
                    val feeMinor = if (isFree || feeText.isBlank()) 0L else CurrencyUtils.parseAmountToMinorUnits(feeText, currency)
                    when {
                        title.isBlank() -> err = "Event title is required."
                        feeMinor == null || feeMinor < 0L -> err = "Enter a valid non-negative fee."
                        else -> onCreate(title.trim(), category, currency, isFree, feeMinor)
                    }
                },
                modifier = Modifier.testTag("confirm_create_event_btn")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}
