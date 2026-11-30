package com.example.service

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class SupportedCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val decimalDigits: Int = 2,
    val prefixSpace: Boolean = false
) {
    USD("USD", "$", "US Dollar ($)", 2, false),
    EUR("EUR", "€", "Euro (€)", 2, false),
    GBP("GBP", "£", "British Pound (£)", 2, false),
    CAD("CAD", "CA$", "Canadian Dollar (CA$)", 2, true),
    AUD("AUD", "A$", "Australian Dollar (A$)", 2, true),
    PKR("PKR", "PKR", "Pakistani Rupee (PKR)", 2, true),
    INR("INR", "₹", "Indian Rupee (₹)", 2, false),
    AED("AED", "AED", "UAE Dirham (AED)", 2, true),
    SAR("SAR", "SAR", "Saudi Riyal (SAR)", 2, true),
    JPY("JPY", "¥", "Japanese Yen (¥)", 0, false),
    SGD("SGD", "S$", "Singapore Dollar (S$)", 2, true),
    MYR("MYR", "RM", "Malaysian Ringgit (RM)", 2, true),
    CHF("CHF", "CHF", "Swiss Franc (CHF)", 2, true),
    TRY("TRY", "₺", "Turkish Lira (₺)", 2, false);

    companion object {
        fun fromCode(code: String?): SupportedCurrency {
            val normalized = code?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.code == normalized } ?: USD
        }
    }
}

object CurrencyUtils {
    const val DEFAULT_CURRENCY_CODE = "USD"

    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }

    fun resolveCurrency(currencyCode: String?): SupportedCurrency = SupportedCurrency.fromCode(currencyCode)

    fun parseAmountToMinorUnits(raw: String, currencyCode: String = DEFAULT_CURRENCY_CODE): Long? {
        val currency = resolveCurrency(currencyCode)
        var cleaned = raw.trim()
        SupportedCurrency.entries.forEach { cur ->
            cleaned = cleaned.replace(cur.code, "", ignoreCase = true)
                .replace(cur.symbol, "", ignoreCase = true)
        }
        cleaned = cleaned
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("₹", "")
            .replace("¥", "")
            .replace("₺", "")
            .replace(",", "")
            .trim()
        if (cleaned.isBlank()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO) return null
            val factor = BigDecimal.TEN.pow(currency.decimalDigits)
            bd.multiply(factor).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun minorUnitsToDecimal(minorUnits: Long, currencyCode: String = DEFAULT_CURRENCY_CODE): BigDecimal {
        val currency = resolveCurrency(currencyCode)
        val factor = BigDecimal.TEN.pow(currency.decimalDigits)
        return BigDecimal(minorUnits).divide(factor, currency.decimalDigits, RoundingMode.HALF_UP)
    }

    fun formatMinorUnits(
        minorUnits: Long,
        currencyCode: String = DEFAULT_CURRENCY_CODE,
        includeSymbol: Boolean = true,
        showDecimalsIfWhole: Boolean = false
    ): String {
        val currency = resolveCurrency(currencyCode)
        val bd = minorUnitsToDecimal(minorUnits, currency.code)
        val hasFraction = currency.decimalDigits > 0 && bd.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0
        val pattern = when {
            currency.decimalDigits == 0 -> "#,##0"
            hasFraction || showDecimalsIfWhole -> "#,##0.${"0".repeat(currency.decimalDigits)}"
            else -> "#,##0"
        }
        val df = DecimalFormat(pattern, symbols)
        val isNeg = bd < BigDecimal.ZERO
        val absFormatted = df.format(bd.abs())
        if (!includeSymbol) {
            return if (isNeg) "-$absFormatted" else absFormatted
        }
        val sign = if (isNeg) "-" else ""
        val sep = if (currency.prefixSpace) " " else ""
        return "$sign${currency.symbol}$sep$absFormatted"
    }

    fun formatPlainMajorNumber(minorUnits: Long, currencyCode: String = DEFAULT_CURRENCY_CODE): String {
        val currency = resolveCurrency(currencyCode)
        val bd = minorUnitsToDecimal(minorUnits, currency.code)
        val hasFraction = currency.decimalDigits > 0 && bd.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0
        return if (hasFraction) bd.stripTrailingZeros().toPlainString() else bd.toBigInteger().toString()
    }
}

