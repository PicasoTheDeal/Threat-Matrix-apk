package com.picasothedeal.threatmatrix.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.picasothedeal.threatmatrix.data.FeedItem
import com.picasothedeal.threatmatrix.data.Filters
import com.picasothedeal.threatmatrix.data.Pulse
import com.picasothedeal.threatmatrix.data.Range
import com.picasothedeal.threatmatrix.data.SEVERITIES
import com.picasothedeal.threatmatrix.data.Sort
import com.picasothedeal.threatmatrix.data.View
import com.picasothedeal.threatmatrix.data.hasHeadline
import com.picasothedeal.threatmatrix.data.reference
import com.picasothedeal.threatmatrix.data.severityLabel
import com.picasothedeal.threatmatrix.data.shortAge
import com.picasothedeal.threatmatrix.data.subReference
import com.picasothedeal.threatmatrix.data.timeAgo
import com.picasothedeal.threatmatrix.data.topicMatcher
import com.picasothedeal.threatmatrix.ui.theme.LocalPalette

private val GUTTER = 16.dp

@Composable
fun FeedScreen(viewModel: ThreatViewModel, dark: Boolean) {
    val palette = LocalPalette.current
    val openItem = viewModel.openId?.let { id -> viewModel.feed?.items?.firstOrNull { it.id == id } }
    val session = viewModel.session
    val modal = viewModel.modal.takeIf { it == Modal.NONE || it == Modal.AUTH || session != null } ?: Modal.NONE

    Box(Modifier.fillMaxSize().background(palette.paper)) {
        // screen readers skip whatever is covered by a panel
        Box(if (openItem != null || modal != Modal.NONE) Modifier.clearAndSetSemantics {} else Modifier) {
            Index(viewModel, dark)
        }
        if (openItem != null) {
            Box(if (modal != Modal.NONE) Modifier.clearAndSetSemantics {} else Modifier) {
                DetailScreen(viewModel, openItem, dark)
            }
        }
        when (modal) {
            Modal.NONE -> Unit
            Modal.AUTH -> AuthDialog(viewModel, dark)
            Modal.TOPICS -> TopicsDialog(viewModel)
            Modal.DELETE -> DeleteAccountDialog(viewModel, session?.username.orEmpty())
        }
        Column(
            modifier = Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(GUTTER),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            viewModel.notices.forEach { notice ->
                Label(
                    "■  ${notice.message}",
                    Modifier
                        .background(if (notice.isError) palette.critical else palette.ink, SoftCorner)
                        .clickable { viewModel.dismiss(notice.id) }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    color = palette.paper
                )
            }
        }
    }
}

@Composable
private fun Index(viewModel: ThreatViewModel, dark: Boolean) {
    val feed = viewModel.feed
    val filters = viewModel.filters
    val visible = viewModel.visible
    val warming = feed != null && feed.items.isEmpty() && feed.pending > 0
    val loaded = feed != null && !warming

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues()
    ) {
        item(key = "header") { Header(viewModel, dark) }
        item(key = "masthead") { Masthead(viewModel, if (loaded) visible.size else null) }
        item(key = "search") { SearchBar(filters.q) { viewModel.updateFilters(viewModel.filters.copy(q = it)) } }
        item(key = "controls") { Controls(viewModel) }

        if (loaded && filters.narrowed) {
            item(key = "status") {
                Row(Modifier.padding(horizontal = GUTTER), verticalAlignment = Alignment.CenterVertically) {
                    Label("Showing ${visible.size} of ${feed.items.size}", Modifier.padding(bottom = 10.dp), color = LocalPalette.current.faint)
                    if (filters.view == View.FOR_YOU && viewModel.topics.isNotEmpty()) {
                        BracketButton("${viewModel.topics.size} topic${if (viewModel.topics.size == 1) "" else "s"}") { viewModel.show(Modal.TOPICS) }
                    }
                }
            }
        }

        if (feed == null && viewModel.feedError != null) {
            item(key = "error") {
                Empty("The index could not be loaded", viewModel.feedError.orEmpty(), "Try again") { viewModel.loadFeed(true) }
            }
        } else if (!loaded) {
            item(key = "loading") { Loading(warming) }
        } else if (visible.isEmpty()) {
            item(key = "empty") { EmptyView(viewModel) }
        } else {
            item(key = "top-rule") { Rule(Modifier.padding(horizontal = GUTTER), strong = true) }
            itemsIndexed(visible, key = { _, item -> "item-${item.id}" }) { index, item ->
                val counts = viewModel.counts[item.id]
                ItemRow(
                    item = item,
                    index = index,
                    now = viewModel.now,
                    likes = counts?.getOrNull(0) ?: 0,
                    comments = counts?.getOrNull(1) ?: 0,
                    liked = item.id in viewModel.liked,
                    onOpen = { viewModel.open(item.id) },
                    onLike = { viewModel.toggleLike(item.id) }
                )
            }
        }
        if (feed != null) item(key = "footer") { Footer(feed.pulse) }
    }
}

