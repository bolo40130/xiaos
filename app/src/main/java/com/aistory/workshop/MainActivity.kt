package com.aistory.workshop

import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistory.workshop.data.*
import com.aistory.workshop.ingest.NovelImporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val Bg = Color(0xFF10131B)
private val CardBg = Color(0xFF1A1F2B)
private val Purple = Color(0xFFB69CFF)
private val Secondary = Color(0xFF9AA4B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovelApp() }
    }
}

@Composable
private fun NovelApp() {
    val context = LocalContext.current
    val dao = remember { NovelDatabase.getInstance(context).novelDao() }
    val works by dao.observeWorks().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var workId by remember { mutableStateOf<String?>(null) }
    var chapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            notice = "正在读取并整理章节…"
            try {
                val parsed = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取文件")
                    require(bytes.size <= 100 * 1024 * 1024) { "文件不能超过 100 MB" }
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "小说.txt"
                    when {
                        name.endsWith(".epub", true) -> NovelImporter.parseEpub(name, bytes)
                        name.endsWith(".txt", true) -> NovelImporter.parseTxt(name, bytes)
                        else -> error("当前支持 TXT 和 EPUB")
                    }
                }
                val now = System.currentTimeMillis()
                val id = UUID.randomUUID().toString()
                val importedWork = WorkEntity(id, parsed.title, parsed.author, sourceType = "local_import", createdAt = now, updatedAt = now)
                val importedChapters = parsed.chapters.mapIndexed { i, c ->
                    ChapterEntity(UUID.randomUUID().toString(), id, chapterIndex = i + 1, title = c.title,
                        content = c.content, sourceType = "imported", wordCount = c.content.length, createdAt = now, updatedAt = now)
                }
                dao.insertWorkWithChapters(importedWork, importedChapters)
                workId = id
                tab = 1
                notice = "导入成功：${parsed.title}（${parsed.chapters.size} 章）"
            } catch (e: Exception) {
                notice = "导入失败：${e.message ?: "未知错误"}"
            } finally { busy = false }
        }
    }
    val chooseFile = { picker.launch(arrayOf("text/plain", "application/epub+zip", "application/octet-stream")) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Bg, surface = CardBg)) {
        Scaffold(
            containerColor = Bg,
            bottomBar = {
                if (chapter == null) NavigationBar(containerColor = CardBg) {
                    val labels = listOf("首页", "书架", "导入", "创作", "我的")
                    val icons = listOf(Icons.Default.Home, Icons.Default.Book, Icons.Default.FileOpen, Icons.Default.AutoAwesome, Icons.Default.Settings)
                    labels.forEachIndexed { i, label ->
                        NavigationBarItem(selected = tab == i, onClick = { tab = i; workId = null },
                            icon = { Icon(icons[i], contentDescription = label) }, label = { Text(label) })
                    }
                }
            }
        ) { padding ->
            when {
                chapter != null -> Reader(chapter!!, { chapter = null }, Modifier.padding(padding))
                workId != null -> Chapters(works.firstOrNull { it.id == workId }, dao, { workId = null }, { chapter = it }, Modifier.padding(padding))
                tab == 0 -> Home(works, chooseFile, { tab = 1 }, { workId = it }, busy, notice, Modifier.padding(padding))
                tab == 1 -> Shelf(works, chooseFile, { workId = it }, busy, notice, Modifier.padding(padding))
                tab == 2 -> ImportPage(chooseFile, busy, notice, Modifier.padding(padding))
                tab == 3 -> SimplePage("AI 创作中心", "下一阶段接入联网模型、大纲规划与逐章续写。", Icons.Default.AutoAwesome, Modifier.padding(padding))
                else -> SimplePage("设置", "模型连接、阅读偏好和本地数据管理。", Icons.Default.Settings, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun Home(works: List<WorkEntity>, import: () -> Unit, shelf: () -> Unit, open: (String) -> Unit, busy: Boolean, notice: String, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("AI 小说工坊", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("让每一个故事，都能继续生长。", color = Secondary) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF29243C))) {
                Column(Modifier.padding(20.dp)) {
                    Text("长篇创作引擎", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("人物、世界观与剧情长期记忆", color = Secondary)
                    Spacer(Modifier.height(8.dp))
                    Text("从导入作品开始，建立可追溯的故事资料库。")
                }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = import, modifier = Modifier.weight(1f)) { Text("导入 TXT / EPUB") }
            OutlinedButton(onClick = shelf, modifier = Modifier.weight(1f)) { Text("我的书架（${works.size}）") }
        } }
        if (notice.isNotBlank()) item { Text(notice, color = Purple, fontSize = 12.sp) }
        if (busy) item { CircularProgressIndicator() }
        item { Text("最近作品", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        if (works.isEmpty()) item { Text("书架还是空的，先导入一部小说吧。", color = Secondary) }
        items(works.take(4), key = { it.id }) { work -> WorkTile(work) { open(work.id) } }
    }
}

@Composable
private fun Shelf(works: List<WorkEntity>, import: () -> Unit, open: (String) -> Unit, busy: Boolean, notice: String, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("我的书架", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("${works.size} 部作品 · 保存在手机本地", color = Secondary)
        Spacer(Modifier.height(12.dp))
        Button(onClick = import, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("导入 TXT / EPUB") }
        if (notice.isNotBlank()) Text(notice, color = Purple, fontSize = 12.sp)
        if (busy) CircularProgressIndicator()
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (works.isEmpty()) item { Text("暂无作品", color = Secondary, modifier = Modifier.padding(16.dp)) }
            items(works, key = { it.id }) { WorkTile(it) { open(it.id) } }
        }
    }
}

@Composable
private fun ImportPage(import: () -> Unit, busy: Boolean, notice: String, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.FileOpen, contentDescription = null, tint = Purple, modifier = Modifier.size(42.dp))
        Text("导入本地小说", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("选择 TXT 或 EPUB 文件。应用会提取正文、整理章节并保存到本地书架。", color = Secondary)
        Spacer(Modifier.height(16.dp))
        Button(onClick = import, enabled = !busy) { Text(if (busy) "正在导入…" else "选择文件") }
        if (busy) CircularProgressIndicator()
        if (notice.isNotBlank()) Text(notice, color = Purple, fontSize = 12.sp)
    }
}

