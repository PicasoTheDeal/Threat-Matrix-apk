package com.picasothedeal.threatmatrix.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.picasothedeal.threatmatrix.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Modal { NONE, AUTH, TOPICS, DELETE }

data class Notice(val id: Long, val message: String, val isError: Boolean)

private data class FilterInput(
    val items: List<FeedItem>,
    val filters: Filters,
    val topics: List<String>,
    val liked: Set<String>,
    val counts: Map<String, List<Int>>,
    val now: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class ThreatViewModel(
    private val repository: ThreatRepository,
    private val store: TokenManager
) : ViewModel() {

    var feed by mutableStateOf<Feed?>(null)
        private set
    var checkedAt by mutableStateOf(0L)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var feedError by mutableStateOf<String?>(null)
        private set
    var now by mutableStateOf(System.currentTimeMillis())
        private set
    var visible by mutableStateOf<List<FeedItem>>(emptyList())
        private set

    var session by mutableStateOf(store.loadSession())
        private set
    var topics by mutableStateOf<List<String>>(emptyList())
        private set
    var counts by mutableStateOf<Map<String, List<Int>>>(emptyMap())
        private set
    var liked by mutableStateOf<Set<String>>(emptySet())
        private set

    var filters by mutableStateOf(Filters())
        private set
    var openId by mutableStateOf<String?>(null)
        private set
    // null while loading
    var comments by mutableStateOf<List<Comment>?>(null)
        private set
    var commentsFailed by mutableStateOf(false)
        private set
    var modal by mutableStateOf(Modal.NONE)
        private set
    var darkTheme by mutableStateOf(store.darkTheme)
        private set
    var notices by mutableStateOf<List<Notice>>(emptyList())
        private set

    private var warmups = 0
    private var noticeId = 0L

    init {
        viewModelScope.launch {
            snapshotFlow {
                FilterInput(
                    feed?.items.orEmpty(),
                    filters,
                    topics,
                    // these only matter in one view and one sort order, skip the work otherwise
                    if (filters.view == View.LIKED) liked else emptySet(),
                    if (filters.sort == Sort.LIKED) counts else emptyMap(),
                    now
                )
            }.mapLatest { input ->
                withContext(Dispatchers.Default) {
                    applyFilters(input.items, input.filters, input.topics, input.liked, input.counts, input.now)
                }
            }.collect { visible = it }
        }
        viewModelScope.launch {
            repository.cachedFeed()?.let {
                feed = it
                checkedAt = it.generatedAt * 1000
            }
            loadFeed()
        }
        loadAccount()
    }

    // feed

    fun loadFeed(force: Boolean = false) {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            try {
                val next = repository.fetchFeed(force)
                // keep what is on screen if the server is still warming up and has nothing yet
                if (next.items.isNotEmpty() || feed?.items.isNullOrEmpty()) feed = next
                checkedAt = System.currentTimeMillis()
                now = checkedAt
                feedError = null
                // right after a deploy the server fills its cache source by source, poll briefly until it is complete
                if (next.pending > 0 && warmups < 8) {
                    warmups += 1
                    launch {
                        delay(6_000)
                        loadFeed(true)
                    }
                }
            } catch (e: ApiException) {
                feedError = e.message
            } finally {
                refreshing = false
            }
        }
    }

    // called every minute while the app is on screen
    fun tick() {
        now = System.currentTimeMillis()
        if (checkedAt > 0 && now - checkedAt > AUTO_REFRESH_MS) loadFeed()
    }

    // session

    private fun loadAccount() {
        val user = session?.username
        viewModelScope.launch {
            try {
                val summary = repository.fetchSummary()
                if (session?.username != user) return@launch
                counts = summary.counts
                liked = summary.liked.toSet()
            } catch (_: ApiException) {
                // counts are optional
            }
        }
        if (user == null) return
        viewModelScope.launch {
            try {
                val tags = repository.fetchTopics()
                if (session?.username == user) topics = tags
            } catch (e: ApiException) {
                if (e.status == 401 && session?.username == user) expired()
            }
        }
    }

    // returns an error message, or null when it worked
    suspend fun authenticate(isSignup: Boolean, username: String, password: String, turnstileToken: String): String? =
        try {
            val next = if (isSignup) repository.signup(username, password, turnstileToken)
            else repository.login(username, password, turnstileToken)
            store.saveSession(next)
            session = next
            modal = if (isSignup) Modal.TOPICS else Modal.NONE
            notify(if (isSignup) "Welcome, ${next.username}." else "Signed in as ${next.username}.")
            loadAccount()
            openId?.let(::loadComments)
            null
        } catch (e: ApiException) {
            e.message
        }

    fun signOut() {
        viewModelScope.launch {
            try {
                // the cookie is still needed for this request, so it is cleared afterwards
                withTimeoutOrNull(3_000) { repository.logout() }
            } catch (_: ApiException) {
                // signed out on this phone either way
            }
            endSession("Signed out.")
        }
    }

    suspend fun deleteAccount(password: String): String? =
        try {
            repository.deleteAccount(password)
            modal = Modal.NONE
            endSession("Your account and everything in it were deleted.")
            null
        } catch (e: ApiException) {
            e.message
        }

    private fun endSession(message: String) {
        store.clearSession()
        session = null
        topics = emptyList()
        liked = emptySet()
        if (filters.view == View.FOR_YOU || filters.view == View.LIKED) filters = filters.copy(view = View.ALL)
        notify(message)
        openId?.let(::loadComments)
    }

    private fun expired() {
        endSession("Your session ended. Please sign in again.")
        modal = Modal.AUTH
    }

    private fun fail(e: ApiException) {
        if (e.status == 401) expired() else notify(e.message ?: "Something went wrong.", isError = true)
    }

    fun changeTopics(next: List<String>) {
        topics = next
        viewModelScope.launch {
            try {
                repository.saveTopics(next)
            } catch (e: ApiException) {
                if (e.status == 401) expired() else notify("Topics could not be saved. Try again.", isError = true)
            }
        }
    }

    // likes

    fun toggleLike(id: String) {
        if (session == null) {
            modal = Modal.AUTH
            return
        }
        val wasLiked = id in liked
        fun show(on: Boolean) {
            val current = counts[id]
            val likes = ((current?.getOrNull(0) ?: 0) + if (on) 1 else -1).coerceAtLeast(0)
            counts = counts + (id to listOf(likes, current?.getOrNull(1) ?: 0))
            liked = if (on) liked + id else liked - id
        }
        show(!wasLiked)
        viewModelScope.launch {
            try {
                applyInteraction(id, repository.setLiked(id, !wasLiked))
            } catch (e: ApiException) {
                show(wasLiked)
                fail(e)
            }
        }
    }

    private fun applyInteraction(id: String, interaction: Interaction) {
        counts = counts + (id to listOf(interaction.likes, interaction.comments.size))
        liked = if (interaction.liked) liked + id else liked - id
        if (openId == id) {
            comments = interaction.comments
            commentsFailed = false
        }
    }

    // comments

    fun open(id: String) {
        openId = id
        loadComments(id)
    }

    fun closeDetail() {
        openId = null
    }

    private fun loadComments(id: String) {
        comments = null
        commentsFailed = false
        viewModelScope.launch {
            try {
                applyInteraction(id, repository.fetchInteraction(id))
            } catch (_: ApiException) {
                if (openId == id) commentsFailed = true
            }
        }
    }

    // each returns true when the server accepted the change

    suspend fun postComment(id: String, content: String, turnstileToken: String): Boolean =
        change(id) { repository.comment(id, content, turnstileToken) }

    suspend fun editComment(id: String, commentId: Long, content: String): Boolean =
        change(id) { repository.editComment(id, commentId, content) }

    suspend fun deleteComment(id: String, commentId: Long): Boolean =
        change(id) { repository.deleteComment(id, commentId) }.also { if (it) notify("Comment deleted.") }

    private suspend fun change(id: String, block: suspend () -> Interaction): Boolean =
        try {
            applyInteraction(id, block())
            true
        } catch (e: ApiException) {
            fail(e)
            false
        }

    // screen

    fun updateFilters(next: Filters) {
        if ((next.view == View.FOR_YOU || next.view == View.LIKED) && session == null) modal = Modal.AUTH
        else filters = next
    }

    fun searchTag(tag: String) {
        openId = null
        filters = Filters(q = tag)
    }

    fun show(next: Modal) {
        modal = next
    }

    fun setDark(dark: Boolean) {
        darkTheme = dark
        store.darkTheme = dark
    }

    fun notify(message: String, isError: Boolean = false) {
        val notice = Notice(++noticeId, message, isError)
        notices = notices.takeLast(2) + notice
        viewModelScope.launch {
            delay(if (isError) 6_000 else 3_500)
            dismiss(notice.id)
        }
    }

    fun dismiss(id: Long) {
        notices = notices.filter { it.id != id }
    }

    private companion object {
        const val AUTO_REFRESH_MS = 5 * 60_000L
    }
}
