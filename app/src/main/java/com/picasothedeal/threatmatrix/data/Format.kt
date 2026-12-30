package com.picasothedeal.threatmatrix.data

import java.net.URI
import java.net.URISyntaxException
import java.security.SecureRandom
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val FULL_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
private val SHORT_DATE = DateTimeFormatter.ofPattern("MMM dd", Locale.ENGLISH)

// iso dates with or without a time, times without a zone are utc
fun parseDate(iso: String): Long? {
    val text = iso.trim().replace(' ', 'T')
    val parsers = listOf<(String) -> Instant>(
        { OffsetDateTime.parse(it).toInstant() },
        { LocalDateTime.parse(it).toInstant(ZoneOffset.UTC) },
        { LocalDate.parse(it).atStartOfDay().toInstant(ZoneOffset.UTC) }
    )
    for (parse in parsers) {
        try {
            return parse(text).toEpochMilli()
        } catch (_: DateTimeException) {
            // try the next shape
        }
    }
    return null
}

private fun format(ms: Long, formatter: DateTimeFormatter): String =
    formatter.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

fun fullDate(iso: String): String = parseDate(iso)?.let { format(it, FULL_DATE) } ?: iso

fun timeAgo(iso: String, now: Long): String = parseDate(iso)?.let { timeAgo(it, now) } ?: ""

fun timeAgo(ms: Long, now: Long): String {
    val seconds = max(0, (now - ms) / 1000)
    fun ago(value: Long, unit: String) = "$value $unit${if (value == 1L) "" else "s"} ago"
    return when {
        seconds < 60 -> "just now"
        seconds < 3600 -> ago((seconds / 60.0).roundToLong(), "minute")
        seconds < 86_400 -> ago((seconds / 3600.0).roundToLong(), "hour")
        seconds < 7 * 86_400 -> (seconds / 86_400.0).roundToLong().let { if (it == 1L) "yesterday" else ago(it, "day") }
        else -> format(ms, FULL_DATE)
    }
}

// compact age for a row in minutes, hours or days, then a date
fun shortAge(iso: String, now: Long): String {
    val ms = parseDate(iso) ?: return ""
    val minutes = max(0, ((now - ms) / 60_000.0).roundToLong())
    return when {
        minutes < 1 -> "NOW"
        minutes < 60 -> "$minutes MIN"
        minutes < 1440 -> "${(minutes / 60.0).roundToLong()} H"
        minutes < 14 * 1440 -> "${(minutes / 1440.0).roundToLong()} D"
        else -> format(ms, SHORT_DATE).uppercase(Locale.ROOT)
    }
}

fun percent(value: Double): String {
    val pct = value * 100
    return when {
        pct >= 10 -> "${pct.roundToInt()}%"
        pct < 0.1 -> "<0.1%"
        else -> String.format(Locale.ROOT, "%.1f%%", pct)
    }
}

fun score(cvss: Double): String = String.format(Locale.ROOT, "%.1f", cvss)

fun wholePercent(value: Double): Int = floor(value * 100).toInt()

fun severityLabel(severity: String): String = severity.replaceFirstChar { it.uppercase(Locale.ROOT) }

// some vulnerabilities have no headline, then the id is their title
fun hasHeadline(item: FeedItem): Boolean = item.title != item.id

fun reference(item: FeedItem): String = when (item.kind) {
    "vuln" -> item.id
    "ransomware" -> "Ransomware claim"
    else -> item.sources.firstOrNull() ?: "News"
}

fun subReference(item: FeedItem): String = when (item.kind) {
    "vuln" -> item.sources.joinToString(" / ")
    "ransomware" -> item.tags.firstOrNull().orEmpty()
    else -> "News"
}

// links are only ever opened when they are plain http or https
fun safeUrl(url: String): String? =
    try {
        url.takeIf { URI(it).run { host != null && (scheme.equals("https", true) || scheme.equals("http", true)) } }
    } catch (_: URISyntaxException) {
        null
    }

// passwords

const val PASSWORD_MIN = 12
const val PASSWORD_MAX = 256
val USERNAME_RE = Regex("^[a-zA-Z0-9_.-]{3,32}$")
private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*-_=+"

fun generatePassword(length: Int = 24): String {
    val random = SecureRandom()
    return buildString { repeat(length) { append(ALPHABET[random.nextInt(ALPHABET.length)]) } }
}

// score runs from zero for too short to four for strong
data class Strength(val score: Int, val label: String)

fun passwordStrength(password: String): Strength {
    if (password.length < PASSWORD_MIN) {
        val missing = PASSWORD_MIN - password.length
        return Strength(0, "$missing more character${if (missing == 1) "" else "s"} needed")
    }
    val classes = listOf("[a-z]", "[A-Z]", "[0-9]", "[^A-Za-z0-9]").count { Regex(it).containsMatchIn(password) }
    val unique = password.toSet().size
    var score = 1
    if (unique >= 8 && (classes >= 2 || password.length >= 16)) score = 2
    if (unique >= 10 && ((classes >= 3 && password.length >= 14) || password.length >= 20)) score = 3
    if (unique >= 12 && ((classes >= 3 && password.length >= 18) || password.length >= 28)) score = 4
    return Strength(score, listOf("", "Weak", "Fair", "Good", "Strong")[score])
}
