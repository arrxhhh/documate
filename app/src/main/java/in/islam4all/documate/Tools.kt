package `in`.islam4all.documate

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ToolDef(val id: String, val title: String, val desc: String, val multi: Boolean)

val TOOLS = listOf(
    ToolDef("merge", "Merge PDFs", "Combine two or more PDFs into one", true),
    ToolDef("split", "Split PDF", "Pick pages to save as a new PDF", false),
    ToolDef("compress", "Compress PDF", "Reduce PDF size with image recompression", false),
    ToolDef("rotate", "Rotate Pages", "Rotate all pages 90°, 180° or 270°", false),
    ToolDef("reorder", "Reorder Pages", "Change the order of pages", false),
    ToolDef("deletepages", "Delete Pages", "Remove selected pages", false),
    ToolDef("extract", "Extract Pages", "Save selected pages separately", false),
    ToolDef("addtext", "Add Text", "Write text on the first page", false),
    ToolDef("sign", "Sign PDF", "Draw your signature on the last page", false),
    ToolDef("ocr", "OCR — Extract Text", "Read English / Hindi text from a scan, offline", false)
)

fun toolIcon(id: String): ImageVector = when (id) {
    "merge" -> Icons.Filled.MergeType
    "split" -> Icons.Filled.CallSplit
    "compress" -> Icons.Filled.Compress
    "rotate" -> Icons.Filled.RotateRight
    "reorder" -> Icons.Filled.SwapVert
    "deletepages" -> Icons.Filled.DeleteSweep
    "extract" -> Icons.Filled.FileCopy
    "addtext" -> Icons.Filled.TextFields
    "sign" -> Icons.Filled.Draw
    "ocr" -> Icons.Filled.TextSnippet
    else -> Icons.Filled.Description
}

fun toolColors(id: String): List<Color> = when (id) {
    "merge" -> listOf(Color(0xFF38BDF8), Color(0xFF2563EB))
    "split" -> listOf(Color(0xFFA78BFA), Color(0xFF7C3AED))
    "compress" -> listOf(Color(0xFF34D399), Color(0xFF059669))
    "rotate" -> listOf(Color(0xFFFBBF24), Color(0xFFD97706))
    "reorder" -> listOf(Color(0xFF60A5FA), Color(0xFF4F46E5))
    "deletepages" -> listOf(Color(0xFFF87171), Color(0xFFDC2626))
    "extract" -> listOf(Color(0xFF2DD4BF), Color(0xFF0D9488))
    "addtext" -> listOf(Color(0xFFF472B6), Color(0xFFDB2777))
    "sign" -> listOf(Color(0xFFF6D48A), Color(0xFFC99A43))
    "ocr" -> listOf(Color(0xFF818CF8), Color(0xFF4338CA))
    else -> listOf(Color(0xFFF6D48A), Color(0xFFC99A43))
}

@Composable
fun toolTitle(tool: ToolDef): String = when (tool.id) {
    "merge" -> tr(tool.title, "PDF जोड़ें")
    "split" -> tr(tool.title, "PDF बाँटें")
    "compress" -> tr(tool.title, "PDF छोटी करें")
    "rotate" -> tr(tool.title, "पेज घुमाएँ")
    "reorder" -> tr(tool.title, "पेज क्रम बदलें")
    "deletepages" -> tr(tool.title, "पेज हटाएँ")
    "extract" -> tr(tool.title, "पेज निकालें")
    "addtext" -> tr(tool.title, "टेक्स्ट जोड़ें")
    "sign" -> tr(tool.title, "हस्ताक्षर करें")
    "ocr" -> tr(tool.title, "OCR — टेक्स्ट निकालें")
    else -> tool.title
}

