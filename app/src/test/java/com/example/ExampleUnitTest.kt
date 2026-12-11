package com.example

import com.example.data.model.Shift
import com.example.export.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testCsvContentMatchesPdfStructure() {
    val sampleShifts = listOf(
      Shift(
        id = "s1",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-12-04",
        startTime = "17:00",
        endTime = "20:32",
        startMillis = 1796662800000L,
        endMillis = 1796675520000L,
        breakMinutes = 0L,
        unpaidBreak = false,
        hourlyRate = 14.15,
        tips = 0.0,
        notes = "",
        source = "MANUAL"
      ),
      Shift(
        id = "s2",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-12-05",
        startTime = "14:00",
        endTime = "01:00",
        startMillis = 1796738400000L,
        endMillis = 1796778000000L,
        breakMinutes = 30L,
        unpaidBreak = true,
        hourlyRate = 14.15,
        tips = 20.0,
        notes = "Noite movimentada",
        source = "OCR"
      )
    )

    val csv = ReportExporter.buildCsvContent(
      workerName = "Lucas",
      periodTitle = "dezembro de 2026",
      currencySymbol = "€",
      currencyCode = "EUR",
      shifts = sampleShifts
    )

    // UTF-8 BOM
    assertTrue(csv.startsWith("\uFEFF"))

    // Header section
    assertTrue(csv.contains("ShiftLog • Relatório Mensal de Horas"))
    assertTrue(csv.contains("Trabalhador;Lucas"))
    assertTrue(csv.contains("Período;Dezembro de 2026"))
    assertTrue(csv.contains("Moeda;EUR (€)"))

    // Summary section matching PDF
    assertTrue(csv.contains("RESUMO DO PERÍODO"))
    assertTrue(csv.contains("Turnos Trabalhados;2 turnos"))
    assertTrue(csv.contains("TOTAL RECEBIDO;"))

    // Breakdown by job matching PDF
    assertTrue(csv.contains("POR LOCAL DE TRABALHO"))
    assertTrue(csv.contains("Local;Turnos;Horas Pagas;Salário Base;Tips;Total"))
    assertTrue(csv.contains("Coqbul;2 turnos;"))

    // Shift details table matching PDF
    assertTrue(csv.contains("DETALHAMENTO DE TURNOS"))
    assertTrue(csv.contains("Data;Local;Horário;Pausa;Horas Pagas;Salário Base;Tips;Total;Observações"))
    assertTrue(csv.contains("04/12/2026 (Sex);Coqbul;17:00 – 20:32;0m;"))
    assertTrue(csv.contains("05/12/2026 (Sáb);Coqbul;14:00 – 01:00;30m;"))
    assertTrue(csv.contains("Noite movimentada"))

    // Total row matching PDF
    assertTrue(csv.contains("TOTAL GERAL;2 turnos;"))
  }

  @Test
  fun testSundayAndDayRatesCalculation() {
    val jobWithSundayPremium = com.example.data.model.Job(
      id = "j1",
      name = "Coqbul",
      hourlyRate = 13.50,
      dayRates = mapOf(
        "SUNDAY" to 16.50,
        "SATURDAY" to 15.00
      )
    )

    // 2026-12-06 is a Sunday
    assertEquals(16.50, jobWithSundayPremium.getRateForDate("2026-12-06"), 0.001)

    // 2026-12-05 is a Saturday
    assertEquals(15.00, jobWithSundayPremium.getRateForDate("2026-12-05"), 0.001)

    // 2026-12-04 is a Friday (fallback to standard rate)
    assertEquals(13.50, jobWithSundayPremium.getRateForDate("2026-12-04"), 0.001)

    // Special day rates map
    val specialRates = jobWithSundayPremium.getSpecialDayRates()
    assertEquals(2, specialRates.size)
    assertEquals(16.50, specialRates["SUNDAY"] ?: 0.0, 0.001)
  }

  @Test
  fun testLanguageLocalizationAndDisplayTitles() {
    val month = com.example.util.YearMonthKey(2026, 11) // December 2026

    // Portuguese
    assertTrue(month.displayTitle("pt").contains("dezembro de 2026"))

    // English
    assertTrue(month.displayTitle("en").contains("December 2026"))

    // Spanish
    assertTrue(month.displayTitle("es").contains("diciembre de 2026"))

    // Weekdays
    assertEquals("Dom", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.SUNDAY, "pt"))
    assertEquals("Sun", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.SUNDAY, "en"))
    assertEquals("Dom", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.SUNDAY, "es"))

    assertEquals("Seg", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.MONDAY, "pt"))
    assertEquals("Mon", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.MONDAY, "en"))
    assertEquals("Lun", com.example.util.ShiftTimeUtils.localizedWeekdayShort(java.util.Calendar.MONDAY, "es"))

    // AppStrings retrieval
    assertEquals("Clock", com.example.ui.i18n.AppStrings.get("en").tabClock)
    assertEquals("Ponto", com.example.ui.i18n.AppStrings.get("pt").tabClock)
    assertEquals("Fichar", com.example.ui.i18n.AppStrings.get("es").tabClock)
  }

  @Test
  fun testCustomDateRangeFilteringAndExport() {
    val shiftsAcrossMonths = listOf(
      Shift(
        id = "s1",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-11-05", // Outside range
        startTime = "10:00",
        endTime = "16:00",
        startMillis = 1000L,
        endMillis = 2000L,
        breakMinutes = 0L,
        unpaidBreak = false,
        hourlyRate = 14.15,
        tips = 0.0
      ),
      Shift(
        id = "s2",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-11-15", // Inside range
        startTime = "12:00",
        endTime = "20:00",
        startMillis = 3000L,
        endMillis = 4000L,
        breakMinutes = 30L,
        unpaidBreak = true,
        hourlyRate = 14.15,
        tips = 15.0
      ),
      Shift(
        id = "s3",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-12-10", // Inside range
        startTime = "17:00",
        endTime = "23:00",
        startMillis = 5000L,
        endMillis = 6000L,
        breakMinutes = 0L,
        unpaidBreak = false,
        hourlyRate = 14.15,
        tips = 10.0
      ),
      Shift(
        id = "s4",
        userId = "u1",
        jobId = "j1",
        jobName = "Coqbul",
        jobInitials = "CO",
        dateIso = "2026-12-20", // Outside range
        startTime = "10:00",
        endTime = "14:00",
        startMillis = 7000L,
        endMillis = 8000L,
        breakMinutes = 0L,
        unpaidBreak = false,
        hourlyRate = 14.15,
        tips = 0.0
      )
    )

    val startDate = "2026-11-10"
    val endDate = "2026-12-15"

    val filtered = shiftsAcrossMonths.filter { it.dateIso in startDate..endDate }
    assertEquals(2, filtered.size)
    assertEquals(listOf("s2", "s3"), filtered.map { it.id })

    val customPeriodTitle = "10/11/2026 a 15/12/2026"
    val csv = ReportExporter.buildCsvContent(
      workerName = "Lucas",
      periodTitle = customPeriodTitle,
      currencySymbol = "€",
      currencyCode = "EUR",
      shifts = filtered
    )

    assertTrue(csv.contains("Período;$customPeriodTitle"))
    assertTrue(csv.contains("Turnos Trabalhados;2 turnos"))
    assertTrue(csv.contains("15/11/2026"))
    assertTrue(csv.contains("10/12/2026"))
  }
}

