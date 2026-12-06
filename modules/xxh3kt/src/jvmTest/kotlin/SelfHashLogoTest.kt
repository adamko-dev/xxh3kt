package dev.adamko.xxh3kt

import de.infix.testBalloon.framework.core.testSuite
import io.kotest.matchers.shouldBe
import kotlin.io.encoding.Base64
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

/**
 * Draws a 4×4 logo from the hash of "xxh3kt", and a banner with the logo and the name.
 *
 * Every tile starts as Kotlin purple. Each of the hash's 16 bytes rotates one tile's hue by `(byte - 128) / 2` degrees
 * (0x00 = -64°, 0x80 = 0°, 0xff = +63°), using an SVG `hueRotate` filter, so every tile stays between blue and
 * magenta.
 *
 * Writes `build/logo/xxh3kt-grid.svg` and `build/logo/xxh3kt-banner.svg`.
 */
val SelfHashLogoTest by testSuite {
  val hash = Xxh3.hash("xxh3kt".encodeToByteArray())
  val bytes = hash.chunked(2).map { it.toInt(16) }

  test("hash bytes") {
    hash shouldBe "f49887ee1b3dddf0c1d46a5316b9b0b9"
    bytes shouldBe listOf(
      0xf4, 0x98, 0x87, 0xee,
      0x1b, 0x3d, 0xdd, 0xf0,
      0xc1, 0xd4, 0x6a, 0x53,
      0x16, 0xb9, 0xb0, 0xb9,
    )
  }

  test("logo svg") {
    writeLogo("xxh3kt-logo.svg", gridSvg(bytes))
  }

  test("banner svg") {
    writeLogo("xxh3kt-banner.svg", bannerSvg(bytes))
  }
}

private fun writeLogo(name: String, svg: String) {
  val output = Path("build/logo/$name")
  output.parent.createDirectories()
  output.writeText(svg)
  println("Wrote ${output.toAbsolutePath()}")
}

/** Kotlin purple. Every tile starts as this colour before its hue is rotated. */
private const val BASE_COLOUR = "#7f52ff"

/** Background behind the tiles: eigengrau (#16161d) nudged towards Kotlin purple. */
private const val BACKGROUND = "#1c1830"

private const val COLUMNS = 4
private const val TILE = 48
private const val GAP = 6

/** Corner radius of the [BACKGROUND] square. The tiles' outer corners use `RADIUS - GAP`, so the two curves are parallel. */
private const val RADIUS = 10

/** Width and height of the logo. */
private const val LOGO_SIZE = GAP + COLUMNS * (TILE + GAP)

/**
 * One [BASE_COLOUR] tile per byte, hue-rotated by `(byte - 128) / 2` degrees, on a [BACKGROUND] square.
 *
 * [x] and [y] place the logo when it is nested inside another SVG, such as the banner.
 */
private fun gridSvg(bytes: List<Int>, x: Int = 0, y: Int = 0): String {
  val size = LOGO_SIZE
  val inner = size - 2 * GAP
  return buildString {
    appendLine("""<svg xmlns="http://www.w3.org/2000/svg" x="$x" y="$y" width="$size" height="$size" viewBox="0 0 $size $size">""")
    appendLine("""  <title>xxh3kt</title>""")
    appendLine("""  <defs>""")
    bytes.forEachIndexed { i, byte ->
      appendLine("""    <filter id="tile-$i"><feColorMatrix type="hueRotate" values="${(byte - 128) / 2}" /></filter>""")
    }
    appendLine("""    <clipPath id="tiles"><rect x="$GAP" y="$GAP" width="$inner" height="$inner" rx="${RADIUS - GAP}" /></clipPath>""")
    appendLine("""  </defs>""")
    appendLine("""  <rect width="$size" height="$size" fill="$BACKGROUND" rx="$RADIUS" />""")
    appendLine("""  <g clip-path="url(#tiles)">""")
    bytes.forEachIndexed { i, _ ->
      val tileX = GAP + (i % COLUMNS) * (TILE + GAP)
      val tileY = GAP + (i / COLUMNS) * (TILE + GAP)
      appendLine("""    <rect x="$tileX" y="$tileY" width="$TILE" height="$TILE" fill="$BASE_COLOUR" filter="url(#tile-$i)" />""")
    }
    appendLine("""  </g>""")
    appendLine("</svg>")
  }
}

