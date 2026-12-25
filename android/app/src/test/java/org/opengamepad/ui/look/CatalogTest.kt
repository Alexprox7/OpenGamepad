package org.opengamepad.ui.look

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.opengamepad.ui.home.after
import java.io.File

/** Everything that can be chosen: runs on the open catalogue and, where it exists, on the premium one. */
class CatalogTest {
    private fun check(where: String, vararg looks: Look?) = looks.filterNotNull().forEach {
        try {
            it.layers; it.shadows; it.glow; it.inside?.layers; it.inside?.shadows
            if (it.ink.isNotEmpty()) argb(it.ink)
        } catch (e: Exception) {
            throw AssertionError("$where: ${e.message}", e)
        }
    }

    private fun variants(v: List<Variant>): List<Variant?> = v.ifEmpty { listOf(null) }

    @Test
    fun everySkinIsBuilt() {
        for (spec in Catalog.skins) for (i in variants(spec.variants).indices) for (hue in listOf(20.0, 200.0)) {
            val skin = spec.skin(i, hue)
            assertEquals(spec.id, skin.id)
            check("skin ${spec.id}/$i", skin.hub, skin.plate?.second, skin.status, skin.window, skin.display)
            argb(skin.ink); argb(skin.select)
            for (on in listOf(false, true)) {
                for (dir in 0..3) check("skin ${spec.id}/$i arm $dir", skin.arm(dir, on))
                for (kind in Kind.entries) for (id in listOf("A", "B", "X", "Y", "LB", "RT", "START", "BACK", "HOME", "m0")) {
                    check("skin ${spec.id}/$i $id $kind", skin.key(id, kind, on))
                }
            }
            skin.base("LS"); skin.knob("RS"); skin.mark(1f); skin.back(true); skin.back(false)
        }
    }

    @Test
    fun everyThemeIsBuilt() {
        for (theme in Catalog.themes) for (v in variants(theme.variants)) for (hue in listOf(20.0, 200.0)) {
            val t = theme.tokens(v, hue)
            check("theme ${theme.id}", Look(bg = t.bg), Look(bg = t.card, sh = t.cardShadow), Look(bg = t.on, ink = t.onInk), Look(bg = t.off, ink = t.ink), t.nav, t.navOn, t.go, t.goDown, t.chip, t.chipOn)
        }
    }

    @Test
    fun everyPieceExists() {
        val pieces = Catalog.packs.flatMap { it.pieces }
        val twice = pieces.groupBy { it.key }.values.filter { it.size > 1 }.flatten()
        assertTrue("only what is already owned may be in two packs", twice.all { it.cents == 0 })
        assertEquals(Catalog.themes.map { it.id }.toSet(), pieces.filter { it.part == Part.THEME }.map { it.id }.toSet())
        assertEquals(Catalog.skins.map { it.id }.toSet(), pieces.filter { it.part == Part.SKIN }.map { it.id }.toSet())
        assertEquals(Catalog.icons.map { it.id }.toSet(), pieces.filter { it.part == Part.ICON }.map { it.id }.toSet())
        assertTrue(Catalog.themes.all { t -> Catalog.skins.any { it.id == t.skin } })
    }

    /** Boxes shrink to almost nothing while the first page moves: the Shapes theme crashed on quick taps. */
    @Test
    fun formsBearAnySize() {
        for (form in listOf(round(22f), round(12f, 0f, 0f, 12f), Disc, blob(50f, 50f, 50f, 50f, 50f, 50f, 50f, 50f), poly(0f, 0f, 100f, 50f, 0f, 100f)))
            for (size in listOf(0f, 1f, 2.6f, 40f)) for (grow in listOf(-6f, -2.5f, 0f, 3f)) form.path(size, 40f, grow)
    }

    @Test
    fun favouritesTakeTurns() {
        assertEquals(null, after("M", emptyList()))
        assertEquals("C", after("M", listOf("C")))
        assertEquals("Y", after("C", listOf("C", "Y")))
        assertEquals("C", after("Y", listOf("C", "Y")))
    }

    @Test
    fun everyIconIsInTheManifest() {
        val manifests = listOf("src/main/AndroidManifest.xml", "../../_private/premium/AndroidManifest.xml").map(::File).filter { it.exists() }.joinToString { it.readText() }
        Catalog.icons.forEach { assertTrue(it.alias, "android:name=\".${it.alias}\"" in manifests) }
    }
}
