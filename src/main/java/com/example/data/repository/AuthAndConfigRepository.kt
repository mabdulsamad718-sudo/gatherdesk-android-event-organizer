package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AuditLogEntity
import com.example.data.local.DefaultEventConstants
import com.example.data.local.EventConfigEntity
import com.example.data.local.EventEntity
import com.example.data.local.GatherDeskDatabase
import com.example.data.local.SyncMetadataEntity
import com.example.data.model.AppModule
import com.example.data.model.AttendeeFieldPolicy
import com.example.data.model.EventCategory
import com.example.pass.PassDesignSpec
import com.example.pass.PassGuidelinesJson
import com.example.pass.PassGuidelinesSpec
import com.example.security.SecurityUtils
import com.example.service.CurrencyUtils
import com.example.service.DateFormatPreference
import com.example.service.DateTimeUtils
import com.example.service.GatherDeskBrandAssets
import com.example.service.PhoneNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class AuthAndConfigRepository(
    private val context: Context,
    private val db: GatherDeskDatabase,
    private val terminalDeviceId: String? = null
) {
    companion object {
        const val LOCAL_ACTOR_ID = "local_organizer"
        const val LOCAL_ACTOR_NAME = "Event Organizer"
        const val LOCAL_ACTOR_ROLE = "LOCAL_ORGANIZER"
        const val LOCAL_TERMINAL_LABEL = "Local Device"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val eventConfigFlow: Flow<EventConfigEntity?> = db.eventConfigDao().observeConfig()
    val eventsFlow: Flow<List<EventEntity>> = db.eventDao().observeAll()
    val syncMetadataFlow: Flow<SyncMetadataEntity?> = db.syncMetadataDao().observe()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecent()

    internal suspend fun currentDeviceId(): String =
        terminalDeviceId ?: SecurityUtils.getOrCreateDeviceId(context)

    suspend fun ensureSeeded() {
        if (db.eventConfigDao().getConfig() == null ||
            db.eventDao().getAll().isEmpty() ||
            db.syncMetadataDao().get() == null
        ) {
            GatherDeskDatabase.seedInitialStructure(db)
        }
    }

    suspend fun updateEventConfig(
        updatedConfig: EventConfigEntity
    ): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val use24Hour = updatedConfig.use24HourTime
        val normalizedStart = if (updatedConfig.startTime.isBlank()) "" else {
            DateTimeUtils.formatTimeForConfig(updatedConfig.startTime, use24Hour)
                .takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Invalid Start Time format (e.g., 02:00 PM or 14:00).")
        }
        val normalizedEnd = if (updatedConfig.endTime.isBlank()) "" else {
            DateTimeUtils.formatTimeForConfig(updatedConfig.endTime, use24Hour)
                .takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Invalid End Time format (e.g., 06:00 PM or 18:00).")
        }
        val normalizedCountdownTime = if (updatedConfig.countdownTime.isBlank()) "" else {
            DateTimeUtils.formatTimeForConfig(updatedConfig.countdownTime, use24Hour)
                .takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Invalid Countdown Time format (e.g., 02:00 PM or 14:00).")
        }
        val cleanDate = if (updatedConfig.isDateTba || updatedConfig.eventDate.isBlank()) {
            ""
        } else {
            DateTimeUtils.parseDateYyyyMmDd(updatedConfig.eventDate)
                ?: throw IllegalArgumentException("Invalid Event Date. Use YYYY-MM-DD format (e.g., 2026-09-15).")
            updatedConfig.eventDate.trim()
        }
        val cleanMapsUrl = updatedConfig.mapsUrl.trim()
        if (cleanMapsUrl.isNotBlank() && !cleanMapsUrl.startsWith("http://") && !cleanMapsUrl.startsWith("https://") && !cleanMapsUrl.startsWith("geo:")) {
            throw IllegalArgumentException("Maps URL must start with https://, http://, or geo:.")
        }

        val cleanWaEndpoint = updatedConfig.waBusinessEndpointUrl.trim()
        if (cleanWaEndpoint.isNotBlank() && !cleanWaEndpoint.startsWith("https://")) {
            throw IllegalArgumentException("Messaging API endpoint URL must use https://.")
        }
        val rawCc = updatedConfig.waCountryCode.trim().ifBlank { "+1" }
        val cleanCc = if (rawCc.startsWith("+")) rawCc else "+$rawCc"
        val cleanOrganizerPhone = updatedConfig.waOrganizerPhone.trim().let { raw ->
            if (raw.isBlank()) "" else PhoneNormalizer.normalize(raw, cleanCc)?.let { PhoneNormalizer.formatDisplay(it) } ?: raw
        }

        val cleanCurrency = CurrencyUtils.resolveCurrency(updatedConfig.currencyCode).code
        val cleanFee = if (updatedConfig.isFreeEvent) 0L else updatedConfig.registrationFeeMinor.coerceAtLeast(0L)
        val cleanDateFormat = DateFormatPreference.fromStored(updatedConfig.dateFormatStyle).name
        val cleanCategory = EventCategory.fromStored(updatedConfig.eventCategory).name

        val deviceId = currentDeviceId()
        val existing = db.eventConfigDao().getConfig()
        val now = System.currentTimeMillis()
        val nextVersion = (existing?.serverVersion ?: updatedConfig.serverVersion) + 1L
        val targetEventUuid = updatedConfig.eventUuid.ifBlank {
            existing?.eventUuid?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
                ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        }
        val cleanTitle = updatedConfig.eventTitle.trim().ifBlank { "Your Event Name" }
        val cleanEventKey = updatedConfig.eventIdKey.trim().ifBlank {
            existing?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY }
                ?: DefaultEventConstants.DEFAULT_EVENT_KEY
        }

        val clean = updatedConfig.copy(
            id = 1,
            eventUuid = targetEventUuid,
            eventTitle = cleanTitle,
            eventDescription = updatedConfig.eventDescription.trim(),
            eventDate = cleanDate,
            startTime = normalizedStart,
            endTime = normalizedEnd,
            venue = updatedConfig.venue.trim(),
            venueAddress = updatedConfig.venueAddress.trim(),
            venueCity = updatedConfig.venueCity.trim(),
            venueCountry = updatedConfig.venueCountry.trim(),
            mapsUrl = cleanMapsUrl,
            eventTimezone = updatedConfig.eventTimezone.trim().ifBlank { DateTimeUtils.DEFAULT_TIMEZONE_ID },
            countdownTitle = updatedConfig.countdownTitle.trim().ifBlank { cleanTitle },
            countdownSubtitle = updatedConfig.countdownSubtitle.trim(),
            countdownTime = normalizedCountdownTime.ifBlank { normalizedStart },
            organizerAttribution = updatedConfig.organizerAttribution.trim(),
            organizingOrg = updatedConfig.organizingOrg.trim(),
            organizingTeam = updatedConfig.organizingTeam.trim(),
            organizerEmail = updatedConfig.organizerEmail.trim(),
            eventIdKey = cleanEventKey,
            eventCategory = cleanCategory,
            registrationFeeMinor = cleanFee,
            currencyCode = cleanCurrency,
            isFreeEvent = updatedConfig.isFreeEvent,
            registrationInstructions = updatedConfig.registrationInstructions.trim(),
            dateFormatStyle = cleanDateFormat,
            use24HourTime = use24Hour,
            customLogoPath = updatedConfig.customLogoPath.trim(),
            waCountryCode = cleanCc,
            waOrganizerName = updatedConfig.waOrganizerName.trim(),
            waOrganizerPhone = cleanOrganizerPhone,
            waInviteTemplate = updatedConfig.waInviteTemplate.trim(),
            waReminderTemplate = updatedConfig.waReminderTemplate.trim(),
            waPassTemplate = updatedConfig.waPassTemplate.trim(),
            waPhoneNumberId = updatedConfig.waPhoneNumberId.trim(),
            waBusinessEndpointUrl = cleanWaEndpoint,
            cloudWorkspaceId = updatedConfig.cloudWorkspaceId.trim().ifBlank { "local-workspace" },
            updatedBy = LOCAL_ACTOR_NAME,
            updatedAt = now,
            deviceId = deviceId,
            serverVersion = nextVersion,
            syncStatus = "LOCAL"
        )

        val serializedSnapshot = json.encodeToString(clean)
        val existingEvent = db.eventDao().getById(targetEventUuid)
        val updatedEventEntity = (existingEvent ?: EventEntity(
            id = targetEventUuid,
            eventIdKey = cleanEventKey,
            title = cleanTitle,
            createdAt = now
        )).copy(
            eventIdKey = cleanEventKey,
            title = cleanTitle,
            organizerAttribution = clean.organizerAttribution,
            institutionContext = clean.organizingOrg,
            isActive = true,
            updatedAt = now,
            updatedBy = LOCAL_ACTOR_NAME,
            deviceId = deviceId,
            serverVersion = (existingEvent?.serverVersion ?: 0L) + 1L,
            syncStatus = "LOCAL",
            category = cleanCategory,
            city = clean.venueCity,
            country = clean.venueCountry,
            configJson = serializedSnapshot
        )

        val audit = buildAuditEntity(
            action = "EVENT_CONFIG_UPDATED",
            module = AppModule.SETTINGS,
            targetId = targetEventUuid,
            details = "Title='${clean.eventTitle}', Key='${clean.eventIdKey}', TBA=${clean.isDateTba}, Date='${clean.eventDate}', Currency='${clean.currencyCode}'",
            deviceId = deviceId,
            timestamp = now,
            eventId = targetEventUuid
        )
        db.withTransaction {
            db.eventConfigDao().upsert(clean)
            db.eventDao().upsert(updatedEventEntity)
            db.eventDao().setActiveEvent(targetEventUuid)
            val meta = db.syncMetadataDao().get() ?: SyncMetadataEntity()
            db.syncMetadataDao().upsert(meta.copy(activeEventId = targetEventUuid, deviceId = deviceId))
            db.auditLogDao().insert(audit)
        }
        clean
    }

    suspend fun createEvent(
        title: String,
        category: EventCategory = EventCategory.CONFERENCE,
        currencyCode: String = CurrencyUtils.DEFAULT_CURRENCY_CODE,
        isFreeEvent: Boolean = true,
        registrationFeeMinor: Long = 0L,
        eventTimezone: String = DateTimeUtils.DEFAULT_TIMEZONE_ID
    ): Result<EventEntity> = runCatching {
        ensureSeeded()
        val cleanTitle = title.trim().ifBlank { throw IllegalArgumentException("Event title is required.") }
        val existingEvents = db.eventDao().getAll()
        val now = System.currentTimeMillis()
        val deviceId = currentDeviceId()
        val newUuid = UUID.randomUUID().toString()
        val baseNum = existingEvents.size + 1
        var keyCandidate = "EVENT-${baseNum.toString().padStart(3, '0')}"
        while (db.eventDao().getByEventKey(keyCandidate) != null) {
            keyCandidate = "EVENT-${UUID.randomUUID().toString().take(4).uppercase()}"
        }

        val cleanCurrency = CurrencyUtils.resolveCurrency(currencyCode).code
        val currentConfig = db.eventConfigDao().getConfig()
        val defaultDesignJson = currentConfig?.passDesignJson?.takeIf { it.isNotBlank() }
            ?: PassDesignSpec.toJson(PassDesignSpec())
        val defaultGuidelinesJson = PassGuidelinesJson.toJson(PassGuidelinesSpec())
        val defaultFieldPolicyJson = AttendeeFieldPolicy.toJson(AttendeeFieldPolicy())

        val newConfig = EventConfigEntity(
            id = 1,
            eventTitle = cleanTitle,
            eventDescription = "",
            eventDate = "",
            isDateTba = true,
            startTime = "",
            endTime = "",
            venue = "",
            organizerAttribution = "",
            expectedMinAttendance = null,
            expectedMaxAttendance = null,
            antiPassbackMinutes = currentConfig?.antiPassbackMinutes ?: 15,
            zeroKnowledgePrivacy = currentConfig?.zeroKnowledgePrivacy ?: false,
            updatedBy = LOCAL_ACTOR_NAME,
            updatedAt = now,
            venueAddress = "",
            mapsUrl = "",
            eventTimezone = eventTimezone.ifBlank { DateTimeUtils.DEFAULT_TIMEZONE_ID },
            countdownTitle = cleanTitle,
            countdownSubtitle = "",
            countdownTime = "",
            isCountdownVisible = true,
            countdownStyle = currentConfig?.countdownStyle ?: "EXECUTIVE_GRID",
            animationsEnabled = currentConfig?.animationsEnabled ?: true,
            eventIdKey = keyCandidate,
            waCountryCode = currentConfig?.waCountryCode ?: "+1",
            waOrganizerName = "",
            waOrganizerPhone = "",
            eventUuid = newUuid,
            deviceId = deviceId,
            serverVersion = 1L,
            syncStatus = "LOCAL",
            eventCategory = category.name,
            registrationFeeMinor = if (isFreeEvent) 0L else registrationFeeMinor.coerceAtLeast(0L),
            currencyCode = cleanCurrency,
            isFreeEvent = isFreeEvent,
            dateFormatStyle = currentConfig?.dateFormatStyle ?: DateFormatPreference.MEDIUM_MMM_DD_YYYY.name,
            use24HourTime = currentConfig?.use24HourTime ?: false,
            customLogoPath = "",
            passDesignJson = defaultDesignJson,
            guidelinesJson = defaultGuidelinesJson,
            attendeeFieldPolicyJson = defaultFieldPolicyJson
        )

        val newEvent = EventEntity(
            id = newUuid,
            eventIdKey = keyCandidate,
            title = cleanTitle,
            organizerAttribution = "",
            institutionContext = "",
            isActive = true,
            createdAt = now,
            updatedAt = now,
            createdBy = LOCAL_ACTOR_NAME,
            updatedBy = LOCAL_ACTOR_NAME,
            deviceId = deviceId,
            serverVersion = 1L,
            syncStatus = "LOCAL",
            deletedAt = null,
            category = category.name,
            city = "",
            country = "",
            configJson = json.encodeToString(newConfig)
        )

        val audit = buildAuditEntity(
            action = "EVENT_CREATED",
            module = AppModule.SETTINGS,
            targetId = newUuid,
            details = "Created event '$cleanTitle' ($keyCandidate, $cleanCurrency)",
            deviceId = deviceId,
            timestamp = now,
            eventId = newUuid
        )

        db.withTransaction {
            db.eventDao().upsert(newEvent)
            db.eventDao().setActiveEvent(newUuid)
            db.eventConfigDao().upsert(newConfig)
            val meta = db.syncMetadataDao().get() ?: SyncMetadataEntity()
            db.syncMetadataDao().upsert(meta.copy(activeEventId = newUuid, deviceId = deviceId))
            db.auditLogDao().insert(audit)
        }
        newEvent
    }

    suspend fun switchActiveEvent(eventId: String): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val target = db.eventDao().getById(eventId)
            ?: throw IllegalArgumentException("Event not found.")
        require(target.deletedAt == null) { "This event has been deleted." }

        val now = System.currentTimeMillis()
        val deviceId = currentDeviceId()
        val currentActiveConfig = db.eventConfigDao().getConfig()

        val targetConfig = target.configJson
            .takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { json.decodeFromString<EventConfigEntity>(raw) }.getOrNull() }
            ?.copy(id = 1, eventUuid = target.id, eventIdKey = target.eventIdKey)
            ?: EventConfigEntity(
                id = 1,
                eventUuid = target.id,
                eventIdKey = target.eventIdKey,
                eventTitle = target.title.ifBlank { "Your Event Name" },
                eventDescription = "",
                eventDate = "",
                isDateTba = true,
                startTime = "",
                endTime = "",
                venue = "",
                organizerAttribution = target.organizerAttribution,
                expectedMinAttendance = null,
                expectedMaxAttendance = null,
                antiPassbackMinutes = 15,
                zeroKnowledgePrivacy = false,
                updatedBy = LOCAL_ACTOR_NAME,
                updatedAt = now,
                eventTimezone = DateTimeUtils.DEFAULT_TIMEZONE_ID,
                countdownTitle = target.title.ifBlank { "Your Event Name" },
                eventCategory = target.category,
                venueCity = target.city,
                venueCountry = target.country
            )

        val audit = buildAuditEntity(
            action = "EVENT_SWITCHED",
            module = AppModule.SETTINGS,
            targetId = target.id,
            details = "Switched active event to '${target.title}' (${target.eventIdKey})",
            deviceId = deviceId,
            timestamp = now,
            eventId = target.id
        )

        db.withTransaction {
            if (currentActiveConfig != null && currentActiveConfig.eventUuid != target.id) {
                db.eventDao().getById(currentActiveConfig.eventUuid)?.let { prev ->
                    db.eventDao().upsert(
                        prev.copy(
                            isActive = false,
                            configJson = json.encodeToString(currentActiveConfig),
                            updatedAt = now
                        )
                    )
                }
            }
            db.eventDao().setActiveEvent(target.id)
            db.eventConfigDao().upsert(targetConfig)
            val meta = db.syncMetadataDao().get() ?: SyncMetadataEntity()
            db.syncMetadataDao().upsert(meta.copy(activeEventId = target.id, deviceId = deviceId))
            db.auditLogDao().insert(audit)
        }
        targetConfig
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> = runCatching {
        ensureSeeded()
        val all = db.eventDao().getAll()
        require(all.size > 1) { "At least one event must remain in GatherDesk." }
        val target = all.firstOrNull { it.id == eventId }
            ?: throw IllegalArgumentException("Event not found.")
        val fallback = all.first { it.id != eventId }
        val now = System.currentTimeMillis()
        val deviceId = currentDeviceId()
        val currentConfig = db.eventConfigDao().getConfig()

        db.withTransaction {
            db.eventDao().softDelete(target.id, now)
            db.auditLogDao().insert(
                buildAuditEntity(
                    action = "EVENT_DELETED",
                    module = AppModule.SETTINGS,
                    targetId = target.id,
                    details = "Deleted event '${target.title}' (${target.eventIdKey})",
                    deviceId = deviceId,
                    timestamp = now,
                    eventId = fallback.id
                )
            )
        }
        if (target.isActive || currentConfig?.eventUuid == target.id) {
            switchActiveEvent(fallback.id).getOrThrow()
        }
    }

    suspend fun savePassDesign(spec: PassDesignSpec): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        updateEventConfig(
            current.copy(passDesignJson = PassDesignSpec.toJson(spec))
        ).getOrThrow()
    }

    suspend fun saveGuidelines(guidelines: PassGuidelinesSpec): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        updateEventConfig(
            current.copy(guidelinesJson = PassGuidelinesJson.toJson(guidelines))
        ).getOrThrow()
    }

    suspend fun saveAttendeeFieldPolicy(policy: AttendeeFieldPolicy): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        updateEventConfig(
            current.copy(attendeeFieldPolicyJson = AttendeeFieldPolicy.toJson(policy))
        ).getOrThrow()
    }

    suspend fun saveCustomLogo(uri: Uri): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        val savedPath = GatherDeskBrandAssets.saveCustomLogoFromUri(context, uri, current.eventUuid).getOrThrow()
        if (current.customLogoPath.isNotBlank() && current.customLogoPath != savedPath) {
            GatherDeskBrandAssets.deleteCustomLogo(current.customLogoPath)
        }
        updateEventConfig(current.copy(customLogoPath = savedPath)).getOrThrow()
    }

    suspend fun saveCustomLogoBytes(bytes: ByteArray, extension: String = "png"): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        val savedPath = GatherDeskBrandAssets.saveCustomLogoBytes(context, bytes, extension, current.eventUuid).getOrThrow()
        if (current.customLogoPath.isNotBlank() && current.customLogoPath != savedPath) {
            GatherDeskBrandAssets.deleteCustomLogo(current.customLogoPath)
        }
        updateEventConfig(current.copy(customLogoPath = savedPath)).getOrThrow()
    }

    suspend fun removeCustomLogo(): Result<EventConfigEntity> = runCatching {
        ensureSeeded()
        val current = db.eventConfigDao().getConfig()
            ?: throw IllegalStateException("Event configuration not initialized.")
        if (current.customLogoPath.isNotBlank()) {
            GatherDeskBrandAssets.deleteCustomLogo(current.customLogoPath)
        }
        updateEventConfig(current.copy(customLogoPath = "")).getOrThrow()
    }

    fun computeConfigSnapshotHash(config: EventConfigEntity?): String {
        if (config == null) return "DEFAULT"
        val raw = "${config.eventUuid}|${config.eventIdKey}|${config.eventTitle}|${config.eventDate}|${config.isDateTba}|${config.startTime}|${config.endTime}|${config.venue}|${config.venueAddress}|${config.eventTimezone}|${config.organizerAttribution}|${config.currencyCode}"
        return SecurityUtils.sha256Hex(raw).take(16)
    }

    suspend fun logAudit(
        action: String,
        module: AppModule,
        targetId: String?,
        details: String
    ) {
        val deviceId = currentDeviceId()
        val activeEventId = db.eventConfigDao().getConfig()?.eventUuid
            ?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_UUID }
            ?: DefaultEventConstants.DEFAULT_EVENT_UUID
        val audit = buildAuditEntity(action, module, targetId, details, deviceId, System.currentTimeMillis(), activeEventId)
        db.auditLogDao().insert(audit)
    }

    internal fun buildAuditEntity(
        action: String,
        module: AppModule,
        targetId: String?,
        details: String,
        deviceId: String,
        timestamp: Long = System.currentTimeMillis(),
        eventId: String = DefaultEventConstants.DEFAULT_EVENT_UUID
    ): AuditLogEntity = AuditLogEntity(
        id = UUID.randomUUID().toString(),
        actorId = LOCAL_ACTOR_ID,
        actorName = LOCAL_ACTOR_NAME,
        actorRole = LOCAL_ACTOR_ROLE,
        action = action,
        module = module.name,
        targetId = targetId,
        details = details,
        timestamp = timestamp,
        eventId = eventId,
        deviceId = deviceId,
        syncStatus = "LOCAL"
    )
}
