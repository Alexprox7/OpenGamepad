package org.opengamepad.ui.look

/** Line symbols on a 24 x 24 grid. */
object Glyphs {
    private fun line(d: String) = Svg("""<g fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">$d</g>""", 24f, 24f)

    val back = line("""<rect x="4" y="4" width="11" height="11"/><rect x="9" y="9" width="11" height="11"/>""")
    val guide = line("""<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="1.5"/>""")
    val start = line("""<path d="M5 7h14M5 12h14M5 17h14"/>""")
    val minus = line("""<path d="M5 12h14"/>""")
    val plus = line("""<path d="M12 5v14M5 12h14"/>""")
    val home = line("""<path d="M4 11.5 12 5l8 6.500M6.500 10v9h11v-9"/>""")

    val pc = line("""<rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/>""")
    val switch = line("""<rect x="2" y="6" width="20" height="12" rx="4"/><path d="M7 6v12M17 6v12"/>""")
    val tv = line("""<rect x="2.5" y="6" width="19" height="12" rx="1.5"/><path d="M7 21h10M9 2.500l3 3.500 3-3.500"/>""")
    val other = plus

    val play = line("""<path d="M7 4.500v15l12-7.500z"/>""")
    val pad = line("""<path d="M7 7h10a5 5 0 0 1 4.800 4l.9 4a2.600 2.600 0 0 1-4.500 2.200L16 15H8l-2.200 2.200A2.600 2.600 0 0 1 1.300 15l.9-4A5 5 0 0 1 7 7zM8 9.500v3M6.500 11h3M16 11h.01"/>""")
    val options = line("""<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2"/><circle cx="9" cy="17" r="2"/>""")

    val landscape = line("""<rect x="2" y="6" width="20" height="12" rx="3"/><circle cx="5.5" cy="12" r=".6"/>""")
    val portrait = line("""<rect x="6" y="2" width="12" height="20" rx="3"/><circle cx="12" cy="5" r=".6"/>""")
    val flipped = line("""<rect x="2" y="6" width="20" height="12" rx="3"/><circle cx="18.5" cy="12" r=".6"/>""")
    val follow = line("""<rect x="8" y="5" width="9" height="14" rx="2"/><path d="M4 9a9 9 0 0 1 4-6M20 15a9 9 0 0 1-4 6"/>""")

    val gyro = line("""<path d="M4 12a8 8 0 0 1 14-5.300M20 12a8 8 0 0 1-14 5.300M18 3v4h-4M6 21v-4h4"/>""")
    val steer = line("""<circle cx="12" cy="12" r="8.5"/><path d="M3.500 12h17M12 12v8.500"/>""")
    val aim = line("""<path d="M4 8V4h4M16 4h4v4M20 16v4h-4M8 20H4v-4"/><circle cx="12" cy="12" r="2.500"/>""")
    val center = line("""<circle cx="12" cy="12" r="7"/><path d="M12 2v6M12 16v6M2 12h6M16 12h6"/>""")
    val rumble = line("""<rect x="8" y="4" width="8" height="16" rx="2"/><path d="M4 9v6M20 9v6"/>""")
    val nfc = line("""<path d="M6 8a8 8 0 0 1 0 8M10 6a12 12 0 0 1 0 12M14 4a16 16 0 0 1 0 16"/>""")
    val moon = line("""<path d="M19 14.500A8 8 0 1 1 9.500 5a6.500 6.500 0 0 0 9.500 9.500z"/>""")
    val close = line("""<path d="M6 6l12 12M18 6 6 18"/>""")
    val kart = line("""<path d="M3 15h18M6 15l2-5h6l3 5M14 10h3"/><circle cx="7" cy="17.5" r="2"/><circle cx="17" cy="17.5" r="2"/>""")
    val cap = line("""<path d="M4 16c0-6 3-9 8-9s8 3 8 9M2 16h20M9 11h6"/>""")

    val next = line("""<path d="m9 5 7 7-7 7"/>""")
    val previous = line("""<path d="m15 5-7 7 7 7"/>""")
    val up = line("""<path d="m6 15 6-6 6 6"/>""")
    val down = line("""<path d="m6 9 6 6 6-6"/>""")
    val bin = line("""<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5"/>""")
    val skins = line("""<path d="M12 3a9 9 0 0 0 0 18c1.500 0 2-1 1.500-2.200-.6-1.400.2-2.800 1.800-2.800H18a3 3 0 0 0 3-3c0-5.500-4-10-9-10z"/><path d="M7.500 12.500h.01M9.500 8h.01M14.500 8h.01"/>""")
    private const val HEART = "M12 20C5 15 3 12 3 8.500A4.500 4.500 0 0 1 12 7a4.500 4.500 0 0 1 9 1.500C21 12 19 15 12 20z"
    val cable = line("""<path d="M8 3v5M16 3v5M6 8h12v3a6 6 0 0 1-12 0zM12 17v4"/>""")
    val heart = line("""<path d="$HEART"/>""")
    val heartFull = Svg("""<path d="$HEART" fill="currentColor"/>""", 24f, 24f)

    /** Signs of the PlayStation buttons, by position. */
    val shapes = mapOf(
        "Y" to """<path d="M12 4 21 19.500H3z"/>""", "B" to """<circle cx="12" cy="12" r="8.5"/>""",
        "A" to """<path d="m5 5 14 14M19 5 5 19"/>""", "X" to """<rect x="4" y="4" width="16" height="16"/>""",
    ).mapValues { Svg("""<g fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">${it.value}</g>""", 24f, 24f) }
    val pen = line("""<path d="M4 20l1-4L16 5l3 3L8 19zM14 7l3 3"/>""")
}
