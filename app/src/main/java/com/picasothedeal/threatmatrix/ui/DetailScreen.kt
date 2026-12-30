package com.picasothedeal.threatmatrix.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picasothedeal.threatmatrix.data.Comment
import com.picasothedeal.threatmatrix.data.FeedItem
import com.picasothedeal.threatmatrix.data.fullDate
import com.picasothedeal.threatmatrix.data.hasHeadline
import com.picasothedeal.threatmatrix.data.percent
import com.picasothedeal.threatmatrix.data.reference
import com.picasothedeal.threatmatrix.data.safeUrl
import com.picasothedeal.threatmatrix.data.score
import com.picasothedeal.threatmatrix.data.severityLabel
import com.picasothedeal.threatmatrix.data.timeAgo
import com.picasothedeal.threatmatrix.data.wholePercent
import com.picasothedeal.threatmatrix.ui.theme.LocalPalette
import kotlinx.coroutines.launch

private const val SITE = "https://threat.tetstack.dev"
private const val COMMENT_MAX = 1000

private fun openUrl(context: Context, url: String, onFail: () -> Unit) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        onFail()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(viewModel: ThreatViewModel, item: FeedItem, dark: Boolean) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    val headline = hasHeadline(item)
    val isLiked = item.id in viewModel.liked
    val likes = viewModel.counts[item.id]?.getOrNull(0) ?: 0
    fun open(url: String) = openUrl(context, url) { viewModel.notify("No app can open this link.", isError = true) }

    BackHandler { viewModel.closeDetail() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.paper)
            // stops taps from reaching the list underneath
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .padding(horizontal = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.End) {
            BracketButton("Close") { viewModel.closeDetail() }
        }
        Rule(strong = true)

        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(top = 20.dp, bottom = 40.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Label(reference(item))
                Label(timeAgo(item.date, viewModel.now), color = palette.faint)
            }
            SelectionContainer {
                Heading(if (headline) item.title else item.id, Modifier.padding(top = 12.dp, bottom = 16.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SeverityTag(item)
                if (item.kev) Flag("Exploited", solid = true)
                if (item.ransomware) Flag("Ransomware", solid = false)
            }
            if (item.summary.isNotEmpty()) {
                SelectionContainer { Body(item.summary, Modifier.padding(top = 18.dp), size = 17.sp) }
            }

            FlowRow(
                Modifier.padding(top = 26.dp, bottom = 36.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                safeUrl(item.url)?.let { url ->
                    BoxButton(if (item.kind == "news") "Read article" else "Open source", primary = true) { open(url) }
                }
                BoxButton(
                    (if (isLiked) "Liked" else "Like") + if (likes > 0) " / $likes" else "",
                    accent = if (isLiked) palette.critical else palette.ink
                ) { viewModel.toggleLike(item.id) }
                BoxButton("Copy link") {
                    copyText(context, "$SITE/?item=${Uri.encode(item.id)}")
                    viewModel.notify("Link copied.")
                }
            }

            Specs(item)

            if (item.tags.isNotEmpty()) {
                SectionTitle("Tags", Modifier.padding(top = 30.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    item.tags.forEach { tag -> Option(tag, selected = false) { viewModel.searchTag(tag) } }
                }
            }

            val links = item.links.mapNotNull { link -> safeUrl(link.url)?.let { link.label to it } } +
                if (item.id.startsWith("CVE-")) {
                    listOf("Search GitHub for ${item.id}" to "https://github.com/search?q=${Uri.encode(item.id)}&type=repositories")
                } else emptyList()
            if (links.isNotEmpty()) {
                SectionTitle("References", Modifier.padding(top = 30.dp))
                Rule(strong = true)
                links.forEach { (label, url) ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { open(url) },
                        Arrangement.SpaceBetween,
                        Alignment.CenterVertically
                    ) {
                        Body(label, Modifier.weight(1f), size = 14.sp)
                        ExternalIcon(palette.ink)
                    }
                    Rule()
                }
            }

            key(item.id) { Comments(viewModel, item.id, dark) }
        }
    }
}

