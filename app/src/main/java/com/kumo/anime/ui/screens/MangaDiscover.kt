package com.kumo.anime.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kumo.anime.Graph
import com.kumo.anime.data.AniList
import com.kumo.anime.data.FAVORITE_FROM
import com.kumo.anime.data.FILTERS
import com.kumo.anime.data.Filter
import com.kumo.anime.data.Kind
import com.kumo.anime.data.MANGA_TYPES
import com.kumo.anime.data.Manga
import com.kumo.anime.data.MangaSort
import com.kumo.anime.data.MangaType
import com.kumo.anime.data.Session
import com.kumo.anime.data.WatchStatus
import com.kumo.anime.data.friendFavorites
import com.kumo.anime.data.label
import com.kumo.anime.ui.AnimeCard
import com.kumo.anime.ui.Pill
import com.kumo.anime.ui.ScreenTitle
import com.kumo.anime.ui.SearchField
import com.kumo.anime.ui.theme.TextDim
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MangaDiscoverState(
    val query: String = "",
    val sort: MangaSort = MangaSort.POPULAR,
    val filter: Filter? = null,
    /** Manga, manhwa, manhua or light novels only; null for everything. */
    val type: MangaType? = null,
    /** When set, the grid shows your own list for that status instead of the catalogue. */
    val mine: WatchStatus? = null,
    val favorites: Boolean = false,
    val items: List<Manga> = emptyList(),
    /** True when nothing matched the search as typed and [items] are the nearest titles instead. */
    val close: Boolean = false,
    val loading: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
)

class MangaDiscoverViewModel : ViewModel() {
    private val _state = MutableStateFlow(MangaDiscoverState())
    val state = _state.asStateFlow()
    private var page = 0
    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var lastReselect = 0

    init { reload() }

    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            reload()
        }
    }

    fun setSort(s: MangaSort) {
        if (s == _state.value.sort) return
        _state.update { it.copy(sort = s) }
        reload()
    }

    fun setFilter(f: Filter?) {
        val old = _state.value
        _state.update { it.copy(filter = f, mine = null, favorites = false) }
        if (f != old.filter) reload()
    }

    fun setType(t: MangaType?) {
        if (t == _state.value.type) return
        _state.update { it.copy(type = t) }
        reload()
    }

    fun setMine(status: WatchStatus?) = _state.update { it.copy(mine = status, favorites = false) }

    fun setFavorites(on: Boolean) = _state.update { it.copy(favorites = on, mine = null) }

    /** The Discover tab was tapped while already showing: fresh results, back at the top. */
    fun reselect(token: Int): Boolean {
        if (token == lastReselect) return false
        lastReselect = token
        Graph.social.refreshFriendRatings()
        reload()
        return true
    }

    fun reload() {
        loadJob?.cancel()
        page = 0
        _state.update { it.copy(items = emptyList(), close = false, endReached = false, error = null, loading = false) }
        loadMore()
    }

    fun loadMore() {
        val s = _state.value
        if (loadJob?.isActive == true || s.endReached) return
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                // One quiet retry covers the phone's network waking up.
                val result = try {
                    AniList.browseManga(page + 1, s.sort, s.filter, s.type, s.query)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    delay(1500)
                    AniList.browseManga(page + 1, s.sort, s.filter, s.type, s.query)
                }
                page++
                _state.update { st ->
                    st.copy(
                        items = (st.items + result.items).distinctBy { it.id }, close = st.close || result.close,
                        endReached = !result.hasNext, loading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Something went wrong") }
            }
        }
    }
}

