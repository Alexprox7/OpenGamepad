package org.opengamepad.ui.home

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.look.Glyphs
import org.opengamepad.ui.look.IconStyle
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Svg
import org.opengamepad.ui.look.SymbolIcon
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.iconStyle
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.tokens

// Building blocks of the menus. Every colour, corner and font comes from the theme's tokens.

@Composable
fun Txt(
    text: String,
    size: Float,
    modifier: Modifier = Modifier,
    weight: Int = tokens.weight,
    color: Color = tokens.ink.color,
    font: FontFamily = tokens.font,
    line: Float = 1.25f,
    align: TextAlign = TextAlign.Start,
    lines: Int = Int.MAX_VALUE,
    spacing: Float = 0f,
) {
    val real = if (size < 22 && font == tokens.font) size * tokens.textScale else size
    Text(
        text, modifier, color = color, fontSize = real.sp, lineHeight = (real * line).sp, fontFamily = font, fontWeight = FontWeight(weight),
        textAlign = align, maxLines = lines, overflow = TextOverflow.Ellipsis, letterSpacing = (real * spacing).sp,
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Txt(text, 14.5f, modifier.padding(horizontal = 2.dp, vertical = 9.dp), weight = 500, font = tokens.noteFont, line = 1.4f)

@Composable
fun Icon(svg: Svg, modifier: Modifier = Modifier, size: Float = 24f, color: String = tokens.ink, line: Float? = null) =
    Box(modifier.size(size.dp).look(remember(svg, color, line) { svg.tinted(color, line) }))

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Txt(text, 15.5f, modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() })

/** Card holding rows, with a thin line between them. */
@Composable
fun Rows(modifier: Modifier = Modifier, vararg rows: (@Composable () -> Unit)?) {
    val t = tokens
    Column(modifier.fillMaxWidth().padding(end = t.shadowRoom.dp, bottom = t.shadowRoom.dp).look(t.cardLook)) {
        rows.filterNotNull().forEachIndexed { i, row ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(t.line.color))
            row()
        }
    }
}

@Composable
private fun RowBody(title: String, note: String?, modifier: Modifier, trailing: @Composable () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 16.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Column(Modifier.weight(1f)) {
        Txt(title, 16f)
        if (!note.isNullOrEmpty()) Txt(note, 13.5f, weight = 500, font = tokens.noteFont, line = 1.3f)
    }
    trailing()
}

/** Marks a theme or a controller as a favourite. */
@Composable
fun Heart(m: HomeModel, piece: org.opengamepad.ui.look.Piece, color: String = tokens.ink) {
    val on = m.likes(piece)
    val label = str(if (on) R.string.favourite_remove else R.string.favourite_add, str(org.opengamepad.ui.look.Catalog.title(piece)))
    val view = androidx.compose.ui.platform.LocalView.current
    val beat = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(on) { if (on) { beat.snapTo(.7f); beat.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = .35f, stiffness = 500f)) } }
    Box(
        Modifier.size(48.dp).clip(CircleShape).toggleable(on, role = Role.Checkbox) { view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY); m.like(piece) }.semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(if (on) Glyphs.heartFull else Glyphs.heart, Modifier.graphicsLayer { scaleX = beat.value; scaleY = beat.value }, color = color) }
}

/** Row that opens something. [value] is shown at its end instead of the arrow. */
@Composable
fun GoRow(title: String, note: String? = null, value: String? = null, onClick: (() -> Unit)?) =
    RowBody(title, note, if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier) {
        if (value != null) Txt(value, 16f, weight = 800) else if (onClick != null) Icon(Glyphs.next, size = 20f)
    }

@Composable
fun SwitchRow(title: String, note: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val t = tokens
    RowBody(title, note, Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        val x by androidx.compose.animation.core.animateFloatAsState(
            if (checked) 23f else 3f, androidx.compose.animation.core.spring(dampingRatio = .6f, stiffness = 700f), label = "switch")
        val round = org.opengamepad.ui.look.round(if (t.titleSize > 40f && t.radius == 0f) 0f else 15f)
        Box(Modifier.size(50.dp, 30.dp).look(Look(bg = if (checked) t.on else t.off, form = round))) {
            Box(Modifier.offset(x.dp, 3.dp).size(24.dp).look(Look(bg = if (checked) t.onInk else t.card, form = round)))
        }
    }
}

/** A few choices under their title, one of them on. */
@Composable
fun ChoiceRow(title: String, options: List<Pair<String, Boolean>>, onPick: (Int) -> Unit) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp)) {
    Txt(title, 16f, Modifier.padding(bottom = 8.dp))
    Chips(options, onPick = onPick)
}

/** Button drawn by the theme; it changes shape while pressed. */
@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, size: Float = 20f, height: Float = tokens.goHeight, onClick: () -> Unit) {
    val t = tokens
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val look = if (down) t.goDown else t.go
    Box(
        modifier.fillMaxWidth().heightIn(min = height.dp).alpha(if (enabled) 1f else .6f)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).look(look).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(text, size, Modifier.graphicsLayer { translationY = look.dy * density }, weight = 800, color = look.ink.color, align = TextAlign.Center) }
}

/** Secondary button with an outline. */
@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val t = tokens
    Box(
        modifier.heightIn(min = 46.dp).alpha(if (enabled) 1f else .5f)
            .box(Look(sh = "inset 0 0 0 2px ${t.off}", form = org.opengamepad.ui.look.round(t.radius)))
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(text, 15f, align = TextAlign.Center) }
}

