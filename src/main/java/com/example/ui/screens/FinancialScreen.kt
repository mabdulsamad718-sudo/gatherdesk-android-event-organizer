package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentTransactionEntity
import com.example.data.local.StudentEntity
import com.example.data.model.PaymentMode
import com.example.data.model.Semester
import com.example.service.CurrencyUtils
import com.example.service.ReportSection
import com.example.service.XlsxEngine
import com.example.ui.theme.ConfirmActionDialog
import com.example.ui.theme.EmptyStatePanel
import com.example.ui.theme.LuxuryChampagne
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryMutedGold
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxurySegmentedTabs
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.MetricTile
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPageContentPadding
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState

private val EXPENSE_CATEGORIES = listOf("Catering", "Venue & Stage", "AV & Lighting", "Printing & Passes", "Logistics", "General")
private val FINANCE_TABS = listOf("Overview", "Payments", "Fees", "Transactions", "Reports")

@Composable
fun FinancialScreen(
    state: GatherDeskUiState,
    requestedTabIndex: Int = 0,
    requestedTabNonce: Int = 0,
    onSaveExpense: (existingId: String?, title: String, category: String, amountPaisa: Long, date: String, notes: String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onIssueRefund: (studentId: String, amountPaisa: Long, reason: String, date: String, revokePass: Boolean) -> Unit,
    onUpdateExpectedFeePaisa: (Long) -> Unit = {},
    onSendFeeReminder: (studentId: String) -> Unit = {},
    onExportPdf: (title: String, subtitle: String, sections: List<ReportSection>, (Intent) -> Unit) -> Unit = { _, _, _, _ -> },
    onExportExcelUri: (Uri, List<XlsxEngine.XlsxSheetData>) -> Unit = { _, _ -> },
    onRecordPayment: (
        studentId: String,
        paymentMode: PaymentMode,
        amountPaisa: Long,
        cashAmountPaisa: Long,
        onlineAmountPaisa: Long,
        paymentDate: String,
        transactionRef: String,
        isReversal: Boolean,
        reversesPaymentId: String?,
        reasonNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val fin = state.financialSummary
    val currencyCode = state.currencyCode
    val isFreeEvent = state.eventConfig?.isFreeEvent ?: true
    val studentsById = remember(state.students) { state.students.associateBy { it.id } }

    var selectedTab by remember { mutableIntStateOf(requestedTabIndex.coerceIn(0, FINANCE_TABS.lastIndex)) }
    LaunchedEffect(requestedTabIndex, requestedTabNonce) {
        selectedTab = requestedTabIndex.coerceIn(0, FINANCE_TABS.lastIndex)
    }

    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showRefundDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var preselectedPaymentStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showExpectedFeeDialog by remember { mutableStateOf(false) }
    var reversingTarget by remember { mutableStateOf<PaymentTransactionEntity?>(null) }
    var paymentFilter by remember { mutableStateOf("ALL") }
    var feeFilter by remember { mutableStateOf("ALL") }

    val financeSheets = remember(state, fin, currencyCode) {
        val summaryRows = listOf(
            listOf("Gross Collected", CurrencyUtils.formatMinorUnits(fin.totalCollectedPaisa, currencyCode)),
            listOf("Cash Collection", CurrencyUtils.formatMinorUnits(fin.cashCollectedPaisa, currencyCode)),
            listOf("Online Collection", CurrencyUtils.formatMinorUnits(fin.onlineCollectedPaisa, currencyCode)),
            listOf("Present Analytical Allocation", CurrencyUtils.formatMinorUnits(fin.presentCollectedPaisa, currencyCode)),
            listOf("Pending Analytical Allocation", CurrencyUtils.formatMinorUnits(fin.absentCollectedPaisa, currencyCode)),
            listOf("Total Expenses", CurrencyUtils.formatMinorUnits(fin.totalExpensesPaisa, currencyCode)),
            listOf("Total Refunds", CurrencyUtils.formatMinorUnits(fin.totalRefundsPaisa, currencyCode)),
            listOf("Net Remaining Balance", CurrencyUtils.formatMinorUnits(fin.netRemainingBalancePaisa, currencyCode))
        )
        listOf(
            XlsxEngine.XlsxSheetData("Treasury_Summary", listOf("Metric", "Amount ($currencyCode)"), summaryRows),
            XlsxEngine.XlsxSheetData(
                "Expenses",
                listOf("Title", "Category", "Amount ($currencyCode)", "Date", "Recorded By", "Notes"),
                state.expenses.map {
                    listOf(it.title, it.category, CurrencyUtils.formatPlainMajorNumber(it.amountPaisa, currencyCode), it.expenseDate, it.recordedBy, it.notes)
                }
            ),
            XlsxEngine.XlsxSheetData(
                "Attendee_Fees",
                listOf("Attendee", "Track", "Mode", "Paid ($currencyCode)", "Expected Fee ($currencyCode)", "Pending ($currencyCode)"),
                state.students.map { st ->
                    val pending = (state.expectedFeePaisa - st.amountPaidPaisa).coerceAtLeast(0L)
                    listOf(
                        st.fullName,
                        st.semester,
                        st.paymentMode,
                        CurrencyUtils.formatPlainMajorNumber(st.amountPaidPaisa, currencyCode),
                        CurrencyUtils.formatPlainMajorNumber(state.expectedFeePaisa, currencyCode),
                        CurrencyUtils.formatPlainMajorNumber(pending, currencyCode)
                    )
                }
            )
        )
    }

    val excelSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportExcelUri(uri, financeSheets)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LuxurySegmentedTabs(
            tabs = FINANCE_TABS,
            selectedIndex = selectedTab,
            onSelectIndex = { selectedTab = it },
            testTagPrefix = "finance_tab"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = SovereignPageContentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        SovereignCard(
                            containerColor = LuxuryMidnightNavy,
                            borderColor = LuxuryMutedGold.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NET LIQUID TREASURY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LuxuryChampagne
                                )
                                StatusPill(text = currencyCode, color = LuxuryChampagne)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = CurrencyUtils.formatMinorUnits(fin.netRemainingBalancePaisa, currencyCode),
                                style = MaterialTheme.typography.displayLarge,
                                color = if (fin.netRemainingBalancePaisa >= 0) LuxuryOnNavyIvory else LuxuryCritical
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Inflow ${CurrencyUtils.formatMinorUnits(fin.totalCollectedPaisa, currencyCode)} · Expenses ${CurrencyUtils.formatMinorUnits(fin.totalExpensesPaisa, currencyCode)} · Refunds ${CurrencyUtils.formatMinorUnits(fin.totalRefundsPaisa, currencyCode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LuxuryOnNavyIvory.copy(alpha = 0.78f)
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SovereignPrimaryButton(
                                    text = "Add Expense",
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        editingExpense = null
                                        showExpenseDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_expense_btn")
                                )
                                SovereignSecondaryButton(
                                    text = "Add Payment",
                                    icon = Icons.Default.AccountBalanceWallet,
                                    enabled = state.students.isNotEmpty(),
                                    onClick = {
                                        preselectedPaymentStudent = null
                                        showPaymentDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("record_payment_btn")
                                )
                            }
                            SovereignSecondaryButton(
                                text = "Issue Attendee Refund",
                                icon = Icons.Default.AssignmentReturn,
                                enabled = state.students.isNotEmpty(),
                                onClick = { showRefundDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("issue_refund_btn")
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile(
                                    label = "Cash Treasury",
                                    value = CurrencyUtils.formatMinorUnits(fin.cashCollectedPaisa, currencyCode),
                                    subtitle = "Hand-cash receipts",
                                    badge = "CASH",
                                    accentColor = LuxuryGoldInk,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Online Treasury",
                                    value = CurrencyUtils.formatMinorUnits(fin.onlineCollectedPaisa, currencyCode),
                                    subtitle = "Card & bank transfers",
                                    badge = "DIGITAL",
                                    accentColor = LuxurySuccess,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile(
                                    label = "Present Allocation",
                                    value = CurrencyUtils.formatMinorUnits(fin.presentCollectedPaisa, currencyCode),
                                    subtitle = "Checked-in attendees",
                                    badge = "PRESENT",
                                    accentColor = LuxurySuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Pending Arrival",
                                    value = CurrencyUtils.formatMinorUnits(fin.absentCollectedPaisa, currencyCode),
                                    subtitle = "Not yet checked in",
                                    badge = "PENDING",
                                    accentColor = LuxuryWarning,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item {
                        val trackRevenue = remember(state.students) {
                            Semester.entries.map { sem ->
                                var count = 0
                                var totalMinor = 0L
                                for (s in state.students) {
                                    if (s.semester == sem.name) {
                                        count++
                                        totalMinor += s.amountPaidPaisa
                                    }
                                }
                                Triple(sem, count, totalMinor)
                            }
                        }
                        SovereignCard {
                            Text("TRACK / TIER COLLECTION", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            Spacer(modifier = Modifier.height(8.dp))
                            trackRevenue.forEachIndexed { idx, (sem, count, semTotal) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${sem.displayName} ($count)", style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk)
                                    Text(
                                        text = CurrencyUtils.formatMinorUnits(semTotal, currencyCode),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LuxuryCharcoalInk,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (idx < trackRevenue.lastIndex) HorizontalDivider(color = LuxuryHairline)
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        SovereignCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Payment Ledger", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                                    Text(
                                        text = "${state.payments.size} append-only transaction(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LuxuryStoneGrey
                                    )
                                }
                                SovereignPrimaryButton(
                                    text = "Record",
                                    icon = Icons.Default.Add,
                                    enabled = state.students.isNotEmpty(),
                                    onClick = {
                                        preselectedPaymentStudent = null
                                        showPaymentDialog = true
                                    },
                                    modifier = Modifier.testTag("record_payment_btn")
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("ALL" to "All", "CASH" to "Cash", "ONLINE" to "Online", "REVERSAL" to "Reversals").forEach { (key, label) ->
                                    FilterChip(
                                        selected = paymentFilter == key,
                                        onClick = { paymentFilter = key },
                                        label = { Text(label) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(paymentFilter == key)
                                    )
                                }
                            }
                        }
                    }

                    val filteredPayments = state.payments.filter { tx ->
                        when (paymentFilter) {
                            "CASH" -> tx.cashAmountPaisa > 0L && !tx.isReversal
                            "ONLINE" -> tx.onlineAmountPaisa > 0L && !tx.isReversal
                            "REVERSAL" -> tx.isReversal || tx.amountPaisa < 0L
                            else -> true
                        }
                    }

                    if (filteredPayments.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "No Payment Entries",
                                description = "Attendee registration payments and reversals will appear in this append-only ledger."
                            )
                        }
                    } else {
                        items(filteredPayments.take(50), key = { it.id }) { tx ->
                            val attendeeName = studentsById[tx.studentId]?.fullName ?: "Attendee ${tx.studentId.take(6)}"
                            val isRev = tx.isReversal || tx.amountPaisa < 0L
                            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(attendeeName, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${tx.paymentMode} · ${tx.reasonNote.ifBlank { "Payment" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LuxuryStoneGrey
                                        )
                                        if (tx.transactionRef.isNotBlank()) {
                                            Text("Ref: ${tx.transactionRef}", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = (if (isRev) "−" else "+") + CurrencyUtils.formatMinorUnits(kotlin.math.abs(tx.amountPaisa), currencyCode),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isRev) LuxuryCritical else LuxurySuccess
                                        )
                                        if (!isRev) {
                                            TextButton(onClick = { reversingTarget = tx }) {
                                                Text("Reverse", color = LuxuryWarning, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        SovereignCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("EXPECTED REGISTRATION FEE", style = MaterialTheme.typography.labelSmall, color = LuxuryGoldInk)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = when {
                                            isFreeEvent || state.expectedFeePaisa <= 0L -> "Free Event (0 $currencyCode)"
                                            else -> CurrencyUtils.formatMinorUnits(state.expectedFeePaisa, currencyCode) + " / attendee"
                                        },
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = LuxuryCharcoalInk
                                    )
                                }
                                SovereignSecondaryButton(
                                    text = "Configure",
                                    icon = Icons.Default.Tune,
                                    onClick = { showExpectedFeeDialog = true },
                                    modifier = Modifier.testTag("configure_expected_fee_btn")
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile(
                                    label = "Pending Attendees",
                                    value = state.pendingPaymentsCount.toString(),
                                    subtitle = "Unpaid or partial balance",
                                    badge = "DUE",
                                    accentColor = if (state.pendingPaymentsCount > 0) LuxuryWarning else LuxurySuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricTile(
                                    label = "Outstanding",
                                    value = CurrencyUtils.formatMinorUnits(state.totalPendingPaisa, currencyCode),
                                    subtitle = "Receivable vs expected fee",
                                    badge = currencyCode,
                                    accentColor = LuxuryMidnightNavy,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL" to "All (${state.students.size})", "PENDING" to "Due / Partial", "PAID" to "Settled").forEach { (key, label) ->
                                    FilterChip(
                                        selected = feeFilter == key,
                                        onClick = { feeFilter = key },
                                        label = { Text(label) },
                                        colors = sovereignChipColors(),
                                        border = sovereignChipBorder(feeFilter == key)
                                    )
                                }
                            }
                        }
                    }

                    val feeStudents = state.students.filter { st ->
                        val isSettled = if (isFreeEvent || state.expectedFeePaisa <= 0L) true else st.amountPaidPaisa >= state.expectedFeePaisa
                        when (feeFilter) {
                            "PENDING" -> !isSettled
                            "PAID" -> isSettled
                            else -> true
                        }
                    }

                    if (feeStudents.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "No Attendees in Filter",
                                description = "Adjust the fee status filter or register attendees to track collection balances."
                            )
                        }
                    } else {
                        items(feeStudents, key = { "fee_${it.id}" }) { st ->
                            val dueMinor = if (!isFreeEvent && state.expectedFeePaisa > 0L) (state.expectedFeePaisa - st.amountPaidPaisa).coerceAtLeast(0L) else 0L
                            val (statusText, statusColor) = when {
                                isFreeEvent && st.amountPaidPaisa <= 0L -> "FREE" to LuxurySuccess
                                st.amountPaidPaisa <= 0L -> "UNPAID" to LuxuryCritical
                                !isFreeEvent && state.expectedFeePaisa > 0L && st.amountPaidPaisa < state.expectedFeePaisa ->
                                    "PARTIAL · Due ${CurrencyUtils.formatMinorUnits(dueMinor, currencyCode)}" to LuxuryWarning
                                else -> "PAID" to LuxurySuccess
                            }
                            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(st.fullName, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "Paid ${CurrencyUtils.formatMinorUnits(st.amountPaidPaisa, currencyCode)} · ${st.paymentMode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LuxuryStoneGrey
                                        )
                                    }
                                    StatusPill(text = statusText, color = statusColor)
                                }
                                if (statusText != "PAID" && statusText != "FREE") {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SovereignSecondaryButton(
                                            text = "Record Payment",
                                            icon = Icons.Default.Add,
                                            onClick = {
                                                preselectedPaymentStudent = st
                                                showPaymentDialog = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SovereignSecondaryButton(
                                            text = "Remind",
                                            icon = Icons.Default.Chat,
                                            onClick = { onSendFeeReminder(st.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("EXPENSES (${state.expenses.size})", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            SovereignPrimaryButton(
                                text = "Add Expense",
                                icon = Icons.Default.Add,
                                onClick = {
                                    editingExpense = null
                                    showExpenseDialog = true
                                },
                                modifier = Modifier.testTag("add_expense_btn")
                            )
                        }
                    }
                    if (state.expenses.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "No Expenses Recorded",
                                description = "Record catering, venue, AV, or printing disbursements here."
                            )
                        }
                    } else {
                        items(state.expenses, key = { it.id }, contentType = { "expense_card" }) { exp ->
                            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exp.title, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                                        Text("${exp.category} · ${exp.expenseDate.ifBlank { "No date" }}", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                                        if (exp.notes.isNotBlank()) {
                                            Text(exp.notes, style = MaterialTheme.typography.bodySmall, color = LuxurySecondaryInk)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(CurrencyUtils.formatMinorUnits(exp.amountPaisa, currencyCode), style = MaterialTheme.typography.labelLarge, color = LuxuryCritical)
                                        Row {
                                            IconButton(onClick = { editingExpense = exp; showExpenseDialog = true }) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = LuxuryMidnightNavy)
                                            }
                                            IconButton(onClick = { deletingExpense = exp }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = LuxuryCritical)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("REFUNDS (${state.refunds.size})", style = MaterialTheme.typography.labelMedium, color = LuxuryWarning)
                            SovereignSecondaryButton(
                                text = "Issue Refund",
                                icon = Icons.Default.AssignmentReturn,
                                enabled = state.students.isNotEmpty(),
                                onClick = { showRefundDialog = true },
                                modifier = Modifier.testTag("issue_refund_btn")
                            )
                        }
                    }
                    if (state.refunds.isNotEmpty()) {
                        items(state.refunds, key = { it.id }, contentType = { "refund_card" }) { ref ->
                            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ref.studentNameSnapshot, style = MaterialTheme.typography.titleMedium, color = LuxuryCharcoalInk)
                                        Text("Reason: ${ref.reason} · ${ref.refundDate}", style = MaterialTheme.typography.bodySmall, color = LuxuryStoneGrey)
                                    }
                                    Text(CurrencyUtils.formatMinorUnits(ref.amountPaisa, currencyCode), style = MaterialTheme.typography.labelLarge, color = LuxuryWarning)
                                }
                            }
                        }
                    }
                }

                else -> {
                    val finSection = ReportSection(
                        "Treasury Reconciliation ($currencyCode)",
                        listOf(
                            "Gross Collected" to CurrencyUtils.formatMinorUnits(fin.totalCollectedPaisa, currencyCode),
                            "Cash Treasury" to CurrencyUtils.formatMinorUnits(fin.cashCollectedPaisa, currencyCode),
                            "Online Treasury" to CurrencyUtils.formatMinorUnits(fin.onlineCollectedPaisa, currencyCode),
                            "Total Expenses" to CurrencyUtils.formatMinorUnits(fin.totalExpensesPaisa, currencyCode),
                            "Total Refunds" to CurrencyUtils.formatMinorUnits(fin.totalRefundsPaisa, currencyCode),
                            "Net Remaining Balance" to CurrencyUtils.formatMinorUnits(fin.netRemainingBalancePaisa, currencyCode),
                            "Expected Fee / Attendee" to CurrencyUtils.formatMinorUnits(state.expectedFeePaisa, currencyCode),
                            "Pending Dues (${state.pendingPaymentsCount} attendees)" to CurrencyUtils.formatMinorUnits(state.totalPendingPaisa, currencyCode)
                        )
                    )
                    val expSection = ReportSection(
                        "Expenses Breakdown (${state.expenses.size})",
                        state.expenses.map { "${it.title} (${it.category})" to CurrencyUtils.formatMinorUnits(it.amountPaisa, currencyCode) }
                    )

                    item {
                        SovereignCard {
                            Text("Export Treasury Ledgers", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Generate PDF financial statements or multi-sheet Excel (.xlsx) workbooks in $currencyCode.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LuxuryStoneGrey
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SovereignPrimaryButton(
                                    text = "Export PDF",
                                    icon = Icons.Default.PictureAsPdf,
                                    onClick = {
                                        onExportPdf(
                                            "Financial Treasury Report",
                                            "${state.eventConfig?.eventTitle ?: "Your Event Name"} · Treasury ($currencyCode)",
                                            listOf(finSection, expSection)
                                        ) { intent ->
                                            context.startActivity(Intent.createChooser(intent, "Share Financial PDF"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SovereignSecondaryButton(
                                    text = "Export .xlsx",
                                    icon = Icons.Default.TableView,
                                    onClick = { excelSaver.launch("GatherDesk_Treasury_${System.currentTimeMillis()}.xlsx") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item {
                        SovereignCard {
                            Text("TREASURY RECONCILIATION", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                            Spacer(modifier = Modifier.height(8.dp))
                            finSection.rows.forEachIndexed { idx, (label, amount) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk, modifier = Modifier.weight(1f))
                                    Text(amount, style = MaterialTheme.typography.labelMedium, color = LuxuryCharcoalInk, fontWeight = FontWeight.SemiBold)
                                }
                                if (idx < finSection.rows.lastIndex) HorizontalDivider(color = LuxuryHairline)
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showExpenseDialog) {
        ExpenseFormDialog(
            initial = editingExpense,
            currencyCode = currencyCode,
            onDismiss = { showExpenseDialog = false },
            onSave = { title, cat, amountPaisa, date, notes ->
                onSaveExpense(editingExpense?.id, title, cat, amountPaisa, date, notes)
                showExpenseDialog = false
            }
        )
    }

    if (showRefundDialog) {
        RefundFormDialog(
            students = state.students,
            currencyCode = currencyCode,
            onDismiss = { showRefundDialog = false },
            onConfirm = { studentId, amountPaisa, reason, date, revoke ->
                onIssueRefund(studentId, amountPaisa, reason, date, revoke)
                showRefundDialog = false
            }
        )
    }

    if (showPaymentDialog) {
        PaymentTransactionDialog(
            students = state.students,
            currencyCode = currencyCode,
            initialStudent = preselectedPaymentStudent,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { studentId, mode, total, cash, online, date, ref, note ->
                onRecordPayment(studentId, mode, total, cash, online, date, ref, false, null, note)
                showPaymentDialog = false
            }
        )
    }

    if (showExpectedFeeDialog) {
        ExpectedFeeDialog(
            currentFeePaisa = state.expectedFeePaisa,
            currencyCode = currencyCode,
            onDismiss = { showExpectedFeeDialog = false },
            onSave = { paisa ->
                onUpdateExpectedFeePaisa(paisa)
                showExpectedFeeDialog = false
            }
        )
    }

    reversingTarget?.let { orig ->
        val attendeeName = studentsById[orig.studentId]?.fullName ?: "Attendee"
        ConfirmActionDialog(
            title = "Append Payment Reversal",
            message = "Append an offsetting negative ledger entry of ${CurrencyUtils.formatMinorUnits(orig.amountPaisa, currencyCode)} for $attendeeName? Original entries are never deleted.",
            confirmText = "Append Reversal",
            isDestructive = true,
            onConfirm = {
                val mode = PaymentMode.entries.firstOrNull { it.name == orig.paymentMode } ?: PaymentMode.CASH
                onRecordPayment(
                    orig.studentId,
                    mode,
                    kotlin.math.abs(orig.amountPaisa),
                    kotlin.math.abs(orig.cashAmountPaisa),
                    kotlin.math.abs(orig.onlineAmountPaisa),
                    orig.paymentDate,
                    orig.transactionRef,
                    true,
                    orig.id,
                    "Reversal of ${orig.id.take(8)}"
                )
                reversingTarget = null
            },
            onDismiss = { reversingTarget = null }
        )
    }

    deletingExpense?.let { exp ->
        ConfirmActionDialog(
            title = "Delete Expense",
            message = "Delete '${exp.title}' (${CurrencyUtils.formatMinorUnits(exp.amountPaisa, currencyCode)}) from the treasury ledger?",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                onDeleteExpense(exp.id)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null }
        )
    }
}

@Composable
private fun ExpectedFeeDialog(
    currentFeePaisa: Long,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var feeInput by remember { mutableStateOf(CurrencyUtils.formatPlainMajorNumber(currentFeePaisa, currencyCode)) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text("Configure Registration Fee", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Set the per-attendee ticket price ($currencyCode), or 0 for a Free event.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LuxuryStoneGrey
                )
                SovereignTextField(
                    value = feeInput,
                    onValueChange = { feeInput = it; err = null },
                    label = "Fee per Attendee ($currencyCode)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.testTag("expected_fee_input")
                )
                if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Save Fee",
                onClick = {
                    val minor = if (feeInput.isBlank()) 0L else CurrencyUtils.parseAmountToMinorUnits(feeInput, currencyCode)
                    if (minor == null || minor < 0L) {
                        err = "Enter a valid non-negative $currencyCode amount."
                    } else {
                        onSave(minor)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}

@Composable
private fun PaymentTransactionDialog(
    students: List<StudentEntity>,
    currencyCode: String,
    initialStudent: StudentEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        studentId: String,
        mode: PaymentMode,
        totalPaisa: Long,
        cashPaisa: Long,
        onlinePaisa: Long,
        date: String,
        ref: String,
        note: String
    ) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(initialStudent ?: students.firstOrNull()) }
    var mode by remember { mutableStateOf(PaymentMode.CASH) }
    var amountStr by remember { mutableStateOf("50") }
    var date by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("Registration contribution") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text("Append Payment Entry", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select Attendee", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    students.forEach { st ->
                        val sel = selectedStudent?.id == st.id
                        FilterChip(
                            selected = sel,
                            onClick = { selectedStudent = st },
                            label = { Text(st.fullName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMode.CASH, PaymentMode.ONLINE).forEach { m ->
                        val sel = mode == m
                        FilterChip(
                            selected = sel,
                            onClick = { mode = m },
                            label = { Text(m.displayName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                SovereignTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; err = null },
                    label = "Amount ($currencyCode) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                SovereignTextField(value = ref, onValueChange = { ref = it }, label = "Transaction Ref")
                SovereignTextField(value = note, onValueChange = { note = it }, label = "Reason / Note")
                SovereignTextField(value = date, onValueChange = { date = it }, label = "Date (YYYY-MM-DD)")
                if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Append Payment",
                onClick = {
                    val st = selectedStudent
                    val minor = CurrencyUtils.parseAmountToMinorUnits(amountStr, currencyCode)
                    when {
                        st == null -> err = "Select an attendee."
                        minor == null || minor <= 0L -> err = "Enter a valid $currencyCode amount > 0."
                        else -> onConfirm(
                            st.id,
                            mode,
                            minor,
                            if (mode == PaymentMode.CASH) minor else 0L,
                            if (mode == PaymentMode.ONLINE) minor else 0L,
                            date,
                            ref,
                            note
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}

@Composable
private fun ExpenseFormDialog(
    initial: ExpenseEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (title: String, category: String, amountPaisa: Long, date: String, notes: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: EXPENSE_CATEGORIES.first()) }
    var amountStr by remember { mutableStateOf(initial?.let { CurrencyUtils.formatPlainMajorNumber(it.amountPaisa, currencyCode) }.orEmpty()) }
    var date by remember { mutableStateOf(initial?.expenseDate.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text(if (initial == null) "Record Expense" else "Edit Expense", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SovereignTextField(value = title, onValueChange = { title = it; err = null }, label = "Expense Title *", modifier = Modifier.testTag("expense_title_input"))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXPENSE_CATEGORIES.forEach { cat ->
                        val sel = category == cat
                        FilterChip(
                            selected = sel,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                SovereignTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; err = null },
                    label = "Amount ($currencyCode) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.testTag("expense_amount_input")
                )
                SovereignTextField(value = date, onValueChange = { date = it }, label = "Date (YYYY-MM-DD)")
                SovereignTextField(value = notes, onValueChange = { notes = it }, label = "Notes / Vendor")
                if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Save Expense",
                onClick = {
                    val minor = CurrencyUtils.parseAmountToMinorUnits(amountStr, currencyCode)
                    when {
                        title.isBlank() -> err = "Title is required."
                        minor == null || minor <= 0L -> err = "Enter a valid $currencyCode amount > 0."
                        else -> onSave(title, category, minor, date, notes)
                    }
                },
                modifier = Modifier.testTag("expense_save_btn")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}

@Composable
private fun RefundFormDialog(
    students: List<StudentEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (studentId: String, amountPaisa: Long, reason: String, date: String, revokePass: Boolean) -> Unit
) {
    var selectedStudent by remember { mutableStateOf(students.firstOrNull()) }
    var amountStr by remember {
        mutableStateOf(selectedStudent?.let { CurrencyUtils.formatPlainMajorNumber(it.amountPaidPaisa, currencyCode) }.orEmpty())
    }
    var reason by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var revokePass by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LuxuryPorcelain,
        title = { Text("Issue Attendee Refund", color = LuxuryCharcoalInk) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select Attendee", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    students.forEach { st ->
                        val sel = selectedStudent?.id == st.id
                        FilterChip(
                            selected = sel,
                            onClick = {
                                selectedStudent = st
                                amountStr = CurrencyUtils.formatPlainMajorNumber(st.amountPaidPaisa, currencyCode)
                            },
                            label = { Text(st.fullName) },
                            colors = sovereignChipColors(),
                            border = sovereignChipBorder(sel)
                        )
                    }
                }
                SovereignTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it; err = null },
                    label = "Refund Amount ($currencyCode) *",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                SovereignTextField(value = reason, onValueChange = { reason = it; err = null }, label = "Refund Reason *")
                SovereignTextField(value = date, onValueChange = { date = it }, label = "Refund Date (YYYY-MM-DD)")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = revokePass,
                        onCheckedChange = { revokePass = it },
                        colors = CheckboxDefaults.colors(checkedColor = LuxuryMidnightNavy)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Also revoke attendee's active pass", style = MaterialTheme.typography.bodySmall, color = LuxurySecondaryInk)
                }
                if (err != null) Text(err!!, style = MaterialTheme.typography.bodySmall, color = LuxuryCritical)
            }
        },
        confirmButton = {
            SovereignPrimaryButton(
                text = "Confirm Refund",
                onClick = {
                    val st = selectedStudent
                    val minor = CurrencyUtils.parseAmountToMinorUnits(amountStr, currencyCode)
                    when {
                        st == null -> err = "Select an attendee."
                        minor == null || minor <= 0L || minor > st.amountPaidPaisa ->
                            err = "Refund must be > 0 and <= ${CurrencyUtils.formatMinorUnits(st.amountPaidPaisa, currencyCode)}."
                        reason.isBlank() -> err = "Reason is required."
                        else -> onConfirm(st.id, minor, reason, date, revokePass)
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = LuxuryStoneGrey) }
        }
    )
}
