package dev.unvoid.originceiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MessageIslandColorsTest {

    @Test
    fun encodeAndDecode_handlesAutoAndSignedArgbSafely() {
        assertEquals("0", MessageIslandColors.encodeSetting(MessageIslandColors.AUTO))
        assertEquals(MessageIslandColors.AUTO, MessageIslandColors.decodeSetting("0"))
        assertEquals(MessageIslandColors.AUTO, MessageIslandColors.decodeSetting(null))
        assertEquals(MessageIslandColors.AUTO, MessageIslandColors.decodeSetting(""))

        // 0xFFFFFFFF (-1 in signed Int) must encode as unsigned positive decimal so `settings put` never sees a `-` flag
        val white = 0xFFFFFFFF.toInt()
        val encodedWhite = MessageIslandColors.encodeSetting(white)
        assertFalse("Encoded color must not start with '-'", encodedWhite.startsWith("-"))
        assertEquals("4294967295", encodedWhite)
        assertEquals(white, MessageIslandColors.decodeSetting(encodedWhite))

        val navy = 0xEB0F2942.toInt()
        val encodedNavy = MessageIslandColors.encodeSetting(navy)
        assertFalse(encodedNavy.startsWith("-"))
        assertEquals(navy, MessageIslandColors.decodeSetting(encodedNavy))
    }

    @Test
    fun parseHexColor_supports6And8DigitHexAndEnforcesMinimumAlpha() {
        assertEquals(0xFF1D4ED8.toInt(), MessageIslandColors.parseHexColor("#1D4ED8"))
        assertEquals(0xEB1D4ED8.toInt(), MessageIslandColors.parseHexColor("#EB1D4ED8"))
        // Alpha 0x05 is clamped to minimum 0x33 (20%) so the island background never turns invisible
        assertEquals(0x331D4ED8, MessageIslandColors.parseHexColor("#051D4ED8"))
        assertNull(MessageIslandColors.parseHexColor("#12345"))
    }

    @Test
    fun resolve_autoAndCustomCombinationsBehaveCorrectly() {
        // 1. Both Auto: capsule stays stock (0), expanded card uses sampled adaptive colors
        val autoBoth = MessageIslandColors.resolve(
            sampledBg = 0xCC111111.toInt(),
            customBg = MessageIslandColors.AUTO,
            customText = MessageIslandColors.AUTO
        )
        assertEquals(MessageIslandColors.AUTO, autoBoth.capsuleBgColor)
        assertEquals(MessageIslandColors.AUTO, autoBoth.capsuleTextColor)
        assertEquals(0xFFFFFFFF.toInt(), autoBoth.primaryTextColor)

        // 2. White custom background + Auto text: both capsule and expanded card switch to dark text automatically
        val lightBgAutoText = MessageIslandColors.resolve(
            sampledBg = 0xCC000000.toInt(),
            customBg = 0xF2FFFFFF.toInt(),
            customText = MessageIslandColors.AUTO
        )
        assertEquals(0xF2FFFFFF.toInt(), lightBgAutoText.cardBgColor)
        assertEquals(0xF2FFFFFF.toInt(), lightBgAutoText.capsuleBgColor)
        assertEquals(0xE6000000.toInt(), lightBgAutoText.primaryTextColor)
        assertEquals(0xE6000000.toInt(), lightBgAutoText.capsuleTextColor)

        // 3. Custom background + Custom font color: both capsule and expanded card apply exact user choices
        val customBg = 0xEB0F2942.toInt()
        val customFg = 0xFFFBBF24.toInt()
        val fullCustom = MessageIslandColors.resolve(
            sampledBg = 0xCC000000.toInt(),
            customBg = customBg,
            customText = customFg
        )
        assertEquals(customBg, fullCustom.cardBgColor)
        assertEquals(customBg, fullCustom.capsuleBgColor)
        assertEquals(customFg, fullCustom.primaryTextColor)
        assertEquals(customFg, fullCustom.capsuleTextColor)
    }

    @Test
    fun hsvRoundTrip_preservesColorComponents() {
        val original = 0xEB1D4ED8.toInt()
        val hsv = MessageIslandColors.argbToHsv(original)
        val rebuilt = MessageIslandColors.hsvToArgb(0xEB, hsv[0], hsv[1], hsv[2])
        assertEquals((original ushr 24) and 0xFF, (rebuilt ushr 24) and 0xFF)
        assertTrue(kotlin.math.abs(((original ushr 16) and 0xFF) - ((rebuilt ushr 16) and 0xFF)) <= 1)
        assertTrue(kotlin.math.abs(((original ushr 8) and 0xFF) - ((rebuilt ushr 8) and 0xFF)) <= 1)
        assertTrue(kotlin.math.abs((original and 0xFF) - (rebuilt and 0xFF)) <= 1)
    }

    @Test
    fun manifestAndXposedAssets_guaranteeDesktopLauncherAndIsolatedScope() {
        val projectAppDir = File(System.getProperty("user.dir") ?: ".").let { cwd ->
            if (File(cwd, "src/main/AndroidManifest.xml").exists()) cwd else File(cwd, "app")
        }
        val manifest = File(projectAppDir, "src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml should exist", manifest.exists())
        val xml = manifest.readText()
        assertTrue("MainActivity must declare ACTION_MAIN", xml.contains("android.intent.action.MAIN"))
        assertTrue("MainActivity must declare CATEGORY_LAUNCHER for desktop icon visibility", xml.contains("android.intent.category.LAUNCHER"))
        assertFalse("Must not replace launcher icon with MODULE_SETTINGS", xml.contains("de.robv.android.xposed.category.MODULE_SETTINGS"))
        assertTrue("Must declare xposedmodule meta-data", xml.contains("android:name=\"xposedmodule\""))

        val xposedInit = File(projectAppDir, "src/main/assets/xposed_init")
        assertTrue(xposedInit.exists())
        assertEquals("dev.unvoid.originceiler.CircleToSearchHook", xposedInit.readText().trim())

        val xposedScope = File(projectAppDir, "src/main/assets/xposed_scope")
        assertTrue(xposedScope.exists())
        val scopes = xposedScope.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(listOf("com.android.systemui", "com.vivo.systemuiplugin"), scopes)
        assertNotNull(OriginIslandLiveUpdatesHook.SETTING_MSG_BG_COLOR)
        assertNotNull(OriginIslandLiveUpdatesHook.SETTING_MSG_TEXT_COLOR)
    }
}
