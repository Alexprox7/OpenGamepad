package org.opengamepad.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.STORE
import org.opengamepad.net.UPDATE_PAGE
import org.opengamepad.str
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.tokens

/** Changes when there is something new to tell; each value is shown once, only to who already used the app. */
const val NEWS = "1.10"

/** What the update brings, and where to leave a star. */
@Composable
fun BoxScope.News(m: HomeModel) {
    val t = tokens
    val uri = LocalUriHandler.current
    fun open(page: String) { runCatching { uri.openUri(page) } }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { m.endNews() } })
    Column(Modifier.align(Alignment.BottomCenter).padding(top = 40.dp).width(390.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Nub looks out from behind the sheet.
        if (m.showNub) Nub(Mood.HAPPY, Modifier.width(150.dp).offset(y = 26.dp), follows = true)
        Column(
            Modifier.fillMaxWidth().look(Look(bg = t.sheet, form = round(26f, 26f, 0f, 0f))).pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp),
        ) {
            Txt(str(R.string.news_title), 32f, Modifier.padding(bottom = 14.dp).semantics { heading() }, weight = 850, line = 1.05f)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf(Glyphs.pad to R.string.news_1, Glyphs.aim to R.string.news_2, Glyphs.cable to R.string.news_3).forEach { (icon, text) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(icon, size = 26f)
                        Txt(str(text), 16.5f, Modifier.weight(1f), weight = 550, font = t.noteFont, line = 1.35f)
                    }
                }
            }
            BigButton(str(R.string.news_play), Modifier.padding(top = 20.dp)) { m.endNews() }
            Txt(str(R.string.news_ask), 15f, Modifier.padding(top = 18.dp, bottom = 10.dp), weight = 500, font = t.noteFont, line = 1.35f)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Google does not allow asking for contributions outside its own payments.
                if (STORE) LineButton(str(R.string.news_rate), Modifier.weight(1f).fillMaxHeight()) { open(UPDATE_PAGE) }
                LineButton(str(R.string.news_star), Modifier.weight(1f).fillMaxHeight()) { open(SOURCE) }
                if (!STORE) LineButton(str(R.string.news_coffee), Modifier.weight(1f).fillMaxHeight()) { open(KOFI) }
            }
        }
    }
}