/** Underlined text that opens something. */
@Composable
fun Link(text: String, modifier: Modifier = Modifier, color: Color = tokens.ink.color, size: Float = 15f, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
    contentAlignment = Alignment.Center,
) {
    Text(text, color = color, fontSize = (size * tokens.textScale).sp, fontFamily = tokens.noteFont, fontWeight = FontWeight(750),
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)
}

/** One choice of a group. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, size: Float = 15f, height: Float = 46f, role: Role = Role.RadioButton, icon: String = "", style: IconStyle = iconStyle, onClick: () -> Unit) {
    val t = tokens
    val look = if (selected) t.chipOn else t.chip
    Box(
        modifier.heightIn(min = height.dp).box(look)
            .selectable(selected, role = role, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (icon.isNotEmpty()) SymbolIcon(icon, 21f, look.ink, style)
            if (text.isNotEmpty()) Txt(text, size, color = look.ink.color, align = TextAlign.Center, lines = 2, line = 1.1f)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(options: List<Pair<String, Boolean>>, modifier: Modifier = Modifier, onPick: (Int) -> Unit) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, (label, on) -> Chip(label, on, Modifier.widthIn(min = 64.dp)) { onPick(i) } }
    }

@Composable
fun Field(label: String, value: String, onValue: (String) -> Unit, number: Boolean = false, max: Int = 60, onDone: () -> Unit = {}) {
    val t = tokens
    Txt(label, 15.5f, Modifier.padding(top = 12.dp, bottom = 5.dp))
    BasicTextField(
        value, { onValue(it.take(max)) }, singleLine = true, cursorBrush = SolidColor(t.ink.color),
        textStyle = TextStyle(color = t.ink.color, fontSize = 19.sp, fontFamily = t.font, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions { onDone() },
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().height(54.dp).look(Look(bg = t.card, sh = "inset 0 0 0 2px ${t.off}", form = org.opengamepad.ui.look.round(t.radius))).padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart) { inner() }
        },
    )
}

@Composable
fun Problem(text: String) = Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(Modifier.size(11.dp).graphicsLayer { rotationZ = 45f }.look(Look(bg = "#ff5b45", form = org.opengamepad.ui.look.round(3f))))
    Txt(text, 15f)
}

/** Colours of the same theme, as small round samples. */
@Composable
fun ColourRow(title: String, variants: List<org.opengamepad.ui.look.Variant>, selected: Int, compact: Boolean = false, onPick: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = if (compact) 46.dp else 58.dp).padding(start = if (compact) 4.dp else 16.dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val t = tokens
    val at = selected.coerceIn(variants.indices)
    Column(Modifier.weight(1f)) {
        Txt(title, 15.5f)
        Txt(str(variants[at].name), 14f, weight = 500, font = t.noteFont)
    }
    variants.forEachIndexed { i, v ->
        val name = str(v.name)
        Box(
            Modifier.size(42.dp, 44.dp).clip(CircleShape).selectable(i == at, role = Role.RadioButton) { onPick(i) }.semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(28.dp).look(Look(bg = v.swatch, form = org.opengamepad.ui.look.Disc, sh = if (i == at) "0 0 0 3px ${t.card},0 0 0 6px ${t.on}" else "0 0 0 2px ${t.off}"))) }
    }
}

/** Title of a page, with the way back when it is not one of the three main ones. */
@Composable
fun Page(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    if (onBack != null) Row(
        Modifier.offset(x = (-6).dp).heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onBack).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Glyphs.previous, size = 22f)
        Txt(str(R.string.back_plain), 16f)
    } else Spacer(Modifier.height(8.dp))
    val t = tokens
    Txt(title, t.titleSize, Modifier.padding(top = 2.dp, bottom = 16.dp).semantics { heading() }, weight = t.titleWeight, font = t.titleFont, line = 1.05f)
    Column(content = content)
}

/** A whole screen drawn like the pages of the menus, with [bottom] always in reach under it. */
@Composable
fun FullPage(title: String, onBack: () -> Unit, bottom: (@Composable RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    BoxWithConstraints(Modifier.fillMaxSize().look(Look(bg = tokens.bg))) {
        val d = LocalDensity.current
        val k = minOf(maxWidth.value / 390f, maxHeight.value / 700f)
        CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale.coerceAtMost(1.25f))) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f).width(390.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp)) { Page(title, onBack, content) }
                if (bottom != null) Box(Modifier.fillMaxWidth().look(tokens.nav), contentAlignment = Alignment.Center) {
                    Row(Modifier.width(390.dp).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp), content = bottom)
                }
            }
        }
    }

/** Card for a group of controls. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val t = tokens
    Column(modifier.fillMaxWidth().padding(end = t.shadowRoom.dp, bottom = t.shadowRoom.dp).look(t.cardLook).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

/** Centres [content] in a column of the width the pages are designed for. */
@Composable
fun BoxScope.Middle(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.align(Alignment.TopCenter).width(LocalPageWidth.current.dp), content = content)

/** Width of the pages in design units: 390 on a phone, a little more on wide screens. */
val LocalPageWidth = androidx.compose.runtime.staticCompositionLocalOf { 390f }

@Composable
fun RowScope.Gap(w: Int) = Spacer(Modifier.width(w.dp))
