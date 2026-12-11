package com.example.data.model

import androidx.annotation.Keep
import com.example.util.ShiftTimeUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String
)

val SUPPORTED_CURRENCIES = listOf(
    CurrencyOption("EUR", "€", "Euro (Irlanda)"),
    CurrencyOption("GBP", "£", "Libra Esterlina"),
    CurrencyOption("USD", "$", "Dólar Americano"),
    CurrencyOption("BRL", "R$", "Real Brasileiro"),
    CurrencyOption("AUD", "A$", "Dólar Australiano"),
    CurrencyOption("CAD", "C$", "Dólar Canadense")
)

val JOB_COLOR_PALETTE = listOf(
    0xFF2979FFL,
    0xFF34D399L,
    0xFFF472B6L,
    0xFFFBBF24L,
    0xFFA78BFAL,
    0xFF38BDF8L
)

enum class ShiftSource {
    MANUAL,
    CLOCK,
    OCR;

    companion object {
        fun fromRaw(raw: String?): ShiftSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workerName: String = "",
    val currencyCode: String = "EUR",
    val currencySymbol: String = "€",
    val language: String = "pt",
    val defaultJobId: String = "",
    val activeClockJobId: String = "",
    val activeClockStartMillis: Long = 0L,
    val activeClockBreakMinutes: Long = 0L,
    val activeBreakStartMillis: Long = 0L,
    val profileSetupComplete: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isClockedIn: Boolean
        get() = activeClockStartMillis > 0L && activeClockJobId.isNotBlank()

    @get:Exclude
    val isOnBreak: Boolean
        get() = isClockedIn && activeBreakStartMillis > 0L
}

@Keep
@IgnoreExtraProperties
data class Job(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val initials: String = "",
    val hourlyRate: Double = 13.50,
    val defaultBreakMinutes: Long = 30L,
    val unpaidBreak: Boolean = true,
    val colorHex: Long = 0xFF2979FFL,
    val dayRates: Map<String, Double> = emptyMap(),
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun getRateForDate(dateIso: String): Double {
        val dowName = ShiftTimeUtils.dayOfWeekNameForIso(dateIso)
        return dayRates[dowName] ?: dayRates[dowName.lowercase(Locale.ROOT)] ?: hourlyRate
    }

    fun getSpecialDayRates(): Map<String, Double> =
        dayRates.filter { it.value > 0.0 && it.value != hourlyRate }
}

@Keep
@IgnoreExtraProperties
data class Shift(
    @DocumentId val id: String = "",
    val userId: String = "",
    val jobId: String = "",
    val jobName: String = "",
    val jobInitials: String = "",
    val dateIso: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val breakMinutes: Long = 0L,
    val unpaidBreak: Boolean = true,
    val hourlyRate: Double = 0.0,
    val tips: Double = 0.0,
    val notes: String = "",
    val source: String = ShiftSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val rawMinutes: Long
        get() = ((endMillis - startMillis).coerceAtLeast(0L)) / 60_000L

    val paidMinutes: Long
        get() = if (unpaidBreak) (rawMinutes - breakMinutes).coerceAtLeast(0L) else rawMinutes

    val paidHours: Double
        get() = paidMinutes / 60.0

    val basePay: Double
        get() = paidHours * hourlyRate

    val totalPay: Double
        get() = basePay + tips
}

data class OcrExtractedShift(
    val tempId: String,
    val dateIso: String,
    val dayLabel: String,
    val startTime: String,
    val endTime: String,
    val breakMinutes: Int,
    val matchedName: String,
    val notes: String,
    val selected: Boolean = true
)

data class OcrScanResult(
    val workerQuery: String,
    val summaryNote: String,
    val shifts: List<OcrExtractedShift>
)