/** The manga half of Discover: the whole AniList manga catalogue, your own reading lists and what friends rate. */
@Composable
fun MangaDiscoverScreen(onOpen: (Int) -> Unit, reselected: Int = 0, vm: MangaDiscoverViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val mine by Graph.social.myManga.collectAsStateWithLifecycle()
    val statusById = remember(mine) { mine.associate { it.animeId to it.status } }
    val session by Graph.social.session.collectAsStateWithLifecycle()
    val signedIn = session is Session.Ready
    val friends by Graph.social.friends.collectAsStateWithLifecycle()
    val picks by Graph.social.friendMangaRatings.collectAsStateWithLifecycle()
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val toTop: () -> Unit = { scope.launch { grid.scrollToItem(0) } }
    LaunchedEffect(reselected) { if (vm.reselect(reselected)) grid.scrollToItem(0) }
    val browsing = s.mine == null && !s.favorites

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenTitle("Discover")
        SearchField(
            value = s.query,
            onValueChange = { vm.setQuery(it); toTop() },
            placeholder = "Search manga, manhwa, light novels",
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            state = grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.query.isBlank() && browsing) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(MangaSort.entries) { sort ->
                                Pill(sort.label, s.sort == sort, { vm.setSort(sort); toTop() }, outlined = false)
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { Pill("All", s.filter == null && browsing, { vm.setFilter(null); toTop() }) }
                        if (signedIn) {
                            items(ListTabs) { st ->
                                Pill(st.label(Kind.MANGA), s.mine == st, { vm.setMine(if (s.mine == st) null else st); toTop() })
                            }
                            item { Pill("Friends' favorites", s.favorites, { vm.setFavorites(!s.favorites); toTop() }) }
                        }
                        items(FILTERS) { f -> Pill(f.label, browsing && s.filter == f, { vm.setFilter(f); toTop() }) }
                    }
                    // Where it's from: Japanese manga, Korean manhwa, Chinese manhua, or light novels.
                    if (browsing) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { Pill("Any type", s.type == null, { vm.setType(null); toTop() }) }
                            items(MANGA_TYPES) { t -> Pill(t.label, s.type == t, { vm.setType(if (s.type == t) null else t); toTop() }) }
                        }
                    }
                }
            }
            if (s.mine != null) {
                val list = mine.filter { it.status == s.mine && it.title.contains(s.query.trim(), ignoreCase = true) }
                    .sortedByDescending { it.updatedAt }
                items(list, key = { it.animeId }) { e ->
                    AnimeCard(
                        title = e.title,
                        cover = e.cover,
                        caption = entryCaption(e),
                        progress = if (e.status == WatchStatus.WATCHING && e.total != null && e.total > 0) e.progress / e.total.toFloat() else null,
                        onClick = { onOpen(e.animeId) },
                    )
                }
                if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Note(if (s.query.isBlank()) "Nothing on this list yet" else "Nothing on this list matches that")
                }
                return@LazyVerticalGrid
            }
            if (s.favorites) {
                val list = friendFavorites(picks.values, mine).filter { it.title.contains(s.query.trim(), ignoreCase = true) }
                items(list, key = { it.animeId }) { p ->
                    AnimeCard(
                        title = p.title,
                        cover = p.cover,
                        status = statusById[p.animeId],
                        caption = if (p.count == 1) "★ ${p.average} · @${p.names.first()}" else "★ ${p.average} avg · ${p.count} friends",
                        onClick = { onOpen(p.animeId) },
                    )
                }
                if (list.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Note(
                        when {
                            s.query.isNotBlank() -> "None of your friends' favorites match that"
                            friends.isEmpty() -> "Add friends to see the manga they rate highly."
                            else -> "None of your friends have rated a manga $FAVORITE_FROM or higher yet."
                        },
                    )
                }
                return@LazyVerticalGrid
            }
            if (s.close) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Nothing is spelled quite like that. These are the closest.",
                        color = TextDim, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            itemsIndexed(s.items, key = { _, m -> m.id }) { i, m ->
                if (i >= s.items.size - 15) LaunchedEffect(s.items.size) { vm.loadMore() }
                // Say what it is when it isn't plain manga, since that's what people filter on.
                val tail = if (m.type != "Manga") m.type else m.year?.toString() ?: m.statusLabel
                AnimeCard(
                    title = m.title,
                    cover = m.cover,
                    tint = m.color,
                    status = statusById[m.id],
                    friends = picks[m.id]?.average,
                    caption = listOfNotNull(m.score?.let { "$it%" }, tail).joinToString(" · ").ifEmpty { null },
                    onClick = { onOpen(m.id) },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    when {
                        s.loading -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        s.error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(s.error!!, color = TextDim, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            TextButton(onClick = { vm.loadMore() }) { Text("Try again") }
                        }
                        s.endReached && s.items.isEmpty() ->
                            Text("Nothing matches that", color = TextDim, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = TextDim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
