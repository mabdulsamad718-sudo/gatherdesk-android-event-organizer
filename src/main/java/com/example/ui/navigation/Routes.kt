package com.example.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.data.model.AppModule
import kotlinx.serialization.Serializable

enum class PrimaryNavSection(val title: String) {
    DASHBOARD("Dashboard"),
    STUDENTS("Attendees"),
    PASSES("Passes"),
    QR_SCANNER("QR Scanner"),
    FINANCE("Finance"),
    SETTINGS("Settings")
}

@Serializable
sealed interface GatherDeskRoute {
    @Serializable data object DashboardRoute : GatherDeskRoute
    @Serializable data class StudentsWorkspaceRoute(val initialTab: Int = 0) : GatherDeskRoute
    @Serializable data class PassesWorkspaceRoute(val initialTab: Int = 0) : GatherDeskRoute
    @Serializable data object QrScannerRoute : GatherDeskRoute
    @Serializable data class FinancialRoute(val initialTab: Int = 0) : GatherDeskRoute
    @Serializable data object SettingsRoute : GatherDeskRoute
    @Serializable data object EventSetupRoute : GatherDeskRoute
}

fun AppModule.toWorkspaceDestination(): Pair<PrimaryNavSection, Int> = when (this) {
    AppModule.DASHBOARD -> PrimaryNavSection.DASHBOARD to 0
    AppModule.STUDENTS -> PrimaryNavSection.STUDENTS to 1
    AppModule.EXCEL_IMPORT -> PrimaryNavSection.STUDENTS to 3
    AppModule.REPORTS -> PrimaryNavSection.STUDENTS to 4
    AppModule.PASS_STUDIO -> PrimaryNavSection.PASSES to 0
    AppModule.ATTENDANCE -> PrimaryNavSection.PASSES to 1
    AppModule.WHATSAPP -> PrimaryNavSection.PASSES to 2
    AppModule.QR_SCANNER -> PrimaryNavSection.QR_SCANNER to 0
    AppModule.FINANCIAL -> PrimaryNavSection.FINANCE to 0
    AppModule.SETTINGS -> PrimaryNavSection.SETTINGS to 0
}

fun PrimaryNavSection.toRoute(initialTab: Int = 0): GatherDeskRoute = when (this) {
    PrimaryNavSection.DASHBOARD -> GatherDeskRoute.DashboardRoute
    PrimaryNavSection.STUDENTS -> GatherDeskRoute.StudentsWorkspaceRoute(initialTab)
    PrimaryNavSection.PASSES -> GatherDeskRoute.PassesWorkspaceRoute(initialTab)
    PrimaryNavSection.QR_SCANNER -> GatherDeskRoute.QrScannerRoute
    PrimaryNavSection.FINANCE -> GatherDeskRoute.FinancialRoute(initialTab)
    PrimaryNavSection.SETTINGS -> GatherDeskRoute.SettingsRoute
}

fun NavDestination?.toPrimarySection(): PrimaryNavSection = when {
    this == null -> PrimaryNavSection.DASHBOARD
    hasRoute<GatherDeskRoute.StudentsWorkspaceRoute>() -> PrimaryNavSection.STUDENTS
    hasRoute<GatherDeskRoute.PassesWorkspaceRoute>() -> PrimaryNavSection.PASSES
    hasRoute<GatherDeskRoute.QrScannerRoute>() -> PrimaryNavSection.QR_SCANNER
    hasRoute<GatherDeskRoute.FinancialRoute>() -> PrimaryNavSection.FINANCE
    hasRoute<GatherDeskRoute.SettingsRoute>() || hasRoute<GatherDeskRoute.EventSetupRoute>() -> PrimaryNavSection.SETTINGS
    else -> PrimaryNavSection.DASHBOARD
}
