package com.innovation313.roshankhata.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * What a page has read from the book (RK-128, 22 Dec 2026). Until then a page held its rows or null: a read that failed
 * looked like a day with no entries, or like one that never finished loading.
 */
sealed interface Read<out T> {
    data object Loading : Read<Nothing>
    data object Failed : Read<Nothing>
    data class Ready<out T>(val value: T) : Read<T>
}

/** [block] run off the main thread, its failure kept as [Read.Failed]. A page left meanwhile still cancels it. */
suspend fun <T> readOf(block: suspend () -> T): Read<T> = withContext(Dispatchers.IO) {
    try {
        Read.Ready(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Read.Failed
    }
}

/** A list the page follows, with its failure as a value: the page starts on [Read.Loading], never on an empty list. */
fun <T> Flow<T>.asRead(): Flow<Read<T>> = map<T, Read<T>> { Read.Ready(it) }.catch { emit(Read.Failed) }

/** Draws [read]: a turning wheel, or that the book could not be read with a button to try again, or [content]. */
@Composable
fun <T> ReadBox(read: Read<T>, onRetry: () -> Unit, content: @Composable (T) -> Unit) {
    val c = LocalRoshanColors.current
    when (read) {
        is Read.Ready -> content(read.value)
        Read.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.brandGreenText)
        }
        Read.Failed -> Column(
            Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(word(W.read_failed), color = c.ink, fontSize = 14.sp, textAlign = TextAlign.Center)
            OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(word(W.try_again), color = c.brandGreenText) }
        }
    }
}
