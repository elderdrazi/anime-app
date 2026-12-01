package com.kumo.anime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.kumo.anime.data.AniList
import com.kumo.anime.data.WatchLink
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Surface2
import com.kumo.anime.ui.theme.TextDim
import com.kumo.anime.ui.theme.TextHi

/**
 * The official services that carry a show ("Where to watch") or a manga ("Where to read"). Each
 * one opens that service's page for it. Shows nothing while loading or when AniList lists none.
 * [ids] is every season of the show, or the one manga.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WhereTo(title: String, key: Int, ids: List<Int>) {
    val links by produceState<List<WatchLink>?>(null, key, ids.size) {
        value = runCatching { AniList.links(key, ids) }.getOrNull()
    }
    val list = links?.takeIf { it.isNotEmpty() } ?: return
    val open = LocalUriHandler.current
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { link ->
                Row(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Surface2)
                        .clickable(onClickLabel = "Open ${link.site}") { runCatching { open.openUri(link.url) } }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(link.site, style = MaterialTheme.typography.labelLarge, color = TextHi)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(14.dp), tint = Accent)
                }
            }
        }
        Text(
            "Official services listed by AniList. What's available depends on your country.",
            style = MaterialTheme.typography.labelSmall, color = TextDim,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
