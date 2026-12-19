package com.mlskin.manager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SFileParserTest {

    @Test
    fun `normalizeUserFilesUrl accepts raw ID and full URLs`() {
        val fromId = SFileParser.normalizeUserFilesUrl("6926871705141054")
        assertEquals("6926871705141054" to "https://sfile.co/user/6926871705141054/files", fromId)

        val fromUrl = SFileParser.normalizeUserFilesUrl("https://sfile.mobi/user/7850401769749814/files")
        assertEquals("7850401769749814" to "https://sfile.co/user/7850401769749814/files", fromUrl)

        assertNull(SFileParser.normalizeUserFilesUrl("   "))
        assertNull(SFileParser.normalizeUserFilesUrl("https://example.com/not-sfile"))
    }

    @Test
    fun `parseUserFilesPage extracts header counts and items`() {
        val html = """
            <html><body>
            <h1>Ryuu's Files</h1>
            <p>Total: 5.281 files</p>
            <div>Page <span>2</span> of <span>212</span></div>
            <div class="card">
                <img src="/smallicon/zip.svg" />
                <div class="min-w-0 flex-1">
                    <a href="https://sfile.co/abc123XYZ">Gusion KOF Skin.zip</a>
                    <p>12.4 MB</p>
                </div>
            </div>
            </body></html>
        """.trimIndent()

        val parsed = SFileParser.parseUserFilesPage(html, requestedPage = 1, sourceId = "src1", fallbackSourceName = "Fallback")
        assertNotNull(parsed)
        assertEquals("Ryuu's Files", parsed.sourceName)
        assertEquals(5281, parsed.totalFiles)
        assertEquals(2, parsed.currentPage)
        assertEquals(212, parsed.totalPages)
        assertEquals(1, parsed.items.size)
        assertEquals("abc123XYZ", parsed.items[0].id)
        assertEquals("Gusion KOF Skin.zip", parsed.items[0].title)
        assertEquals("12.4 MB", parsed.items[0].size)
        assertEquals("zip", parsed.items[0].iconType)
    }
}
