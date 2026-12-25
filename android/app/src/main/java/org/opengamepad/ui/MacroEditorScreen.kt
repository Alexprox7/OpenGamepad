package org.opengamepad.ui

import org.opengamepad.str
import org.opengamepad.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.opengamepad.macro.MacroConfig
import org.opengamepad.ui.home.BigButton
import org.opengamepad.ui.home.FullPage
import org.opengamepad.ui.home.LineButton
import org.opengamepad.ui.home.Note
import org.opengamepad.ui.home.Problem
import org.opengamepad.ui.home.Txt
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.tokens
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor

/**
 * Text editor for the macro configuration (JSON). [onSave] returns an error message,
 * or null when the configuration was accepted.
 */
@Composable
fun MacroEditorScreen(
    initial: String,
    onSave: (String) -> String?,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var text by remember { mutableStateOf(initial) }
    var message by remember { mutableStateOf<String?>(null) }
    val t = tokens
    FullPage(
        str(R.string.advanced_title), onClose,
        bottom = { BigButton(str(R.string.save), Modifier.weight(1f)) { message = onSave(text) ?: str(R.string.saved) } },
    ) {
        message?.let { if (it == str(R.string.saved)) Txt(it, 16f, Modifier.padding(bottom = 8.dp)) else Problem(it) }
        BasicTextField(
            text, { text = it; message = null }, cursorBrush = SolidColor(t.ink.color),
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = t.ink.color),
            modifier = Modifier.fillMaxWidth().padding(end = t.shadowRoom.dp).look(t.cardLook).padding(14.dp),
        )
        LineButton(str(R.string.restore_example), Modifier.padding(top = 14.dp)) { text = MacroConfig.EXAMPLE; message = null }
        Note(str(R.string.json_help))
    }
}
