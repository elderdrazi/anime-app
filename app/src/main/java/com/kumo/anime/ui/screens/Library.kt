package com.kumo.anime.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kumo.anime.Graph
import com.kumo.anime.data.Entry
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Owned
import com.kumo.anime.data.Section
import com.kumo.anime.data.label
import com.kumo.anime.data.Session
import com.kumo.anime.data.Suggestion
import com.kumo.anime.data.WatchStatus
import com.kumo.anime.ui.AnimeCard
import com.kumo.anime.ui.EmptyState
import com.kumo.anime.ui.Pill
import com.kumo.anime.ui.ScreenTitle
import com.kumo.anime.ui.SetupNotice
import com.kumo.anime.ui.progressLabel
import com.kumo.anime.ui.shareProfile
import com.kumo.anime.ui.theme.TextDim

/** Tab order used on both your list and a friend's profile. */
val ListTabs = listOf(WatchStatus.WATCHING, WatchStatus.PLANNED, WatchStatus.WATCHED)

@Composable
fun LibraryScreen(onOpen: (Int) -> Unit, onOpenManga: (Int) -> Unit = {}) {
    val social = Graph.social
    val kind by Section.kind.collectAsStateWithLifecycle()
    if (kind == Kind.MANGA) {
        MangaLibrary(onOpenManga)
        return
    }
    val session by social.session.collectAsStateWithLifecycle()
    val me = (session as? Session.Ready)?.me
    if (me == null) {
        SetupNotice()
        return
    }
    val ctx = LocalContext.current
    val mine by social.myEntries.collectAsStateWithLifecycle()
    val suggestions by social.suggestions.collectAsStateWithLifecycle()
    val together = suggestions.filter { it.status == "accepted" && it.kind == Kind.ANIME }.sortedByDescending { it.createdAt }
    var tab by rememberSaveable { mutableIntStateOf(if (mine.any { it.status == WatchStatus.WATCHING }) 0 else 1) }
    val shelf = shelfOf(Kind.ANIME)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenTitle("My list") {
            IconButton(onClick = { shareProfile(ctx, me.username) }) { Icon(Icons.Outlined.Share, "Share your list") }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (together.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TogetherRow(together, me.uid, mine, onOpen)
                }
            }
            entryTabs(mine, tab, { tab = it }, onOpen, emptyTitle = { st ->
                when (st) {
                    WatchStatus.WATCHING -> "Nothing in progress"
                    WatchStatus.PLANNED -> "Start your watch list"
                    WatchStatus.WATCHED -> "Nothing finished yet"
                }
            }, emptyBody = "Find something in Discover and tap Want, Watching or Watched.", owned = shelf)
        }
    }
}

/** The manga half of My list: Reading, Want to read and Read. */
@Composable
private fun MangaLibrary(onOpen: (Int) -> Unit) {
    val social = Graph.social
    val session by social.session.collectAsStateWithLifecycle()
    val me = (session as? Session.Ready)?.me
    if (me == null) {
        SetupNotice()
        return
    }
    val ctx = LocalContext.current
    val mine by social.myManga.collectAsStateWithLifecycle()
    val suggestions by social.suggestions.collectAsStateWithLifecycle()
    val together = suggestions.filter { it.status == "accepted" && it.kind == Kind.MANGA }.sortedByDescending { it.createdAt }
    var tab by rememberSaveable { mutableIntStateOf(if (mine.any { it.status == WatchStatus.WATCHING }) 0 else 1) }
    val shelf = shelfOf(Kind.MANGA)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenTitle("My list") {
            IconButton(onClick = { shareProfile(ctx, me.username) }) { Icon(Icons.Outlined.Share, "Share your list") }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (together.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TogetherRow(together, me.uid, mine, onOpen, "Reading together", "Manga you and a friend agreed on")
                }
            }
            entryTabs(mine, tab, { tab = it }, onOpen, emptyTitle = { st ->
                when (st) {
                    WatchStatus.WATCHING -> "Nothing in progress"
                    WatchStatus.PLANNED -> "Start your reading list"
                    WatchStatus.WATCHED -> "Nothing finished yet"
                }
            }, emptyBody = "Find something in Discover and tap Want, Reading or Read.", kind = Kind.MANGA, owned = shelf)
        }
    }
}

