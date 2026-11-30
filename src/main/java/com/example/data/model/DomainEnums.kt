package com.example.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class OrganizerRole(val label: String) {
    SUPER_ADMIN("Lead Organizer"),
    ORGANIZER("Organizer")
}

@Serializable
enum class EventCategory(val displayName: String) {
    CONFERENCE("Conference"),
    WORKSHOP("Workshop"),
    MEETUP("Meetup"),
    SUMMIT("Summit"),
    SEMINAR("Seminar"),
    SOCIAL("Social / Gala"),
    FESTIVAL("Festival"),
    CUSTOM("Custom");

    companion object {
        fun fromStored(raw: String?): EventCategory =
            entries.firstOrNull { it.name == raw?.trim() } ?: CONFERENCE
    }
}

@Serializable
enum class FieldRequirement(val displayName: String) {
    REQUIRED("Required"),
    OPTIONAL("Optional"),
    HIDDEN("Hidden")
}

@Serializable
@Immutable
data class AttendeeFieldPolicy(
    val email: FieldRequirement = FieldRequirement.OPTIONAL,
    val phone: FieldRequirement = FieldRequirement.OPTIONAL,
    val organization: FieldRequirement = FieldRequirement.OPTIONAL,
    val roleOrDepartment: FieldRequirement = FieldRequirement.OPTIONAL,
    val categoryOrGroup: FieldRequirement = FieldRequirement.OPTIONAL,
    val registrationNumber: FieldRequirement = FieldRequirement.OPTIONAL,
    val gender: FieldRequirement = FieldRequirement.HIDDEN,
    val payment: FieldRequirement = FieldRequirement.OPTIONAL
) {
    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun toJson(policy: AttendeeFieldPolicy): String = json.encodeToString(policy)

        fun fromJson(raw: String?): AttendeeFieldPolicy {
            if (raw.isNullOrBlank()) return AttendeeFieldPolicy()
            return runCatching { json.decodeFromString<AttendeeFieldPolicy>(raw) }.getOrDefault(AttendeeFieldPolicy())
        }
    }
}

@Serializable
enum class Semester(val displayName: String, val shortLabel: String) {
    GENERAL("General", "General"),
    SEM_1("Group A / Track 1", "Track 1"),
    SEM_2("Group B / Track 2", "Track 2"),
    SEM_3("Group C / Track 3", "Track 3"),
    SEM_4("Group D / Track 4", "Track 4"),
    SEM_5("VIP / Speaker", "VIP");

    companion object {
        fun fromInput(raw: String): Semester? {
            val normalized = raw.trim().lowercase()
            return when {
                normalized in listOf("general", "all", "standard", "attendee", "guest", "") -> GENERAL
                normalized in listOf("1", "1st", "track 1", "group a", "group a / track 1", "1st semester", "1st sem", "sem 1", "semester 1", "first") -> SEM_1
                normalized in listOf("2", "2nd", "track 2", "group b", "group b / track 2", "2nd semester", "2nd sem", "sem 2", "semester 2", "second") -> SEM_2
                normalized in listOf("3", "3rd", "track 3", "group c", "group c / track 3", "3rd semester", "3rd sem", "sem 3", "semester 3", "third") -> SEM_3
                normalized in listOf("4", "4th", "track 4", "group d", "group d / track 4", "4th semester", "4th sem", "sem 4", "semester 4", "fourth") -> SEM_4
                normalized in listOf("5", "5th", "vip", "speaker", "vip / speaker", "5th semester", "5th sem", "sem 5", "semester 5", "fifth") -> SEM_5
                else -> GENERAL
            }
        }
    }
}

@Serializable
enum class Gender(val displayName: String) {
    UNSPECIFIED("Not Specified"),
    MALE("Male"),
    FEMALE("Female");

    companion object {
        fun fromInput(raw: String): Gender? {
            val normalized = raw.trim().lowercase()
            return when {
                normalized in listOf("m", "male", "boy", "boys", "gentleman", "gentlemen") -> MALE
                normalized in listOf("f", "female", "girl", "girls", "lady", "ladies") -> FEMALE
                normalized in listOf("", "n/a", "na", "none", "unspecified", "not specified", "other") -> UNSPECIFIED
                else -> null
            }
        }
    }
}

@Serializable
enum class PaymentMode(val displayName: String) {
    CASH("Cash"),
    ONLINE("Online / Card"),
    CASH_ONLINE("Cash + Online");

