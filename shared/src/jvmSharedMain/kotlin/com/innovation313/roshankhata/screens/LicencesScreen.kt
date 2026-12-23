package com.innovation313.roshankhata.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.innovation313.roshankhata.data.OpenSourceParts
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.word

/**
 * Open-source licences, opened from About (23 Dec 2026): the parts this app is built with, the fonts, and the licences in
 * full. A plain page in About's own colours and sizes; names, links and licence texts are Latin in every language.
 */
@Composable
fun LicencesScreen(computer: Boolean, modifier: Modifier = Modifier) {
    val c = LocalRoshanColors.current
    @Composable
    fun heading(text: String, latin: Boolean = false) = Text(
        text, Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 4.dp),
        color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, style = if (latin) LATIN else TextStyle.Default
    )
    @Composable
    fun row(p: OpenSourceParts.Part) = Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(p.name, color = c.ink, fontSize = 14.sp, style = LATIN)
        Text(p.licence, color = c.inkSoft, fontSize = 13.sp, style = LATIN)
        Text(p.link, color = c.textMuted, fontSize = 12.sp, style = LATIN)
    }
    LazyColumn(modifier.fillMaxSize().background(c.pageBg).testTag("licences"), contentPadding = PaddingValues(20.dp)) {
        item { Text(word(W.licences_intro), color = c.inkSoft, fontSize = 14.sp, lineHeight = 14.sp * 1.55f) }
        items(OpenSourceParts.of(computer)) { row(it) }
        item { heading(word(W.licences_fonts)) }
        items(OpenSourceParts.fonts) { row(it) }
        item { heading(word(W.licences_texts)) }
        for ((name, text) in OpenSourceParts.texts(computer)) {
            item { heading(name, latin = true) }
            items(text) { Text(it, Modifier.padding(bottom = 8.dp), color = c.inkSoft, fontSize = 12.sp, lineHeight = 17.sp, style = LATIN) }
        }
    }
}

private val LATIN = TextStyle(textDirection = TextDirection.Ltr)