@Composable
private fun Header(viewModel: ThreatViewModel, dark: Boolean) {
    val session = viewModel.session
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = GUTTER, vertical = 4.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically
    ) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClickLabel = "Show the full index") { viewModel.updateFilters(Filters()) },
            Arrangement.spacedBy(10.dp),
            Alignment.CenterVertically
        ) {
            Logo(Modifier.size(28.dp))
            Label("Threat Matrix", size = 12.sp, maxLines = 1)
        }
        TickStrip(Modifier.weight(1f))
        BracketButton(if (dark) "Light" else "Dark") { viewModel.setDark(!dark) }
        if (session == null) {
            BracketButton("Sign in", solid = true) { viewModel.show(Modal.AUTH) }
        } else {
            Box {
                BracketButton(session.username.let { if (it.length > 10) it.take(9) + "…" else it }) { menuOpen = true }
                Menu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    entries = listOf(
                        "[1] Topics you follow" to { viewModel.show(Modal.TOPICS) },
                        "[2] Sign out" to { viewModel.signOut() },
                        "[3] Delete account" to { viewModel.show(Modal.DELETE) }
                    )
                )
            }
        }
    }
}

@Composable
private fun Menu(expanded: Boolean, onDismiss: () -> Unit, entries: List<Pair<String, () -> Unit>>) {
    val palette = LocalPalette.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = SoftCorner,
        containerColor = palette.paper,
        border = BorderStroke(1.dp, palette.ink)
    ) {
        entries.forEach { (label, action) ->
            DropdownMenuItem(
                text = { Label(label) },
                onClick = {
                    onDismiss()
                    action()
                }
            )
        }
    }
}

@Composable
private fun Masthead(viewModel: ThreatViewModel, count: Int?) {
    val palette = LocalPalette.current
    Column(Modifier.padding(start = GUTTER, end = GUTTER, top = 24.dp, bottom = 18.dp)) {
        Row {
            // long names such as vulnerabilities need a smaller size to stay on one line
            val title = viewModel.filters.view.title
            Body(
                title,
                Modifier.weight(1f, fill = false),
                size = if (title.length > 11) 46.sp else if (title.length > 7) 58.sp else 78.sp,
                weight = FontWeight.Medium,
                lineHeight = 1.em,
                letterSpacing = (-0.06).em,
                maxLines = 1
            )
            if (count != null) Label("($count)", Modifier.padding(start = 10.dp, top = 10.dp), size = 13.sp)
        }
        viewModel.feed?.sources?.filter { !it.ok }?.forEach { source ->
            Label("${source.label}  no signal", Modifier.padding(top = 6.dp), color = palette.critical)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (viewModel.feedError != null && viewModel.feed != null) {
                Label("Offline, showing saved data", color = palette.critical)
            } else if (viewModel.checkedAt > 0) {
                Label("Updated ${timeAgo(viewModel.checkedAt, viewModel.now)}", color = palette.faint)
            }
            BracketButton("Refresh", enabled = !viewModel.refreshing) { viewModel.loadFeed(true) }
        }
    }
}

