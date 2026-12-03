package com.megalofit.util

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Segundos que se muestran en una cuenta atrás (4,2 s → "5"). */
fun ceilSeconds(ms: Long): Long = (ms.coerceAtLeast(0) + 999) / 1000

fun formatClock(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

fun formatElapsed(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Minúsculas y sin tildes, para que "biceps" encuentre "Bíceps". */
fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

fun plural(n: Int, one: String, many: String) = if (n == 1) "$n $one" else "$n $many"

private val spanish = Locale("es", "ES")
private val sessionDateFormat = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", spanish)

/** "mié 3 dic · 18:42" */
fun formatSessionDate(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    sessionDateFormat.format(Instant.ofEpochMilli(epochMs).atZone(zone))

/** Lunes a las 00:00 de esta semana, en epoch ms. */
fun startOfWeekMillis(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone).toInstant().toEpochMilli()

/** 40.0 → "40", 42.5 → "42,5", 1234.56 → "1234,6" */
fun formatKg(kg: Double): String {
    val rounded = Math.round(kg * 10) / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else "%.1f".format(spanish, rounded)
}

/** Acepta coma o punto. null si no es un número válido (o es negativo). */
fun parseKg(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }
