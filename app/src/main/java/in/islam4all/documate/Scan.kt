package `in`.islam4all.documate

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ScanScreen(store: Store, onSaved: () -> Unit, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pages = remember { mutableStateListOf<Bitmap>() }
    var mode by remember { mutableStateOf("camera") } // camera | edit
    var selected by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var saveAs by remember { mutableStateOf<String?>(null) } // pdf | jpg

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { hasPermission = it }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                val bmps = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            ctx.contentResolver.openInputStream(uri)?.use {
                                ImageOps.decodeBytes(it.readBytes())
                            }
                        }.getOrNull()
                    }
                }
                pages.addAll(bmps)
                if (pages.isNotEmpty()) { selected = pages.lastIndex; mode = "edit" }
                busy = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            mode == "camera" && !hasPermission -> {
                Column(
                    Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    IconBadge(Icons.Filled.CameraAlt, 90)
                    Spacer(Modifier.height(18.dp))
                    Text(tr("Scan documents", "दस्तावेज़ स्कैन करें"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "DocuMate needs camera permission to scan. Scans never leave this phone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(20.dp))
                    GoldButton(tr("Allow camera", "कैमरा अनुमति दें"), Modifier.fillMaxWidth()) {
                        permLauncher.launch(Manifest.permission.CAMERA)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null)
                        Spacer(Modifier.size(8.dp))
                        Text(tr("Import pages from gallery", "गैलरी से पेज लाएँ"))
                    }
                }
            }
            mode == "camera" -> {
                CameraCapture(
                    pageCount = pages.size,
                    onCaptured = { bmp ->
                        pages.add(bmp); selected = pages.lastIndex; mode = "edit"
                    },
                    onGallery = { galleryLauncher.launch("image/*") },
                    onDone = { if (pages.isNotEmpty()) mode = "edit" },
                    toast = toast
                )
            }
            else -> {
                if (pages.isEmpty()) {
                    mode = "camera"
                } else {
                    ScanEditor(
                        pages = pages, selected = selected,
                        onSelect = { selected = it },
                        onAddPage = { mode = "camera" },
                        onRetake = {
                            pages.removeAt(selected)
                            selected = (selected - 1).coerceAtLeast(0)
                            mode = "camera"
                        },
                        onSavePdf = { saveAs = "pdf" },
                        onSaveJpg = { saveAs = "jpg" },
                        toast = toast
                    )
                }
            }
        }
        if (busy) LoadingOverlay("Loading pages…")
    }

    saveAs?.let { kind ->
        InputDialog(
            title = if (kind == "pdf") "Save as PDF" else "Save as JPG",
            label = "File name",
            initial = "Scan ${fmtDate(System.currentTimeMillis())}",
            confirmText = "Save",
            onDismiss = { saveAs = null },
            onConfirm = { name ->
                saveAs = null; busy = true
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching {
                            val tmp = File(ctx.cacheDir, "scan_out.${kind}")
                            if (kind == "pdf") {
                                PdfOps.imagesToPdf(pages.toList(), tmp)
                                store.addLocalFile(tmp, name, "pdf", "Personal")
                            } else {
                                tmp.writeBytes(ImageOps.toJpeg(pages[selected]))
                                store.addLocalFile(tmp, name, "jpg", "Personal")
                            }
                            true
                        }.getOrDefault(false)
                    }
                    busy = false
                    if (ok) {
                        pages.clear(); mode = "camera"
                        toast("Saved to Documents"); onSaved()
                    } else toast("Could not save. Check storage and try again.")
                }
            }
        )
    }
}