@Composable
private fun SearchBar(query: String, onChange: (String) -> Unit) {
    Column(Modifier.padding(horizontal = GUTTER)) {
        Rule(strong = true)
        Row(Modifier.heightIn(min = 58.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Label("Search")
            InputField(
                value = query,
                onValueChange = { onChange(it.take(120)) },
                modifier = Modifier.weight(1f).semantics { contentDescription = "Search the index" },
                placeholder = "CVE, product, vendor",
                boxed = false,
                fontSize = 18.sp,
                trailing = if (query.isEmpty()) null else {
                    { BracketButton("Clear") { onChange("") } }
                }
            )
        }
        Rule(strong = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(viewModel: ThreatViewModel) {
    val palette = LocalPalette.current
    val filters = viewModel.filters
    val items = viewModel.feed?.items.orEmpty()
    val exploited = remember(items) { items.count { it.kev } }
    val forYou = remember(items, viewModel.topics) { items.count(topicMatcher(viewModel.topics)) }
    val sources = remember(items) { items.flatMap { it.sources }.distinct().sortedBy { it.lowercase() } }
    var panelOpen by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    var sourceOpen by remember { mutableStateOf(false) }

    Column {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = GUTTER, vertical = 6.dp),
            Arrangement.spacedBy(2.dp)
        ) {
            View.entries.forEach { view ->
                val active = filters.view == view
                val count = when (view) {
                    View.EXPLOITED -> exploited
                    View.FOR_YOU -> forYou.takeIf { viewModel.topics.isNotEmpty() }
                    else -> null
                }
                Box(
                    Modifier.heightIn(min = 44.dp).clickable { viewModel.updateFilters(filters.copy(view = view)) },
                    contentAlignment = Alignment.Center
                ) {
                    Label(
                        view.label + (count?.let { " " + it.toString().padStart(2, '0') } ?: ""),
                        Modifier
                            .background(if (active) palette.ink else Color.Transparent, SoftCorner)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        color = if (active) palette.paper else palette.dim,
                        size = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = GUTTER), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BracketButton(
                "Filters" + if (filters.active > 0) " ${filters.active}" else "",
                solid = panelOpen || filters.active > 0
            ) { panelOpen = !panelOpen }
            Box {
                Row(
                    Modifier.heightIn(min = 44.dp).clickable(onClickLabel = "Change sorting") { sortOpen = true },
                    Arrangement.spacedBy(6.dp),
                    Alignment.CenterVertically
                ) {
                    Label("Sort:", color = palette.faint)
                    Label(filters.sort.label, underline = true)
                }
                Menu(sortOpen, { sortOpen = false }, Sort.entries.map { sort ->
                    sort.label to { viewModel.updateFilters(filters.copy(sort = sort)) }
                })
            }
        }

        if (panelOpen) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = GUTTER),
                Arrangement.spacedBy(16.dp)
            ) {
                Rule()
                Column {
                    SectionTitle("Severity")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        SEVERITIES.forEach { severity ->
                            val on = severity in filters.severity
                            Option(severityLabel(severity), selected = on, mark = severityColor(severity)) {
                                viewModel.updateFilters(
                                    filters.copy(severity = if (on) filters.severity - severity else filters.severity + severity)
                                )
                            }
                        }
                    }
                }
                Column {
                    SectionTitle("Published")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Range.entries.forEach { range ->
                            Option(range.label, selected = filters.range == range) { viewModel.updateFilters(filters.copy(range = range)) }
                        }
                    }
                }
                Column {
                    SectionTitle("Source")
                    Box {
                        Option(filters.source.ifEmpty { "All sources" }, selected = false) { sourceOpen = true }
                        Menu(sourceOpen, { sourceOpen = false }, (listOf("") + sources).map { source ->
                            source.ifEmpty { "All sources" } to { viewModel.updateFilters(filters.copy(source = source)) }
                        })
                    }
                }
                if (filters.active > 0 || filters.q.isNotEmpty()) {
                    BracketButton("Clear all") { viewModel.updateFilters(Filters(view = filters.view, sort = filters.sort)) }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemRow(
    item: FeedItem,
    index: Int,
    now: Long,
    likes: Int,
    comments: Int,
    liked: Boolean,
    onOpen: () -> Unit,
    onLike: () -> Unit
) {
    val palette = LocalPalette.current
    val headline = hasHeadline(item)
    Column(Modifier.fillMaxWidth().padding(horizontal = GUTTER)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClickLabel = "Open", onClick = onOpen).padding(top = 14.dp, bottom = 6.dp),
            Arrangement.spacedBy(7.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label((index + 1).toString().padStart(3, '0'), Modifier.width(40.dp), color = palette.faint, maxLines = 1)
                Label(reference(item), maxLines = 1)
                Label(subReference(item), Modifier.weight(1f).padding(horizontal = 10.dp), color = palette.faint, maxLines = 1)
                Label(shortAge(item.date, now), color = palette.dim, maxLines = 1)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Body(
                    if (headline) item.title else item.summary,
                    size = 16.sp,
                    weight = FontWeight.Medium,
                    lineHeight = 1.28.em,
                    letterSpacing = (-0.014).em,
                    maxLines = 2
                )
                if (headline && item.summary.isNotEmpty()) Body(item.summary, color = palette.dim, size = 13.5.sp, maxLines = 2)
            }
            if (item.severity != null || item.kev || item.ransomware) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    SeverityTag(item)
                    if (item.kev) Flag("Exploited", solid = true)
                    if (item.ransomware) Flag("Ransomware", solid = false)
                }
            }
        }
        Row(Modifier.padding(start = 28.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Row(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(onClickLabel = if (liked) "Remove like" else "Like", onClick = onLike)
                    .semantics { contentDescription = if (liked) "Liked, $likes likes" else "$likes likes" }
                    .padding(horizontal = 12.dp),
                Arrangement.spacedBy(5.dp),
                Alignment.CenterVertically
            ) {
                val color = if (liked) palette.critical else palette.faint
                if (likes > 0) Label(likes.toString(), color = color)
                HeartIcon(liked, color)
            }
            if (comments > 0) {
                Row(
                    Modifier.semantics { contentDescription = "$comments comments" },
                    Arrangement.spacedBy(5.dp),
                    Alignment.CenterVertically
                ) {
                    Label(comments.toString(), color = palette.faint)
                    CommentIcon(palette.faint)
                }
            }
        }
        Rule()
    }
}

@Composable
private fun Loading(warming: Boolean) {
    val palette = LocalPalette.current
    Column(Modifier.padding(horizontal = GUTTER, vertical = 28.dp), Arrangement.spacedBy(12.dp)) {
        Logo(Modifier.size(44.dp), flap = true)
        Label(if (warming) "Collecting the first batch of data from the sources" else "Loading the index", color = palette.faint)
        listOf(0.62f, 0.8f, 0.48f, 0.71f, 0.55f, 0.84f).forEach { width ->
            Box(Modifier.padding(top = 12.dp).fillMaxWidth(width).height(9.dp).background(palette.rule))
        }
    }
}

@Composable
private fun EmptyView(viewModel: ThreatViewModel) {
    val filters = viewModel.filters
    when {
        filters.view == View.FOR_YOU && viewModel.topics.isEmpty() -> Empty(
            "Follow a few topics",
            "Choose the products and threats you care about, and this view will show only what mentions them.",
            "Choose topics"
        ) { viewModel.show(Modal.TOPICS) }

        filters.view == View.LIKED && viewModel.liked.isEmpty() -> Empty("Nothing liked yet", "Use the heart on any item to keep it here.")

        viewModel.feed?.items.isNullOrEmpty() -> Empty(
            "No data yet",
            "None of the sources have answered so far. This usually clears up within a few minutes.",
            "Try again"
        ) { viewModel.loadFeed(true) }

        else -> Empty("No matches", "Nothing in the feed fits this search and these filters.", "Clear search and filters") {
            viewModel.updateFilters(Filters(view = filters.view))
        }
    }
}

@Composable
private fun Empty(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.padding(PaddingValues(horizontal = GUTTER, vertical = 56.dp))) {
        Logo(Modifier.size(56.dp))
        Heading(title, Modifier.padding(top = 18.dp, bottom = 12.dp), size = 34.sp)
        Body(text, color = LocalPalette.current.dim)
        if (action != null) {
            Spacer(Modifier.height(22.dp))
            BoxButton(action, primary = true, onClick = onAction)
        }
    }
}

@Composable
private fun Footer(pulse: Pulse) {
    val palette = LocalPalette.current
    Column(Modifier.padding(horizontal = GUTTER, vertical = 40.dp), Arrangement.spacedBy(8.dp)) {
        Rule(strong = true)
        Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Logo(Modifier.size(22.dp))
            Label("Threat Matrix")
        }
        pulse.infocon?.let { level ->
            Row {
                Label("SANS ISC threat level: ", color = palette.faint)
                Label(
                    level,
                    color = when (level) {
                        "green" -> palette.low
                        "yellow" -> palette.medium
                        "orange" -> palette.high
                        "red" -> palette.critical
                        else -> palette.ink
                    }
                )
            }
        }
        if (pulse.ports.isNotEmpty()) {
            Label("Most probed ports: " + pulse.ports.take(6).joinToString(" ") { it.port.toString() }, color = palette.faint)
        }
        Label(
            "Data: CISA KEV, NVD, CIRCL, GitHub Advisories, FIRST EPSS, ransomware.live, SANS ISC, public news feeds",
            color = palette.faint
        )
    }
}
