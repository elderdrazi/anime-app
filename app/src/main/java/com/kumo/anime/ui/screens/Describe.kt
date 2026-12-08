package com.kumo.anime.ui.screens

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kumo.anime.Graph
import com.kumo.anime.data.Describe
import com.kumo.anime.data.DescribeException
import com.kumo.anime.data.Show
import com.kumo.anime.ui.AnimeCard
import com.kumo.anime.ui.theme.Hairline
import com.kumo.anime.ui.theme.TextDim
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DescribeState(
    val text: String = "",
    val busy: Boolean = false,
    /** Null until a search has been made; empty when one found nothing. */
    val results: List<Show>? = null,
    val error: String? = null,
    /** Searches left today. */
    val left: Int = Describe.DAILY,
)

class DescribeViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(DescribeState(left = Describe.left(app)))
    val state = _state.asStateFlow()
    private var started = false

    /** Carries over what was typed into the search box, the first time the screen opens. */
    fun start(text: String) {
        if (started) return
        started = true
        setText(text)
    }

    fun setText(text: String) = _state.update { it.copy(text = text.take(Describe.MAX_LENGTH)) }

    fun find() {
        val s = _state.value
        if (s.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val shows = Describe.find(getApplication(), s.text)
                _state.update { it.copy(busy = false, results = shows, left = Describe.left(getApplication())) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = (e as? DescribeException)?.message ?: "Something went wrong. Try again."
                _state.update { it.copy(busy = false, error = message, left = Describe.left(getApplication())) }
            }
        }
    }
}

/** Finding a show you can't name: describe what you remember and get the likeliest shows back. */
@Composable
fun DescribeScreen(initial: String, onBack: () -> Unit, onOpen: (Int) -> Unit, vm: DescribeViewModel = viewModel()) {
    LaunchedEffect(Unit) { vm.start(initial) }
    val s by vm.state.collectAsStateWithLifecycle()
    val mine by Graph.social.myEntries.collectAsStateWithLifecycle()
    val statusById = remember(mine) { mine.associate { it.animeId to it.status } }
    val focus = LocalFocusManager.current
    val results = s.results

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text("Describe it", style = MaterialTheme.typography.titleLarge)
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Can't remember what it was called? Say what you do remember and Kumo will suggest the shows that fit.",
                        style = MaterialTheme.typography.bodyMedium, color = TextDim,
                    )
                    OutlinedTextField(
                        value = s.text,
                        onValueChange = vm::setText,
                        placeholder = { Text("The plot, a character, a scene, roughly when it aired…", color = TextDim) },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Hairline),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { focus.clearFocus(); vm.find() },
                        enabled = !s.busy && s.left > 0 && s.text.trim().length >= 10,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        if (s.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text("Find it")
                    }
                    Text(
                        "Your description is sent to Google's Gemini to work out the title, and Google may use it" +
                            " to improve its services, so leave out anything personal. " +
                            if (s.left > 0) "${s.left} of ${Describe.DAILY} searches left today." else "That's all ${Describe.DAILY} searches for today.",
                        style = MaterialTheme.typography.labelSmall, color = TextDim,
                    )
                }
            }
            val error = s.error
            when {
                error != null -> item(span = { GridItemSpan(maxLineSpan) }) { Message(error) }
                results == null -> Unit
                results.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Message("Nothing came to mind for that. Try adding a character, the setting, or roughly when it aired.")
                }
                else -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text("Best guesses, most likely first", style = MaterialTheme.typography.titleSmall)
                    }
                    items(results, key = { it.anime.id }) { show ->
                        val a = show.anime
                        AnimeCard(
                            title = a.title,
                            cover = a.cover,
                            tint = a.color,
                            status = statusById[a.id],
                            caption = a.meta.ifEmpty { null },
                            onClick = { onOpen(a.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, color = TextDim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
