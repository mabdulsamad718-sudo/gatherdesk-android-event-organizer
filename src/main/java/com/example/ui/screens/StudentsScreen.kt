package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.StudentEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.FieldRequirement
import com.example.data.model.Gender
import com.example.data.model.PassStatus
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.data.repository.StudentDraft
import com.example.service.CurrencyUtils
import com.example.service.DateTimeUtils
import com.example.service.PhoneNormalizer
import com.example.ui.theme.ConfirmActionDialog
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import java.io.File

private enum class StudentSort(val label: String) {
    RECENT("Recent"),
    NAME_ASC("Name A–Z"),
    AMOUNT_DESC("Amount High")
}

@Composable
fun StudentsScreen(
    state: GatherDeskUiState,
    canMintPasses: Boolean,
    externalAddTrigger: Int = 0,
    onSaveStudent: (StudentDraft, () -> Unit) -> Unit,
    onDeleteStudents: (List<String>) -> Unit,
    onBulkGeneratePasses: (List<String>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var semesterFilter by remember { mutableStateOf<Semester?>(null) }
    var paymentFilter by remember { mutableStateOf<PaymentMode?>(null) }
    var passFilter by remember { mutableStateOf<PassStatus?>(null) }
    var attendanceFilter by remember { mutableStateOf<AttendanceStatus?>(null) }
    var sortOption by remember { mutableStateOf(StudentSort.RECENT) }
    var displayLimit by remember(searchQuery, semesterFilter, paymentFilter, passFilter, attendanceFilter, sortOption) {
        mutableStateOf(50)
    }

    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var selectionMode by remember { mutableStateOf(false) }

    var editingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var inspectingStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var pendingDeleteIds by remember { mutableStateOf<List<String>?>(null) }
    val tzId = state.eventConfig?.eventTimezone
    val use24Hour = state.eventConfig?.use24HourTime ?: false
    val currencyCode = state.currencyCode
    val isFreeEvent = state.eventConfig?.isFreeEvent ?: true

    LaunchedEffect(externalAddTrigger) {
        if (externalAddTrigger > 0) {
            editingStudent = null
            showAddEditDialog = true
        }
    }

    val filteredAttendees = remember(
        state.students, searchQuery, semesterFilter, paymentFilter, passFilter, attendanceFilter, sortOption
    ) {
        val base = state.students.filter { s ->
            val matchesQuery = searchQuery.isBlank() ||
                s.fullName.contains(searchQuery, ignoreCase = true) ||
                s.email.contains(searchQuery, ignoreCase = true) ||
                s.organization.contains(searchQuery, ignoreCase = true) ||
                s.registrationNumber.contains(searchQuery, ignoreCase = true) ||
                s.whatsappNumber.contains(searchQuery, ignoreCase = true) ||
                s.normalizedWhatsapp.contains(searchQuery, ignoreCase = true) ||
                s.department.contains(searchQuery, ignoreCase = true) ||
                s.transactionRef.contains(searchQuery, ignoreCase = true)
            matchesQuery &&
                (semesterFilter == null || s.semester == semesterFilter?.name) &&
                (paymentFilter == null || s.paymentMode == paymentFilter?.name) &&
                (passFilter == null || s.passStatus == passFilter?.name) &&
                (attendanceFilter == null || s.attendanceStatus == attendanceFilter?.name)
        }
        when (sortOption) {
            StudentSort.RECENT -> base.sortedByDescending { it.updatedAt }
            StudentSort.NAME_ASC -> base.sortedBy { it.fullName.lowercase() }
            StudentSort.AMOUNT_DESC -> base.sortedByDescending { it.amountPaidPaisa }
        }
    }
    val visibleAttendees = remember(filteredAttendees, displayLimit) {
        filteredAttendees.take(displayLimit)
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingStudent = null
                    showAddEditDialog = true
                },
                containerColor = LuxuryMidnightNavy,
                contentColor = LuxuryOnNavyIvory,
                modifier = Modifier.testTag("add_student_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Attendee")
            }
        }
    ) { innerPad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPad),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SovereignTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search by name, email, phone, organization, or ID",
                    trailingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = LuxuryStoneGrey) },
                    modifier = Modifier.testTag("students_search_input")
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = semesterFilter == null,
                            onClick = { semesterFilter = null },
                            label = { Text("All Tracks") },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(semesterFilter == null)
                        )
                        Semester.entries.forEach { sem ->
                            val sel = semesterFilter == sem
                            FilterChip(
                                selected = sel,
                                onClick = { semesterFilter = if (sel) null else sem },
                                label = { Text(sem.shortLabel) },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PassStatus.entries.forEach { ps ->
                            val sel = passFilter == ps
                            FilterChip(
                                selected = sel,
                                onClick = { passFilter = if (sel) null else ps },
                                label = { Text("Pass: ${ps.displayName}") },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                        AttendanceStatus.entries.forEach { at ->
                            val sel = attendanceFilter == at
                            FilterChip(
                                selected = sel,
                                onClick = { attendanceFilter = if (sel) null else at },
                                label = { Text(at.displayName) },
                                colors = sovereignChipColors(),
                                border = sovereignChipBorder(sel)
                            )
                        }
                        if (!isFreeEvent) {
                            PaymentMode.entries.forEach { pm ->
                                val sel = paymentFilter == pm
                                FilterChip(
                                    selected = sel,
                                    onClick = { paymentFilter = if (sel) null else pm },
                                    label = { Text(pm.displayName) },
                                    colors = sovereignChipColors(),
                                    border = sovereignChipBorder(sel)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${visibleAttendees.size} of ${filteredAttendees.size} attendee(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = LuxuryStoneGrey
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            StudentSort.entries.forEach { s ->
                                val sel = sortOption == s
                                FilterChip(
                                    selected = sel,
                                    onClick = { sortOption = s },
                                    label = { Text(s.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = sovereignChipColors(),
                                    border = sovereignChipBorder(sel)
                                )
                            }
                        }
                    }
                }
            }

            if (filteredAttendees.isNotEmpty()) {
                item {
                    SovereignCard(containerColor = LuxuryStoneSurface, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    if (!selectionMode) {
                                        selectionMode = true
                                        selectedIds = filteredAttendees.map { it.id }.toSet()
                                    } else {
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (selectionMode) "Clear (${selectedIds.size})" else "Bulk Select",
                                    color = LuxuryMidnightNavy,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (selectionMode && selectedIds.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (canMintPasses) {
                                        TextButton(onClick = {
                                            onBulkGeneratePasses(selectedIds.toList())
                                            selectionMode = false
                                            selectedIds = emptySet()
                                        }) {
                                            Icon(Icons.Default.Badge, null, tint = LuxurySuccess, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Mint Passes", color = LuxurySuccess)
                                        }
                                    }
                                    TextButton(onClick = { pendingDeleteIds = selectedIds.toList() }) {
                                        Icon(Icons.Default.Delete, null, tint = LuxuryCritical, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Delete", color = LuxuryCritical)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filteredAttendees.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Default.Groups,
                        title = if (state.students.isEmpty()) "No Attendees Registered" else "No Matching Attendees",
                        description = if (state.students.isEmpty()) {
                            "Register attendees individually or switch to Import to load a .xlsx or .csv roster."
                        } else {
                            "Adjust your search or filter selections."
                        },
                        actionLabel = "Add First Attendee",
                        onAction = {
                            editingStudent = null
                            showAddEditDialog = true
                        }
                    )
                }
            } else {
                items(visibleAttendees, key = { it.id }, contentType = { "student_card" }) { attendee ->
                    val isSelected = attendee.id in selectedIds
                    AttendeeListCard(
                        attendee = attendee,
                        currencyCode = currencyCode,
                        isFreeEvent = isFreeEvent,
                        expectedFeePaisa = state.expectedFeePaisa,
                        selectionMode = selectionMode,
                        selected = isSelected,
                        onToggleSelect = {
                            selectedIds = if (isSelected) selectedIds - attendee.id else selectedIds + attendee.id
                        },
                        onClick = {
                            if (selectionMode) {
                                selectedIds = if (isSelected) selectedIds - attendee.id else selectedIds + attendee.id
                            } else {
                                inspectingStudent = attendee
                            }
                        },
                        onEdit = {
                            editingStudent = attendee
                            showAddEditDialog = true
                        },
                        onDelete = { pendingDeleteIds = listOf(attendee.id) }
                    )
                }
                if (visibleAttendees.size < filteredAttendees.size) {
                    item(key = "load_more_students") {
                        SovereignSecondaryButton(
                            text = "Load Next 50 (${filteredAttendees.size - visibleAttendees.size} remaining)",
                            onClick = { displayLimit += 50 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showAddEditDialog) {
        BackHandler { showAddEditDialog = false }
        StudentFormDialog(
            initial = editingStudent,
            state = state,
            onDismiss = { showAddEditDialog = false },
            onSave = { draft ->
                onSaveStudent(draft) { showAddEditDialog = false }
            }
        )
    }

    inspectingStudent?.let { st ->
        BackHandler { inspectingStudent = null }
        StudentProfileDialog(
            student = st,
            currencyCode = currencyCode,
            tzId = tzId,
            use24Hour = use24Hour,
            onDismiss = { inspectingStudent = null },
            onEdit = {
                inspectingStudent = null
                editingStudent = st
                showAddEditDialog = true
            }
        )
    }

    pendingDeleteIds?.let { ids ->
        ConfirmActionDialog(
            title = "Delete Attendee Record(s)",
            message = "Delete ${ids.size} attendee record(s) along with their associated passes and attendance logs? This cannot be undone.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                onDeleteStudents(ids)
                pendingDeleteIds = null
                selectionMode = false
                selectedIds = emptySet()
            },
            onDismiss = { pendingDeleteIds = null }
        )
    }
}

@Composable
private fun AttendeeListCard(
    attendee: StudentEntity,
    currencyCode: String,
    isFreeEvent: Boolean,
    expectedFeePaisa: Long,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semLabel = Semester.entries.firstOrNull { it.name == attendee.semester }?.shortLabel ?: attendee.semester
    val (payLabel, payColor) = remember(attendee.amountPaidPaisa, expectedFeePaisa, currencyCode, isFreeEvent) {
        val amountStr = CurrencyUtils.formatMinorUnits(attendee.amountPaidPaisa, currencyCode)
        when {
            isFreeEvent && attendee.amountPaidPaisa <= 0L -> "Free" to LuxurySuccess
            attendee.amountPaidPaisa <= 0L -> "Unpaid" to LuxuryCritical
            expectedFeePaisa > 0L && attendee.amountPaidPaisa < expectedFeePaisa -> "Partial · $amountStr" to LuxuryWarning
            else -> "Paid · $amountStr" to LuxurySuccess
        }
    }
    val passLabel = when (attendee.passStatus) {
        PassStatus.ACTIVE.name -> "Pass Active"
        PassStatus.REVOKED.name -> "Revoked"
        PassStatus.SUPERSEDED.name -> "Superseded"
        else -> "Unissued"
    }
    val passColor = when (attendee.passStatus) {
        PassStatus.ACTIVE.name -> LuxuryMidnightNavy
        PassStatus.REVOKED.name -> LuxuryCritical
        else -> LuxuryWarning
    }

    val subtitleText = listOfNotNull(
        attendee.organization.takeIf { it.isNotBlank() },
        attendee.department.takeIf { it.isNotBlank() && it != "General" },
        semLabel.takeIf { it.isNotBlank() },
        attendee.email.takeIf { it.isNotBlank() } ?: attendee.normalizedWhatsapp.takeIf { it.isNotBlank() }
    ).joinToString(" · ").ifBlank { "Registered Attendee" }

    SovereignCard(
        onClick = onClick,
        borderColor = if (selected) LuxuryMidnightNavy else LuxuryHairline,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.testTag("student_card_${attendee.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                IconButton(onClick = onToggleSelect) {
                    Icon(
                        imageVector = if (selected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = "Select attendee",
                        tint = LuxuryMidnightNavy
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LuxuryStoneSurface)
                    .border(1.dp, LuxuryHairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val avatarContext = LocalContext.current
                val avatarFile = remember(attendee.photoUri) {
                    attendee.photoUri?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                }
                if (avatarFile != null) {
                    AsyncImage(
                        model = remember(avatarFile) {
                            ImageRequest.Builder(avatarContext)
                                .data(avatarFile)
                                .size(160)
                                .crossfade(false)
                                .build()
                        },
                        contentDescription = attendee.fullName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, tint = LuxuryGoldInk)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attendee.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    color = LuxuryCharcoalInk,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(text = payLabel, color = payColor)
                    StatusPill(text = passLabel, color = passColor)
                }
            }

            Column {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_student_${attendee.id}")) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit attendee", tint = LuxuryMidnightNavy)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_student_${attendee.id}")) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete attendee", tint = LuxuryCritical)
                }
            }
        }
    }
}

@Composable
fun ManualStudentRegistrationScreen(
    state: GatherDeskUiState = GatherDeskUiState(),
    onSaveStudent: (StudentDraft, () -> Unit) -> Unit,
    onCompleted: () -> Unit = {}
) {
    var formResetKey by remember { mutableStateOf(0) }
    val policy = state.attendeeFieldPolicy
    val currencyCode = state.currencyCode
    val defaultCc = state.eventConfig?.waCountryCode?.ifBlank { "+1" } ?: "+1"
    val isFreeEvent = state.eventConfig?.isFreeEvent ?: true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SovereignCard(contentPadding = PaddingValues(16.dp)) {
            StatusPill(text = "ATTENDEE REGISTRATION", color = LuxuryGoldInk)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Register New Attendee", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Configure required or optional fields in Event Setup. Currency: $currencyCode · Default CC: $defaultCc",
                style = MaterialTheme.typography.bodySmall,
                color = LuxuryStoneGrey
            )
            Spacer(modifier = Modifier.height(12.dp))
            androidx.compose.runtime.key(formResetKey) {
                StudentFormFieldsPanel(
                    initial = null,
                    policy = policy,
                    currencyCode = currencyCode,
                    defaultCountryCode = defaultCc,
                    isFreeEvent = isFreeEvent,
                    expectedFeeMinor = state.expectedFeePaisa,
                    submitLabel = "Save Attendee Record",
                    onSubmit = { draft ->
                        onSaveStudent(draft) {
                            formResetKey++
                            onCompleted()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun StudentFormFieldsPanel(
    initial: StudentEntity?,
    policy: AttendeeFieldPolicy,
    currencyCode: String,
    defaultCountryCode: String,
    isFreeEvent: Boolean,
    expectedFeeMinor: Long,
    submitLabel: String,
    onSubmit: (StudentDraft) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    var fullName by remember { mutableStateOf(initial?.fullName.orEmpty()) }
    var email by remember { mutableStateOf(initial?.email.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.whatsappNumber.orEmpty()) }
    var organization by remember { mutableStateOf(initial?.organization.orEmpty()) }
    var department by remember { mutableStateOf(initial?.department.orEmpty()) }
    var section by remember { mutableStateOf(initial?.section.orEmpty()) }
    var registrationNumber by remember { mutableStateOf(initial?.registrationNumber.orEmpty()) }
    var semester by remember {
        mutableStateOf(
            Semester.entries.firstOrNull { it.name == initial?.semester } ?: Semester.GENERAL
        )
    }
    var gender by remember {
        mutableStateOf(
            Gender.entries.firstOrNull { it.name == initial?.gender } ?: Gender.UNSPECIFIED
        )
    }
    var paymentMode by remember {
        mutableStateOf(
            PaymentMode.entries.firstOrNull { it.name == initial?.paymentMode } ?: PaymentMode.CASH
        )
    }
    var totalAmount by remember {
        mutableStateOf(
            when {
                initial != null -> CurrencyUtils.formatPlainMajorNumber(initial.amountPaidPaisa, currencyCode)
                isFreeEvent -> "0"
                expectedFeeMinor > 0L -> CurrencyUtils.formatPlainMajorNumber(expectedFeeMinor, currencyCode)
                else -> "0"
            }
        )
    }
    var cashAmount by remember {
        mutableStateOf(
            if (initial != null) CurrencyUtils.formatPlainMajorNumber(initial.cashAmountPaisa, currencyCode) else "0"
        )
    }
    var onlineAmount by remember {
        mutableStateOf(
            if (initial != null) CurrencyUtils.formatPlainMajorNumber(initial.onlineAmountPaisa, currencyCode) else "0"
        )
    }
    var paymentDate by remember { mutableStateOf(initial?.paymentDate.orEmpty()) }
    var trxRef by remember { mutableStateOf(initial?.transactionRef.orEmpty()) }
    var photoUri by remember { mutableStateOf(initial?.photoUri) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) photoUri = uri.toString()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(LuxuryStoneSurface)
                    .border(1.dp, LuxuryHairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val formCtx = LocalContext.current
                if (!photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = remember(photoUri) {
                            val src = if (photoUri!!.startsWith("/")) File(photoUri!!) else Uri.parse(photoUri)
                            ImageRequest.Builder(formCtx)
                                .data(src)
                                .size(180)
                                .crossfade(false)
                                .build()
                        },
                        contentDescription = "Selected photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, tint = LuxuryGoldInk)
                }
            }
            SovereignSecondaryButton(
                text = "Pick Photo",
                icon = Icons.Default.PhotoCamera,
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            )
        }

        SovereignTextField(
            value = fullName,
            onValueChange = { fullName = it; validationError = null },
            label = "Full Name *",
            modifier = Modifier.testTag("student_form_name")
        )

        if (policy.email != FieldRequirement.HIDDEN) {
            val req = if (policy.email == FieldRequirement.REQUIRED) " *" else ""
            SovereignTextField(
                value = email,
                onValueChange = { email = it; validationError = null },
                label = "Email$req",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.testTag("student_form_email")
            )
        }

        if (policy.phone != FieldRequirement.HIDDEN) {
            val req = if (policy.phone == FieldRequirement.REQUIRED) " *" else ""
            SovereignTextField(
                value = phone,
                onValueChange = { phone = it; validationError = null },
                label = "Phone / Messaging$req ($defaultCountryCode ...)",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.testTag("student_form_whatsapp")
            )
        }

        if (policy.organization != FieldRequirement.HIDDEN || policy.registrationNumber != FieldRequirement.HIDDEN) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (policy.organization != FieldRequirement.HIDDEN) {
                    val req = if (policy.organization == FieldRequirement.REQUIRED) " *" else ""
                    SovereignTextField(
                        value = organization,
                        onValueChange = { organization = it; validationError = null },
                        label = "Organization$req",
                        modifier = Modifier.weight(1.2f)
                    )
                }
                if (policy.registrationNumber != FieldRequirement.HIDDEN) {
                    val req = if (policy.registrationNumber == FieldRequirement.REQUIRED) " *" else ""
                    SovereignTextField(
                        value = registrationNumber,
                        onValueChange = { registrationNumber = it; validationError = null },
                        label = "Registration #$req",
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }

        if (policy.roleOrDepartment != FieldRequirement.HIDDEN || policy.categoryOrGroup != FieldRequirement.HIDDEN) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (policy.roleOrDepartment != FieldRequirement.HIDDEN) {
                    val req = if (policy.roleOrDepartment == FieldRequirement.REQUIRED) " *" else ""
                    SovereignTextField(
                        value = department,
                        onValueChange = { department = it; validationError = null },
                        label = "Role / Department$req",
                        modifier = Modifier.weight(1.2f)
                    )
                }
                if (policy.categoryOrGroup != FieldRequirement.HIDDEN) {
                    val req = if (policy.categoryOrGroup == FieldRequirement.REQUIRED) " *" else ""
                    SovereignTextField(
                        value = section,
                        onValueChange = { section = it; validationError = null },
                        label = "Category / Group$req",
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }

            Text("Track / Tier", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Semester.entries.forEach { sem ->
                    val sel = semester == sem
                    FilterChip(
                        selected = sel,
                        onClick = { semester = sem },
                        label = { Text(sem.shortLabel) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }
        }

        if (policy.gender != FieldRequirement.HIDDEN) {
            Text("Gender", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gender.entries.forEach { g ->
                    val sel = gender == g
                    FilterChip(
                        selected = sel,
                        onClick = { gender = g },
                        label = { Text(g.displayName) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }
        }

        if (policy.payment != FieldRequirement.HIDDEN) {
            Text("Payment Mode", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentMode.entries.forEach { pm ->
                    val sel = paymentMode == pm
                    FilterChip(
                        selected = sel,
                        onClick = { paymentMode = pm },
                        label = { Text(pm.displayName) },
                        colors = sovereignChipColors(),
                        border = sovereignChipBorder(sel)
                    )
                }
            }

            val reqFee = if (policy.payment == FieldRequirement.REQUIRED && !isFreeEvent) " *" else " (0 for Free)"
            SovereignTextField(
                value = totalAmount,
                onValueChange = { totalAmount = it; validationError = null },
                label = "Total Paid ($currencyCode)$reqFee",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.testTag("student_form_amount")
            )

            if (paymentMode == PaymentMode.CASH_ONLINE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SovereignTextField(
                        value = cashAmount,
                        onValueChange = { cashAmount = it },
                        label = "Cash ($currencyCode)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    SovereignTextField(
                        value = onlineAmount,
                        onValueChange = { onlineAmount = it },
                        label = "Online ($currencyCode)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SovereignTextField(
                    value = paymentDate,
                    onValueChange = { paymentDate = it },
                    label = "Payment Date",
                    placeholder = "YYYY-MM-DD",
                    modifier = Modifier.weight(1f)
                )
                SovereignTextField(
                    value = trxRef,
                    onValueChange = { trxRef = it },
                    label = "Reference ID",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!validationError.isNullOrBlank()) {
            Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onCancel != null) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = LuxuryStoneGrey)
                }
                Spacer(modifier = Modifier.weight(1f))
            }
            SovereignPrimaryButton(
                text = submitLabel,
                onClick = {
                    val norm = if (phone.isBlank()) "" else PhoneNormalizer.normalize(phone, defaultCountryCode)
                    val totalMinor = if (totalAmount.isBlank()) 0L else CurrencyUtils.parseAmountToMinorUnits(totalAmount, currencyCode)
                    val cashMinor = if (paymentMode == PaymentMode.CASH_ONLINE) {
                        if (cashAmount.isBlank()) 0L else CurrencyUtils.parseAmountToMinorUnits(cashAmount, currencyCode)
                    } else 0L
                    val onlineMinor = if (paymentMode == PaymentMode.CASH_ONLINE) {
                        if (onlineAmount.isBlank()) 0L else CurrencyUtils.parseAmountToMinorUnits(onlineAmount, currencyCode)
                    } else 0L

                    when {
                        fullName.isBlank() -> validationError = "Full name is required."
                        policy.email == FieldRequirement.REQUIRED && email.isBlank() ->
                            validationError = "Email is required."
                        email.isNotBlank() && (!email.contains("@") || !email.contains(".")) ->
                            validationError = "Enter a valid email address."
                        policy.phone == FieldRequirement.REQUIRED && phone.isBlank() ->
                            validationError = "Phone number is required."
                        phone.isNotBlank() && norm == null ->
                            validationError = "Invalid international phone number."
                        policy.organization == FieldRequirement.REQUIRED && organization.isBlank() ->
                            validationError = "Organization is required."
                        policy.roleOrDepartment == FieldRequirement.REQUIRED && department.isBlank() ->
                            validationError = "Role / Department is required."
                        policy.categoryOrGroup == FieldRequirement.REQUIRED && section.isBlank() ->
                            validationError = "Category / Group is required."
                        policy.registrationNumber == FieldRequirement.REQUIRED && registrationNumber.isBlank() ->
                            validationError = "Registration # is required."
                        totalMinor == null || totalMinor < 0L ->
                            validationError = "Enter a valid non-negative $currencyCode amount."
                        policy.payment == FieldRequirement.REQUIRED && !isFreeEvent && totalMinor <= 0L ->
                            validationError = "Payment amount > 0 is required for paid events."
                        paymentMode == PaymentMode.CASH_ONLINE && (cashMinor == null || onlineMinor == null || cashMinor + onlineMinor != totalMinor) ->
                            validationError = "Cash + Online amounts must equal Total $currencyCode."
                        else -> onSubmit(
                            StudentDraft(
                                existingId = initial?.id,
                                fullName = fullName,
                                whatsappNumber = phone,
                                department = department.ifBlank { "General" },
                                section = section,
                                semester = semester,
                                gender = gender,
                                paymentMode = paymentMode,
                                totalAmountPaisa = totalMinor,
                                cashAmountPaisa = cashMinor ?: 0L,
                                onlineAmountPaisa = onlineMinor ?: 0L,
                                paymentDate = paymentDate,
                                transactionRef = trxRef,
                                photoSourceUri = photoUri,
                                email = email,
                                organization = organization,
                                registrationNumber = registrationNumber,
                                roleOrGroup = section
                            )
                        )
                    }
                },
                modifier = if (onCancel == null) Modifier.fillMaxWidth().testTag("student_form_submit") else Modifier.testTag("student_form_submit")
            )
        }
    }
}

@Composable
private fun StudentFormDialog(
    initial: StudentEntity?,
    state: GatherDeskUiState,
    onDismiss: () -> Unit,
    onSave: (StudentDraft) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = {
            Text(
                text = if (initial == null) "Register Attendee" else "Edit Attendee",
                style = MaterialTheme.typography.headlineMedium,
                color = LuxuryCharcoalInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudentFormFieldsPanel(
                    initial = initial,
                    policy = state.attendeeFieldPolicy,
                    currencyCode = state.currencyCode,
                    defaultCountryCode = state.eventConfig?.waCountryCode?.ifBlank { "+1" } ?: "+1",
                    isFreeEvent = state.eventConfig?.isFreeEvent ?: true,
                    expectedFeeMinor = state.expectedFeePaisa,
                    submitLabel = if (initial == null) "Save Attendee" else "Update",
                    onSubmit = onSave,
                    onCancel = onDismiss
                )
            }
        },
        confirmButton = {},
        dismissButton = null
    )
}

@Composable
private fun StudentProfileDialog(
    student: StudentEntity,
    currencyCode: String,
    tzId: String?,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit
) {
    val sem = Semester.entries.firstOrNull { it.name == student.semester }?.displayName ?: student.semester
    val tzShort = DateTimeUtils.shortTimezoneAbbreviation(tzId)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text(student.fullName, style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (student.email.isNotBlank()) {
                    Text("Email: ${student.email}", style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk)
                }
                if (student.whatsappNumber.isNotBlank() || student.normalizedWhatsapp.isNotBlank()) {
                    Text("Phone: ${student.normalizedWhatsapp.ifBlank { student.whatsappNumber }}", style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk)
                }
                if (student.organization.isNotBlank() || student.registrationNumber.isNotBlank()) {
                    Text(
                        listOfNotNull(
                            student.organization.takeIf { it.isNotBlank() },
                            student.registrationNumber.takeIf { it.isNotBlank() }?.let { "ID: $it" }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LuxurySecondaryInk
                    )
                }
                Text(
                    "Track / Role: ${student.department} · $sem ${if (student.section.isNotBlank()) "· ${student.section}" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LuxurySecondaryInk
                )
                Text(
                    "Payment: ${CurrencyUtils.formatMinorUnits(student.amountPaidPaisa, currencyCode)} (${student.paymentMode})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LuxuryMidnightNavy,
                    fontWeight = FontWeight.SemiBold
                )
                if (student.paymentMode == PaymentMode.CASH_ONLINE.name) {
                    Text(
                        "Split: Cash ${CurrencyUtils.formatMinorUnits(student.cashAmountPaisa, currencyCode)} + Online ${CurrencyUtils.formatMinorUnits(student.onlineAmountPaisa, currencyCode)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryStoneGrey
                    )
                }
                if (student.paymentDate.isNotBlank() || student.transactionRef.isNotBlank()) {
                    Text("Date/Ref: ${student.paymentDate} · ${student.transactionRef}", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                }
                Text("Pass Status: ${student.passStatus}", style = MaterialTheme.typography.labelMedium, color = LuxurySuccess)
                val checkInDetail = student.checkInTimestamp?.let { ts ->
                    " at ${DateTimeUtils.formatShortDateTime(ts, tzId, use24Hour)} $tzShort"
                }.orEmpty()
                Text("Attendance: ${student.attendanceStatus} (${student.checkInMethod})$checkInDetail", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(text = "Edit Attendee", onClick = onEdit)
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = LuxuryStoneGrey) }
        }
    )
}

@Composable
fun sovereignChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LuxuryMidnightNavy,
    selectedLabelColor = LuxuryOnNavyIvory,
    containerColor = LuxuryPorcelain,
    labelColor = LuxuryCharcoalInk
)

@Composable
fun sovereignChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = 1.dp,
    color = if (selected) LuxuryMidnightNavy else LuxuryHairline
)
