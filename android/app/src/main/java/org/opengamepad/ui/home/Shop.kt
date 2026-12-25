package org.opengamepad.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.opengamepad.R
import org.opengamepad.str
import org.opengamepad.ui.PadPicture
import org.opengamepad.ui.look.AppIcon
import org.opengamepad.ui.look.Catalog
import org.opengamepad.ui.look.HomeTheme
import org.opengamepad.ui.look.LocalTokens
import org.opengamepad.ui.look.Look
import org.opengamepad.ui.look.Pack
import org.opengamepad.ui.look.Part
import org.opengamepad.ui.look.Piece
import org.opengamepad.ui.look.color
import org.opengamepad.ui.look.box
import org.opengamepad.ui.look.look
import org.opengamepad.ui.look.round
import org.opengamepad.ui.look.shape
import org.opengamepad.ui.look.tokens
import kotlin.math.roundToInt

/** The themes: first the ones the user has, then the others. */
@Composable
fun ThemesPage(m: HomeModel) {
    val theme = Catalog.theme(m.themeId)
    val (mine, others) = Catalog.packs.partition { it.missing(m.owned).isEmpty() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = if (m.hint != null) 110.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Page(str(R.string.themes), m::back) {
                Rows(
                    Modifier,
                    { SwitchRow(str(R.string.lock_pad), str(R.string.lock_pad_note), m.lockPad) { m.lockPad = it } },
                    if (theme.variants.isEmpty()) null else ({ ColourRow(str(R.string.colour_of, str(theme.title)), theme.variants, m.colour(theme.id)) { m.setColour(theme.id, it) } }),
                )
                Heading(str(R.string.favourites))
                val turns = @Composable { part: Part -> m.turns(part).takeIf { it.size > 1 }?.let { l -> str(R.string.rotate_some, l.joinToString(", ") { str(Catalog.title(it)) }) } ?: str(R.string.rotate_none) }
                Rows(
                    Modifier,
                    { SwitchRow(str(R.string.rotate_themes), turns(Part.THEME), m.rotateThemes) { m.rotateThemes = it } },
                    { SwitchRow(str(R.string.rotate_skins), turns(Part.SKIN), m.rotateSkins) { m.rotateSkins = it } },
                )
                if (others.isNotEmpty()) Heading(str(R.string.themes_yours))
            }
        }
        items(mine, key = { it.id }) { PackCard(m, it) }
        if (others.isNotEmpty()) item { Heading(str(R.string.themes_more)) }
        items(others, key = { it.id }) { PackCard(m, it) }
    }
}

@Composable
private fun PackCard(m: HomeModel, pack: Pack) {
    val t = tokens
    val rest = pack.rest(m.owned)
    val price = when {
        pack.cents == 0 -> str(R.string.price_gift)
        rest == 0 -> str(R.string.price_owned)
        pack.spent(m.owned) == 0 -> euro(pack.cents)
        else -> str(R.string.price_rest, euro(rest))
    }
    Column(Modifier.fillMaxWidth().padding(end = t.shadowRoom.dp).box(t.cardLook).clickable(role = Role.Button) { m.open(Sub.PACK, pack.id) }) {
        Row(Modifier.height(104.dp).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val shown = pack.pieces.take(3)
            shown.forEachIndexed { i, p -> Picture(m, p, if (i > 0 && shown[i - 1].part == Part.SKIN) 96 else if (shown.count { it.part == Part.SKIN } == 2) 120 else 160) }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(str(pack.title), 17f)
                Txt(str(pack.note), 13.5f, weight = 500, font = t.noteFont)
            }
            Txt(price, 15f, weight = 800)
        }
    }
}