@Composable
private fun Specs(item: FeedItem) {
    SectionTitle("Specs")
    Rule(strong = true)
    item.severity?.let { severity ->
        Fact("Severity", severityLabel(severity) + (item.cvss?.let { " · CVSS ${score(it)}" } ?: ""))
    }
    item.epss?.let { epss ->
        val rank = item.epssPercentile?.takeIf { it > 0 }?.let { " (higher than ${wholePercent(it)}% of CVEs)" } ?: ""
        Fact("Exploit likelihood", "${percent(epss)} in the next 30 days$rank", ruler = epss)
    }
    if (item.kev) {
        Fact("Exploitation", "Confirmed in the wild (CISA KEV)" + (item.due?.let { " · US agencies must fix by ${fullDate(it)}" } ?: ""))
    }
    Fact(if (item.kind == "ransomware") "Listed" else "Published", fullDate(item.date))
    Fact(if (item.sources.size > 1) "Sources" else "Source", item.sources.joinToString(", "))
}

@Composable
private fun Fact(label: String, value: String, ruler: Double? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Label(label, Modifier.width(120.dp).padding(top = 2.dp, end = 12.dp), color = LocalPalette.current.faint)
        Column(Modifier.weight(1f)) {
            if (ruler != null) Ruler(ruler, Modifier.padding(top = 4.dp, bottom = 6.dp))
            Body(value, size = 14.sp)
        }
    }
    Rule()
}

@Composable
private fun Comments(viewModel: ThreatViewModel, itemId: String, dark: Boolean) {
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val turnstile = rememberTurnstileState()
    val comments = viewModel.comments
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    SectionTitle("Notes" + if (comments.isNullOrEmpty()) "" else " (${comments.size})", Modifier.padding(top = 34.dp))
    if (viewModel.session == null) {
        LinkButton("Sign in to like items and leave comments") { viewModel.show(Modal.AUTH) }
    } else {
        InputField(
            value = draft,
            onValueChange = { draft = it.take(COMMENT_MAX) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Add a note for yourself or others. Links are not allowed.",
            singleLine = false,
            minLines = 3,
            fontSize = 15.sp
        )
        // the human check only loads once there is something to post
        if (draft.isNotBlank() || sending) {
            Spacer(Modifier.height(8.dp))
            TurnstileWidget(turnstile, dark)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label(if (draft.length > COMMENT_MAX - 200) "${COMMENT_MAX - draft.length} left" else "", color = palette.faint)
            BoxButton(if (sending) "Posting…" else "Post", primary = true, enabled = draft.isNotBlank() && !sending) {
                sending = true
                scope.launch {
                    val token = turnstile.getToken()
                    if (token == null) {
                        viewModel.notify("Please complete the verification first.", isError = true)
                    } else {
                        if (viewModel.postComment(itemId, draft.trim(), token)) draft = ""
                        turnstile.reset()
                    }
                    sending = false
                }
            }
        }
    }

    when {
        viewModel.commentsFailed -> Label("Comments could not be loaded.", Modifier.padding(vertical = 10.dp), color = palette.faint)
        comments == null -> Label("Loading comments…", Modifier.padding(vertical = 10.dp), color = palette.faint)
        comments.isEmpty() -> Label("No comments yet.", Modifier.padding(vertical = 10.dp), color = palette.faint)
        else -> {
            Rule(Modifier.padding(top = 12.dp), strong = true)
            comments.asReversed().forEach { comment ->
                key(comment.id) { CommentRow(viewModel, itemId, comment) }
            }
        }
    }
}

@Composable
private fun CommentRow(viewModel: ThreatViewModel, itemId: String, comment: Comment) {
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    val editing = edit

    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Label(comment.username)
            Label(timeAgo(comment.createdAt, viewModel.now), color = LocalPalette.current.faint)
        }
        if (editing != null) {
            InputField(
                value = editing,
                onValueChange = { edit = it.take(COMMENT_MAX) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                singleLine = false,
                minLines = 3,
                fontSize = 15.sp
            )
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp, Alignment.End)) {
                BoxButton("Cancel") { edit = null }
                BoxButton("Save", primary = true, enabled = editing.isNotBlank()) {
                    scope.launch { if (viewModel.editComment(itemId, comment.id, editing.trim())) edit = null }
                }
            }
        } else {
            SelectionContainer { Body(comment.content, Modifier.padding(top = 4.dp)) }
            if (comment.mine) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (confirming) {
                        Label("Delete this comment?", color = LocalPalette.current.faint)
                        LinkButton("Delete") {
                            scope.launch {
                                viewModel.deleteComment(itemId, comment.id)
                                confirming = false
                            }
                        }
                        LinkButton("Keep") { confirming = false }
                    } else {
                        LinkButton("Edit") { edit = comment.content }
                        LinkButton("Delete") { confirming = true }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Rule()
    }
}
