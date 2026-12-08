package com.kumo.anime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Section
import com.kumo.anime.data.label
import com.kumo.anime.ui.ModeSwitch
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.kumo.anime.ui.theme.Bg
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kumo.anime.Graph
import com.kumo.anime.data.Entry
import com.kumo.anime.data.Profile
import com.kumo.anime.data.WatchStatus
import com.kumo.anime.data.topRated
import com.kumo.anime.ui.AnimeCard
import com.kumo.anime.ui.Avatar
import com.kumo.anime.ui.LocalSnackbar
import com.kumo.anime.ui.theme.TextDim
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    uid: String, onBack: () -> Unit, onOpen: (Int) -> Unit, onAchievements: (String) -> Unit, onOpenManga: (Int) -> Unit = {},
) {
    val social = Graph.social
    val profile by produceState<Profile?>(null, uid) { value = runCatching { social.profile(uid) }.getOrNull() }
    // Their anime and manga arrive together; the switch at the top picks which half is showing.
    val kind by Section.kind.collectAsStateWithLifecycle()
    val everything by remember(uid) { social.entriesOf(uid) }.collectAsStateWithLifecycle(emptyList())
    val entries = remember(everything, kind) { everything.filter { it.kind == kind } }
    val myAnime by social.myEntries.collectAsStateWithLifecycle()
    val myManga by social.myManga.collectAsStateWithLifecycle()
    val mine = if (kind == Kind.MANGA) myManga else myAnime
    val open = if (kind == Kind.MANGA) onOpenManga else onOpen
    val friends by social.friends.collectAsStateWithLifecycle()
    val isMe = uid == social.myUid
    val isFriend = friends.any { it.uid == uid }
    val blockedPeople by social.blocked.collectAsStateWithLifecycle()
    val isBlocked = uid in blockedPeople
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var blocking by remember { mutableStateOf(false) }
    var requested by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current

    val myPlanned = mine.filter { it.status == WatchStatus.PLANNED }.map { it.animeId }.toSet()
    val bothWant = entries.filter { it.status == WatchStatus.PLANNED && it.animeId in myPlanned }
    val myById = mine.associateBy { it.animeId }
    val top = remember(entries) { topRated(entries, Int.MAX_VALUE) }
    val bothWatching = entries.filter { it.status == WatchStatus.WATCHING && myById[it.animeId]?.status == WatchStatus.WATCHING }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Box(Modifier.weight(1f).padding(top = 5.dp), contentAlignment = Alignment.Center) { ModeSwitch() }
            val p = profile
            // Keeps the switch centred when there's no menu on the right.
            if (isMe || p == null || social.myUid == null) Spacer(Modifier.width(48.dp))
            if (!isMe && p != null && social.myUid != null) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Report") }, onClick = { menu = false; reporting = true })
                        DropdownMenuItem(
                            text = { Text(if (isBlocked) "Unblock" else "Block") },
                            onClick = {
                                menu = false
                                if (isBlocked) scope.launch { runCatching { social.unblock(uid) } } else blocking = true
                            },
                        )
                    }
                }
            }
        }
        if (isBlocked) {
            Text(
                "You've blocked this person. They can't see your list or send you anything.",
                style = MaterialTheme.typography.bodySmall, color = TextDim,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                // The art of their favourite shows as a cover photo, with their picture overlapping its lower edge.
                val covered = top.isNotEmpty()
                Box(Modifier.fillMaxWidth()) {
                if (covered) CoverPhoto(top, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)))
                Column(
                    Modifier.fillMaxWidth().padding(top = if (covered) 104.dp else 0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val name = profile?.username ?: ""
                    Box(if (covered) Modifier.clip(CircleShape).background(Bg).padding(4.dp) else Modifier) {
                        Avatar(name.ifEmpty { "?" }, uid, 76.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(if (name.isEmpty()) "" else "@$name", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${entries.count { it.status == WatchStatus.WATCHED }} ${WatchStatus.WATCHED.label(kind).lowercase()} · " +
                            "${entries.count { it.status == WatchStatus.PLANNED }} ${WatchStatus.PLANNED.label(kind).lowercase()}",
                        style = MaterialTheme.typography.bodySmall, color = TextDim,
                    )
                    Spacer(Modifier.height(14.dp))
                    val p = profile
                    if (!isMe && !isFriend && !isBlocked && p != null && social.myUid != null) {
                        if (requested) {
                            OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(12.dp)) { Text("Request sent") }
                        } else {
                            Button(
                                onClick = {
                                    scope.launch {
                                        runCatching { social.sendFriendRequest(p) }
                                            .onSuccess { requested = true }
                                            .onFailure { snackbar.showSnackbar("Couldn't send the request") }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                            ) { Text("Add friend") }
                        }
                    }
                }
                }
            }
            // Level and achievements, as last saved by their phone. Older versions of the app save none.
            profile?.let { p ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LevelCard(p.xp, p.unlocked.size, onClick = { onAchievements(uid) })
                }
                if (p.unlocked.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { LatestBadges(p.unlocked) { onAchievements(uid) } }
                }
                if (p.trivia.played > 0) {
                    item(span = { GridItemSpan(maxLineSpan) }) { TriviaScoreCard(p.trivia) }
                }
            }
            if (top.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    TopTen(top, open, "Ratings  ·  ${top.size}")
                }
            }
            if (!isMe && bothWatching.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SharedRow(if (kind == Kind.MANGA) "You're both reading" else "You're both watching", bothWatching, open) { theirs ->
                        val my = myById[theirs.animeId]?.progress ?: 0
                        when {
                            my > theirs.progress -> "You're ${my - theirs.progress} ahead"
                            my < theirs.progress -> "${theirs.progress - my} ahead of you"
                            else -> "Neck and neck"
                        }
                    }
                }
            }
            if (!isMe && bothWant.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SharedRow(if (kind == Kind.MANGA) "You both want to read" else "You both want to watch", bothWant, open) { null }
                }
            }
            entryTabs(
                entries, tab, { tab = it }, open, emptyTitle = { "Nothing here yet" },
                emptyBody = if (kind == Kind.MANGA) "When they add manga, it'll appear here." else "When they add shows, they'll appear here.",
                kind = kind,
            )
        }
    }

    val target = profile
    if (reporting && target != null) {
        ReportDialog(
            target,
            onDismiss = { reporting = false },
            onSent = {
                reporting = false
                scope.launch { snackbar.showSnackbar("Report sent. Thank you.") }
            },
        )
    }
    if (blocking && target != null) {
        AlertDialog(
            onDismissRequest = { blocking = false },
            title = { Text("Block @${target.username}?") },
            text = {
                Text("They come off your friends list, can't see your list, and nothing they send will reach you. They aren't told. You can unblock them from your Profile tab.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        blocking = false
                        scope.launch {
                            runCatching { social.block(target) }
                                .onSuccess { snackbar.showSnackbar("Blocked @${target.username}.") }
                                .onFailure { snackbar.showSnackbar("Couldn't block them. Check your connection and try again.") }
                        }
                    },
                ) { Text("Block") }
            },
            dismissButton = { TextButton(onClick = { blocking = false }) { Text("Cancel") } },
        )
    }
}

