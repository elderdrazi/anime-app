package com.kumo.anime.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Bg
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.Mint
import com.kumo.anime.ui.theme.TextBody
import com.kumo.anime.ui.theme.TextDim
import com.kumo.anime.ui.theme.TextHi
import kotlinx.coroutines.launch

/** One stop on the tour: a picture, a headline and a couple of sentences. */
internal data class TourPage(val icon: ImageVector, val tint: Color, val title: String, val body: String)

/** Kept short on purpose: five stops, each one thing the app is for. */
internal val TourPages = listOf(
    TourPage(
        Icons.Outlined.Explore, Accent, "Find any anime or manga",
        "Discover has everything on AniList: what's popular, trending and airing now. Search forgives typos, and Describe it finds a show from what you remember of it.",
    ),
    TourPage(
        Icons.Outlined.Bookmarks, Color(0xFF85B7EB), "Keep your place",
        "Mark a show Want, Watching or Watched, then tick off episodes season by season. Kumo lets you know when a new episode airs.",
    ),
    TourPage(
        Icons.AutoMirrored.Outlined.MenuBook, Color(0xFFEFC36A), "Anime and manga",
        "The switch at the top flips the whole app between the two. Manga gets its own lists, ratings and chapter tracking.",
    ),
    TourPage(
        Icons.Outlined.Groups, Color(0xFFF0997B), "Better with friends",
        "Add friends by username to see their lists and how far along they are. Recommend a show, or agree on one to watch together.",
    ),
    TourPage(
        Icons.Outlined.EmojiEvents, Mint, "Make it yours",
        "Rate what you watch to build your top ten, earn levels and achievements, and try the trivia question of the day. Collectors can switch on Track what I own from the Profile tab.",
    ),
)

/**
 * The tour itself: swipe or tap Next, and leave at any point with Skip. It takes the whole screen,
 * so nothing behind it can be tapped by accident.
 */
@Composable
fun TourScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { TourPages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == TourPages.lastIndex
    // Back steps to the previous stop; from the first one it leaves the tour.
    BackHandler {
        if (pager.currentPage == 0) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage - 1) }
    }
    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "kumo", style = MaterialTheme.typography.titleLarge, color = Accent,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            // On the last stop the big button already leaves, so Skip steps aside.
            if (!last) TextButton(onClick = onDone) { Text("Skip", color = TextDim) }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
            val page = TourPages[i]
            // Scrolls if the text doesn't fit, on a small screen or with large text.
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 36.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(148.dp).clip(CircleShape).background(page.tint.copy(alpha = 0.10f))
                        .border(1.dp, page.tint.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(96.dp).clip(CircleShape).background(page.tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(page.icon, null, Modifier.size(46.dp), tint = page.tint)
                    }
                }
                Spacer(Modifier.height(36.dp))
                Text(page.title, style = MaterialTheme.typography.headlineSmall, color = TextHi, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(page.body, style = MaterialTheme.typography.bodyLarge, color = TextBody, textAlign = TextAlign.Center)
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(bottom = 20.dp).semantics { contentDescription = "Step ${pager.currentPage + 1} of ${TourPages.size}" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TourPages.indices.forEach { i ->
                val here = i == pager.currentPage
                val width by animateDpAsState(if (here) 22.dp else 7.dp, label = "dot")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(7.dp).width(width).clip(RoundedCornerShape(50))
                        .background(if (here) Accent else Hairline),
                )
            }
        }
        Button(
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 20.dp).height(52.dp),
        ) { Text(if (last) "Get started" else "Next") }
    }
}
