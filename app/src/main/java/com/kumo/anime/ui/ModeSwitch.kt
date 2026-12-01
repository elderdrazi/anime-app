package com.kumo.anime.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Section
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.OnAccent
import com.kumo.anime.ui.theme.Surface1
import com.kumo.anime.ui.theme.TextDim

/**
 * The slider at the top that flips the whole app between its anime half and its manga half.
 * Tap a side, or drag across it.
 */
@Composable
fun ModeSwitch(modifier: Modifier = Modifier) {
    val kind by Section.kind.collectAsStateWithLifecycle()
    val width = 216.dp
    val shape = RoundedCornerShape(50)
    val thumb by animateDpAsState(if (kind == Kind.ANIME) 0.dp else width / 2, spring(dampingRatio = 0.8f, stiffness = 500f), label = "mode")
    Box(
        modifier.width(width).height(38.dp).clip(shape).background(Surface1).border(1.dp, Hairline, shape)
            .pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(onDragStart = { moved = 0f }) { _, dx ->
                    moved += dx
                    if (moved > 24f) Section.set(Kind.MANGA) else if (moved < -24f) Section.set(Kind.ANIME)
                }
            },
    ) {
        Box(Modifier.offset(x = thumb).width(width / 2).fillMaxHeight().padding(3.dp).clip(shape).background(Accent))
        Row(Modifier.fillMaxSize()) {
            Kind.entries.forEach { k ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab,
                    ) { Section.set(k) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        k.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (kind == k) OnAccent else TextDim,
                    )
                }
            }
        }
    }
}