/** Your copies of one kind, newest first, or null while "Track what I own" is off. */
@Composable
private fun shelfOf(kind: Kind): List<Owned>? {
    val all by Graph.social.owned.collectAsStateWithLifecycle()
    return if (trackingOwned()) all.filter { it.kind == kind } else null
}

/** Under a list card: where you are in a show you're watching, plus your rating if you gave one. */
fun entryCaption(e: Entry): String? {
    val place = when {
        e.kind == Kind.MANGA -> if (e.total != null) "Ch ${e.progress} / ${e.total}" else "Ch ${e.progress}"
        else -> e.label ?: progressLabel(e.progress, e.total)
    }
    val where = if (e.status == WatchStatus.WATCHING) place else null
    val rated = e.rating?.let { "★ $it" }
    // Where you are comes first, so it's the rating that gets cut off when space is tight.
    return listOfNotNull(where, rated).joinToString(" · ").ifEmpty { null }
}

/** Shared by My list and profiles: status pills plus the matching grid. */
@OptIn(ExperimentalLayoutApi::class)
fun LazyGridScope.entryTabs(
    entries: List<Entry>,
    tab: Int,
    onTab: (Int) -> Unit,
    onOpen: (Int) -> Unit,
    emptyTitle: (WatchStatus) -> String,
    emptyBody: String,
    kind: Kind = Kind.ANIME,
    /** Your own copies, for a fourth "Owned" tab. Null leaves the tab out: on other people's profiles, and with tracking off. */
    owned: List<Owned>? = null,
) {
    // The Owned tab can disappear while it's selected (tracking switched off); fall back to the first list.
    val onShelf = owned != null && tab == ListTabs.size
    val status = ListTabs.getOrElse(tab) { ListTabs.first() }
    item(span = { GridItemSpan(maxLineSpan) }) {
        val pills: @Composable () -> Unit = {
            ListTabs.forEachIndexed { i, st ->
                val n = entries.count { it.status == st }
                Pill("${st.label(kind)}  $n", !onShelf && status == st, { onTab(i) }, outlined = false)
            }
            if (owned != null) Pill("Owned  ${owned.size}", onShelf, { onTab(ListTabs.size) }, outlined = false)
        }
        if (owned != null) {
            // Four don't fit across a phone, and one hidden off the edge would never be found, so these wrap.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) { pills() }
        } else {
            // Scrolls sideways when the three don't fit, on narrow screens or with large text.
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState()),
            ) { pills() }
        }
    }
    if (onShelf) {
        if (owned.isNullOrEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    "Nothing on your shelf yet",
                    if (kind == Kind.MANGA) "Open a manga and tap Own it to add your copy." else "Open a show and tap Own it to add your copy.",
                )
            }
        }
        // What it's on goes under the cover; the note is a tap away on its page.
        items(owned.orEmpty(), key = { "own${it.id}" }) { o ->
            AnimeCard(title = o.title, cover = o.cover, onClick = { onOpen(o.id) }, caption = o.summary)
        }
        return
    }
    val shown = entries.filter { it.status == status }.sortedByDescending { it.updatedAt }
    if (shown.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) { EmptyState(emptyTitle(status), emptyBody) }
    }
    items(shown, key = { it.animeId }) { e ->
        AnimeCard(
            title = e.title,
            cover = e.cover,
            onClick = { onOpen(e.animeId) },
            caption = entryCaption(e),
            progress = if (e.status == WatchStatus.WATCHING && e.total != null && e.total > 0) e.progress / e.total.toFloat() else null,
        )
    }
}

@Composable
private fun TogetherRow(
    together: List<Suggestion>, myUid: String, mine: List<Entry>, onOpen: (Int) -> Unit,
    title: String = "Watching together", blurb: String = "Shows you and a friend agreed on",
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(blurb, style = MaterialTheme.typography.labelSmall, color = TextDim)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 10.dp)) {
            items(together, key = { it.id }) { s ->
                val e = mine.firstOrNull { it.animeId == s.animeId }
                AnimeCard(
                    title = s.title,
                    cover = s.cover,
                    onClick = { onOpen(s.animeId) },
                    caption = "with @${s.partnerName(myUid)}",
                    status = e?.status,
                    modifier = Modifier.width(100.dp),
                )
            }
        }
    }
}
