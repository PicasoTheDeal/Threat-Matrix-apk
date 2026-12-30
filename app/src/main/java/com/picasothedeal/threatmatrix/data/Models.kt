package com.picasothedeal.threatmatrix.data

import com.google.gson.annotations.SerializedName

// every field has a default so gson can build the object when the server leaves a field out

data class FeedLink(
    val label: String = "",
    val url: String = ""
)

data class FeedItem(
    val id: String = "",
    // vuln, news or ransomware
    val kind: String = "",
    val title: String = "",
    val summary: String = "",
    val url: String = "",
    val date: String = "",
    val sources: List<String> = emptyList(),
    // critical, high, medium or low
    val severity: String? = null,
    val cvss: Double? = null,
    val epss: Double? = null,
    val epssPercentile: Double? = null,
    val kev: Boolean = false,
    val ransomware: Boolean = false,
    val due: String? = null,
    val tags: List<String> = emptyList(),
    val links: List<FeedLink> = emptyList()
)

data class SourceStatus(
    val key: String = "",
    val label: String = "",
    val ok: Boolean = false,
    val fetchedAt: Long = 0,
    val count: Int = 0
)

data class ProbedPort(
    val port: Int = 0,
    val records: Long = 0
)

data class Pulse(
    val infocon: String? = null,
    val ports: List<ProbedPort> = emptyList()
)

data class Feed(
    val version: String = "",
    // seconds since 1970
    val generatedAt: Long = 0,
    val pending: Int = 0,
    val sources: List<SourceStatus> = emptyList(),
    val items: List<FeedItem> = emptyList(),
    val pulse: Pulse = Pulse()
)

data class Comment(
    val id: Long = 0,
    val content: String = "",
    @field:SerializedName("created_at") val createdAt: String = "",
    val username: String = "",
    val mine: Boolean = false
)

data class Interaction(
    val likes: Int = 0,
    val liked: Boolean = false,
    val comments: List<Comment> = emptyList()
)

data class InteractionSummary(
    // item id to a pair of likes and comments
    val counts: Map<String, List<Int>> = emptyMap(),
    val liked: List<String> = emptyList()
)

data class InteractionRequest(
    val action: String,
    @field:SerializedName("log_id") val logId: String,
    val content: String? = null,
    @field:SerializedName("comment_id") val commentId: Long? = null,
    val turnstileToken: String? = null
)

data class InteractionResponse(
    val success: Boolean = false,
    val interaction: Interaction = Interaction()
)

data class AuthRequest(
    val username: String,
    val password: String,
    val turnstileToken: String
)

// the session itself lives in a cookie, the app only knows who is signed in and until when
data class Session(
    val username: String = "",
    // seconds since 1970
    val expiresAt: Long = 0
)

data class Topics(
    val tags: List<String> = emptyList()
)

data class DeleteAccountRequest(
    val password: String
)

data class SuccessResponse(
    val success: Boolean = false
)

data class ErrorResponse(
    val error: String? = null
)
