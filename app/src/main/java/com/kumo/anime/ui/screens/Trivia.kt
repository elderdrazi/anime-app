package com.kumo.anime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kumo.anime.Graph
import com.kumo.anime.data.Question
import com.kumo.anime.data.Trivia
import com.kumo.anime.data.TriviaScore
import com.kumo.anime.ui.Card
import com.kumo.anime.ui.LocalSnackbar
import com.kumo.anime.ui.theme.Accent
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.Mint
import com.kumo.anime.ui.theme.TextBody
import com.kumo.anime.ui.theme.TextDim
import com.kumo.anime.ui.theme.TextHi
import kotlinx.coroutines.launch

private fun tally(score: TriviaScore) = "${score.right} right out of ${score.played}"

/**
 * Your own trivia card: tap it for today's question. On Discover it's a nudge that goes away once
 * the day's question is answered ([untilAnswered]); on your profile it stays and carries your score.
 */
@Composable
fun TriviaCard(onOpen: (Int) -> Unit, modifier: Modifier = Modifier, untilAnswered: Boolean = false) {
    val record by Graph.social.record.collectAsStateWithLifecycle()
    var playing by rememberSaveable { mutableStateOf(false) }
    if (playing) TriviaDialog(onDismiss = { playing = false }, onOpen = onOpen)
    // Until your profile has arrived there's no telling whether today's is already answered.
    if (!record.loaded) return
    val score = record.trivia
    val today = Trivia.today()
    val answered = score.day == today
    if (untilAnswered && answered) return
    val run = score.runOn(today)
    TriviaRow(
        title = "Trivia of the day",
        line = when {
            untilAnswered || score.played == 0 -> "One anime question a day. Tap to answer."
            !answered -> "Today's question is waiting  ·  ${tally(score)}"
            run > 1 -> "${tally(score)}  ·  $run in a row"
            else -> tally(score)
        },
        score = score.right.takeIf { !untilAnswered },
        modifier = modifier,
        onClick = { playing = true },
    )
}

/** Someone else's trivia score, as it appears on their profile. Nothing until they've played. */
@Composable
fun TriviaScoreCard(score: TriviaScore, modifier: Modifier = Modifier) {
    if (score.played == 0) return
    TriviaRow(
        title = "Trivia",
        line = tally(score) + if (score.best > 1) "  ·  best run ${score.best}" else "",
        score = score.right,
        modifier = modifier,
        onClick = null,
    )
}

@Composable
private fun TriviaRow(title: String, line: String, score: Int?, modifier: Modifier, onClick: (() -> Unit)?) {
    Card(modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick) else Modifier)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Quiz, null, Modifier.size(20.dp), tint = Accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(line, style = MaterialTheme.typography.labelSmall, color = TextDim)
            }
            if (score != null) {
                Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$score", style = MaterialTheme.typography.titleLarge)
                    Text("score", style = MaterialTheme.typography.labelSmall, color = TextDim)
                }
            } else if (onClick != null) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = TextDim)
            }
        }
    }
}

/** Today's question. One answer counts; after that it shows which was right until tomorrow. */
@Composable
private fun TriviaDialog(onDismiss: () -> Unit, onOpen: (Int) -> Unit) {
    val social = Graph.social
    val record by social.record.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val day = remember { Trivia.today() }
    var attempt by remember { mutableIntStateOf(0) }
    val loaded by produceState<Result<Question>?>(null, attempt) {
        value = null
        value = runCatching { Trivia.question(day) }
    }
    val question = loaded?.getOrNull()
    // The choice just tapped shows at once, without waiting for it to be saved.
    var tapped by remember { mutableStateOf<Int?>(null) }
    val pick = tapped ?: record.trivia.pick.takeIf { record.trivia.day == day && it >= 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Trivia of the day") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val result = loaded
                when {
                    result == null -> Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                    question == null -> {
                        Text(
                            result.exceptionOrNull()?.message ?: "Today's question couldn't be loaded.",
                            style = MaterialTheme.typography.bodyMedium, color = TextBody,
                        )
                        TextButton(onClick = { attempt++ }) { Text("Try again") }
                    }
                    else -> {
                        Text(question.text, style = MaterialTheme.typography.bodyLarge, color = TextHi)
                        Spacer(Modifier.height(2.dp))
                        question.options.forEachIndexed { i, option ->
                            Choice(
                                text = option,
                                right = pick != null && i == question.answer,
                                wrong = pick == i && i != question.answer,
                                onClick = if (pick != null) null else {
                                    {
                                        tapped = i
                                        scope.launch {
                                            runCatching { social.answerTrivia(question.day, i, i == question.answer) }
                                                .onFailure { snackbar.showSnackbar("Couldn't save your answer. Check your connection.") }
                                        }
                                    }
                                },
                            )
                        }
                        if (pick != null) {
                            Text(
                                if (pick == question.answer) "Correct! Come back tomorrow for the next one."
                                else "Not this time. A new question arrives tomorrow.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (pick == question.answer) Mint else TextBody,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (pick != null) "Done" else "Later") } },
        dismissButton = if (pick != null && question != null) {
            { TextButton(onClick = { onDismiss(); onOpen(question.showId) }) { Text("See the show") } }
        } else null,
    )
}

@Composable
private fun Choice(text: String, right: Boolean, wrong: Boolean, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(12.dp)
    val edge = when {
        right -> Mint
        wrong -> MaterialTheme.colorScheme.error
        else -> Hairline
    }
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .then(if (right) Modifier.background(Mint.copy(alpha = 0.12f)) else Modifier)
            .border(1.dp, edge, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f))
        when {
            right -> Icon(Icons.Outlined.Check, "Right answer", Modifier.size(18.dp), tint = Mint)
            wrong -> Icon(Icons.Outlined.Close, "Your answer", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
}