@Composable
private fun CameraCapture(
    pageCount: Int,
    onCaptured: (Bitmap) -> Unit,
    onGallery: () -> Unit,
    onDone: () -> Unit,
    toast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }
    var capturing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(ctx).get().unbindAll()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { context ->
                val previewView = PreviewView(context)
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    runCatching {
                        val provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA,
                            preview, imageCapture
                        )
                    }.onFailure { toast("Camera could not start") }
                }, ContextCompat.getMainExecutor(context))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
        // Document guide frame
        Box(
            Modifier.fillMaxSize().padding(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.fillMaxWidth().height(420.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Transparent)
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = Gold, style = Stroke(width = 3f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
                    )
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f)).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (pageCount == 0) "Fit the document inside the frame"
                else "$pageCount page(s) captured — add more or finish",
                color = Color.White, fontSize = 13.sp
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onGallery) {
                    Icon(Icons.Filled.PhotoLibrary, "Gallery", tint = Color.White)
                }
                Box(
                    Modifier.size(74.dp).clip(CircleShape).background(Gold)
                        .clickable(enabled = !capturing) {
                            capturing = true
                            val out = File(ctx.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                            val options = ImageCapture.OutputFileOptions.Builder(out).build()
                            imageCapture.takePicture(
                                options, ContextCompat.getMainExecutor(ctx),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                        capturing = false
                                        val bmp = ImageOps.decode(out)
                                        if (bmp != null) onCaptured(bmp)
                                        else toast("Capture failed, try again")
                                    }
                                    override fun onError(exception: ImageCaptureException) {
                                        capturing = false
                                        toast("Capture failed, try again")
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.CameraAlt, "Capture", tint = Navy, modifier = Modifier.size(34.dp))
                }
                if (pageCount > 0) {
                    GoldButton("Done") { onDone() }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }
        }
    }
}

