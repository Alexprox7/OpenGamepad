package org.opengamepad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val CardShape = RoundedCornerShape(18.dp)

/** Section card: icon tile, title, one-line description, then the content. */
@Composable
internal fun Card(
    icon: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = LocalPalette.current
    Column(
        modifier
            .clip(CardShape)
            .background(p.surface)
            .border(1.dp, p.outline, CardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon.isNotEmpty()) Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(p.surfaceHigh),
                contentAlignment = Alignment.Center,
            ) { Text(icon, fontSize = 20.sp) }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = p.muted, fontSize = 13.sp, lineHeight = 17.sp)
            }
        }
        content()
    }
}

/** Small caps label above a group of controls. */
@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = Faint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, modifier = modifier)
}

@Composable
internal fun StatusPill(text: String, kind: StatusKind) {
    val color = when (kind) {
        StatusKind.CONNECTED -> Success
        StatusKind.ERROR -> Danger
        StatusKind.BUSY -> Accent
        StatusKind.IDLE -> Faint
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dot(color)
        Text(text, color = if (kind == StatusKind.IDLE) Muted else color, fontSize = 13.sp)
    }
}

@Composable
internal fun Dot(color: Color) {
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}

/** Asks for a name (saved TVs, controller layouts); [onSave] gets it trimmed, never blank. */
@Composable
fun NameDialog(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = { Text(org.opengamepad.str(org.opengamepad.R.string.name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim()) }, enabled = name.isNotBlank()) {
                Text(org.opengamepad.str(org.opengamepad.R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(org.opengamepad.str(org.opengamepad.R.string.cancel)) } },
    )
}