@Composable
private fun WorkTile(work: WorkEntity, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Default.Book, contentDescription = null, tint = Purple, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f)) {
                Text(work.title, fontWeight = FontWeight.SemiBold)
                Text(work.author.ifBlank { "作者未填写" }, color = Secondary, fontSize = 12.sp)
            }
            Text("›", color = Secondary, fontSize = 24.sp)
        }
    }
}

@Composable
private fun Chapters(work: WorkEntity?, dao: NovelDao, back: () -> Unit, open: (ChapterEntity) -> Unit, modifier: Modifier) {
    if (work == null) return
    val chapters by dao.observeChapters(work.id).collectAsState(initial = emptyList())
    Column(modifier.fillMaxSize().padding(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.ArrowBack, contentDescription = "返回", modifier = Modifier.clickable(onClick = back))
            Column {
                Text(work.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${chapters.size} 章", color = Secondary)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 16.dp)) {
            items(chapters, key = { it.id }) { c ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBg), modifier = Modifier.fillMaxWidth().clickable { open(c) }) {
                    Row(Modifier.padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(c.chapterIndex.toString().padStart(2, '0'), color = Purple)
                        Column {
                            Text(c.title, fontWeight = FontWeight.Medium)
                            Text("${c.wordCount} 字", color = Secondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Reader(chapter: ChapterEntity, back: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Default.ArrowBack, contentDescription = "返回目录", modifier = Modifier.clickable(onClick = back))
            Text(chapter.title, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn {
            item {
                Text(chapter.title, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 24.dp))
                Text(chapter.content, fontSize = 18.sp, lineHeight = 32.sp, color = Color(0xFFE7E5ED))
                Spacer(Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun SimplePage(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Icon(icon, contentDescription = null, tint = Purple, modifier = Modifier.size(40.dp))
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Secondary)
    }
}
