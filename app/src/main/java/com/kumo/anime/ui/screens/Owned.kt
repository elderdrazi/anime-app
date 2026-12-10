package com.kumo.anime.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kumo.anime.Graph
import com.kumo.anime.data.Format
import com.kumo.anime.data.Kind
import com.kumo.anime.data.Owned
import com.kumo.anime.data.Ownership
import com.kumo.anime.ui.Pill
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.TextBody
import com.kumo.anime.ui.theme.TextDim

/** Whether "Track what I own" is on for the person using the app right now. */
@Composable
fun trackingOwned(): Boolean {
    val choice by Ownership.choice.collectAsStateWithLifecycle()
    val owned by Graph.social.owned.collectAsStateWithLifecycle()
    return Ownership.isOn(choice, owned.size)
}

/**
 * On a show's or manga's page while tracking is on: "Own it" until you've saved a copy, then what
 * it's on. Tapping opens the formats and your note either way.
 */
@Composable
internal fun OwnRow(copy: Owned?, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(shape).border(1.dp, Hairline, shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Inventory2, null, Modifier.size(18.dp), tint = if (copy != null) Accent else TextDim)
        Spacer(Modifier.width(10.dp))
        Text(
            if (copy != null) "You own it" else "Do you own it?",
            style = MaterialTheme.typography.labelLarge, color = TextBody,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            copy?.summary ?: "Own it",
            style = MaterialTheme.typography.labelLarge, color = Accent,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
        )
    }
}

/**
 * Pick what your copy is on (more than one is fine: the DVD and the Blu-ray) and add a note.
 * [onSave] gets the formats and the note; [onRemove] takes it off your shelf.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OwnDialog(
    kind: Kind, title: String, current: Owned?,
    onDismiss: () -> Unit, onSave: (List<Format>, String) -> Unit, onRemove: () -> Unit,
) {
    var picked by remember { mutableStateOf(current?.formats?.toSet() ?: emptySet()) }
    var note by remember { mutableStateOf(current?.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (current != null) "Your copy" else "Own it") },
        text = {
            Column {
                Text(
                    title, style = MaterialTheme.typography.bodyMedium, color = TextDim,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                Text("What's it on?", style = MaterialTheme.typography.labelMedium, color = TextDim)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Format.choicesFor(kind).forEach { f ->
                        Pill(f.label, f in picked, { picked = if (f in picked) picked - f else picked + f })
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(Owned.NOTE_MAX) },
                    label = { Text("Notes (optional)") },
                    placeholder = {
                        Text(if (kind == Kind.MANGA) "Volumes 1 to 12, box set…" else "Season 1 box set, lent to Sam…")
                    },
                    supportingText = {
                        Text(
                            if (note.length > Owned.NOTE_MAX - 100) "${note.length} / ${Owned.NOTE_MAX}" else "Only you can see what you own and your notes.",
                        )
                    },
                    minLines = 2,
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Hairline),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            // Nothing to save until at least one format is picked.
            TextButton(onClick = { onSave(Owned.cleanFormats(kind, picked), note) }, enabled = picked.isNotEmpty()) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