private val REPORT_REASONS = listOf("Inappropriate picture", "Offensive username", "Harassment or spam", "Something else")

/** Sends a report about someone to the people who run Kumo, and offers to block them as well. */
@Composable
private fun ReportDialog(target: Profile, onDismiss: () -> Unit, onSent: () -> Unit) {
    var reason by remember { mutableStateOf(REPORT_REASONS.first()) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Report @${target.username}") },
        text = {
            Column {
                REPORT_REASONS.forEach { r ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { reason = r },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = reason == r, onClick = { reason = r })
                        Text(r, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    label = { Text("Anything to add? (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    error ?: "Reports are reviewed by the people who run Kumo. The person isn't told who reported them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error else TextDim,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (busy) return@TextButton
                    busy = true
                    scope.launch {
                        runCatching { Graph.social.report(target, reason, note) }
                            .onSuccess { onSent() }
                            .onFailure { error = "Couldn't send the report. Check your connection and try again."; busy = false }
                    }
                },
            ) { Text("Send report") }
        },
        dismissButton = { TextButton(onClick = { if (!busy) onDismiss() }) { Text("Cancel") } },
    )
}

@Composable
private fun SharedRow(title: String, items: List<Entry>, onOpen: (Int) -> Unit, caption: (Entry) -> String?) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 10.dp)) {
            items(items, key = { it.animeId }) { e ->
                AnimeCard(e.title, e.cover, { onOpen(e.animeId) }, Modifier.width(100.dp), caption = caption(e))
            }
        }
    }
}
