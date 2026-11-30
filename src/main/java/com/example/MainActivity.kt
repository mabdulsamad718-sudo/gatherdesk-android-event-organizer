package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppModule
import com.example.data.model.WhatsAppTemplateType
import com.example.ui.navigation.GatherDeskRoute
import com.example.ui.navigation.PrimaryNavSection
import com.example.ui.navigation.toPrimarySection
import com.example.ui.navigation.toRoute
import com.example.ui.navigation.toWorkspaceDestination
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EventSetupScreen
import com.example.ui.screens.FinancialScreen
import com.example.ui.screens.PassesWorkspaceScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentsWorkspaceScreen
import com.example.ui.theme.GatherDeskTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LuxuryBottomNavBar
import com.example.ui.theme.LuxuryChampagne
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryTopBar
import com.example.ui.theme.LuxuryWarmIvory
import com.example.ui.theme.ProvideGatherDeskMotion
import com.example.ui.theme.SovereignTransitions
import com.example.ui.theme.sectionIcon
import com.example.ui.viewmodel.GatherDeskUiState
import com.example.ui.viewmodel.GatherDeskViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GatherDeskTheme {
                GatherDeskRoot()
            }
        }
    }
}

@Composable
fun GatherDeskRoot() {
    val context = LocalContext.current
    val vm: GatherDeskViewModel = viewModel(factory = GatherDeskViewModel.Factory(context))
    val state by vm.uiState.collectAsStateWithLifecycle()

    ProvideGatherDeskMotion(userPrefEnabled = state.eventConfig?.animationsEnabled ?: true) {
        GatherDeskAppShell(
            state = state,
            vm = vm
        )
    }
}