    companion object {
        fun fromInput(raw: String): PaymentMode? {
            val normalized = raw.trim().lowercase()
            return when {
                normalized in listOf("cash", "hand cash", "cash treasury", "free", "waived", "none", "") -> CASH
                normalized in listOf(
                    "online", "card", "credit card", "debit card", "stripe", "paypal", "venmo",
                    "zelle", "bank", "wire", "ach", "sepa", "upi", "easypaisa", "jazzcash",
                    "nayapay", "sadapay", "transfer", "raast"
                ) -> ONLINE
                normalized in listOf("cash + online", "cash+online", "both", "split", "mixed", "cash & online") -> CASH_ONLINE
                else -> null
            }
        }
    }
}

@Serializable
enum class PassStatus(val displayName: String) {
    UNISSUED("Unissued"),
    ACTIVE("Active"),
    REVOKED("Revoked"),
    SUPERSEDED("Superseded")
}

@Serializable
enum class PassVariant(val displayName: String) {
    STANDARD("Event Pass"),
    VIP("VIP Pass"),
    GENTLEMEN("Gentlemen Pass"),
    LADIES("Ladies Pass")
}

@Serializable
enum class AttendanceStatus(val displayName: String) {
    PENDING("Pending"),
    PRESENT("Present")
}

@Serializable
enum class CheckInMethod(val displayName: String) {
    NONE("Not Checked In"),
    QR_SCAN("QR Scan"),
    MANUAL_OVERRIDE("Manual Entry")
}

@Serializable
enum class WhatsAppDeliveryStatus(val displayName: String) {
    PREPARED("Prepared"),
    OPENED_IN_WHATSAPP("Opened in WhatsApp"),
    CONFIRMED_SENT("Manually Confirmed Sent"),
    API_ACCEPTED("API Accepted"),
    DELIVERED("Delivered"),
    FAILED("Failed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromStored(raw: String): WhatsAppDeliveryStatus {
            return when (raw.trim().uppercase()) {
                "PENDING", "PREPARED" -> PREPARED
                "INITIATED", "OPENED_IN_WHATSAPP" -> OPENED_IN_WHATSAPP
                "CONFIRMED_SENT" -> CONFIRMED_SENT
                "API_ACCEPTED" -> API_ACCEPTED
                "DELIVERED" -> DELIVERED
                "FAILED" -> FAILED
                "CANCELLED" -> CANCELLED
                else -> entries.firstOrNull { it.name == raw } ?: PREPARED
            }
        }
    }
}

@Serializable
enum class WhatsAppTemplateType(val displayName: String) {
    PASS_DELIVERY("Pass Delivery"),
    INVITATION("Event Invitation"),
    PAYMENT_REMINDER("Payment Reminder"),
    CUSTOM("Custom Message")
}

@Serializable
enum class SyncConnectionState(val displayName: String) {
    BACKEND_UNCONFIGURED("Offline Standalone"),
    OFFLINE_LOCAL("Offline Local"),
    PENDING_OUTBOX("Pending Outbox"),
    CLOUD_SYNCED("Synced"),
    SYNC_ERROR("Sync Error")
}

@Serializable
enum class SyncRecordStatus {
    LOCAL_PENDING,
    SYNCED,
    CONFLICT
}

@Serializable
enum class ConflictStatus(val displayName: String) {
    OPEN("Needs Review"),
    RESOLVED_KEEP_LOCAL("Kept Local"),
    RESOLVED_KEEP_REMOTE("Kept Remote"),
    RESOLVED_MERGED("Merged")
}

@Serializable
enum class DeviceStatus(val displayName: String) {
    ACTIVE("Active"),
    REVOKED("Revoked")
}

@Serializable
enum class AppModule(val title: String) {
    DASHBOARD("Dashboard"),
    STUDENTS("Attendees"),
    EXCEL_IMPORT("Import"),
    PASS_STUDIO("Passes"),
    WHATSAPP("Dispatch"),
    QR_SCANNER("QR Scanner"),
    ATTENDANCE("Attendance"),
    FINANCIAL("Finance"),
    REPORTS("Reports"),
    SETTINGS("Settings")
}

@Serializable
data class PermissionSet(
    val canAccessDashboard: Boolean = true,
    val canManageStudents: Boolean = true,
    val canImportExcel: Boolean = true,
    val canUsePassStudio: Boolean = true,
    val canUseWhatsApp: Boolean = true,
    val canScanQr: Boolean = true,
    val canManageAttendance: Boolean = true,
    val canOverrideAttendance: Boolean = true,
    val canViewFinancials: Boolean = true,
    val canViewReports: Boolean = true,
    val canManageSettings: Boolean = true
) {
    companion object {
        fun superAdminDefault() = PermissionSet()
        fun organizerDefault() = PermissionSet()
    }
}

@Serializable
enum class CountdownStyle(val displayName: String) {
    EXECUTIVE_GRID("Executive 4-Tile Grid"),
    COMPACT_BAR("Compact Horizon Ticker"),
    MINIMAL_EDITORIAL("Editorial Clean Banner")
}


