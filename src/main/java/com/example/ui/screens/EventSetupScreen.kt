package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.EventConfigEntity
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.EventCategory
import com.example.data.model.FieldRequirement
import com.example.pass.CustomGuidelineItem
import com.example.pass.GuidelineNumberingStyle
import com.example.pass.PassGuidelinesSpec
import com.example.pass.PassTextAlign
import com.example.service.CurrencyUtils
import com.example.service.DateFormatPreference
import com.example.service.DateTimeUtils
import com.example.service.SupportedCurrency
import com.example.ui.theme.ConfirmActionDialog
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySegmentedTabs
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import java.util.UUID

private val SETUP_TABS = listOf("Events & Info", "Schedule & Venue", "Logo & Brand", "Guidelines", "Attendee Fields")

@Composable
fun EventSetupScreen(
    state: GatherDeskUiState,
    onBack: () -> Unit,
    onSaveConfig: (EventConfigEntity) -> Unit,
    onCreateEvent: (
        title: String,
        category: EventCategory,
        currencyCode: String,
        isFreeEvent: Boolean,
        registrationFeeMinor: Long,
        eventTimezone: String
    ) -> Unit,
    onSwitchEvent: (String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onUploadLogo: (Uri) -> Unit,
    onRemoveLogo: () -> Unit,
    onUpdateGuidelines: (PassGuidelinesSpec) -> Unit,
    onUpdateFieldPolicy: (AttendeeFieldPolicy) -> Unit,
    onToggleGatherDeskBranding: (Boolean) -> Unit = {},
    onOpenPassStudio: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val cfg = state.eventConfig
    var activeTab by remember { mutableIntStateOf(0) }
    var showNewEventDialog by remember { mutableStateOf(false) }
    var showDeleteEventConfirm by remember { mutableStateOf(false) }

    // Editable state synced to active config
    var eventTitle by remember(cfg) { mutableStateOf(cfg?.eventTitle ?: "Your Event Name") }
    var eventIdKey by remember(cfg) { mutableStateOf(cfg?.eventIdKey ?: "EVENT-001") }
    var eventDescription by remember(cfg) { mutableStateOf(cfg?.eventDescription.orEmpty()) }
    var eventCategory by remember(cfg) { mutableStateOf(EventCategory.fromStored(cfg?.eventCategory)) }
    var organizingOrg by remember(cfg) { mutableStateOf(cfg?.organizingOrg.orEmpty()) }
    var organizingTeam by remember(cfg) { mutableStateOf(cfg?.organizingTeam.orEmpty()) }
    var organizerAttribution by remember(cfg) { mutableStateOf(cfg?.organizerAttribution.orEmpty()) }
    var organizerName by remember(cfg) { mutableStateOf(cfg?.waOrganizerName.orEmpty()) }
    var organizerEmail by remember(cfg) { mutableStateOf(cfg?.organizerEmail.orEmpty()) }
    var organizerPhone by remember(cfg) { mutableStateOf(cfg?.waOrganizerPhone.orEmpty()) }
    var currencyCode by remember(cfg) { mutableStateOf(state.currencyCode) }
    var isFreeEvent by remember(cfg) { mutableStateOf(cfg?.isFreeEvent ?: true) }
    var feeInput by remember(cfg) {
        mutableStateOf(
            cfg?.registrationFeeMinor?.takeIf { it > 0L }
                ?.let { CurrencyUtils.formatPlainMajorNumber(it, state.currencyCode) }
                .orEmpty()
        )
    }
    var regInstructions by remember(cfg) { mutableStateOf(cfg?.registrationInstructions.orEmpty()) }

    // Schedule & Venue
    var isDateTba by remember(cfg) { mutableStateOf(cfg?.isDateTba ?: true) }
    var eventDate by remember(cfg) { mutableStateOf(cfg?.eventDate.orEmpty()) }
    var use24Hour by remember(cfg) { mutableStateOf(cfg?.use24HourTime ?: false) }
    var dateFormatPref by remember(cfg) { mutableStateOf(DateFormatPreference.fromStored(cfg?.dateFormatStyle)) }
    var startTime by remember(cfg) { mutableStateOf(cfg?.startTime.orEmpty()) }
    var endTime by remember(cfg) { mutableStateOf(cfg?.endTime.orEmpty()) }
    var eventTimezone by remember(cfg) { mutableStateOf(cfg?.eventTimezone ?: DateTimeUtils.DEFAULT_TIMEZONE_ID) }
    var venue by remember(cfg) { mutableStateOf(cfg?.venue.orEmpty()) }
    var venueAddress by remember(cfg) { mutableStateOf(cfg?.venueAddress.orEmpty()) }
    var venueCity by remember(cfg) { mutableStateOf(cfg?.venueCity.orEmpty()) }
    var venueCountry by remember(cfg) { mutableStateOf(cfg?.venueCountry.orEmpty()) }
    var mapsUrl by remember(cfg) { mutableStateOf(cfg?.mapsUrl.orEmpty()) }

    // Guidelines
    var guidelines by remember(state.guidelinesSpec) { mutableStateOf(state.guidelinesSpec) }
    var guidelineDialogItem by remember { mutableStateOf<CustomGuidelineItem?>(null) }
    var showGuidelineDialog by remember { mutableStateOf(false) }

    // Field Policy
    var fieldPolicy by remember(state.attendeeFieldPolicy) { mutableStateOf(state.attendeeFieldPolicy) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) onUploadLogo(uri)
    }

    fun buildConfigUpdate(): EventConfigEntity? {
        val base = cfg ?: return null
        val feeMinor = if (isFreeEvent || feeInput.isBlank()) 0L
        else (CurrencyUtils.parseAmountToMinorUnits(feeInput, currencyCode) ?: 0L).coerceAtLeast(0L)
        return base.copy(
            eventTitle = eventTitle,
            eventIdKey = eventIdKey.ifBlank { base.eventIdKey },
            eventDescription = eventDescription,
            eventCategory = eventCategory.name,
            organizingOrg = organizingOrg,
            organizingTeam = organizingTeam,
            organizerAttribution = organizerAttribution.ifBlank { listOf(organizingOrg, organizingTeam).filter { it.isNotBlank() }.joinToString(" · ") },
            waOrganizerName = organizerName,
            organizerEmail = organizerEmail,
            waOrganizerPhone = organizerPhone,
            currencyCode = currencyCode,
            isFreeEvent = isFreeEvent,
            registrationFeeMinor = feeMinor,
            registrationInstructions = regInstructions,
            isDateTba = isDateTba,
            eventDate = if (isDateTba) "" else eventDate,
            use24HourTime = use24Hour,
            dateFormatStyle = dateFormatPref.name,
            startTime = startTime,
            endTime = endTime,
            eventTimezone = eventTimezone,
            venue = venue,
            venueAddress = venueAddress,
            venueCity = venueCity,
            venueCountry = venueCountry,
            mapsUrl = mapsUrl,
            countdownTitle = eventTitle.ifBlank { base.countdownTitle }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("event_setup_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = LuxuryMidnightNavy)
                Text(" Back", color = LuxuryMidnightNavy, fontWeight = FontWeight.SemiBold)
            }
            SovereignSecondaryButton(
                text = "Open Pass Studio",
                icon = Icons.Default.Badge,
                onClick = onOpenPassStudio,
                modifier = Modifier.testTag("event_setup_open_pass_studio_btn")
            )
        }

        LuxurySegmentedTabs(
            tabs = SETUP_TABS,
            selectedIndex = activeTab,
            onSelectIndex = { activeTab = it },
            testTagPrefix = "event_setup_tab"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = SovereignPageContentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (activeTab) {
                0 -> {
                    item(key = "multi_event_bar") {
                        SovereignCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(text = "MULTI-EVENT WORKSPACE (${state.events.size})", color = LuxuryGoldInk)
                                if (state.events.size > 1) {
                                    TextButton(onClick = { showDeleteEventConfirm = true }) {
                                        Text("Delete Active", color = LuxuryCritical)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            }
                        }
                    }

                    item(key = "general_details") {
                        SovereignCard {
                            Text("GENERAL EVENT DETAILS", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            Spacer(modifier = Modifier.height(10.dp))
                            SovereignTextField(value = eventTitle, onValueChange = { eventTitle = it }, label = "Event Title *", modifier = Modifier.testTag("setup_event_title"))
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = eventIdKey, onValueChange = { eventIdKey = it.uppercase().replace(" ", "-") }, label = "Event Key / Code *")
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = eventDescription, onValueChange = { eventDescription = it }, label = "Subtitle / Description", singleLine = false)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Event Category", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EventCategory.entries.forEach { cat ->
                                    val sel = eventCategory == cat
                                    FilterChip(
                                        selected = sel,
                                        onClick = { eventCategory = cat },
                                        label = { Text(cat.displayName, style = MaterialTheme.typography.labelSmall) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(sel)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PermissionSwitchRow(
                                label = "Free Event (No Admission Fee)",
                                checked = isFreeEvent,
                                onCheckedChange = { isFreeEvent = it }
                            )
                            Text("Currency", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SupportedCurrency.entries.forEach { cur ->
                                    val sel = currencyCode == cur.code
                                    FilterChip(
                                        selected = sel,
                                        onClick = { currencyCode = cur.code },
                                        label = { Text("${cur.code} (${cur.symbol})", style = MaterialTheme.typography.labelSmall) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(sel)
                                    )
                                }
                            }
                            if (!isFreeEvent) {
                                SovereignTextField(
                                    value = feeInput,
                                    onValueChange = { feeInput = it },
                                    label = "Standard Registration Fee ($currencyCode)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            SovereignTextField(value = regInstructions, onValueChange = { regInstructions = it }, label = "Registration Instructions", singleLine = false)
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = organizingOrg, onValueChange = { organizingOrg = it }, label = "Organizing Company / Institution")
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = organizingTeam, onValueChange = { organizingTeam = it }, label = "Department / Organizing Team")
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = organizerName, onValueChange = { organizerName = it }, label = "Organizer Contact Name")
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SovereignTextField(value = organizerEmail, onValueChange = { organizerEmail = it }, label = "Contact Email", modifier = Modifier.weight(1f))
                                SovereignTextField(value = organizerPhone, onValueChange = { organizerPhone = it }, label = "Contact Phone", modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SovereignPrimaryButton(
                                text = "Save Event Details",
                                icon = Icons.Default.Save,
                                onClick = { buildConfigUpdate()?.let(onSaveConfig) },
                                modifier = Modifier.fillMaxWidth().testTag("setup_save_general_btn")
                            )
                        }
                    }
                }

                1 -> {
                    item(key = "schedule_venue") {
                        SovereignCard {
                            val tzAbbr = DateTimeUtils.shortTimezoneAbbreviation(eventTimezone)
                            Text("SCHEDULE, TIMEZONE & VENUE", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            Spacer(modifier = Modifier.height(8.dp))
                            PermissionSwitchRow("Date To Be Announced (TBA)", isDateTba) { isDateTba = it }
                            PermissionSwitchRow("Use 24-Hour Clock Format", use24Hour) { use24Hour = it }
                            if (!isDateTba) {
                                SovereignDateFieldWithPicker(
                                    label = "Event Date (YYYY-MM-DD)",
                                    value = eventDate,
                                    onValueChange = { eventDate = it },
                                    onOpenCalendar = {
                                        launchPlatformDatePicker(context, eventDate, eventTimezone) { eventDate = it }
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SovereignTimeField("Start Time", startTime, use24Hour, tzAbbr, { startTime = it }, Modifier.weight(1f))
                                SovereignTimeField("End Time", endTime, use24Hour, tzAbbr, { endTime = it }, Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Date Format", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = eventTimezone, onValueChange = { eventTimezone = it }, label = "IANA Timezone (e.g., UTC, America/New_York, Europe/London)")
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = venue, onValueChange = { venue = it }, label = "Venue Name")
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = venueAddress, onValueChange = { venueAddress = it }, label = "Street Address", singleLine = false)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SovereignTextField(value = venueCity, onValueChange = { venueCity = it }, label = "City", modifier = Modifier.weight(1f))
                                SovereignTextField(value = venueCountry, onValueChange = { venueCountry = it }, label = "Country", modifier = Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            SovereignTextField(value = mapsUrl, onValueChange = { mapsUrl = it }, label = "Maps URL (https://...)")
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (mapsUrl.isNotBlank()) {
                                    SovereignSecondaryButton(
                                        text = "Open Maps",
                                        icon = Icons.Default.LocationOn,
                                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsUrl.trim()))) } },
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }
                                SovereignPrimaryButton(
                                    text = "Save Schedule & Venue",
                                    icon = Icons.Default.Save,
                                    onClick = { buildConfigUpdate()?.let(onSaveConfig) },
                                    modifier = Modifier.weight(1.1f).testTag("setup_save_schedule_btn")
                                )
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "logo_brand") {
                        SovereignCard {
                            StatusPill(text = "ASPECT-RATIO & ALPHA SAFE", color = LuxurySuccess)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Custom Event Logo", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                            Text(
                                text = "Upload PNG, JPG, or WebP artwork using the Android Photo Picker. Logos preserve aspect ratio and transparency without circular cropping.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LuxuryStoneGrey
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!cfg?.customLogoPath.isNullOrBlank()) {
                                    CustomEventLogoBox(logoPath = cfg?.customLogoPath, size = 96.dp)
                                } else {
                                    StatusPill(text = "NO LOGO UPLOADED", color = LuxuryStoneGrey)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    SovereignPrimaryButton(
                                        text = "Upload Logo",
                                        icon = Icons.Default.Image,
                                        onClick = {
                                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier.fillMaxWidth().testTag("setup_upload_logo_btn")
                                    )
                                    if (!cfg?.customLogoPath.isNullOrBlank()) {
                                        SovereignSecondaryButton(
                                            text = "Remove Logo",
                                            icon = Icons.Default.Delete,
                                            borderColor = LuxuryCritical,
                                            textColor = LuxuryCritical,
                                            onClick = onRemoveLogo,
                                            modifier = Modifier.fillMaxWidth().testTag("setup_remove_logo_btn")
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = LuxuryHairline)
                            Spacer(modifier = Modifier.height(10.dp))
                            PermissionSwitchRow(
                                label = "Show GatherDesk branding watermark on exported passes (Off by default)",
                                checked = state.passDesignSpec.includeGatherDeskBranding,
                                onCheckedChange = onToggleGatherDeskBranding
                            )
                        }
                    }
                }

                3 -> {
                    item(key = "guidelines_editor") {
                        SovereignCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("EVENT GUIDELINES", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                                SovereignSecondaryButton(
                                    text = "Add Rule",
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        guidelineDialogItem = null
                                        showGuidelineDialog = true
                                    },
                                    modifier = Modifier.testTag("add_guideline_btn")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            PermissionSwitchRow("Show guidelines on Pass Front", guidelines.showOnFront) {
                                guidelines = guidelines.copy(showOnFront = it)
                            }
                            PermissionSwitchRow("Show guidelines on Pass Back", guidelines.showOnBack) {
                                guidelines = guidelines.copy(showOnBack = it)
                            }
                            PermissionSwitchRow("Append separate PDF guidelines sheet", guidelines.separatePdfPage) {
                                guidelines = guidelines.copy(separatePdfPage = it)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Numbering Style", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GuidelineNumberingStyle.entries.forEach { st ->
                                    val sel = guidelines.numberingStyle == st
                                    FilterChip(
                                        selected = sel,
                                        onClick = { guidelines = guidelines.copy(numberingStyle = st) },
                                        label = { Text(st.displayName, style = MaterialTheme.typography.labelSmall) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(sel)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Alignment", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PassTextAlign.entries.forEach { al ->
                                    val sel = guidelines.alignment == al
                                    FilterChip(
                                        selected = sel,
                                        onClick = { guidelines = guidelines.copy(alignment = al) },
                                        label = { Text(al.displayName) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(sel)
                                    )
                                }
                            }
                            var sliderVal by remember(guidelines.fontSizeSp) { mutableFloatStateOf(guidelines.fontSizeSp) }
                            Text("Font Size: ${sliderVal.toInt()} pt", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                            Slider(
                                value = sliderVal,
                                onValueChange = {
                                    sliderVal = it
                                    guidelines = guidelines.copy(fontSizeSp = it)
                                },
                                valueRange = 10f..22f
                            )
                            SovereignTextField(
                                value = guidelines.closingNote,
                                onValueChange = { guidelines = guidelines.copy(closingNote = it) },
                                label = "Optional Closing Note"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            guidelines.items.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${idx + 1}. ${item.text}", style = MaterialTheme.typography.bodySmall, color = LuxuryCharcoalInk)
                                        Text(
                                            text = if (item.showOnPass) "Shown on pass" else "Hidden on pass",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LuxuryStoneGrey
                                        )
                                    }
                                    IconButton(
                                        enabled = idx > 0,
                                        onClick = {
                                            val list = guidelines.items.toMutableList()
                                            val moved = list.removeAt(idx)
                                            list.add(idx - 1, moved)
                                            guidelines = guidelines.copy(items = list)
                                        }
                                    ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                    IconButton(
                                        enabled = idx < guidelines.items.lastIndex,
                                        onClick = {
                                            val list = guidelines.items.toMutableList()
                                            val moved = list.removeAt(idx)
                                            list.add(idx + 1, moved)
                                            guidelines = guidelines.copy(items = list)
                                        }
                                    ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                                    IconButton(onClick = {
                                        guidelineDialogItem = item
                                        showGuidelineDialog = true
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Edit rule", tint = LuxuryMidnightNavy) }
                                    IconButton(onClick = {
                                        guidelines = guidelines.copy(items = guidelines.items.filterNot { it.id == item.id })
                                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete rule", tint = LuxuryCritical) }
                                }
                                if (idx < guidelines.items.lastIndex) HorizontalDivider(color = LuxuryHairline)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            SovereignPrimaryButton(
                                text = "Save Guidelines",
                                icon = Icons.Default.Save,
                                onClick = { onUpdateGuidelines(guidelines) },
                                modifier = Modifier.fillMaxWidth().testTag("save_guidelines_btn")
                            )
                        }
                    }
                }

                else -> {
                    item(key = "field_policy_editor") {
                        SovereignCard {
                            Text("ATTENDEE REGISTRATION FIELD POLICY", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Choose which attendee fields are Required, Optional, or Hidden for this event.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LuxuryStoneGrey
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FieldPolicySelector("Email", fieldPolicy.email) { fieldPolicy = fieldPolicy.copy(email = it) }
                            FieldPolicySelector("Phone / WhatsApp", fieldPolicy.phone) { fieldPolicy = fieldPolicy.copy(phone = it) }
                            FieldPolicySelector("Organization / Company", fieldPolicy.organization) { fieldPolicy = fieldPolicy.copy(organization = it) }
                            FieldPolicySelector("Department / Role", fieldPolicy.roleOrDepartment) { fieldPolicy = fieldPolicy.copy(roleOrDepartment = it) }
                            FieldPolicySelector("Category / Track", fieldPolicy.categoryOrGroup) { fieldPolicy = fieldPolicy.copy(categoryOrGroup = it) }
                            FieldPolicySelector("Registration / Ticket #", fieldPolicy.registrationNumber) { fieldPolicy = fieldPolicy.copy(registrationNumber = it) }
                            FieldPolicySelector("Gender", fieldPolicy.gender) { fieldPolicy = fieldPolicy.copy(gender = it) }
                            FieldPolicySelector("Payment Amount", fieldPolicy.payment) { fieldPolicy = fieldPolicy.copy(payment = it) }
                            Spacer(modifier = Modifier.height(12.dp))
                            SovereignPrimaryButton(
                                text = "Save Attendee Field Policy",
                                icon = Icons.Default.Save,
                                onClick = { onUpdateFieldPolicy(fieldPolicy) },
                                modifier = Modifier.fillMaxWidth().testTag("save_field_policy_btn")
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showNewEventDialog) {
        NewEventDialog(
            defaultTimezone = eventTimezone,
            defaultCurrency = currencyCode,
            onDismiss = { showNewEventDialog = false },
            onCreate = { title, cat, curr, free, fee ->
                onCreateEvent(title, cat, curr, free, fee, eventTimezone)
                showNewEventDialog = false
            }
        )
    }

    if (showDeleteEventConfirm && cfg != null) {
        ConfirmActionDialog(
            title = "Delete Active Event",
            message = "Delete '${cfg.eventTitle}' and switch to another event?",
            confirmText = "Delete Event",
            isDestructive = true,
            onConfirm = {
                onDeleteEvent(cfg.eventUuid)
                showDeleteEventConfirm = false
            },
            onDismiss = { showDeleteEventConfirm = false }
        )
    }

    if (showGuidelineDialog) {
        GuidelineItemDialog(
            initial = guidelineDialogItem,
            onDismiss = { showGuidelineDialog = false },
            onSave = { text, showOnPass ->
                val updatedList = if (guidelineDialogItem == null) {
                    guidelines.items + CustomGuidelineItem(id = UUID.randomUUID().toString(), text = text, showOnPass = showOnPass)
                } else {
                    guidelines.items.map {
                        if (it.id == guidelineDialogItem!!.id) it.copy(text = text, showOnPass = showOnPass) else it
                    }
                }
                guidelines = guidelines.copy(items = updatedList)
                showGuidelineDialog = false
            }
        )
    }
}

@Composable
private fun FieldPolicySelector(
    label: String,
    current: FieldRequirement,
    onChange: (FieldRequirement) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldRequirement.entries.forEach { req ->
                val sel = current == req
                FilterChip(
                    selected = sel,
                    onClick = { onChange(req) },
                    label = { Text(req.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(sel)
                )
            }
        }
    }
}

@Composable
private fun GuidelineItemDialog(
    initial: CustomGuidelineItem?,
    onDismiss: () -> Unit,
    onSave: (text: String, showOnPass: Boolean) -> Unit
) {
    var text by remember { mutableStateOf(initial?.text.orEmpty()) }
    var showOnPass by remember { mutableStateOf(initial?.showOnPass ?: true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text(if (initial == null) "Add Guideline" else "Edit Guideline", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SovereignTextField(value = text, onValueChange = { text = it }, label = "Guideline Text *", singleLine = false)
                PermissionSwitchRow("Show on Pass", showOnPass) { showOnPass = it }
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Save",
                enabled = text.isNotBlank(),
                onClick = { onSave(text.trim(), showOnPass) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}
