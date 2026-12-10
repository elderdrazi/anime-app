package com.kumo.anime.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.kumo.anime.Graph
import com.kumo.anime.data.AniList
import com.kumo.anime.data.FriendEntry
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Manga
import com.kumo.anime.data.Session
import com.kumo.anime.data.WatchStatus
import com.kumo.anime.data.label
import com.kumo.anime.ui.Avatar
import com.kumo.anime.ui.Card
import com.kumo.anime.ui.Cover
import com.kumo.anime.ui.EmptyState
import com.kumo.anime.ui.LocalSnackbar
import com.kumo.anime.ui.ProgressBar
import com.kumo.anime.ui.parseHex
import com.kumo.anime.ui.statusColor
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Bg
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.Surface2
import com.kumo.anime.ui.theme.TextBody
import com.kumo.anime.ui.theme.TextDim
import com.kumo.anime.ui.theme.personColor
import kotlinx.coroutines.launch

/** A manga's page: what it is, your chapter, your rating, and what your friends are doing with it. */
@Composable
fun MangaDetailScreen(id: Int, onBack: () -> Unit, onOpenUser: (String) -> Unit) {
    var manga by remember(id) { mutableStateOf(AniList.cachedManga(id)) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(id, attempt) {
        if (manga?.full != true) {
            runCatching { AniList.manga(id) }
                .onSuccess { manga = it }
                .onFailure { if (manga == null) error = it.message }
        }
    }
    Box(Modifier.fillMaxSize()) {
        when {
            manga != null -> MangaContent(manga!!, onOpenUser)
            error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState("Couldn't load this one", error!!) {
                    Button(onClick = { error = null; attempt++ }) { Text("Try again") }
                }
            }
            else -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), strokeWidth = 2.dp)
        }
        Box(
            Modifier.statusBarsPadding().padding(8.dp).size(40.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MangaContent(manga: Manga, onOpenUser: (String) -> Unit) {
    val social = Graph.social
    val session by social.session.collectAsStateWithLifecycle()
    val signedIn = session is Session.Ready
    val mine by social.myManga.collectAsStateWithLifecycle()
    val entry = remember(mine, manga.id) { mine.firstOrNull { it.animeId == manga.id } }
    val friends by social.friends.collectAsStateWithLifecycle()
    var friendEntries by remember { mutableStateOf<List<FriendEntry>>(emptyList()) }
    LaunchedEffect(friends, manga.id) {
        if (signedIn && friends.isNotEmpty()) friendEntries = runCatching { social.friendMangaEntries(manga.id) }.getOrDefault(emptyList())
    }
    val picks by social.friendMangaRatings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    var sheet by remember { mutableStateOf<SendKind?>(null) }
    var settingChapter by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var rating by remember { mutableStateOf(false) }
    val tracking = trackingOwned()
    val shelf by social.owned.collectAsStateWithLifecycle()
    val copy = remember(shelf, manga.id) { shelf.firstOrNull { it.kind == Kind.MANGA && it.id == manga.id } }
    var owning by remember { mutableStateOf(false) }

    fun act(block: suspend () -> Unit) {
        if (!signedIn) {
            scope.launch { snackbar.showSnackbar("Set up sign-in to save your list") }
            return
        }
        scope.launch { runCatching { block() }.onFailure { snackbar.showSnackbar("Couldn't save. Check your connection.") } }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
        Box(Modifier.fillMaxWidth().height(300.dp)) {
            AsyncImage(
                model = manga.banner ?: manga.cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(230.dp)
                    .background(parseHex(manga.color)?.copy(alpha = 0.4f) ?: Surface2),
            )
            Box(Modifier.fillMaxWidth().height(230.dp).background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Bg)))
            Box(
                Modifier.fillMaxWidth().height(110.dp)
                    .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent)),
            )
            Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                Cover(manga.cover, Modifier.width(112.dp).height(168.dp).border(2.dp, Bg, RoundedCornerShape(12.dp)), manga.color)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.padding(bottom = 4.dp)) {
                    Text(manga.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    // The original-language title, or the romanised one when the main title is the English one.
                    val other = manga.nativeTitle ?: manga.romaji?.takeIf { it != manga.title }
                    if (other != null) Text(other, style = MaterialTheme.typography.bodySmall, color = TextDim, maxLines = 1)
                    Spacer(Modifier.height(4.dp))
                    Text(manga.meta, style = MaterialTheme.typography.bodySmall, color = TextDim)
                    val extra = listOfNotNull(
                        manga.score?.let { "$it% rating" },
                        manga.volumes?.let { if (it == 1) "1 volume" else "$it volumes" },
                        manga.author,
                    ).joinToString(" · ")
                    if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodySmall, color = TextDim, maxLines = 2)
                    picks[manga.id]?.let { p ->
                        Text(
                            if (p.count == 1) "@${p.names.first()} rates it ${p.average}" else "Friends rate it ${p.average} · ${p.count} ratings",
                            style = MaterialTheme.typography.bodySmall, color = Accent, maxLines = 1,
                        )
                    }
                }
            }
        }

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatchStatus.entries.forEach { st ->
                    StatusChoice(st, entry?.status == st, Modifier.weight(1f), Kind.MANGA) {
                        act { social.setMangaStatus(manga, if (entry?.status == st) null else st) }
                    }
                }
            }

            if (entry != null && entry.status != WatchStatus.PLANNED) RatingRow(entry.rating) { rating = true }

            // With "Track what I own" on: whether there's a copy of this on your shelf.
            if (signedIn && tracking) OwnRow(copy) { owning = true }

            val reading = entry?.status == WatchStatus.WATCHING
            if (reading || friendEntries.any { it.entry.status != WatchStatus.PLANNED }) {
                ChapterTracker(
                    total = manga.chapters,
                    mine = entry?.progress?.takeIf { reading },
                    friends = friendEntries,
                    onStep = { d -> act { social.setMangaProgress(manga, ((entry?.progress ?: 0) + d).coerceAtLeast(0), friendEntries) } },
                    onSetExact = { settingChapter = true },
                    onOpenUser = onOpenUser,
                )
            } else if (friendEntries.isNotEmpty()) {
                Card {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        friendEntries.forEach { fe ->
                            Row(Modifier.fillMaxWidth().clickable { onOpenUser(fe.friend.uid) }, verticalAlignment = Alignment.CenterVertically) {
                                Avatar(fe.friend.username, fe.friend.uid, 28.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("@${fe.friend.username}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                Text(fe.entry.status.label(Kind.MANGA), style = MaterialTheme.typography.labelMedium, color = statusColor(fe.entry.status))
                            }
                        }
                    }
                }
            }

            WhereTo("Where to read", manga.id, listOf(manga.id))

            if (signedIn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SendKind.entries.forEach { kind ->
                        FilledTonalButton(
                            onClick = { sheet = kind },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Icon(kind.icon, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(kind.title(Kind.MANGA), maxLines = 1)
                        }
                    }
                }
            }

            if (manga.genres.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    manga.genres.forEach { g ->
                        Text(
                            g,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDim,
                            modifier = Modifier.border(1.dp, Hairline, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            if (!manga.description.isNullOrBlank()) {
                Column(Modifier.animateContentSize().clickable { expanded = !expanded }) {
                    Text("Synopsis", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        manga.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextBody,
                        maxLines = if (expanded) Int.MAX_VALUE else 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (expanded) "Show less" else "Read more",
                        style = MaterialTheme.typography.labelLarge,
                        color = Accent,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }

    sheet?.let { kind ->
        SendSheet(kind, Kind.MANGA, manga.title, friendEntries, onDismiss = { sheet = null }) { friend, note ->
            if (kind == SendKind.TOGETHER) social.suggestManga(friend, manga, note) else social.recommendManga(friend, manga, note)
        }
    }
    if (rating) {
        RatingDialog(
            current = entry?.rating,
            onDismiss = { rating = false },
            onSet = { value -> rating = false; act { social.setMangaRating(manga, value) } },
        )
    }
    if (owning) {
        OwnDialog(
            Kind.MANGA, manga.title, copy,
            onDismiss = { owning = false },
            onSave = { formats, note ->
                owning = false
                act { social.setOwned(Kind.MANGA, manga.id, manga.title, manga.cover, formats, note) }
            },
            onRemove = { owning = false; act { social.removeOwned(Kind.MANGA, manga.id) } },
        )
    }
    if (settingChapter) {
        SetEpisodeDialog(
            title = "Which chapter are you on?",
            current = entry?.progress?.takeIf { it > 0 } ?: 1,
            total = manga.chapters,
            onDismiss = { settingChapter = false },
            onSet = { ch -> settingChapter = false; act { social.setMangaProgress(manga, ch, friendEntries) } },
        )
    }
}

/**
 * Your chapter with step buttons, and how far each friend has got. While a series is still coming
 * out there's no last chapter, so the bars are scaled against whoever is furthest along.
 */
@Composable
private fun ChapterTracker(
    total: Int?,
    /** Your chapter, or null when you aren't reading it yourself. */
    mine: Int?,
    friends: List<FriendEntry>,
    onStep: (Int) -> Unit,
    onSetExact: () -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val scaleMax = (total ?: (listOfNotNull(mine) + friends.map { it.entry.progress }).maxOrNull() ?: 1).coerceAtLeast(1)
    Card {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (mine != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable(onClick = onSetExact), verticalAlignment = Alignment.Bottom) {
                        Text("Chapter $mine", style = MaterialTheme.typography.titleMedium)
                        if (total != null) Text("  / $total", style = MaterialTheme.typography.bodyMedium, color = TextDim)
                    }
                    StepButton(Icons.Outlined.Remove, "Previous chapter") { onStep(-1) }
                    Spacer(Modifier.width(8.dp))
                    StepButton(Icons.Outlined.Add, "Next chapter", primary = true) { onStep(1) }
                }
                ProgressBar(mine / scaleMax.toFloat())
            }
            val reading = friends.filter { it.entry.status != WatchStatus.PLANNED }
            if (reading.isNotEmpty()) {
                Text("Friends", style = MaterialTheme.typography.labelMedium, color = TextDim)
                reading.sortedByDescending { it.entry.progress }.forEach { fe ->
                    val done = fe.entry.status == WatchStatus.WATCHED
                    val ch = if (done) total ?: fe.entry.progress else fe.entry.progress
                    Row(Modifier.fillMaxWidth().clickable { onOpenUser(fe.friend.uid) }, verticalAlignment = Alignment.CenterVertically) {
                        Avatar(fe.friend.username, fe.friend.uid, 26.dp)
                        Spacer(Modifier.width(10.dp))
                        ProgressBar(ch / scaleMax.toFloat(), Modifier.weight(1f), color = personColor(fe.friend.uid).first)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (done) "done" else "ch $ch",
                            style = MaterialTheme.typography.labelMedium, color = TextDim, maxLines = 1,
                            modifier = Modifier.width(52.dp),
                        )
                    }
                }
            }
        }
    }
}