/** One pack, piece by piece: try, use or buy each, or take the rest together. */
@Composable
fun PackPage(m: HomeModel, pack: Pack) = Page(str(pack.title), m::back) {
    val t = tokens
    val owned = m.owned
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        pack.pieces.forEach { p ->
            val own = p.key in owned
            Column(Modifier.fillMaxWidth().padding(end = t.shadowRoom.dp).look(t.cardLook).padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.width(104.dp), contentAlignment = Alignment.Center) { Picture(m, p, 104) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Txt(str(Catalog.title(p)), 17f, weight = 750, lines = 2, line = 1.15f)
                                Txt(str(p.part.title), 13.5f, weight = 500, font = t.noteFont)
                            }
                            if (p.part != Part.ICON) Heart(m, p)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (p.part != Part.ICON) Chip(str(R.string.trial), false, Modifier.weight(1f)) { m.trial = p }
                            if (own && m.uses(p)) Box(Modifier.weight(1f).heightIn(min = 46.dp), contentAlignment = Alignment.Center) { Txt(str(R.string.in_use), 15f) }
                            else Chip(if (own) str(R.string.use) else euro(pack.price(p, owned)), true, Modifier.weight(1f)) { if (own) m.use(p) else m.buy(pack, p) }
                        }
                    }
                }
                val variants = when (p.part) { Part.THEME -> Catalog.theme(p.id).variants; Part.SKIN -> Catalog.skin(p.id).variants; Part.ICON -> emptyList() }
                if (variants.isNotEmpty()) ColourRow(str(R.string.colour), variants, m.colour(p.id), compact = true) { m.setColour(p.id, it) }
            }
        }
    }
    val missing = pack.missing(owned)
    if (missing.isEmpty()) return@Page
    val rest = pack.rest(owned)
    val spent = pack.spent(owned)
    BigButton(str(if (spent == 0) R.string.buy_all else R.string.buy_rest, euro(rest)), Modifier.padding(top = 14.dp), size = 17f) { m.buy(pack, null) }
    val apart = pack.apart(owned)
    Note(
        if (spent == 0) str(R.string.apart_note, euro(apart))
        else str(R.string.rest_note, euro(spent), euro(apart), ((1 - rest / apart.toFloat()) * 100).roundToInt()) + if (missing.any { rest <= it.cents }) " " + str(R.string.last_note) else "",
    )
}

@Composable
private fun Picture(m: HomeModel, p: Piece, width: Int) = when (p.part) {
    Part.THEME -> PlayPicture(m, Catalog.theme(p.id))
    Part.SKIN -> PadPicture(m.skin(p.id), Modifier.width(width.dp).height((width * 390 / 844f).dp).clip(shape(7f)))
    Part.ICON -> IconPicture(Catalog.icon(p.id), 56)
}

/** The first page of a theme, small and still. */
@Composable
private fun PlayPicture(m: HomeModel, theme: HomeTheme) {
    val d = LocalDensity.current
    val t = m.tokens(theme)
    Box(Modifier.size(42.dp, 86.dp).clip(shape(7f)).clearAndSetSemantics {}) {
        CompositionLocalProvider(LocalDensity provides Density(d.density * 42 / 390f, 1f), LocalTokens provides t) {
            Box(Modifier.requiredSize(390.dp, 798.dp).look(Look(bg = t.bg))) {
                Box(Modifier.fillMaxSize().padding(top = 28.dp)) { theme.play(remember { Play.sample() }) }
            }
        }
        // Takes the touches meant for the picture and leaves them to the card.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {})
    }
}

@Composable
fun IconPicture(icon: AppIcon, size: Int) = BoxWithConstraints(Modifier.size(size.dp).clip(shape(size * .26f)).look(Look(bg = icon.back))) {
    // The launcher shows the middle 72 of the 108 units.
    androidx.compose.foundation.Image(painterResource(icon.front), null, Modifier.align(Alignment.Center).requiredSize((size * 1.5f).dp))
}

@Composable
fun IconPage(m: HomeModel) = Page(str(R.string.app_icon), m::back) {
    val t = tokens
    Catalog.icons.chunked(3).forEach { line ->
        Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            line.forEach { icon ->
                val piece = remember(icon) { Catalog.packs.flatMap { it.pieces }.first { it.part == Part.ICON && it.id == icon.id } }
                val own = piece.key in m.owned
                val on = m.iconId == icon.id
                Column(
                    Modifier.weight(1f).box(Look(bg = if (on) t.on else "", form = round(t.radius))).selectable(on, role = Role.RadioButton) { if (own) m.use(piece) else m.open(Sub.PACK, Catalog.packOf(piece).id) }.padding(horizontal = 2.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    IconPicture(icon, 66)
                    val ink = (if (on) t.onInk else t.ink).color
                    Txt(str(icon.title), 14f, color = ink, line = 1.15f, align = androidx.compose.ui.text.style.TextAlign.Center)
                    if (!own) Txt(euro(Catalog.packOf(piece).price(piece, m.owned)), 13f, weight = 500, color = ink, font = t.noteFont)
                }
            }
            repeat(3 - line.size) { Box(Modifier.weight(1f)) }
        }
    }
    Note(str(R.string.icon_note))
}
