package com.ngstudio.brainlogic.core

/**
 * The 16 original Glyph Lock icons as SVG path data in a 100×100 box, filled with the even-odd rule.
 * This file is the single source: the app draws them with Compose's PathParser, and
 * SimulationTest.exportGlyphs writes the SVG files in godot/art/glyphs from the same strings for the Godot playfield.
 */
object Glyphs {
    val names = listOf(
        "Star", "Moon", "Bolt", "Flame", "Drop", "Leaf", "Crown", "Gem",
        "Key", "Bell", "Anchor", "Shell", "Planet", "Eye", "Heart", "Comet",
    )

    private fun circle(cx: Double, cy: Double, r: Double) =
        "M${cx - r} $cy A$r $r 0 1 0 ${cx + r} $cy A$r $r 0 1 0 ${cx - r} $cy Z"

    private fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double, rot: Double) : String {
        val a = Math.toRadians(rot)
        val x1 = cx - rx * kotlin.math.cos(a); val y1 = cy - rx * kotlin.math.sin(a)
        val x2 = cx + rx * kotlin.math.cos(a); val y2 = cy + rx * kotlin.math.sin(a)
        fun f(d: Double) = "%.2f".format(java.util.Locale.US, d)
        return "M${f(x1)} ${f(y1)} A$rx $ry $rot 1 0 ${f(x2)} ${f(y2)} A$rx $ry $rot 1 0 ${f(x1)} ${f(y1)} Z"
    }

    val paths: List<String> = listOf(
        // Star
        "M50 8 L61.2 36.6 L91.9 38.4 L68.1 57.9 L75.9 87.6 L50 71 L24.1 87.6 L31.9 57.9 L8.1 38.4 L38.8 36.6 Z",
        // Moon (crescent)
        "M62 6 A44 44 0 1 0 94 64 A36 36 0 0 1 62 6 Z",
        // Bolt
        "M60 4 L18 56 L46 56 L36 96 L82 40 L54 40 L64 4 Z",
        // Flame, with an inner tongue cut out
        "M50 4 C62 26 84 36 84 62 C84 82 68 96 50 96 C32 96 16 82 16 62 C16 46 28 36 34 24 C36 36 42 42 48 44 C46 30 46 16 50 4 Z " +
            "M50 58 C56 66 64 70 64 80 C64 87 58 92 50 92 C42 92 36 87 36 80 C36 72 44 68 50 58 Z",
        // Drop with a shine
        "M50 4 C66 30 84 46 84 64 C84 84 68 96 50 96 C32 96 16 84 16 64 C16 46 34 30 50 4 Z " +
            "M30 62 C30 54 34 48 38 44 C36 52 36 58 38 66 Z",
        // Leaf with a vein
        "M12 88 C12 40 44 12 92 8 C92 56 62 86 16 90 Z M20 80 L70 28 L74 32 L24 84 Z",
        // Crown
        "M10 76 L16 28 L34 50 L50 14 L66 50 L84 28 L90 76 Z M12 82 L88 82 L88 94 L12 94 Z",
        // Gem with facets
        "M28 10 L72 10 L94 38 L50 94 L6 38 Z M30 40 L70 40 L50 78 Z M34 16 L66 16 L72 32 L28 32 Z",
        // Key
        circle(30.0, 32.0, 24.0) + " " + circle(30.0, 32.0, 10.0) + " M48 46 L54 52 L94 90 L88 96 L82 90 L76 96 L70 90 L76 84 Z",
        // Bell
        "M50 6 C30 6 22 24 22 44 L22 64 L10 78 L90 78 L78 64 L78 44 C78 24 70 6 50 6 Z M38 84 A12 12 0 0 0 62 84 Z",
        // Anchor
        circle(50.0, 14.0, 10.0) + " " + circle(50.0, 14.0, 4.5) +
            " M46 26 L54 26 L54 82 L46 82 Z M28 34 L44 34 L44 42 L28 42 Z M56 34 L72 34 L72 42 L56 42 Z" +
            " M12 56 L22 50 C24 68 34 80 44 83 L44 85 L56 85 L56 83 C66 80 76 68 78 50 L88 56 C84 80 68 95 50 95 C32 95 16 80 12 56 Z",
        // Shell (scallop) with ridges
        "M50 94 L12 46 C12 22 30 6 50 6 C70 6 88 22 88 46 Z M48 86 L30 18 L34 16 L50 84 Z M50 84 L48 12 L52 12 L50 84 Z M50 84 L66 16 L70 18 L52 86 Z",
        // Planet with a ring
        circle(50.0, 50.0, 25.0) + " " + ellipse(50.0, 50.0, 46.0, 14.0, -18.0) + " " + ellipse(50.0, 50.0, 35.0, 7.0, -18.0),
        // Eye
        "M4 50 C24 16 76 16 96 50 C76 84 24 84 4 50 Z " + circle(50.0, 50.0, 19.0) + " " + circle(50.0, 50.0, 8.0),
        // Heart
        "M50 90 C20 70 6 52 6 34 C6 18 18 8 32 8 C40 8 46 12 50 20 C54 12 60 8 68 8 C82 8 94 18 94 34 C94 52 80 70 50 90 Z",
        // Comet
        circle(68.0, 32.0, 18.0) + " M52 46 L58 52 L18 90 Z M48 34 L50 42 L6 60 Z M60 54 L66 54 L40 96 Z",
    )

    fun svg(index: Int, fill: String = "#ffffff"): String =
        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="256" height="256">""" +
            """<path fill="$fill" fill-rule="evenodd" d="${paths[index]}"/></svg>"""
}
