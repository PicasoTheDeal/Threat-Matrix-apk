package com.picasothedeal.threatmatrix.data

import java.util.Locale

// the same views, filters and sorting as the website

enum class View(val label: String, val title: String) {
    ALL("Everything", "Index"),
    VULN("Vulnerabilities", "Vulnerabilities"),
    EXPLOITED("Exploited", "Exploited"),
    NEWS("News", "News"),
    RANSOMWARE("Ransomware", "Ransomware"),
    FOR_YOU("For you", "For you"),
    LIKED("Liked", "Liked")
}

enum class Range(val label: String, val millis: Long) {
    ANY("Any time", 0),
    DAY("24 hours", 86_400_000L),
    WEEK("7 days", 7 * 86_400_000L),
    MONTH("30 days", 30 * 86_400_000L)
}

enum class Sort(val label: String) {
    NEWEST("Newest"),
    SEVERITY("Most severe"),
    EPSS("Most likely exploited"),
    LIKED("Most liked")
}

val SEVERITIES = listOf("critical", "high", "medium", "low")

data class Filters(
    val q: String = "",
    val view: View = View.ALL,
    val severity: Set<String> = emptySet(),
    val source: String = "",
    val range: Range = Range.ANY,
    val sort: Sort = Sort.NEWEST
) {
    val active: Int
        get() = listOf(severity.isNotEmpty(), source.isNotEmpty(), range != Range.ANY).count { it }

    val narrowed: Boolean
        get() = q.isNotEmpty() || view != View.ALL || active > 0
}

private fun haystack(item: FeedItem): String =
    (listOf(item.id, item.title, item.summary) + item.sources + item.tags).joinToString(" ").lowercase(Locale.ROOT)

// matches whole words so the topic rat does not match integration
fun topicMatcher(topics: Collection<String>): (FeedItem) -> Boolean {
    val patterns = topics
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .map { Regex("(^|[^a-z0-9])${Regex.escape(it)}($|[^a-z0-9])") }
    return { item ->
        patterns.isNotEmpty() && haystack(item).let { text -> patterns.any { it.containsMatchIn(text) } }
    }
}

fun applyFilters(
    items: List<FeedItem>,
    filters: Filters,
    topics: Collection<String>,
    liked: Set<String>,
    likeCounts: Map<String, List<Int>>,
    now: Long
): List<FeedItem> {
    val terms = filters.q.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }
    val matchesTopics = topicMatcher(topics)
    val since = if (filters.range == Range.ANY) null else now - filters.range.millis

    val out = items.filter { item ->
        val inView = when (filters.view) {
            View.ALL -> true
            View.VULN -> item.kind == "vuln"
            View.EXPLOITED -> item.kev
            View.NEWS -> item.kind == "news"
            View.RANSOMWARE -> item.kind == "ransomware"
            View.FOR_YOU -> matchesTopics(item)
            View.LIKED -> item.id in liked
        }
        inView &&
            (filters.severity.isEmpty() || item.severity in filters.severity) &&
            (filters.source.isEmpty() || filters.source in item.sources) &&
            (since == null || (parseDate(item.date) ?: 0) >= since) &&
            (terms.isEmpty() || haystack(item).let { text -> terms.all { it in text } })
    }

    val byDate = compareByDescending<FeedItem> { it.date }
    return when (filters.sort) {
        Sort.NEWEST -> out
        Sort.SEVERITY -> out.sortedWith(
            compareByDescending<FeedItem> { severityRank(it.severity) }.thenByDescending { it.cvss ?: 0.0 }.then(byDate)
        )
        Sort.EPSS -> out.sortedWith(compareByDescending<FeedItem> { it.epss ?: -1.0 }.then(byDate))
        Sort.LIKED -> out.sortedWith(compareByDescending<FeedItem> { likeCounts[it.id]?.getOrNull(0) ?: 0 }.then(byDate))
    }
}

fun severityRank(severity: String?): Int = if (severity in SEVERITIES) SEVERITIES.size - SEVERITIES.indexOf(severity) else 0

// topics

val TOPIC_GROUPS: Map<String, List<String>> = linkedMapOf(
    "Frameworks and libraries" to listOf("React", "Vue", "Angular", "Svelte", "Laravel", "Django", "Flask", "Spring", "Next.js", "Nuxt", "Vite", "Express", "Ruby on Rails", "ASP.NET", "jQuery", "npm", "WordPress"),
    "Attack types" to listOf("Zero-Day", "Malware", "Phishing", "Ransomware", "RAT", "DDoS", "SQL Injection", "XSS", "CSRF", "Buffer Overflow", "Privilege Escalation", "Supply Chain", "Remote Code Execution"),
    "Software and platforms" to listOf("Google Workspace", "Telegram", "WhatsApp", "Discord", "Slack", "Microsoft 365", "Zoom", "AWS", "Azure", "Cloudflare", "Docker", "Kubernetes", "GitLab", "GitHub", "Oracle", "SAP", "Chrome", "Firefox"),
    "Operating systems" to listOf("Linux", "Windows", "macOS", "Android", "iOS", "FreeBSD", "Ubuntu", "Debian", "Red Hat"),
    "Networking and hardware" to listOf("Cisco", "Juniper", "Fortinet", "Palo Alto", "Ubiquiti", "Ivanti", "SonicWall", "NVIDIA", "Intel", "AMD", "Broadcom")
)

const val TOPIC_MAX = 60
private val TOPIC_RE = Regex("^[\\p{L}\\p{N} .+#/_-]{1,40}$")

// mirrors the server's rules so the user sees the result before saving
fun normalizeTopic(input: String): String? =
    input.trim().replace(Regex("\\s+"), " ").uppercase(Locale.ROOT).takeIf { TOPIC_RE.matches(it) }
