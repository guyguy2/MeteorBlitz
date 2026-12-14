package com.happypuppy.meteorblitz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class LauncherIconAssetTest {

    private val repoRoot: File by lazy {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        dir
    }

    private val resDir: File get() = File(repoRoot, "app/src/main/res")

    @Test
    fun adaptiveLauncherIconsReferenceRedesignedLayers() {
        for (name in listOf("ic_launcher.xml", "ic_launcher_round.xml")) {
            val xml = File(resDir, "mipmap-anydpi/$name").readText()
            assertTrue("$name missing drawable background", xml.contains("@drawable/ic_launcher_background"))
            assertTrue("$name missing foreground", xml.contains("@drawable/ic_launcher_foreground"))
            assertTrue("$name missing monochrome", xml.contains("@drawable/ic_launcher_monochrome"))
        }
    }

    @Test
    fun foregroundAndMonochromeFocalArtworkStayWithin66dpSafeZone() {
        val safeRadius = 33.0
        for (name in listOf("ic_launcher_foreground.xml", "ic_launcher_monochrome.xml")) {
            val file = File(resDir, "drawable/$name")
            assertTrue("Missing $name", file.exists())
            val maxRadius = computeMaxFocalRadius(file)
            assertTrue(
                "$name focal artwork exceeds 66dp safe radius (33.0): got $maxRadius",
                maxRadius <= safeRadius,
            )
            assertTrue(
                "$name focal artwork is unexpectedly tiny: maxRadius=$maxRadius",
                maxRadius >= 24.0,
            )
        }
    }

    @Test
    fun allIconVectorsUse108dpViewport() {
        val vectors = listOf(
            "ic_launcher_background.xml",
            "ic_launcher_foreground.xml",
            "ic_launcher_monochrome.xml",
            "ic_splash.xml",
        )
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for (name in vectors) {
            val doc = factory.newDocumentBuilder().parse(File(resDir, "drawable/$name"))
            val root = doc.documentElement
            assertEquals("vector", root.tagName)
            assertEquals("108", root.getAttributeNS(ANDROID_NS, "viewportWidth"))
            assertEquals("108", root.getAttributeNS(ANDROID_NS, "viewportHeight"))
        }
    }

    @Test
    fun storeIconIsOpaque512x512PngUnderOneMegabyte() {
        val iconFile = File(repoRoot, "docs/store-assets/icon_512.png")
        assertTrue("Missing docs/store-assets/icon_512.png", iconFile.exists())
        assertTrue("icon_512.png exceeds 1 MB", iconFile.length() <= 1_048_576L)

        val image = ImageIO.read(iconFile)
        assertEquals(512, image.width)
        assertEquals(512, image.height)
        assertFalse("icon_512.png must not have an alpha channel", image.colorModel.hasAlpha())
    }

    private fun computeMaxFocalRadius(file: File): Double {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val root = factory.newDocumentBuilder().parse(file).documentElement
        var maxR = 0.0

        fun walk(node: org.w3c.dom.Element, transform: (Double, Double) -> Pair<Double, Double>) {
            val children = node.childNodes
            for (idx in 0 until children.length) {
                val child = children.item(idx) as? org.w3c.dom.Element ?: continue
                when (child.tagName) {
                    "group" -> {
                        val tx = child.getAttributeNS(ANDROID_NS, "translateX").toDoubleOrNull() ?: 0.0
                        val ty = child.getAttributeNS(ANDROID_NS, "translateY").toDoubleOrNull() ?: 0.0
                        val rotRad = Math.toRadians(child.getAttributeNS(ANDROID_NS, "rotation").toDoubleOrNull() ?: 0.0)
                        val sx = child.getAttributeNS(ANDROID_NS, "scaleX").toDoubleOrNull() ?: 1.0
                        val sy = child.getAttributeNS(ANDROID_NS, "scaleY").toDoubleOrNull() ?: 1.0
                        val c = cos(rotRad)
                        val s = sin(rotRad)
                        walk(child) { x, y ->
                            val x2 = x * sx
                            val y2 = y * sy
                            transform(x2 * c - y2 * s + tx, x2 * s + y2 * c + ty)
                        }
                    }

                    "path" -> {
                        val d = child.getAttributeNS(ANDROID_NS, "pathData")
                        // Skip rectangular bounding boxes used solely for soft ambient radial glows.
                        if (d.contains('H') && d.contains('V')) continue
                        val tokens = PATH_TOKEN_REGEX.findAll(d).map { it.value }.toList()
                        var i = 0
                        var cmd = ""
                        while (i < tokens.size) {
                            val tok = tokens[i]
                            if (tok.length == 1 && tok[0].isLetter()) {
                                cmd = tok
                                i++
                                continue
                            }
                            when (cmd) {
                                "M", "L", "T" -> {
                                    val (wx, wy) = transform(tokens[i].toDouble(), tokens[i + 1].toDouble())
                                    maxR = maxOf(maxR, hypot(wx - 54.0, wy - 54.0))
                                    i += 2
                                }

                                "C" -> {
                                    val (wx, wy) = transform(tokens[i + 4].toDouble(), tokens[i + 5].toDouble())
                                    maxR = maxOf(maxR, hypot(wx - 54.0, wy - 54.0))
                                    i += 6
                                }

                                "A" -> {
                                    val (wx, wy) = transform(tokens[i + 5].toDouble(), tokens[i + 6].toDouble())
                                    maxR = maxOf(maxR, hypot(wx - 54.0, wy - 54.0))
                                    i += 7
                                }

                                else -> i++
                            }
                        }
                    }
                }
            }
        }

        walk(root) { x, y -> x to y }
        return maxR
    }

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        val PATH_TOKEN_REGEX = Regex("[A-Za-z]|[-+]?\\d*\\.?\\d+")
    }
}
