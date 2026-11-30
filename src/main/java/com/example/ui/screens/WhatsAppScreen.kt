package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.EventConfigEntity
import com.example.data.local.PassEntity
import com.example.data.local.StudentEntity
import com.example.data.local.WhatsAppLogEntity
import com.example.data.model.PassStatus
import com.example.data.model.WhatsAppDeliveryStatus
import com.example.data.model.WhatsAppTemplateType
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.MetricTile
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignExpandableContent
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import java.net.URLEncoder

@Composable
fun WhatsAppScreen(
    state: GatherDeskUiState,
    onQueuePasses: (List<String>, WhatsAppTemplateType) -> Unit,
    onUpdateMessage: (logId: String, newBody: String) -> Unit,
    onUpdateStatus: (logId: String, status: WhatsAppDeliveryStatus, errorNote: String?) -> Unit,
    onSendViaCloudApi: (logId: String, bearerToken: String) -> Unit,
    onSaveDispatchConfig: (EventConfigEntity) -> Unit,
    onExportSharePassPng: (StudentEntity, PassEntity, (Intent) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val cfg = state.eventConfig
    var statusFilter by remember { mutableStateOf<WhatsAppDeliveryStatus?>(null) }
    var selectedTemplate by remember { mutableStateOf(WhatsAppTemplateType.PASS_DELIVERY) }
    var configExpanded by remember { mutableStateOf(false) }

    var editingLog by remember { mutableStateOf<WhatsAppLogEntity?>(null) }
    var editDraftBody by remember { mutableStateOf("") }
    var cloudApiDialogLog by remember { mutableStateOf<WhatsAppLogEntity?>(null) }
    var cloudApiBearerToken by remember { mutableStateOf("") }

    var waCountryCode by remember(cfg?.waCountryCode) { mutableStateOf(cfg?.waCountryCode?.ifBlank { "+1" } ?: "+1") }
    var waOrganizerName by remember(cfg?.waOrganizerName) { mutableStateOf(cfg?.waOrganizerName.orEmpty()) }
    var waOrganizerPhone by remember(cfg?.waOrganizerPhone) { mutableStateOf(cfg?.waOrganizerPhone.orEmpty()) }
    var waPassTpl by remember(cfg?.waPassTemplate) { mutableStateOf(cfg?.waPassTemplate.orEmpty()) }
    var waInviteTpl by remember(cfg?.waInviteTemplate) { mutableStateOf(cfg?.waInviteTemplate.orEmpty()) }
    var waReminderTpl by remember(cfg?.waReminderTemplate) { mutableStateOf(cfg?.waReminderTemplate.orEmpty()) }
    var waCloudEnabled by remember(cfg?.waCloudApiEnabled) { mutableStateOf(cfg?.waCloudApiEnabled ?: false) }
    var waPhoneNumberId by remember(cfg?.waPhoneNumberId) { mutableStateOf(cfg?.waPhoneNumberId.orEmpty()) }
    var waEndpointUrl by remember(cfg?.waBusinessEndpointUrl) { mutableStateOf(cfg?.waBusinessEndpointUrl.orEmpty()) }

    val studentMap = remember(state.students) { state.students.associateBy { it.id } }
    val passMap = remember(state.passes) { state.passes.associateBy { it.id } }

    val eligibleNotQueued = remember(state.students, state.passes, state.whatsAppLogs, selectedTemplate) {
        val queuedIdsForTemplate = state.whatsAppLogs
            .filter {
                it.status != WhatsAppDeliveryStatus.CANCELLED.name &&
                    it.templateType == selectedTemplate.name
            }
            .map { it.studentId }
            .toSet()

        if (selectedTemplate == WhatsAppTemplateType.PASS_DELIVERY) {
            val activePassStudentIds = state.passes
                .filter { it.status == PassStatus.ACTIVE.name }
                .map { it.studentId }
                .toSet()
            state.students.filter { it.id in activePassStudentIds && it.id !in queuedIdsForTemplate }
        } else {
            state.students.filter { it.id !in queuedIdsForTemplate }
        }
    }

    var displayLimit by remember(statusFilter) { mutableStateOf(50) }
    val filteredLogs = remember(state.whatsAppLogs, statusFilter) {
        if (statusFilter == null) state.whatsAppLogs
        else state.whatsAppLogs.filter { WhatsAppDeliveryStatus.fromStored(it.status) == statusFilter }
    }
    val visibleLogs = remember(filteredLogs, displayLimit) {
        filteredLogs.take(displayLimit)
    }

    val counts = remember(state.whatsAppLogs) {
        var prepared = 0; var opened = 0; var confirmed = 0; var apiAccepted = 0; var delivered = 0; var failed = 0
        for (log in state.whatsAppLogs) {
            when (WhatsAppDeliveryStatus.fromStored(log.status)) {
                WhatsAppDeliveryStatus.PREPARED -> prepared++
                WhatsAppDeliveryStatus.OPENED_IN_WHATSAPP -> opened++
                WhatsAppDeliveryStatus.CONFIRMED_SENT -> confirmed++
                WhatsAppDeliveryStatus.API_ACCEPTED -> apiAccepted++
                WhatsAppDeliveryStatus.DELIVERED -> delivered++
                WhatsAppDeliveryStatus.FAILED -> failed++
                WhatsAppDeliveryStatus.CANCELLED -> Unit
            }
        }
        intArrayOf(prepared, opened, confirmed + delivered, apiAccepted, failed)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = SovereignPageContentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "dispatch_header") {
            SovereignCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "DISPATCH PROTOCOL", color = LuxuryWarning)
                    StatusPill(
                        text = if (state.isWhatsAppAppInstalled) "WHATSAPP INSTALLED" else "CHOOSER FALLBACK",
                        color = if (state.isWhatsAppAppInstalled) LuxurySuccess else LuxuryStoneGrey
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Pass & Message Dispatch Desk",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LuxuryCharcoalInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Drafts prepare offline. Opening WhatsApp records 'Opened in WhatsApp'; tap 'Confirm Sent' after sending, or use Cloud API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("SELECT TEMPLATE CAMPAIGN", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        WhatsAppTemplateType.PASS_DELIVERY,
                        WhatsAppTemplateType.INVITATION,
                        WhatsAppTemplateType.PAYMENT_REMINDER
                    ).forEach { tpl ->
                        val sel = selectedTemplate == tpl
                        FilterChip(
                            selected = sel,
                            onClick = { selectedTemplate = tpl },
                            label = { Text(tpl.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                SovereignPrimaryButton(
                    text = "Prepare ${eligibleNotQueued.size} ${selectedTemplate.displayName} Message(s)",
                    icon = Icons.Default.Chat,
                    enabled = eligibleNotQueued.isNotEmpty(),
                    onClick = { onQueuePasses(eligibleNotQueued.map { it.id }, selectedTemplate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_whatsapp_passes_btn")
                )
            }
        }

        item(key = "wa_config_panel") {
            SovereignCard(borderColor = LuxuryHairline) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { configExpanded = !configExpanded }
                        .padding(vertical = 4.dp)
                        .testTag("wa_config_expand_btn"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Settings, null, tint = LuxuryMidnightNavy)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Messaging Configuration & Templates", style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk)
                            Text(
                                text = "Default CC: ${cfg?.waCountryCode?.ifBlank { "+1" } ?: "+1"} · Cloud API: ${if (cfg?.waCloudApiEnabled == true) "Enabled" else "Off"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LuxuryStoneGrey
                            )
                        }
                    }
                    Icon(
                        imageVector = if (configExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Config",
                        tint = LuxuryMidnightNavy
                    )
                }

                SovereignExpandableContent(visible = configExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SovereignTextField(
                                value = waCountryCode,
                                onValueChange = { waCountryCode = it },
                                label = "Country Code",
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
                        Text(
                            text = "Placeholders: {name}, {event}, {attribution}, {venue}, {schedule}, {variant}, {passCode}, {organizerName}, {organizerPhone}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LuxuryGoldInk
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable WhatsApp Cloud API", style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                                Text("Optional HTTPS webhook dispatch (token entered at send time)", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                            }
                            Switch(
                                checked = waCloudEnabled,
                                onCheckedChange = { waCloudEnabled = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = LuxuryMidnightNavy)
                            )
                        }
                        if (waCloudEnabled) {
                            SovereignTextField(
                                value = waPhoneNumberId,
                                onValueChange = { waPhoneNumberId = it },
                                label = "Phone Number ID (reference)"
                            )
                            SovereignTextField(
                                value = waEndpointUrl,
                                onValueChange = { waEndpointUrl = it },
                                label = "HTTPS Cloud API Endpoint URL",
                                placeholder = "https://graph.facebook.com/v20.0/<id>/messages"
                            )
                        }
                        SovereignPrimaryButton(
                            text = "Save Dispatch Configuration",
                            icon = Icons.Default.Save,
                            onClick = {
                                val base = cfg ?: return@SovereignPrimaryButton
                                onSaveDispatchConfig(
                                    base.copy(
                                        waCountryCode = waCountryCode.ifBlank { "+1" },
                                        waOrganizerName = waOrganizerName,
                                        waOrganizerPhone = waOrganizerPhone,
                                        waPassTemplate = waPassTpl,
                                        waInviteTemplate = waInviteTpl,
                                        waReminderTemplate = waReminderTpl,
                                        waCloudApiEnabled = waCloudEnabled,
                                        waPhoneNumberId = waPhoneNumberId,
                                        waBusinessEndpointUrl = waEndpointUrl
                                    )
                                )
                                configExpanded = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item(key = "wa_kpis") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Prepared / Opened",
                    value = "${counts[0] + counts[1]}",
                    subtitle = "${counts[0]} prepared · ${counts[1]} opened",
                    badge = "QUEUE",
                    accentColor = LuxuryWarning,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Confirmed / API",
                    value = "${counts[2] + counts[3]}",
                    subtitle = "${counts[2]} confirmed · ${counts[3]} API · ${counts[4]} failed",
                    badge = "STATUS",
                    accentColor = LuxurySuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item(key = "wa_filters") {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${state.whatsAppLogs.size})") },
                    colors = sovereignChipColors(),
                    border = sovereignChipBorder(statusFilter == null)
                )
                WhatsAppDeliveryStatus.entries.forEach { st ->
                    val sel = statusFilter == st
                    FilterChip(
                        selected = sel,
                        onClick = { statusFilter = st },
                        label = { Text(st.displayName) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item(key = "wa_empty") {
                EmptyStatePanel(
                    icon = Icons.Default.Chat,
                    title = "Dispatch Queue Clear",
                    description = "Select a template campaign above to prepare attendee messages offline."
                )
            }
        } else {
            items(visibleLogs, key = { it.id }, contentType = { "wa_log" }) { log ->
                val student = studentMap[log.studentId]
                val pass = log.passId?.let { passMap[it] }
                val resolvedStatus = WhatsAppDeliveryStatus.fromStored(log.status)
                val pillColor = when (resolvedStatus) {
                    WhatsAppDeliveryStatus.CONFIRMED_SENT,
                    WhatsAppDeliveryStatus.DELIVERED -> LuxurySuccess
                    WhatsAppDeliveryStatus.API_ACCEPTED -> LuxuryMidnightNavy
                    WhatsAppDeliveryStatus.FAILED -> LuxuryCritical
                    WhatsAppDeliveryStatus.CANCELLED -> LuxuryStoneGrey
                    else -> LuxuryWarning
                }

                SovereignCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.recipientName, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                            Text("${log.normalizedWhatsapp} · Attempts: ${log.attemptCount}", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                        }
                        StatusPill(text = resolvedStatus.displayName, color = pillColor)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = log.messageBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxurySecondaryInk
                    )
                    if (!log.lastError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Note: ${log.lastError}", style = MaterialTheme.typography.labelSmall, color = LuxuryCritical)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SovereignPrimaryButton(
                            text = "Open WhatsApp",
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = {
                                onUpdateStatus(log.id, WhatsAppDeliveryStatus.OPENED_IN_WHATSAPP, null)
                                val digits = log.normalizedWhatsapp.filter { it.isDigit() }
                                val encoded = URLEncoder.encode(log.messageBody, "UTF-8")
                                val uri = Uri.parse("https://wa.me/$digits?text=$encoded")
                                val directIntent = Intent(Intent.ACTION_VIEW, uri)
                                val launched = runCatching { context.startActivity(directIntent); true }.getOrDefault(false)
                                if (!launched) {
                                    val shareFallback = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, log.messageBody)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareFallback, "Send Message")) }
                                }
                            },
                            modifier = Modifier.testTag("wa_launch_${log.id}")
                        )
                        SovereignSecondaryButton(
                            text = "Edit",
                            icon = Icons.Default.Edit,
                            onClick = {
                                editingLog = log
                                editDraftBody = log.messageBody
                            }
                        )
                        if (cfg?.waCloudApiEnabled == true && cfg.waBusinessEndpointUrl.isNotBlank()) {
                            SovereignSecondaryButton(
                                text = "Cloud API",
                                icon = Icons.Default.CloudUpload,
                                onClick = { cloudApiDialogLog = log }
                            )
                        }
                        if (student != null && pass != null) {
                            SovereignSecondaryButton(
                                text = "Share Pass PNG",
                                icon = Icons.Default.Share,
                                onClick = {
                                    onUpdateStatus(log.id, WhatsAppDeliveryStatus.OPENED_IN_WHATSAPP, null)
                                    onExportSharePassPng(student, pass) { shareIntent ->
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Official Pass"))
                                    }
                                }
                            )
                        }
                        SovereignSecondaryButton(
                            text = "Confirm Sent",
                            icon = Icons.Default.CheckCircle,
                            borderColor = LuxurySuccess,
                            textColor = LuxurySuccess,
                            onClick = { onUpdateStatus(log.id, WhatsAppDeliveryStatus.CONFIRMED_SENT, null) },
                            modifier = Modifier.testTag("wa_confirm_sent_${log.id}")
                        )
                        SovereignSecondaryButton(
                            text = "Failed",
                            icon = Icons.Default.ErrorOutline,
                            borderColor = LuxuryCritical,
                            textColor = LuxuryCritical,
                            onClick = { onUpdateStatus(log.id, WhatsAppDeliveryStatus.FAILED, "Marked failed by organizer") },
                            modifier = Modifier.testTag("wa_mark_failed_${log.id}")
                        )
                        if (resolvedStatus == WhatsAppDeliveryStatus.FAILED || resolvedStatus == WhatsAppDeliveryStatus.CANCELLED) {
                            SovereignSecondaryButton(
                                text = "Retry",
                                icon = Icons.Default.Refresh,
                                onClick = { onUpdateStatus(log.id, WhatsAppDeliveryStatus.PREPARED, null) }
                            )
                        } else {
                            SovereignSecondaryButton(
                                text = "Cancel",
                                icon = Icons.Default.Cancel,
                                onClick = { onUpdateStatus(log.id, WhatsAppDeliveryStatus.CANCELLED, null) }
                            )
                        }
                    }
                }
            }
            if (visibleLogs.size < filteredLogs.size) {
                item(key = "load_more_wa") {
                    SovereignSecondaryButton(
                        text = "Load Next 50 (${filteredLogs.size - visibleLogs.size} remaining)",
                        onClick = { displayLimit += 50 },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    editingLog?.let { log ->
        AlertDialog(
            onDismissRequest = { editingLog = null },
            containerColor = LuxuryPorcelain,
            title = { Text("Edit Message · ${log.recipientName}", color = LuxuryCharcoalInk) },
            text = {
                SovereignTextField(
                    value = editDraftBody,
                    onValueChange = { editDraftBody = it },
                    label = "Personalized Message",
                    singleLine = false
                )
            },
            confirmButton = {
                SovereignPrimaryButton(
                    text = "Save Message",
                    enabled = editDraftBody.isNotBlank(),
                    onClick = {
                        onUpdateMessage(log.id, editDraftBody)
                        editingLog = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { editingLog = null }) {
                    Text("Cancel", color = LuxuryStoneGrey)
                }
            }
        )
    }

    cloudApiDialogLog?.let { log ->
        AlertDialog(
            onDismissRequest = { cloudApiDialogLog = null },
            containerColor = LuxuryPorcelain,
            title = { Text("Send via Cloud API", color = LuxuryCharcoalInk) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Dispatches to ${log.normalizedWhatsapp} via configured HTTPS Cloud API endpoint. Token stays in memory for this request only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                    SovereignTextField(
                        value = cloudApiBearerToken,
                        onValueChange = { cloudApiBearerToken = it },
                        label = "Bearer Token"
                    )
                }
            },
            confirmButton = {
                SovereignPrimaryButton(
                    text = "Send Request",
                    enabled = cloudApiBearerToken.isNotBlank(),
                    onClick = {
                        onSendViaCloudApi(log.id, cloudApiBearerToken)
                        cloudApiDialogLog = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { cloudApiDialogLog = null }) {
                    Text("Cancel", color = LuxuryStoneGrey)
                }
            }
        )
    }
}
