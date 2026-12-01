package com.aistory.workshop.ingest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class NovelImporterTest {
    @Test
    fun txtWithoutHeadingsBecomesSingleChapter() {
        val novel = NovelImporter.parseTxt("测试.txt", "第一段正文。\n第二段正文。".toByteArray(Charsets.UTF_8))
        assertEquals("测试", novel.title)
        assertEquals(1, novel.chapters.size)
        assertTrue(novel.chapters[0].content.contains("第二段正文"))
    }

    @Test
    fun txtRecognizesChineseChapterHeadings() {
        val source = "序言\n\n第一章 初遇\n第一章内容\n\n第二章 转折\n第二章内容"
        val novel = NovelImporter.parseTxt("长篇.txt", source.toByteArray(Charsets.UTF_8))
        assertEquals(3, novel.chapters.size)
        assertEquals("序章", novel.chapters[0].title)
        assertEquals("第一章 初遇", novel.chapters[1].title)
        assertTrue(novel.chapters[2].content.contains("第二章内容"))
    }

    @Test
    fun epubUsesSpineOrderAndReadsMetadata() {
        val bytes = zipOf(
            "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="OPS/book.opf"/></rootfiles></container>""",
            "OPS/book.opf" to """<package><metadata><dc:title>示例作品</dc:title><dc:creator>作者甲</dc:creator></metadata><manifest><item id="c2" href="two.xhtml"/><item id="c1" href="one.xhtml"/></manifest><spine><itemref idref="c1"/><itemref idref="c2"/></spine></package>""",
            "OPS/one.xhtml" to """<html><body><h1>第一章</h1><p>正文一</p></body></html>""",
            "OPS/two.xhtml" to """<html><body><h1>第二章</h1><p>正文二</p></body></html>"""
        )
        val novel = NovelImporter.parseEpub("fallback.epub", bytes)
        assertEquals("示例作品", novel.title)
        assertEquals("作者甲", novel.author)
        assertEquals("第一章", novel.chapters[0].title)
        assertEquals("第二章", novel.chapters[1].title)
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(value.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
