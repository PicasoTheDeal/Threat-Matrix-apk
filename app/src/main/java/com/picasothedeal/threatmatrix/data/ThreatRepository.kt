package com.picasothedeal.threatmatrix.data

import com.google.gson.Gson
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

// status 0 means the server could not be reached
class ApiException(val status: Int, message: String) : Exception(message)

class ThreatRepository(
    private val api: ApiService,
    private val gson: Gson = Gson()
) {
    // the last feed kept on the phone, or null when there is none yet
    suspend fun cachedFeed(): Feed? =
        try {
            loadFeed("only-if-cached, max-stale=2147483647").takeIf { it.items.isNotEmpty() }
        } catch (_: ApiException) {
            null
        }

    suspend fun fetchFeed(force: Boolean = false): Feed = loadFeed(if (force) "no-cache" else null)

    // the list needs a unique id per row
    private suspend fun loadFeed(cacheControl: String?): Feed =
        call { api.getFeed(cacheControl) }.let { feed -> feed.copy(items = feed.items.distinctBy { it.id }) }

    suspend fun login(username: String, password: String, turnstileToken: String): Session =
        call { api.login(AuthRequest(username, password, turnstileToken)) }

    suspend fun signup(username: String, password: String, turnstileToken: String): Session =
        call { api.signup(AuthRequest(username, password, turnstileToken)) }

    suspend fun logout() {
        call { api.logout() }
    }

    suspend fun deleteAccount(password: String) {
        call { api.deleteAccount(DeleteAccountRequest(password)) }
    }

    suspend fun fetchTopics(): List<String> = call { api.getTopics() }.tags

    suspend fun saveTopics(tags: List<String>) {
        call { api.saveTopics(Topics(tags)) }
    }

    suspend fun fetchSummary(): InteractionSummary = call { api.getSummary() }

    suspend fun fetchInteraction(id: String): Interaction = call { api.getInteraction(id) }

    suspend fun setLiked(id: String, liked: Boolean): Interaction =
        interact(InteractionRequest(if (liked) "like" else "unlike", id))

    suspend fun comment(id: String, content: String, turnstileToken: String): Interaction =
        interact(InteractionRequest("comment", id, content = content, turnstileToken = turnstileToken))

    suspend fun editComment(id: String, commentId: Long, content: String): Interaction =
        interact(InteractionRequest("edit_comment", id, content = content, commentId = commentId))

    suspend fun deleteComment(id: String, commentId: Long): Interaction =
        interact(InteractionRequest("delete_comment", id, commentId = commentId))

    private suspend fun interact(request: InteractionRequest): Interaction = call { api.interact(request) }.interaction

    private suspend fun <T : Any> call(block: suspend () -> Response<T>): T {
        val response = try {
            block()
        } catch (_: JsonParseException) {
            throw ApiException(502, "The server sent an unexpected response.")
        } catch (_: IOException) {
            throw ApiException(0, "Can't reach the server. Check your connection and try again.")
        }
        if (!response.isSuccessful) {
            throw ApiException(response.code(), errorMessage(response) ?: "Request failed (${response.code()}).")
        }
        return response.body() ?: throw ApiException(502, "The server sent an unexpected response.")
    }

    private fun errorMessage(response: Response<*>): String? =
        try {
            response.errorBody()?.string()?.let { gson.fromJson(it, ErrorResponse::class.java)?.error }
        } catch (_: JsonParseException) {
            null
        } catch (_: IOException) {
            null
        }
}