@Composable
fun toolDesc(tool: ToolDef): String = when (tool.id) {
    "merge" -> tr(tool.desc, "दो या अधिक PDF को एक बनाएँ")
    "split" -> tr(tool.desc, "चुने पेज नई PDF में सहेजें")
    "compress" -> tr(tool.desc, "PDF का आकार घटाएँ")
    "rotate" -> tr(tool.desc, "सभी पेज 90°, 180° या 270° घुमाएँ")
    "reorder" -> tr(tool.desc, "पेजों का क्रम बदलें")
    "deletepages" -> tr(tool.desc, "चुने पेज हटाएँ")
    "extract" -> tr(tool.desc, "चुने पेज अलग सहेजें")
    "addtext" -> tr(tool.desc, "पहले पेज पर टेक्स्ट लिखें")
    "sign" -> tr(tool.desc, "आखिरी पेज पर हस्ताक्षर बनाएँ")
    "ocr" -> tr(tool.desc, "स्कैन से अंग्रेज़ी / हिन्दी टेक्स्ट ऑफ़लाइन पढ़ें")
    else -> tool.desc
}

@Composable
fun ToolsScreen(store: Store, refresh: Int, onOpenTool: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(tr("PDF Tools", "PDF टूल्स"), fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            tr("Everything runs on this phone. Originals are never changed.",
                "सब कुछ इसी फ़ोन पर चलता है। असली फ़ाइल कभी नहीं बदलती।"),
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(TOOLS) { tool ->
                AppCard(Modifier.fillMaxWidth().height(148.dp), onClick = { onOpenTool(tool.id) }) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.align(Alignment.TopEnd).size(74.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(toolColors(tool.id)[0].copy(alpha = 0.30f), Color.Transparent)
                                    )
                                )
                        )
                        Column(Modifier.fillMaxSize().padding(16.dp)) {
                            IconBadge(toolIcon(tool.id), 50, toolColors(tool.id), Color.White)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                toolTitle(tool), fontWeight = FontWeight.Bold,
                                fontSize = 15.sp, maxLines = 1
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                toolDesc(tool), fontSize = 11.sp, maxLines = 2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
fun ToolScreen(
    store: Store, toolId: String, refresh: Int,
    onBack: () -> Unit, onChanged: () -> Unit, toast: (String) -> Unit
) {
    val tool = TOOLS.first { it.id == toolId }
    if (toolId == "ocr") {
        OcrScreen(store, onBack, onChanged, toast)
        return
    }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdfs = remember(refresh) { store.docs.filter { it.isPdf } }
    val selectedIds = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    var busyText by remember { mutableStateOf("Processing…") }
    var outputName by remember { mutableStateOf("") }
    var quality by remember { mutableFloatStateOf(55f) }
    var rotateDeg by remember { mutableIntStateOf(90) }
    var addTextValue by remember { mutableStateOf("") }
    val pageSelection = remember { mutableStateListOf<Int>() }
    var pageOrder by remember { mutableStateOf<List<Int>>(emptyList()) }
    var signature by remember { mutableStateOf<Bitmap?>(null) }
    var resultNote by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true; busyText = "Importing…"
            scope.launch {
                uris.forEach { uri -> store.importUri(uri)?.let { selectedIds.add(it.id) } }
                busy = false; onChanged()
            }
        }
    }

    val singleDoc = pdfs.firstOrNull { it.id == selectedIds.firstOrNull() }
    val pageCount = singleDoc?.let { PdfOps.pageCount(store.docFile(it)) } ?: 0
    val needsPages = toolId in listOf("split", "deletepages", "extract", "reorder")

    fun runTool() {
        val docs = pdfs.filter { it.id in selectedIds }
        if (docs.isEmpty()) { toast("Select a PDF first"); return }
        if (tool.multi && docs.size < 2) { toast("Select at least two PDFs"); return }
        if (needsPages && toolId != "reorder" && pageSelection.isEmpty()) {
            toast("Select at least one page"); return
        }
        if (toolId == "addtext" && addTextValue.isBlank()) { toast("Write some text first"); return }
        if (toolId == "sign" && signature == null) { toast("Draw your signature first"); return }
        val name = outputName.ifBlank {
            when (toolId) {
                "merge" -> "Merged PDF"
                "compress" -> docs[0].name + " compressed"
                else -> docs[0].name + " edited"
            }
        }
        busy = true; busyText = "Processing on this phone…"; resultNote = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = File(ctx.cacheDir, "tool_out.pdf")
                    var note: String? = null
                    when (toolId) {
                        "merge" -> PdfOps.merge(
                            selectedIds.mapNotNull { id -> pdfs.firstOrNull { it.id == id } }
                                .map { store.docFile(it) }, out
                        )
                        "split", "extract" ->
                            PdfOps.selectPages(store.docFile(docs[0]), pageSelection.sorted(), out)
                        "deletepages" -> {
                            val keep = (0 until pageCount).filter { it !in pageSelection }
                            require(keep.isNotEmpty()) { "You cannot delete every page" }
                            PdfOps.selectPages(store.docFile(docs[0]), keep, out)
                        }
                        "rotate" -> PdfOps.selectPages(
                            store.docFile(docs[0]), (0 until pageCount).toList(), out, rotateDeg
                        )
                        "reorder" -> PdfOps.selectPages(
                            store.docFile(docs[0]),
                            pageOrder.ifEmpty { (0 until pageCount).toList() }, out
                        )
                        "compress" -> {
                            val before = store.docFile(docs[0]).length()
                            val after = PdfOps.compress(
                                store.docFile(docs[0]), out, quality.toInt()
                            )
                            note = if (after < before)
                                "Size: ${fmtSize(before)} → ${fmtSize(after)}"
                            else
                                "This PDF could not be made smaller (${fmtSize(before)} → ${fmtSize(after)}). " +
                                    "Text-based PDFs often cannot be compressed much."
                        }
                        "addtext" -> PdfOps.addText(store.docFile(docs[0]), addTextValue, out)
                        "sign" -> PdfOps.addSignature(store.docFile(docs[0]), signature!!, out)
                    }
                    store.addLocalFile(out, name, "pdf", docs[0].category)
                    note ?: "Saved “$name” to Documents. Original unchanged."
                }
            }
            busy = false
            result.onSuccess { resultNote = it; onChanged(); toast("Done") }
                .onFailure { toast(it.message ?: "Something went wrong") }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            SubHeader(toolTitle(tool), toolDesc(tool), onBack = onBack) {
                IconBadge(toolIcon(tool.id), 44, toolColors(tool.id), Color.White)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/pdf")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.UploadFile, null); Spacer(Modifier.size(8.dp))
                Text(tr("Import PDF from phone", "फ़ोन से PDF आयात करें"))
            }
            Spacer(Modifier.height(10.dp))

            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pdfs.isEmpty()) {
                    item {
                        EmptyState(
                            tr("No PDFs yet", "अभी कोई PDF नहीं"),
                            tr("Import a PDF above, or scan one from the Scan tab.",
                                "ऊपर PDF आयात करें, या स्कैन टैब से स्कैन करें।")
                        )
                    }
                }
                items(pdfs) { doc ->
                    val sel = doc.id in selectedIds
                    AppCard(Modifier.fillMaxWidth(), onClick = {
                        if (tool.multi) {
                            if (sel) selectedIds.remove(doc.id) else selectedIds.add(doc.id)
                        } else {
                            selectedIds.clear(); selectedIds.add(doc.id)
                            pageSelection.clear()
                            pageOrder = (0 until PdfOps.pageCount(store.docFile(doc))).toList()
                        }
                    }) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DocThumb(store, doc, 48)
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(doc.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    "${doc.pageCount} pages • ${fmtSize(doc.size)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Checkbox(checked = sel, onCheckedChange = null)
                        }
                    }
                }

                if (singleDoc != null && needsPages && pageCount > 0) {
                    item {
                        SectionTitle(
                            when (toolId) {
                                "deletepages" -> "Tap pages to delete"
                                "reorder" -> "Tap a page, then use arrows below the grid"
                                else -> "Tap pages to include"
                            }
                        )
                    }
                    item {
                        PageGrid(store, singleDoc, pageCount, pageSelection, pageOrder) { idx ->
                            if (toolId == "reorder") {
                                pageSelection.clear(); pageSelection.add(idx)
                            } else {
                                if (idx in pageSelection) pageSelection.remove(idx)
                                else pageSelection.add(idx)
                            }
                        }
                    }
                    if (toolId == "reorder") {
                        item {
                            val pos = pageOrder.indexOf(pageSelection.firstOrNull() ?: -1)
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                OutlinedButton(
                                    enabled = pos > 0,
                                    onClick = {
                                        val l = pageOrder.toMutableList()
                                        val tmp = l[pos - 1]; l[pos - 1] = l[pos]; l[pos] = tmp
                                        pageOrder = l
                                    }
                                ) { Text("← Move earlier") }
                                OutlinedButton(
                                    enabled = pos >= 0 && pos < pageOrder.lastIndex,
                                    onClick = {
                                        val l = pageOrder.toMutableList()
                                        val tmp = l[pos + 1]; l[pos + 1] = l[pos]; l[pos] = tmp
                                        pageOrder = l
                                    }
                                ) { Text("Move later →") }
                            }
                            Text(
                                "New order: " + pageOrder.joinToString(", ") { "${it + 1}" },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (toolId == "compress" && singleDoc != null) {
                    item {
                        SectionTitle("Quality: ${quality.toInt()}")
                        Slider(
                            value = quality, onValueChange = { quality = it },
                            valueRange = 25f..90f
                        )
                        Text(
                            "Lower quality = smaller file. Pages are recompressed as images; " +
                                "text stays readable but is no longer selectable.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (toolId == "rotate") {
                    item {
                        SectionTitle("Rotate by")
                        ChipRow(
                            listOf("90°", "180°", "270°"), "$rotateDeg°"
                        ) { rotateDeg = it.removeSuffix("°").toInt() }
                    }
                }
                if (toolId == "addtext") {
                    item {
                        SectionTitle("Text for first page")
                        OutlinedTextField(
                            value = addTextValue, onValueChange = { addTextValue = it },
                            label = { Text("Text") }, modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                }
                if (toolId == "sign") {
                    item {
                        SectionTitle("Draw your signature")
                        SignaturePad { signature = it }
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = outputName, onValueChange = { outputName = it },
                        label = { Text(tr("Output file name (optional)", "आउटपुट फ़ाइल नाम (वैकल्पिक)")) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                }
                resultNote?.let { note ->
                    item {
                        AppCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.CheckCircle, null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.size(10.dp))
                                Text(note, fontSize = 13.sp)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            GoldButton(toolTitle(tool), Modifier.fillMaxWidth()) { runTool() }
            Spacer(Modifier.height(8.dp))
        }
        if (busy) LoadingOverlay(busyText)
    }
}

@Composable
private fun PageGrid(
    store: Store, doc: Doc, pageCount: Int,
    selection: List<Int>, order: List<Int>,
    onTap: (Int) -> Unit
) {
    val displayOrder = order.ifEmpty { (0 until pageCount).toList() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxWidth().height(
            (((displayOrder.size + 2) / 3) * 150).dp.coerceAtMost(450.dp)
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(displayOrder) { pageIdx ->
            val bmp = remember(doc.id, pageIdx) {
                PdfOps.renderPage(store.docFile(doc), pageIdx, 320)
            }
            val sel = pageIdx in selection
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().height(118.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onTap(pageIdx) },
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Page ${pageIdx + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                    if (sel) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp)
                                .size(24.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "✓", color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold, fontSize = 13.sp
                            )
                        }
                    }
                }
                Text("Page ${pageIdx + 1}", fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SignaturePad(onDone: (Bitmap) -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    Column {
        Box(
            Modifier.fillMaxWidth().height(180.dp)
                .clip(RoundedCornerShape(14.dp)).background(Color.White)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { current = listOf(it) },
                        onDrag = { change, _ ->
                            change.consume(); current = current + change.position
                        },
                        onDragEnd = {
                            if (current.size > 1) strokes.add(current)
                            current = emptyList()
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                (strokes + listOf(current)).forEach { stroke ->
                    if (stroke.size > 1) {
                        val path = Path().apply {
                            moveTo(stroke[0].x, stroke[0].y)
                            stroke.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(path, Color.Black, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    }
                }
            }
            if (strokes.isEmpty() && current.isEmpty()) {
                Text(
                    "Sign here", Modifier.align(Alignment.Center),
                    color = Color.Gray, fontSize = 14.sp
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { strokes.clear(); current = emptyList() }) {
                Text("Clear")
            }
            GoldButton("Use signature") {
                if (strokes.isEmpty()) return@GoldButton
                val w = 900; val h = 360
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.BLACK
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 7f
                    strokeCap = android.graphics.Paint.Cap.ROUND
                }
                // Scale strokes from pad size estimate to bitmap.
                val all = strokes.flatten()
                val maxX = all.maxOf { it.x }.coerceAtLeast(1f)
                val maxY = all.maxOf { it.y }.coerceAtLeast(1f)
                val minX = all.minOf { it.x }; val minY = all.minOf { it.y }
                val sx = (w - 40) / (maxX - minX).coerceAtLeast(1f)
                val sy = (h - 40) / (maxY - minY).coerceAtLeast(1f)
                val s = minOf(sx, sy)
                strokes.forEach { stroke ->
                    val path = android.graphics.Path()
                    stroke.forEachIndexed { i, p ->
                        val x = 20 + (p.x - minX) * s
                        val y = 20 + (p.y - minY) * s
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, paint)
                }
                onDone(bmp)
            }
        }
    }
}

@Composable
fun OcrScreen(
    store: Store, onBack: () -> Unit, onChanged: () -> Unit, toast: (String) -> Unit,
    initialDoc: Doc? = null
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var selected by remember { mutableStateOf(initialDoc) }
    var hindi by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(initialDoc?.ocrText ?: "") }
    var search by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                selected = store.importUri(uri)
                busy = false; onChanged()
            }
        }
    }

    fun runOcr() {
        val doc = selected ?: run { toast("Select a document first"); return }
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = store.docFile(doc)
                    val bmp = if (doc.isPdf) PdfOps.renderPage(file, 0, 2200)
                    else ImageOps.decode(file, 2200)
                    val bitmap = bmp ?: throw IllegalStateException("Could not read this document")
                    Ocr.recognize(bitmap, hindi)
                }
            }
            busy = false
            result.onSuccess {
                text = it
                doc.ocrText = it; store.save(); onChanged()
                if (it.isBlank()) toast("No text found on this page")
            }.onFailure { toast("OCR failed: ${it.message}") }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            SubHeader(
                tr("OCR — Extract Text", "OCR — टेक्स्ट निकालें"),
                tr("Runs fully offline on this phone.", "पूरी तरह ऑफ़लाइन, इसी फ़ोन पर चलता है।"),
                onBack = onBack
            ) {
                IconBadge(toolIcon("ocr"), 44, toolColors("ocr"), Color.White)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        importLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(tr("Import file", "फ़ाइल आयात करें")) }
            }
            Spacer(Modifier.height(8.dp))
            ChipRow(listOf("English", "Hindi"), if (hindi) "Hindi" else "English") {
                hindi = it == "Hindi"
            }
            Spacer(Modifier.height(10.dp))
            if (selected == null) {
                SectionTitle(tr("Choose a document", "दस्तावेज़ चुनें"))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(store.docs) { doc ->
                        AppCard(Modifier.fillMaxWidth(), onClick = {
                            selected = doc; text = doc.ocrText
                        }) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DocThumb(store, doc, 48)
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(doc.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        doc.ext.uppercase() + " • " + fmtSize(doc.size),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val doc = selected!!
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        DocThumb(store, doc, 52)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(doc.name, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(
                                if (doc.isPdf) "First page will be read" else "Image will be read",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { selected = null; text = "" }) {
                            Text("Change")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GoldButton(
                    if (text.isBlank()) tr("Extract text", "टेक्स्ट निकालें")
                    else tr("Run OCR again", "OCR फिर चलाएँ"),
                    Modifier.fillMaxWidth()
                ) { runOcr() }
                if (text.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        label = { Text("Search in extracted text") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    if (search.isNotBlank()) {
                        val count = text.lowercase().split(search.lowercase()).size - 1
                        Text(
                            "“$search” found $count time(s)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = {
                            clipboard.setText(AnnotatedString(text)); toast("Text copied")
                        }) {
                            Icon(Icons.Filled.ContentCopy, null)
                            Spacer(Modifier.size(6.dp)); Text("Copy text")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AppCard(Modifier.fillMaxWidth().weight(1f)) {
                        LazyColumn(Modifier.padding(14.dp)) {
                            item {
                                SelectionContainer {
                                    Text(text, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        if (busy) LoadingOverlay("Reading text offline…")
    }
}