@Composable
private fun GatherDeskAppShell(
    state: GatherDeskUiState,
    vm: GatherDeskViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isEventSetupDestination = backStackEntry?.destination?.route?.contains("EventSetupRoute") == true
    val currentSection = remember(backStackEntry?.destination) {
        backStackEntry?.destination.toPrimarySection()
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val motionEnabled = LocalMotionEnabled.current

    var studentsTabIndex by remember { mutableIntStateOf(0) }
    var studentsTabNonce by remember { mutableIntStateOf(0) }
    var externalAddStudentNonce by remember { mutableIntStateOf(0) }

    var passesTabIndex by remember { mutableIntStateOf(0) }
    var passesTabNonce by remember { mutableIntStateOf(0) }

    var financeTabIndex by remember { mutableIntStateOf(0) }
    var financeTabNonce by remember { mutableIntStateOf(0) }

    val visibleSections = PrimaryNavSection.entries

    LaunchedEffect(state.bannerMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessages()
        }
    }

    fun navigateToSection(section: PrimaryNavSection, tabIndex: Int? = null) {
        if (tabIndex != null) {
            when (section) {
                PrimaryNavSection.STUDENTS -> {
                    studentsTabIndex = tabIndex
                    studentsTabNonce++
                }
                PrimaryNavSection.PASSES -> {
                    passesTabIndex = tabIndex
                    passesTabNonce++
                }
                PrimaryNavSection.FINANCE -> {
                    financeTabIndex = tabIndex
                    financeTabNonce++
                }
                else -> Unit
            }
        }
        if (currentSection == section && !isEventSetupDestination) return
        navController.navigate(section.toRoute(tabIndex ?: 0)) {
            popUpTo(GatherDeskRoute.DashboardRoute) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToEventSetup() {
        navController.navigate(GatherDeskRoute.EventSetupRoute) {
            launchSingleTop = true
        }
    }

    fun navigateToLegacyModule(target: AppModule, openAddStudent: Boolean = false) {
        val (section, tab) = target.toWorkspaceDestination()
        if (openAddStudent) {
            externalAddStudentNonce++
        }
        navigateToSection(section, tab)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LuxuryWarmIvory)
    ) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = LuxuryWarmIvory,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = LuxuryMidnightNavy,
                        contentColor = LuxuryOnNavyIvory,
                        actionColor = LuxuryChampagne
                    )
                }
            },
            topBar = {
                LuxuryTopBar(
                    currentSection = currentSection,
                    eventTitle = state.eventConfig?.eventTitle ?: "Your Event Name",
                    subtitleOverride = if (isEventSetupDestination) "Event Setup Studio" else null
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    LuxuryBottomNavBar(
                        sections = visibleSections,
                        selectedSection = currentSection,
                        onSelectSection = { sec -> navigateToSection(sec) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = LuxuryPorcelain,
                        header = {
                            Image(
                                painter = painterResource(id = R.drawable.gatherdesk_logo),
                                contentDescription = "Official GatherDesk Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .padding(top = 10.dp, bottom = 8.dp)
                                    .size(42.dp)
                            )
                        }
                    ) {
                        visibleSections.forEach { section ->
                            NavigationRailItem(
                                selected = currentSection == section,
                                onClick = { navigateToSection(section) },
                                icon = { Icon(sectionIcon(section), contentDescription = section.title) },
                                label = { Text(section.title, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LuxuryOnNavyIvory,
                                    selectedTextColor = LuxuryMidnightNavy,
                                    unselectedIconColor = LuxuryStoneGrey,
                                    unselectedTextColor = LuxuryStoneGrey,
                                    indicatorColor = LuxuryMidnightNavy
                                )
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = GatherDeskRoute.DashboardRoute,
                    enterTransition = { SovereignTransitions.enterTransition(motionEnabled) },
                    exitTransition = { SovereignTransitions.exitTransition(motionEnabled) },
                    popEnterTransition = { SovereignTransitions.enterTransition(motionEnabled) },
                    popExitTransition = { SovereignTransitions.exitTransition(motionEnabled) },
                    modifier = Modifier.weight(1f)
                ) {
                    composable<GatherDeskRoute.DashboardRoute> {
                        DashboardScreen(
                            state = state,
                            onNavigate = { mod -> navigateToLegacyModule(mod, openAddStudent = false) },
                            onAddStudentQuickAction = { navigateToLegacyModule(AppModule.STUDENTS, openAddStudent = true) },
                            onOpenEventSetup = { navigateToEventSetup() },
                            onSwitchEvent = vm::switchEvent
                        )
                    }
                    composable<GatherDeskRoute.StudentsWorkspaceRoute> {
                        StudentsWorkspaceScreen(
                            state = state,
                            requestedTabIndex = studentsTabIndex,
                            requestedTabNonce = studentsTabNonce,
                            externalAddStudentNonce = externalAddStudentNonce,
                            onSaveStudent = vm::saveStudent,
                            onDeleteStudents = vm::deleteStudents,
                            onBulkGeneratePasses = { ids -> vm.generateBulkPasses(ids, false) },
                            onPickSpreadsheet = vm::loadSpreadsheetFromUri,
                            onSaveTemplate = vm::writeImportTemplateToUri,
                            onExportRosterWorkbook = vm::exportWorkbookToUri,
                            onUpdateMapping = vm::updateColumnMapping,
                            onCommitImport = vm::commitExcelImport,
                            onClearSession = vm::clearExcelSession,
                            onExportReportPdf = vm::exportReportPdfAndShare
                        )
                    }
                    composable<GatherDeskRoute.PassesWorkspaceRoute> {
                        PassesWorkspaceScreen(
                            state = state,
                            requestedTabIndex = passesTabIndex,
                            requestedTabNonce = passesTabNonce,
                            onGeneratePass = vm::generatePass,
                            onBulkGenerateUnissued = { ids -> vm.generateBulkPasses(ids, false) },
                            onRevokePass = vm::revokePass,
                            onExportSharePng = vm::exportAndSharePassPng,
                            onExportSharePdf = vm::exportAndSharePassesPdf,
                            onPrintPasses = { items, jobName -> vm.printPasses(context, items, jobName) },
                            onUpdatePassDesign = { spec, recordHistory, persistNow ->
                                vm.updatePassDesign(spec, recordHistory, persistNow)
                            },
                            onCommitPassDesign = vm::commitPassDesignPersistence,
                            onUndoPassEdit = vm::undoPassEdit,
                            onRedoPassEdit = vm::redoPassEdit,
                            onResetPassLayout = vm::resetPassLayout,
                            onSelectEditorElement = vm::selectEditorElement,
                            onOpenEventSetup = { navigateToEventSetup() },
                            onOpenQrScanner = { navigateToSection(PrimaryNavSection.QR_SCANNER) },
                            onManualAttendanceAction = vm::manualAttendanceAction,
                            onQueueWhatsAppPasses = vm::queueWhatsAppPasses,
                            onUpdateWhatsAppMessage = vm::updateWhatsAppMessage,
                            onUpdateWhatsAppStatus = vm::updateWhatsAppDeliveryStatus,
                            onSendWhatsAppViaCloudApi = vm::sendWhatsAppViaCloudApi,
                            onSaveDispatchConfig = vm::updateEventConfig
                        )
                    }
                    composable<GatherDeskRoute.QrScannerRoute> {
                        QrScannerScreen(
                            state = state,
                            onVerifyCode = vm::verifyQrToken,
                            onClearOutcome = vm::clearQrOutcome
                        )
                    }
                    composable<GatherDeskRoute.FinancialRoute> {
                        FinancialScreen(
                            state = state,
                            requestedTabIndex = financeTabIndex,
                            requestedTabNonce = financeTabNonce,
                            onSaveExpense = vm::saveExpense,
                            onDeleteExpense = vm::deleteExpense,
                            onIssueRefund = vm::issueRefund,
                            onUpdateExpectedFeePaisa = vm::updateExpectedFeePaisa,
                            onSendFeeReminder = { studentId ->
                                vm.queueWhatsAppPasses(listOf(studentId), WhatsAppTemplateType.PAYMENT_REMINDER)
                                navigateToSection(PrimaryNavSection.PASSES, 2)
                            },
                            onExportPdf = vm::exportReportPdfAndShare,
                            onExportExcelUri = vm::exportWorkbookToUri,
                            onRecordPayment = vm::recordPaymentTransaction
                        )
                    }
                    composable<GatherDeskRoute.SettingsRoute> {
                        SettingsScreen(
                            state = state,
                            onSaveConfig = vm::updateEventConfig,
                            onExportBackupUri = vm::exportBackupToUri,
                            onRestoreBackupUri = vm::restoreBackupFromUri,
                            onRefreshSafetyBackups = vm::refreshSafetyBackups,
                            onOpenEventSetup = { navigateToEventSetup() },
                            onCreateEvent = vm::createEvent,
                            onSwitchEvent = vm::switchEvent,
                            onDeleteEvent = vm::deleteEvent
                        )
                    }
                    composable<GatherDeskRoute.EventSetupRoute> {
                        EventSetupScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onSaveConfig = vm::updateEventConfig,
                            onCreateEvent = vm::createEvent,
                            onSwitchEvent = vm::switchEvent,
                            onDeleteEvent = vm::deleteEvent,
                            onUploadLogo = vm::uploadCustomLogo,
                            onRemoveLogo = vm::removeCustomLogo,
                            onUpdateGuidelines = vm::updateGuidelines,
                            onUpdateFieldPolicy = vm::updateFieldPolicy,
                            onToggleGatherDeskBranding = { enabled ->
                                vm.updatePassDesign(
                                    state.passDesignSpec.copy(includeGatherDeskBranding = enabled),
                                    recordHistory = true,
                                    persistNow = true
                                )
                            },
                            onOpenPassStudio = { navigateToSection(PrimaryNavSection.PASSES, 0) }
                        )
                    }
                }
            }
        }
    }
}
