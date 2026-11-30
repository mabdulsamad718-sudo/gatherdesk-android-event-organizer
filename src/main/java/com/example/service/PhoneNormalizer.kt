package com.example.service

object PhoneNormalizer {
    /**
     * Normalizes international phone numbers to standard E.164 format.
     * Supports explicit "+<code><number>", "00<code><number>", and national numbers
     * prefixed using the event's configured default country code (default "+1").
     */
    fun normalize(raw: String, defaultCountryCode: String = "+1"): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null

        val cleanCcDigits = defaultCountryCode.filter { it.isDigit() }.ifBlank { "1" }
        val hasLeadingPlus = trimmed.startsWith("+")
        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return null

        val candidate = when {
            digitsOnly.startsWith("00") && digitsOnly.length >= 9 ->
                "+" + digitsOnly.drop(2)
            hasLeadingPlus ->
                "+$digitsOnly"
            digitsOnly.startsWith("0") && digitsOnly.length >= 8 ->
                "+$cleanCcDigits" + digitsOnly.drop(1)
            digitsOnly.startsWith(cleanCcDigits) && digitsOnly.length in (cleanCcDigits.length + 7)..15 ->
                "+$digitsOnly"
            digitsOnly.length in 7..12 && (cleanCcDigits.length + digitsOnly.length) in 8..15 ->
                "+$cleanCcDigits$digitsOnly"
            digitsOnly.length in 10..15 ->
                "+$digitsOnly"
            else -> return null
        }

        return if (isValidE164(candidate)) candidate else null
    }

    fun isValidE164(e164: String): Boolean {
        if (!e164.startsWith("+")) return false
        val digits = e164.drop(1)
        if (digits.length !in 7..15) return false
        if (!digits.all { it.isDigit() }) return false
        return digits.first() in '1'..'9'
    }

    fun formatDisplay(normalized: String): String {
        if (!normalized.startsWith("+")) return normalized
        val digits = normalized.drop(1)
        return when {
            digits.startsWith("1") && digits.length == 11 ->
                "+1 (${digits.substring(1, 4)}) ${digits.substring(4, 7)}-${digits.substring(7)}"
            digits.length >= 10 -> {
                val ccLen = if (digits.startsWith("1")) 1 else if (digits.length >= 12) 2 else 2
                "+${digits.take(ccLen)} ${digits.drop(ccLen)}"
            }
            else -> normalized
        }
    }

    fun maskForPrivacy(normalized: String): String {
        return if (normalized.length >= 6) {
            normalized.take(4) + "••••" + normalized.takeLast(3)
        } else {
            "••••"
        }
    }
}