@Composable
private fun ScanEditor(
    pages: MutableList<Bitmap>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onAddPage: () -> Unit,
    onRetake: () -> Unit,
    onSavePdf: () -> Unit,
    onSaveJpg: () -> Unit,
    toast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var filter by remember(selected) { mutableStateOf("original") }
    var brightness by remember(selected) { mutableFloatStateOf(0f) }
    var contrast by remember(selected) { mutableFloatStateOf(0f) }
    var quad by remember(selected) {
        mutableStateOf(floatArrayOf(0.04f, 0.04f, 0.96f, 0.04f, 0.96f, 0.96f, 0.04f, 0.96f))
    }
    var busy by remember { mutableStateOf(false) }
    val current = pages[selected.coerceIn(0, pages.lastIndex)]
    val preview = remember(current, filter, brightness, contrast) {
        ImageOps.applyFilter(current, filter, brightness, contrast)
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            Text(
                "Page ${selected + 1} of ${pages.size}",
                fontWeight = FontWeight.Bold, fontSize = 17.sp
            )
            Spacer(Modifier.height(10.dp))

            // Image with draggable crop corners
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(430.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                val density = LocalDensity.current
                val boxW = constraints.maxWidth.toFloat()
                val boxH = with(density) { 430.dp.toPx() }
                val imgAspect = preview.width.toFloat() / preview.height
                val boxAspect = boxW / boxH
                val dispW: Float; val dispH: Float
                if (imgAspect > boxAspect) { dispW = boxW; dispH = boxW / imgAspect }
                else { dispH = boxH; dispW = boxH * imgAspect }
                val offX = (boxW - dispW) / 2; val offY = (boxH - dispH) / 2

                Image(
                    bitmap = preview.asImageBitmap(), contentDescription = "Scanned page",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                )
                Canvas(Modifier.fillMaxSize()) {
                    val pts = (0..3).map { i ->
                        Offset(offX + quad[i * 2] * dispW, offY + quad[i * 2 + 1] * dispH)
                    }
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                        close()
                    }
                    drawPath(path, Gold, style = Stroke(width = 3f))
                }
                for (i in 0..3) {
                    val cx = offX + quad[i * 2] * dispW
                    val cy = offY + quad[i * 2 + 1] * dispH
                    Box(
                        Modifier
                            .offset { IntOffset((cx - 20).roundToInt(), (cy - 20).roundToInt()) }
                            .size(40.dp).clip(CircleShape)
                            .background(Gold.copy(alpha = 0.9f))
                            .pointerInput(i, dispW, dispH) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val q = quad.copyOf()
                                    q[i * 2] = (q[i * 2] + drag.x / dispW).coerceIn(0f, 1f)
                                    q[i * 2 + 1] = (q[i * 2 + 1] + drag.y / dispH).coerceIn(0f, 1f)
                                    quad = q
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(Navy))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Drag the gold corners to the document edges, then Apply crop.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = {
                    busy = true
                    scope.launch {
                        quad = withContext(Dispatchers.Default) { ImageOps.estimateQuad(current) }
                        busy = false
                    }
                }) { Icon(Icons.Filled.Crop, null); Spacer(Modifier.size(6.dp)); Text("Auto detect") }
                OutlinedButton(onClick = {
                    busy = true
                    scope.launch {
                        val warped = withContext(Dispatchers.Default) {
                            ImageOps.warp(preview, quad)
                        }
                        pages[selected] = warped
                        filter = "original"; brightness = 0f; contrast = 0f
                        quad = floatArrayOf(0.02f, 0.02f, 0.98f, 0.02f, 0.98f, 0.98f, 0.02f, 0.98f)
                        busy = false; toast("Crop applied")
                    }
                }) { Text("Apply crop") }
                OutlinedButton(onClick = {
                    pages[selected] = ImageOps.rotate(preview, 90f)
                    filter = "original"; brightness = 0f; contrast = 0f
                }) { Icon(Icons.Filled.RotateRight, null); Spacer(Modifier.size(6.dp)); Text("Rotate") }
                OutlinedButton(onClick = onRetake) {
                    Icon(Icons.Filled.Refresh, null); Spacer(Modifier.size(6.dp)); Text("Retake")
                }
                OutlinedButton(onClick = {
                    if (pages.size > 1) {
                        pages.removeAt(selected)
                        onSelect((selected - 1).coerceAtLeast(0))
                    } else toast("Only one page — use Retake")
                }) { Icon(Icons.Filled.Delete, null); Spacer(Modifier.size(6.dp)); Text("Delete page") }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("Filter")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "original" to "Original", "grayscale" to "Grayscale",
                    "bw" to "Black & White", "enhanced" to "Enhanced"
                ).forEach { (key, label) ->
                    val sel = filter == key
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(
                                if (sel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { filter = key }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            label,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Brightness", fontSize = 13.sp)
            Slider(value = brightness, onValueChange = { brightness = it }, valueRange = -100f..100f)
            Text("Contrast", fontSize = 13.sp)
            Slider(value = contrast, onValueChange = { contrast = it }, valueRange = -100f..100f)
            OutlinedButton(
                onClick = {
                    pages[selected] = preview
                    filter = "original"; brightness = 0f; contrast = 0f
                    toast("Adjustments applied")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Apply filter & adjustments to this page") }

            Spacer(Modifier.height(16.dp))
            SectionTitle("Pages")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pages.forEachIndexed { i, bmp ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(64.dp, 84.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelect(i) }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(), contentDescription = "Page ${i + 1}",
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                            )
                            if (i == selected) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawRoundRect(Gold, style = Stroke(width = 5f))
                                }
                            }
                        }
                        Text("${i + 1}", fontSize = 12.sp)
                    }
                }
                Box(
                    Modifier.size(64.dp, 84.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onAddPage() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, "Add page", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    enabled = selected > 0,
                    onClick = {
                        val tmp = pages[selected - 1]
                        pages[selected - 1] = pages[selected]; pages[selected] = tmp
                        onSelect(selected - 1)
                    }
                ) { Icon(Icons.Filled.ArrowBack, null); Text(" Move") }
                Text("Reorder page", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    enabled = selected < pages.lastIndex,
                    onClick = {
                        val tmp = pages[selected + 1]
                        pages[selected + 1] = pages[selected]; pages[selected] = tmp
                        onSelect(selected + 1)
                    }
                ) { Text("Move "); Icon(Icons.Filled.ArrowForward, null) }
            }

            Spacer(Modifier.height(18.dp))
            GoldButton("Save as PDF (${pages.size} page${if (pages.size > 1) "s" else ""})", Modifier.fillMaxWidth()) {
                pages[selected] = preview; onSavePdf()
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { pages[selected] = preview; onSaveJpg() },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Save this page as JPG") }
            Spacer(Modifier.height(30.dp))
        }
        if (busy) LoadingOverlay()
    }
}