//region Banner

/** Space around the logo, between the logo and the name, and after the name. */
private const val BANNER_MARGIN = 39
private const val BANNER_HEIGHT = LOGO_SIZE + 2 * BANNER_MARGIN
private const val FONT_SIZE = 160
private const val NAME = "xxh3kt"

/**
 * Each JetBrains Mono character is 0.6 em wide, but the visible letters start and end about 0.05 em inside that.
 * Trimming it off both ends makes the gaps either side of the name match [BANNER_MARGIN].
 */
private const val CHAR_WIDTH = FONT_SIZE * 0.6
private const val SIDE_BEARING = FONT_SIZE * 0.05
private val NAME_WIDTH = (NAME.length * CHAR_WIDTH - 2 * SIDE_BEARING).toInt()

/** Sized to fit the logo and the name, with [BANNER_MARGIN] in every gap. */
private val BANNER_WIDTH = BANNER_MARGIN + LOGO_SIZE + BANNER_MARGIN + NAME_WIDTH + BANNER_MARGIN

/**
 * JetBrains Mono Regular (SIL Open Font License 1.1), cut down to only the glyphs in "xxh3kt":
 * https://fonts.googleapis.com/css2?family=JetBrains+Mono&text=xxh3kt
 *
 * Embedded in the SVG because images on GitHub and in `<img>` tags can't load external fonts.
 */
private val fontBase64: String by lazy {
  val font = object {}.javaClass.getResource("/jetbrains-mono-xxh3kt.woff2")
    ?: error("Missing test resource jetbrains-mono-xxh3kt.woff2")
  Base64.encode(font.readBytes())
}

/** The logo on the left and "xxh3kt" on the right, white on black, like the Dokkatoo banner. */
private fun bannerSvg(bytes: List<Int>): String {
  val textX = (BANNER_MARGIN + LOGO_SIZE + BANNER_MARGIN - SIDE_BEARING).toInt()
  // Rendered 480 px tall, like the Dokkatoo banner.
  val height = 480
  val width = BANNER_WIDTH * height / BANNER_HEIGHT
  // JetBrains Mono's lowercase ascenders are about 0.73 em tall; drop the baseline by half that to centre the name.
  val baseline = BANNER_HEIGHT / 2 + (FONT_SIZE * 0.73 / 2).toInt()
  return buildString {
    appendLine("""<svg xmlns="http://www.w3.org/2000/svg" width="$width" height="$height" viewBox="0 0 $BANNER_WIDTH $BANNER_HEIGHT">""")
    appendLine("""  <title>xxh3kt</title>""")
    appendLine("""  <defs>""")
    appendLine("""    <style>""")
    appendLine("""      @font-face {""")
    appendLine("""        font-family: 'JetBrains Mono';""")
    appendLine("""        src: url(data:font/woff2;base64,$fontBase64) format('woff2');""")
    appendLine("""      }""")
    appendLine("""    </style>""")
    appendLine("""  </defs>""")
    appendLine("""  <rect width="100%" height="100%" fill="black" />""")
    append(gridSvg(bytes, x = BANNER_MARGIN, y = BANNER_MARGIN).prependIndent("  "))
    appendLine()
    appendLine("""  <text x="$textX" y="$baseline" font-family="'JetBrains Mono', monospace" font-size="$FONT_SIZE" fill="white">$NAME</text>""")
    appendLine("</svg>")
  }
}

//endregion
