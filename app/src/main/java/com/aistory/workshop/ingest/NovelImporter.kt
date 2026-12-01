package com.aistory.workshop.ingest

import android.net.Uri
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.Charset
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

data class ImportedChapter(val title: String, val content: String)
data class ImportedNovel(val title: String, val author: String, val chapters: List<ImportedChapter>)

object NovelImporter {
    fun parseTxt(fileName: String, bytes: ByteArray): ImportedNovel {
        val text = decodeText(bytes).replace("\r\n", "\n").replace('\r', '\n').trim()
        require(text.isNotBlank()) { "文件内容为空" }
        val heading = Regex("(?m)^\\s*(第[0-9〇零一二三四五六七八九十百千万两ＯO〇]+[章节回卷部篇].{0,50})\\s*$")
        val matches = heading.findAll(text).toList()
        val chapters = if (matches.isEmpty()) {
            listOf(ImportedChapter("正文", text))
        } else {
            buildList {
                val preface = text.substring(0, matches.first().range.first).trim()
                if (preface.isNotBlank()) add(ImportedChapter("序章", preface))
                matches.forEachIndexed { index, match ->
                    val start = match.range.last + 1
                    val end = matches.getOrNull(index + 1)?.range?.first ?: text.length
                    val body = text.substring(start, end).trim()
                    if (body.isNotBlank()) add(ImportedChapter(match.value.trim(), body))
                }
            }
        }
        require(chapters.isNotEmpty()) { "没有识别到有效正文" }
        return ImportedNovel(fileName.substringBeforeLast('.', fileName), "", chapters)
    }

    fun parseEpub(fileName: String, bytes: ByteArray): ImportedNovel {
        val entries = linkedMapOf<String, ByteArray>()
        var expandedBytes = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entryCount = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                require(entryCount <= 10_000) { "EPUB 文件条目异常过多" }
                if (!entry.isDirectory) {
                    require(!entry.name.startsWith("/") && !entry.name.split('/').contains("..")) { "EPUB 包含非法路径" }
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        expandedBytes += count
                        require(expandedBytes <= 150L * 1024 * 1024) { "EPUB 解压内容超过 150 MB 限制" }
                        output.write(buffer, 0, count)
                    }
                    entries[entry.name] = output.toByteArray()
                }
                zip.closeEntry()
            }
        }
        val container = entries["META-INF/container.xml"]?.toString(Charsets.UTF_8)
            ?: error("EPUB 缺少 container.xml")
        val opfPath = Regex("full-path=[\"']([^\"']+)[\"']").find(container)?.groupValues?.get(1)
            ?: error("无法定位 EPUB 书籍信息")
        val opf = entries[opfPath]?.toString(Charsets.UTF_8) ?: error("EPUB 目录文件缺失")
        val base = opfPath.substringBeforeLast('/', "")
        val items = Regex("<item\\b([^>]+?)/?>", RegexOption.IGNORE_CASE).findAll(opf).associate { match ->
            val attrs = match.groupValues[1]
            val id = Regex("id=[\"']([^\"']+)[\"']").find(attrs)?.groupValues?.get(1).orEmpty()
            val href = Regex("href=[\"']([^\"']+)[\"']").find(attrs)?.groupValues?.get(1).orEmpty()
            id to href
        }.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        val spine = Regex("<itemref\\b[^>]*idref=[\"']([^\"']+)[\"'][^>]*/?>", RegexOption.IGNORE_CASE)
            .findAll(opf).map { it.groupValues[1] }.toList()
        val chapters = spine.mapNotNull { id ->
            val href = items[id] ?: return@mapNotNull null
            val cleanHref = href.substringBefore('#').substringBefore('?')
            val decodedHref = Uri.decode(cleanHref)
            val path = normalizePath(if (base.isBlank()) decodedHref else "$base/$decodedHref")
            val html = entries[path]?.toString(Charsets.UTF_8) ?: return@mapNotNull null
            val doc = Jsoup.parse(html)
            doc.select("script,style,nav").remove()
            val body = doc.body().text().trim()
            if (body.isBlank()) null else {
                val title = doc.selectFirst("h1,h2,title")?.text()?.trim()?.takeIf { it.isNotBlank() } ?: "正文片段"
                ImportedChapter(title, body)
            }
        }
        require(chapters.isNotEmpty()) { "没有从 EPUB 目录中提取到正文，请检查文件是否完整" }
        val title = Regex("<dc:title[^>]*>(.*?)</dc:title>", RegexOption.IGNORE_CASE or RegexOption.DOT_MATCHES_ALL)
            .find(opf)?.groupValues?.get(1)?.let { Jsoup.parse(it).text() }
            ?: fileName.substringBeforeLast('.', fileName)
        val author = Regex("<dc:creator[^>]*>(.*?)</dc:creator>", RegexOption.IGNORE_CASE or RegexOption.DOT_MATCHES_ALL)
            .find(opf)?.groupValues?.get(1)?.let { Jsoup.parse(it).text() }.orEmpty()
        return ImportedNovel(title, author, chapters)
    }

    private fun normalizePath(path: String): String {
        val stack = mutableListOf<String>()
        path.replace('\\', '/').split('/').forEach {
            when (it) {
                "", "." -> Unit
                ".." -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                else -> stack.add(it)
            }
        }
        return stack.joinToString("/")
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)
        }
        fun strict(charset: Charset): String = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
        return runCatching { strict(Charsets.UTF_8) }
            .recoverCatching { strict(Charset.forName("GB18030")) }
            .getOrElse { bytes.toString(Charsets.ISO_8859_1) }
    }
}
