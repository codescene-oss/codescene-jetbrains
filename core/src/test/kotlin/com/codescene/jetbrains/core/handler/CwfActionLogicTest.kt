package com.codescene.jetbrains.core.handler

import com.codescene.jetbrains.core.models.message.OpenDocsForFunction
import com.codescene.jetbrains.core.models.shared.Fn
import com.codescene.jetbrains.core.models.shared.RangeCamelCase
import com.codescene.jetbrains.core.util.TelemetryEvents
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Path
import java.nio.file.Paths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CwfActionLogicTest {
    @Test
    fun `isUrlAllowed accepts known allowed https destinations`() {
        val allowedUrls =
            listOf(
                "https://codescene.io/docs/page",
                "https://docs.codescene.io/page",
                "https://codescene.com/product/free-trial",
                "https://supporthub.codescene.com/kb-tickets/new",
                "https://helpcenter.codescene.com/articles/a",
                "https://forms.clickup.com/form/a",
                "https://refactoring.com/catalog/replaceTempWithQuery.html",
                "https://en.wikipedia.org/wiki/Code_smell",
                "https://blog.ploeh.dk/2018/08/27/on-constructor-over-injection/",
            )

        allowedUrls.forEach { url ->
            assertEquals(url, true, isUrlAllowed(url))
        }
    }

    @Test
    fun `isUrlAllowed rejects malformed and bypass URLs`() {
        val rejectedUrls =
            listOf(
                "https://example.com",
                "https://codescene.io.evil.com/foo",
                "https://codescene.io@evil.test",
                "http://codescene.io",
                "https://codescene.io:444/foo",
                "",
                "   ",
                "/relative/path",
                "not a url",
                "https:///missing-host",
                "https://codescene.io.",
                "https://blog.ploeh.dk/2018/08/27/other-article/",
            )

        rejectedUrls.forEach { url ->
            assertEquals(url, false, isUrlAllowed(url))
        }
    }

    @Test
    fun `isCwfLocalFilePathAllowed rejects blank uri and paths outside roots`() {
        val root = createCwfGuardRoot()
        val roots = listOf(root)

        val outsideRoot =
            Paths
                .get(root)
                .resolveSibling("cwf-guard-outside")
                .resolve("secret.txt")
                .toAbsolutePath()
                .normalize()
                .toString()

        assertFalse(isCwfLocalFilePathAllowed("", roots))
        assertFalse(isCwfLocalFilePathAllowed("file:///etc/passwd", roots))
        assertFalse(isCwfLocalFilePathAllowed(outsideRoot, roots))
        assertFalse(isCwfLocalFilePathAllowed("../../../cwf-guard-outside/secret.txt", roots))

        writeFileUnderRoot(root, "src/Main.kt")
        assertTrue(isCwfLocalFilePathAllowed(Paths.get(root, "src/Main.kt").toString(), roots))
        assertTrue(isCwfLocalFilePathAllowed("src/Main.kt", roots))
        assertFalse(isCwfLocalFilePathAllowed("<<<", roots))
    }

    @Test
    fun `isCwfLocalFilePathAllowed rejects blank invalid or unresolvable roots`() {
        val root = createCwfGuardRoot()
        writeFileUnderRoot(root, "src/Main.kt")

        assertFalse(isCwfLocalFilePathAllowed("src/Main.kt", listOf("")))
        assertFalse(isCwfLocalFilePathAllowed("src/Main.kt", listOf("   ")))
        assertFalse(isCwfLocalFilePathAllowed("src/Main.kt", listOf("<<<")))
        assertTrue(isCwfLocalFilePathAllowed("src/Main.kt", listOf(root, "<<<")))
        assertFalse(isCwfLocalFilePathAllowed("src/missing.kt", listOf(root)))
        assertFalse(isCwfLocalFilePathAllowed("a\u0000b.kt", listOf(root)))
    }

    @Test
    fun `parseCwfPath returns null when path string is not valid`() {
        assertNull(parseCwfPath("bad\u0000file.kt"))
    }

    @Test
    fun `isCwfLocalFilePathAllowed fails closed for invalid root path syntax`() {
        val root = createCwfGuardRoot()
        val file = Paths.get(writeFileUnderRoot(root, "ok.kt"))
        val invalidRoot = invalidRootForPathsGet()

        assertFalse(isRealPathUnderAllowedRoot(file, invalidRoot))
        assertFalse(isCwfLocalFilePathAllowed("ok.kt", listOf(invalidRoot)))
    }

    @Test
    fun `isCwfLocalFilePathAllowed allows absolute path under root`() {
        val root = createCwfGuardRoot()
        val absolute = writeFileUnderRoot(root, "Abs.kt")
        assertTrue(isCwfLocalFilePathAllowed(Paths.get(absolute).toAbsolutePath().toString(), listOf(root)))
        assertFalse(
            isCwfLocalFilePathAllowed(
                Paths.get(absolute).toAbsolutePath().toString(),
                listOf(invalidRootForPathsGet()),
            ),
        )
    }

    @Test
    fun `resolveRealPathString returns null when path is missing or access is denied`() {
        val missing = Paths.get(System.getProperty("java.io.tmpdir"), "cwf-missing-${System.nanoTime()}")
        assertNull(resolveRealPathString(missing))

        val path = mockk<Path>()
        every { path.toRealPath() } throws SecurityException("denied")
        assertNull(resolveRealPathString(path))
    }

    @Test
    fun `toDocsData maps open docs message`() {
        val fn = Fn(name = "x", range = RangeCamelCase(1, 1, 1, 1))
        val docs = OpenDocsForFunction(docType = "type", fileName = "/a.kt", fn = fn)
        val result = toDocsData(docs)

        assertEquals("type", result.docType)
        assertEquals("/a.kt", result.fileData.fileName)
        assertEquals(fn, result.fileData.fn)
    }

    @Test
    fun `telemetry helpers create expected events`() {
        assertEquals(TelemetryEvents.OPEN_LINK, telemetryForOpenUrl("https://codescene.io").eventName)
        assertEquals(TelemetryEvents.OPEN_SETTINGS, telemetryForOpenSettings().eventName)
    }

    @Test
    fun `telemetryForOpenUrl sends only the lower-case host`() {
        mapOf(
            "https://codescene.io/docs/page?token=secret#section" to "codescene.io",
            "https://user:password@CodeScene.IO:8443/docs" to "codescene.io",
            "https://codescene.io" to "codescene.io",
            "https://[::1]/x" to "[::1]",
            "mailto:someone@codescene.com" to "",
            "not a url ?token=secret" to "",
            "https://[::1" to "",
        ).forEach { (url, host) -> assertEquals(url, mapOf("host" to host), telemetryForOpenUrl(url).data) }
    }

    private fun createCwfGuardRoot(): String {
        val root = Paths.get(System.getProperty("java.io.tmpdir"), "cwf-guard-test-${System.nanoTime()}")
        root.toFile().mkdirs()
        return root.toAbsolutePath().normalize().toString()
    }

    private fun writeFileUnderRoot(
        root: String,
        relative: String,
    ): String {
        val path = Paths.get(root, relative)
        path.parent?.toFile()?.mkdirs()
        path.toFile().writeText("")
        return path.toString()
    }

    private fun invalidRootForPathsGet(): String =
        if (System.getProperty("os.name").lowercase().contains("win")) {
            "C:\\temp\\bad\u0000file"
        } else {
            "/tmp/bad\u0000file"
        }
}
