package org.opengamepad.ui.look

import androidx.compose.ui.text.font.FontFamily
import org.opengamepad.R
import org.opengamepad.ui.home.ClassicPlay
import org.opengamepad.ui.home.PosterPlay
import org.opengamepad.ui.home.PocketPlay
import org.opengamepad.ui.home.YoursPlay

/** App themes of the open app. */
object FreeThemes {
    val all: List<HomeTheme> by lazy { listOf(
        HomeTheme("M", R.string.theme_manifesto, variants = FreeSkins.posterColours, make = { v ->
            val on = v!!["on"]
            val hard = "0 0 0 3px #111,6px 6px 0 3px #111"
            Tokens(
                bg = v["main"], card = "#ffffff", ink = "#111111", on = on, onInk = "#111111", radius = 0f, font = Fonts.archivo, titleSize = 44f, titleWeight = 900, weight = 800,
                cardShadow = hard, sliceEdge = "0 0 0 3px #111", sliceShadow = "6px 6px 0 3px #111", shadowRoom = 9f,
                nav = Look(bg = "#ffffff", sh = "inset 0 3px 0 #111"), navOn = Look(bg = "#111111", ink = "#ffffff"),
                go = Look(bg = on, ink = "#111111", sh = hard), goDown = Look(bg = on, ink = "#111111", sh = "0 0 0 3px #111", dx = 6f, dy = 6f),
                chip = Look(bg = "#ffffff", ink = "#111111", sh = "0 0 0 3px #111"), chipOn = Look(bg = "#111111", ink = "#ffffff", sh = "0 0 0 3px #111"),
            )
        }, play = { PosterPlay(it) }),
        HomeTheme("C", R.string.theme_pocket, make = {
            val wood = "linear-gradient(#46322b,#2c1e1a)"
            Tokens(
                bg = wood, card = "#46322b", ink = "#f1e8d8", on = "#e3aa2f", onInk = "#2a1c17", radius = 12f, font = Fonts.saira,
                cardShadow = "inset 0 1px 0 #ffffff1c", sliceShadow = "0 5px 0 #a5977f",
                nav = Look(sh = "inset 0 2px 0 #1d1311"), navOn = Look(ink = "#e3aa2f"),
                go = Look(bg = "#e3aa2f", ink = "#2a1c17", form = round(12f), sh = "0 6px 0 #96690b,inset 0 2px 0 #ffe09a"),
                goDown = Look(bg = "#e3aa2f", ink = "#2a1c17", form = round(12f), sh = "0 1px 0 #96690b", dy = 5f),
                chip = Look(bg = "#f1e8d8", ink = "#2a1c17", form = round(9f), sh = "0 4px 0 #a5977f,inset 0 1px 0 #fff"),
                chipOn = Look(bg = "#79bbd3", ink = "#2a1c17", form = round(9f), sh = "0 4px 0 #3c7288,inset 0 1px 0 #ffffff80"),
            )
        }, play = { PocketPlay(it) }),
        HomeTheme("L", R.string.theme_classic, variants = FreeSkins.classicColours, make = { v ->
            val line = v!!["line"]; val on = v["on"]
            val dots = v.name == R.string.theme_oled
            val r = if (dots) 10f else 18f
            Tokens(
                bg = if (dots) "radial-gradient(circle,#ffffff24 1px,#ffffff00 1.300px) 0 0/16px 16px,#000000" else v["bg"],
                card = v["card"], ink = v["ink"], on = on, onInk = v["onInk"], radius = r, font = FontFamily.Default,
                sheet = v["bg"], cardShadow = "inset 0 0 0 1px $line", titleWeight = 650, weight = 600,
                navOn = Look(bg = fade(on, .26), ink = v["ink"], form = round(18f)),
                go = Look(bg = on, ink = v["onInk"], form = round(30f)), goDown = Look(bg = on, ink = v["onInk"], form = round(30f), light = .85f),
            )
        }, play = { ClassicPlay(it) }),
        HomeTheme("Y", R.string.theme_yours, make = {
            val c = YoursColours(FreeSkins.hue)
            Tokens(
                bg = c.paper, card = c.card, ink = c.c4, on = c.c3, onInk = "#fff", radius = 22f, font = Fonts.robotoFlex, titleWeight = 700,
                navOn = Look(bg = c.c3, ink = "#fff", form = round(30f)),
                go = Look(bg = c.c3, ink = "#fff", form = round(34f)), goDown = Look(bg = c.c3, ink = "#fff", form = round(18f)), goHeight = 68f,
                chip = Look(bg = c.card, ink = c.c4, form = round(10f)), chipOn = Look(bg = c.c3, ink = "#fff", form = round(25f)),
            )
        }, play = { YoursPlay(it) }),
    ) }
}
