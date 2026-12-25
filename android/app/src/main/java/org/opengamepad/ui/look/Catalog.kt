package org.opengamepad.ui.look

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.opengamepad.R

enum class Part(@StringRes val title: Int) { THEME(R.string.part_theme), SKIN(R.string.part_skin), ICON(R.string.part_icon) }

/** One thing that can be used or bought. Prices are in cents. */
data class Piece(val part: Part, val id: String, val cents: Int = 0) {
    val key get() = "${part.name}:$id"
}

/** Pieces that belong together. Buying them one by one never costs more than the whole. */
class Pack(val id: String, @StringRes val title: Int, @StringRes val note: Int, val cents: Int, val pieces: List<Piece>) {
    fun missing(owned: Set<String>) = pieces.filter { it.key !in owned }
    fun spent(owned: Set<String>) = pieces.filter { it.key in owned }.sumOf { it.cents }
    /** What is left to pay for the whole pack: the pieces already bought are deducted. */
    fun rest(owned: Set<String>) = if (missing(owned).isEmpty()) 0 else (cents - spent(owned)).coerceAtLeast(0)
    fun price(piece: Piece, owned: Set<String>) = minOf(piece.cents, rest(owned))
    /** Price of the missing pieces one by one. */
    fun apart(owned: Set<String>) = missing(owned).sumOf { it.cents }
    /** Keys obtained by buying [piece] (null = everything): once the pack is paid for, all of it. */
    fun bought(piece: Piece?, owned: Set<String>): Set<String> =
        if (piece == null || rest(owned) <= piece.cents) missing(owned).map { it.key }.toSet() else setOf(piece.key)
}

fun trio(id: String, theme: Int = 199, icon: Int = 99) =
    listOf(Piece(Part.THEME, id, theme), Piece(Part.SKIN, id, theme), Piece(Part.ICON, id, icon))

/** A launcher icon: an activity-alias in the manifest. */
class AppIcon(val id: String, @StringRes val title: Int, @DrawableRes val front: Int, val back: String, val alias: String)

/** Everything the app can look like: the open part plus [Premium], empty in the open build. */
object Catalog {
    private val free = listOf(
        Pack("manifesto", R.string.theme_manifesto, R.string.pack_all, 0, trio("M", 0, 0)),
        Pack("pocket", R.string.theme_pocket, R.string.pack_all, 0, trio("C", 0, 0)),
        Pack("classic", R.string.theme_classic, R.string.pack_classic, 0, listOf(
            Piece(Part.THEME, "L"), Piece(Part.SKIN, "L"), Piece(Part.SKIN, "D"), Piece(Part.SKIN, "O"), Piece(Part.ICON, "L"))),
        Pack("yours", R.string.theme_yours, R.string.pack_all, 0, trio("Y", 0, 0)),
        Pack("forms", R.string.theme_forms, R.string.pack_skin, 0, listOf(Piece(Part.SKIN, "F"))),
        Pack("lounge", R.string.theme_lounge, R.string.pack_skin, 0, listOf(Piece(Part.SKIN, "N"))),
    )
    val packs = free + Premium.packs
    val skins = FreeSkins.all + Premium.skins
    val themes = FreeThemes.all + Premium.themes
    val icons = listOf(
        AppIcon("M", R.string.theme_manifesto, R.drawable.ic_front_m, "#5fc9f3", "MainActivity"),
        AppIcon("C", R.string.theme_pocket, R.drawable.ic_front_c, "#3b2a25", "IconPocket"),
        AppIcon("L", R.string.theme_classic, R.drawable.ic_launcher_foreground, "#000000", "IconClassic"),
        AppIcon("Y", R.string.theme_yours, R.drawable.ic_front_y, "#c0e8ed", "IconYours"),
    ) + Premium.icons

    /** Pieces that cost nothing are owned from the start. */
    val gifts = packs.flatMap { it.pieces }.filter { it.cents == 0 }.map { it.key }.toSet()

    val pieces = packs.flatMap { it.pieces }.associateBy { it.key }

    fun skin(id: String) = skins.firstOrNull { it.id == id } ?: skins.first()
    fun theme(id: String) = themes.firstOrNull { it.id == id } ?: themes.first()
    fun icon(id: String) = icons.firstOrNull { it.id == id } ?: icons.first()
    fun pack(id: String) = packs.first { it.id == id }
    fun packOf(piece: Piece) = packs.first { p -> p.pieces.any { it.key == piece.key } }
    @StringRes fun title(piece: Piece) = when (piece.part) {
        Part.THEME -> theme(piece.id).title
        Part.SKIN -> skin(piece.id).title
        Part.ICON -> icon(piece.id).title
    }
}
