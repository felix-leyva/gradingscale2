package de.felixlf.gradingscale2.tools.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComposePreviewRendererTest {

    @Test
    fun formFactorsMatchCanonicalPreviewDimensions() {
        assertEquals(411, PreviewFormFactor.Phone.widthDp)
        assertEquals(891, PreviewFormFactor.Phone.heightDp)
        assertEquals(1.5f, PreviewFormFactor.Phone.density)

        assertEquals(673, PreviewFormFactor.Foldable.widthDp)
        assertEquals(841, PreviewFormFactor.Foldable.heightDp)
        assertEquals(1.5f, PreviewFormFactor.Foldable.density)

        assertEquals(1280, PreviewFormFactor.Tablet.widthDp)
        assertEquals(800, PreviewFormFactor.Tablet.heightDp)
        assertEquals(1.0f, PreviewFormFactor.Tablet.density)

        assertEquals(1920, PreviewFormFactor.Desktop.widthDp)
        assertEquals(1080, PreviewFormFactor.Desktop.heightDp)
        assertEquals(1.0f, PreviewFormFactor.Desktop.density)
    }

    @Test
    fun configRoundsPixelDimensionsAndAllowsZeroFrameTimings() {
        val phoneConfig = PreviewRenderConfig.forFormFactor(
            filename = "phone.png",
            formFactor = PreviewFormFactor.Phone,
            warmupFrames = 0,
            frameStepMillis = 0L,
            framePauseMillis = 0L,
        )
        assertEquals(617, phoneConfig.widthPx)
        assertEquals(1337, phoneConfig.heightPx)

        val tabletConfig = PreviewRenderConfig.forFormFactor(
            filename = "tablet.png",
            formFactor = PreviewFormFactor.Tablet,
        )
        assertEquals(1280, tabletConfig.widthPx)
        assertEquals(800, tabletConfig.heightPx)
    }

    @Test
    fun configRejectsInvalidPreconditions() {
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "", widthDp = 100, heightDp = 100, density = 1f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "   ", widthDp = 100, heightDp = 100, density = 1f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 0, heightDp = 100, density = 1f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = -10, heightDp = 100, density = 1f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 0, density = 1f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 0f)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = Float.NaN)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = Float.POSITIVE_INFINITY)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 1f, warmupFrames = -1)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 1f, frameStepMillis = -1L)
        }
        assertFailsWith<IllegalArgumentException> {
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 1f, framePauseMillis = -1L)
        }
    }

    @Test
    fun configCarriesFontScale_andDefaultsToOne() {
        val defaultConfig = PreviewRenderConfig(filename = "a.png", widthDp = 320, heightDp = 640, density = 1.5f)
        assertEquals(1f, defaultConfig.fontScale)
        assertEquals(
            1f,
            PreviewRenderConfig.forFormFactor(filename = "phone.png", formFactor = PreviewFormFactor.Phone).fontScale,
        )

        val scaledConfig = defaultConfig.copy(fontScale = 2f)
        assertEquals(2f, scaledConfig.fontScale)
        assertEquals(480, defaultConfig.widthPx)
        assertEquals(960, defaultConfig.heightPx)
        assertEquals(defaultConfig.widthPx, scaledConfig.widthPx)
        assertEquals(defaultConfig.heightPx, scaledConfig.heightPx)
    }

    @Test
    fun configRejectsInvalidFontScale() {
        listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY).forEach { invalidScale ->
            assertFailsWith<IllegalArgumentException>("fontScale $invalidScale must be rejected") {
                PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 1f, fontScale = invalidScale)
            }
        }
        assertEquals(
            0.01f,
            PreviewRenderConfig(filename = "a.png", widthDp = 100, heightDp = 100, density = 1f, fontScale = 0.01f).fontScale,
        )
    }

    @Test
    fun renderToPng_appliesFontScale() {
        val tempRoot = Files.createTempDirectory("preview-renderer-font-scale").toFile()
        try {
            val normalWidth = measuredTextWidthPx(tempRoot, fontScale = 1f)
            val doubledWidth = measuredTextWidthPx(tempRoot, fontScale = 2f)

            assertTrue(normalWidth > 0, "Expected the sample text to be laid out")
            assertTrue(
                doubledWidth > normalWidth * 3 / 2,
                "Expected fontScale 2 to widen the text: 1x = $normalWidth px, 2x = $doubledWidth px",
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun measuredTextWidthPx(
        outputDir: File,
        fontScale: Float,
    ): Int {
        var measuredWidth = 0
        val config = PreviewRenderConfig(
            filename = "text-$fontScale.png",
            widthDp = 400,
            heightDp = 100,
            density = 1f,
            fontScale = fontScale,
            warmupFrames = 1,
            frameStepMillis = 16L,
            framePauseMillis = 0L,
        )
        ComposePreviewRenderer.renderToPng(File(outputDir, config.filename), config) {
            BasicText(text = "WWWW", onTextLayout = { layout -> measuredWidth = layout.size.width })
        }
        return measuredWidth
    }

    @Test
    fun outputResolverAppliesSystemPropertyOverEnvAndRejectsBlank() {
        assertEquals(
            File("/prop/dir"),
            PreviewOutputResolver.resolve(systemProperty = "/prop/dir", envValue = "/env/dir"),
        )
        assertEquals(
            File("/prop/trimmed"),
            PreviewOutputResolver.resolve(systemProperty = "  /prop/trimmed  ", envValue = "/env/dir"),
        )
        assertEquals(
            File("/env/dir"),
            PreviewOutputResolver.resolve(systemProperty = "   ", envValue = "/env/dir"),
        )
        assertEquals(
            File("/env/dir"),
            PreviewOutputResolver.resolve(systemProperty = null, envValue = "/env/dir"),
        )
        assertNull(PreviewOutputResolver.resolve(systemProperty = "", envValue = "   "))
        assertNull(PreviewOutputResolver.resolve(systemProperty = null, envValue = null))
    }

    @Test
    fun renderToPngCreatesValidPngInNestedDirectory() {
        val tempRoot = Files.createTempDirectory("preview-renderer-test").toFile()
        try {
            val outputFile = File(tempRoot, "nested/sample.png")
            val config = PreviewRenderConfig(
                filename = "sample.png",
                widthDp = 64,
                heightDp = 48,
                density = 1.0f,
                warmupFrames = 1,
                frameStepMillis = 16L,
                framePauseMillis = 0L,
            )

            val result = ComposePreviewRenderer.renderToPng(outputFile, config) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFF336699)))
            }

            assertEquals(outputFile, result)
            assertTrue(result.exists())
            val bytes = result.readBytes()
            assertTrue(bytes.size > PNG_MAGIC_HEADER.size, "Expected non-empty PNG payload")
            assertEquals(
                PNG_MAGIC_HEADER.toList(),
                bytes.take(PNG_MAGIC_HEADER.size),
                "Expected standard 8-byte PNG signature",
            )
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun renderIfEnabledSkipsBlockWhenDisabled() {
        val previousProperty = System.getProperty(PreviewOutputResolver.OUTPUT_DIR_PROPERTY)
        var invoked = false
        try {
            System.clearProperty(PreviewOutputResolver.OUTPUT_DIR_PROPERTY)
            if (PreviewOutputResolver.resolve() == null) {
                val files = ComposePreviewRenderer.renderIfEnabled(subdir = "ignored") {
                    invoked = true
                }
                assertTrue(files.isEmpty())
                assertTrue(!invoked, "Expected renderIfEnabled not to invoke block when disabled")
            }
        } finally {
            if (previousProperty != null) {
                System.setProperty(PreviewOutputResolver.OUTPUT_DIR_PROPERTY, previousProperty)
            }
        }
    }

    private companion object {
        val PNG_MAGIC_HEADER = byteArrayOf(
            0x89.toByte(),
            'P'.code.toByte(),
            'N'.code.toByte(),
            'G'.code.toByte(),
            0x0D.toByte(),
            0x0A.toByte(),
            0x1A.toByte(),
            0x0A.toByte(),
        )
    }
}
