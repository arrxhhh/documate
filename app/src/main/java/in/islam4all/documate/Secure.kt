package `in`.islam4all.documate

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

@Composable
private fun AutoLockEffect(onLock: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) onLock()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

/** Returns unlocked state handling PIN setup/unlock for kind vault|smart. */
@Composable
private fun PinGate(
    store: Store, kind: String, title: String, subtitle: String,
    onBack: () -> Unit, toast: (String) -> Unit,
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }
    var setupStep by remember { mutableStateOf(0) }
    var firstPin by remember { mutableStateOf("") }
    AutoLockEffect { unlocked = false }

    if (unlocked) {
        content()
        return
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconBadge(Icons.Filled.Lock, 84)
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(22.dp))
        if (!store.hasPin(kind)) {
            Text(
                "Set a 4–6 digit PIN first. It is stored only as a secure hash.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            GoldButton(tr("Set PIN", "PIN सेट करें"), Modifier.fillMaxWidth()) { setupStep = 1 }
        } else {
            GoldButton(tr("Unlock with PIN", "PIN से खोलें"), Modifier.fillMaxWidth()) { setupStep = 3 }
            if (store.prefs.getBoolean("biometric_enabled", true) && biometricAvailable(ctx)) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        showBiometric(ctx, title, { unlocked = true }, { toast(it) })
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(tr("Use fingerprint / face", "फ़िंगरप्रिंट / चेहरा उपयोग करें")) }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack, modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text(tr("Back", "पीछे")) }
    }

    when (setupStep) {
        1 -> PinDialog(
            title = "Set PIN", subtitle = "Choose a 4–6 digit PIN.",
            onDismiss = { setupStep = 0 },
            onSubmit = { pin -> firstPin = pin; setupStep = 2; null }
        )
        2 -> PinDialog(
            title = "Confirm PIN", subtitle = "Enter the same PIN again.",
            onDismiss = { setupStep = 0 },
            onSubmit = { pin ->
                if (pin == firstPin) {
                    store.setPin(kind, pin); setupStep = 0; unlocked = true
                    toast("PIN set"); null
                } else "PINs do not match. Try again."
            }
        )
        3 -> PinDialog(
            title = title, subtitle = "Enter your PIN.",
            allowBiometric = store.prefs.getBoolean("biometric_enabled", true) &&
                biometricAvailable(ctx),
            onDismiss = { setupStep = 0 },
            onBiometric = {
                setupStep = 0
                showBiometric(ctx, title, { unlocked = true }, { toast(it) })
            },
            onSubmit = { pin ->
                if (store.checkPin(kind, pin)) {
                    setupStep = 0; unlocked = true; null
                } else "Wrong PIN. Try again."
            }
        )
    }
}

@Composable
fun VaultScreen(store: Store, onBack: () -> Unit, toast: (String) -> Unit) {
    PinGate(
        store, "vault", "Private Vault",
        "Documents here are encrypted on this phone and never appear in normal lists.",
        onBack, toast
    ) {
        VaultContent(store, onBack, toast)
    }
}

@Composable
private fun VaultContent(store: Store, onBack: () -> Unit, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<VaultItem?>(null) }
    var deleting by remember { mutableStateOf<VaultItem?>(null) }
    var changePinStep by remember { mutableStateOf(0) }
    var newPin by remember { mutableStateOf("") }
    val items = remember(refresh) { store.vaultItems.toList() }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    uris.forEach { uri ->
                        runCatching {
                            val rawName = store.queryName(uri)
                            val ext = rawName.substringAfterLast('.', "").lowercase()
                                .ifBlank { mimeToExt(ctx.contentResolver.getType(uri)) }
                                .ifBlank { "bin" }
                            val bytes = ctx.contentResolver.openInputStream(uri)
                                ?.use { it.readBytes() } ?: return@runCatching
                            val item = VaultItem(
                                name = sanitizeName(rawName.substringBeforeLast('.')),
                                ext = ext, size = bytes.size.toLong()
                            )
                            store.vaultFile(item).writeBytes(Crypto.encrypt(bytes))
                            store.vaultItems.add(0, item)
                        }
                    }
                    store.saveVaultMeta()
                }
                busy = false; refresh++
                toast("Added to Private Vault")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            SubHeader(
                tr("Private Vault", "प्राइवेट वॉल्ट"),
                tr("Encrypted on this phone 🔒", "इस फ़ोन पर एन्क्रिप्टेड 🔒"),
                onBack = onBack
            ) {
                IconButton(onClick = { changePinStep = 1 }) {
                    Icon(Icons.Filled.Edit, "Change PIN")
                }
            }
            Spacer(Modifier.height(10.dp))
            GoldButton(tr("Add documents to Vault", "वॉल्ट में दस्तावेज़ जोड़ें"), Modifier.fillMaxWidth()) {
                importLauncher.launch(arrayOf("application/pdf", "image/*"))
            }
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty()) {
                EmptyState(
                    tr("Vault is empty", "वॉल्ट खाली है"),
                    tr("Add Aadhaar, PAN, passport scans or any private document. " +
                        "They stay encrypted and hidden from normal lists.",
                        "आधार, PAN, पासपोर्ट स्कैन या कोई निजी दस्तावेज़ जोड़ें। ये एन्क्रिप्टेड रहते हैं।")
                )
            } else {
                LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items) { item ->
                        AppCard(Modifier.fillMaxWidth(), onClick = { viewing = item }) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Lock, null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        "${item.ext.uppercase()} • ${fmtSize(item.size)} • ${fmtDate(item.created)}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { deleting = item }) {
                                    Icon(Icons.Filled.Delete, "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
        if (busy) LoadingOverlay("Encrypting…")
    }

    viewing?.let { item ->
        VaultViewer(store, item, onClose = { viewing = null }, toast)
    }
    deleting?.let { item ->
        ConfirmDialog(
            "Delete from Vault?",
            "“${item.name}” will be permanently deleted. This cannot be undone.",
            onDismiss = { deleting = null },
            onConfirm = {
                store.vaultFile(item).delete()
                store.vaultItems.remove(item); store.saveVaultMeta()
                deleting = null; refresh++; toast("Deleted")
            }
        )
    }
    when (changePinStep) {
        1 -> PinDialog(
            "Current PIN", "Enter your current Vault PIN.",
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin ->
                if (store.checkPin("vault", pin)) { changePinStep = 2; null }
                else "Wrong PIN."
            }
        )
        2 -> PinDialog(
            "New PIN", "Choose a new 4–6 digit PIN.",
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin -> newPin = pin; changePinStep = 3; null }
        )
        3 -> PinDialog(
            "Confirm new PIN", "Enter the new PIN again.",
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin ->
                if (pin == newPin) {
                    store.setPin("vault", pin); changePinStep = 0
                    toast("Vault PIN changed"); null
                } else "PINs do not match."
            }
        )
    }
}

@Composable
private fun VaultViewer(store: Store, item: VaultItem, onClose: () -> Unit, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    var page by remember { mutableStateOf(0) }
    val tempFile = remember(item.id) {
        runCatching {
            val bytes = Crypto.decrypt(store.vaultFile(item).readBytes())
            File(ctx.cacheDir, "vault_view.${item.ext}").apply { writeBytes(bytes) }
        }.getOrNull()
    }
    DisposableEffect(item.id) {
        onDispose { tempFile?.delete() }
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            SubHeader(item.name, onBack = onClose)
            Spacer(Modifier.height(10.dp))
            if (tempFile == null) {
                EmptyState("Could not open", "This vault file could not be decrypted.")
            } else if (item.ext.equals("pdf", true)) {
                val count = remember { PdfOps.pageCount(tempFile) }
                val bmp = remember(page) { PdfOps.renderPage(tempFile, page, 1600) }
                Box(
                    Modifier.fillMaxWidth().weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) Image(
                        bitmap = bmp.asImageBitmap(), contentDescription = item.name,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(enabled = page > 0, onClick = { page-- }) { Text("Previous") }
                    Text("Page ${page + 1} of $count", fontSize = 13.sp)
                    OutlinedButton(enabled = page < count - 1, onClick = { page++ }) { Text("Next") }
                }
            } else {
                val bmp = remember { ImageOps.decode(tempFile, 1800) }
                Box(
                    Modifier.fillMaxWidth().weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) Image(
                        bitmap = bmp.asImageBitmap(), contentDescription = item.name,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                    ) else Text("Preview not available for this file type")
                }
            }
        }
    }
}

// ---------------- Smart Document Information ----------------

@Composable
fun SmartScreen(store: Store, onBack: () -> Unit, toast: (String) -> Unit) {
    PinGate(
        store, "smart", "Smart Document Info",
        "Document numbers, dates and expiry reminders — protected by its own PIN.",
        onBack, toast
    ) {
        SmartContent(store, onBack, toast)
    }
}

@Composable
private fun SmartContent(store: Store, onBack: () -> Unit, toast: (String) -> Unit) {
    val ctx = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var viewing by remember { mutableStateOf<SmartDoc?>(null) }
    var editing by remember { mutableStateOf<SmartDoc?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<SmartDoc?>(null) }
    var remindersOn by remember {
        mutableStateOf(store.prefs.getBoolean("reminders_enabled", true))
    }
    var changePinStep by remember { mutableStateOf(0) }
    var newPin by remember { mutableStateOf("") }
    val docs = remember(refresh) {
        store.smartDocs.sortedBy { if (it.expiryDate > 0) it.expiryDate else Long.MAX_VALUE }
    }
    val notifPerm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) toast("Notifications are off — reminders will show only inside DocuMate")
    }

    if (creating || editing != null) {
        SmartEditor(
            store = store,
            initial = editing,
            onCancel = { creating = false; editing = null },
            onSave = { sd, photoBytes, photoRemoved ->
                if (editing == null) store.smartDocs.add(sd)
                else {
                    val idx = store.smartDocs.indexOfFirst { it.id == sd.id }
                    if (idx >= 0) store.smartDocs[idx] = sd
                }
                if (photoBytes != null) {
                    store.smartPhotoFile(sd).writeBytes(Crypto.encrypt(photoBytes))
                    sd.photoExt = "jpg"
                } else if (photoRemoved) {
                    store.smartPhotoFile(sd).delete()
                    sd.photoExt = ""
                }
                store.saveSmart()
                scheduleReminders(ctx)
                creating = false; editing = null; refresh++
                if (viewing?.id == sd.id) viewing = sd
                toast("Saved")
            }
        )
        return
    }

    viewing?.let { sd ->
        SmartDetail(
            store = store, sd = sd,
            onBack = { viewing = null },
            onEdit = { editing = sd }
        )
        return
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        SubHeader(
            tr("Smart Document Info", "स्मार्ट दस्तावेज़ जानकारी"),
            tr("Encrypted on this phone 🔒", "इस फ़ोन पर एन्क्रिप्टेड 🔒"),
            onBack = onBack
        ) {
            IconButton(onClick = { changePinStep = 1 }) {
                Icon(Icons.Filled.Edit, tr("Change PIN", "PIN बदलें"))
            }
            IconButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, "Add document info")
            }
        }
        Spacer(Modifier.height(8.dp))
        AppCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(Icons.Filled.Notifications, 42,
                    listOf(AccentBlue, Color(0xFF2563EB)), Color.White)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Expiry reminders", "समाप्ति अनुस्मारक"), fontWeight = FontWeight.SemiBold)
                    Text(
                        tr("90, 30, 7 and 1 day before expiry. Notifications never show document numbers.",
                            "समाप्ति से 90, 30, 7 और 1 दिन पहले। सूचनाओं में दस्तावेज़ नंबर नहीं दिखते।"),
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = remindersOn, onCheckedChange = { on ->
                    remindersOn = on
                    store.prefs.edit().putBoolean("reminders_enabled", on).apply()
                    if (on) {
                        scheduleReminders(ctx)
                        if (ContextCompat.checkSelfPermission(
                                ctx, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                })
            }
        }
        Spacer(Modifier.height(12.dp))
        if (docs.isEmpty()) {
            EmptyState(
                tr("No document info yet", "अभी कोई दस्तावेज़ जानकारी नहीं"),
                tr("Add Aadhaar, PAN, Driving Licence, Passport, insurance and more. " +
                    "DocuMate will remind you before they expire.",
                    "आधार, PAN, ड्राइविंग लाइसेंस, पासपोर्ट, बीमा आदि जोड़ें। समाप्ति से पहले याद दिलाया जाएगा।")
            )
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(docs) { sd ->
                    val statusColor = when (sd.status) {
                        "Expired" -> MaterialTheme.colorScheme.error
                        "Expiring Soon" -> Color(0xFFD97706)
                        "Active" -> Color(0xFF2E7D32)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    // Tapping a document opens its view page, not the edit page.
                    AppCard(Modifier.fillMaxWidth(), onClick = { viewing = sd }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SmartThumb(store, sd)
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        sd.title.ifBlank { sd.type },
                                        fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1
                                    )
                                    Text(
                                        sd.type, fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(statusColor.copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        sd.status, color = statusColor,
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(onClick = { editing = sd }) {
                                    Icon(Icons.Filled.Edit, "Edit", modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { deleting = sd }) {
                                    Icon(Icons.Filled.Delete, "Delete", modifier = Modifier.size(19.dp))
                                }
                            }
                            if (sd.expiryDate > 0) {
                                val d = daysUntil(sd.expiryDate)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    tr("Expires", "समाप्ति") + " ${fmtDate(sd.expiryDate)}" +
                                        if (d >= 0) " ($d " + tr("days left", "दिन बाकी") + ")"
                                        else " (${-d} " + tr("days ago", "दिन पहले") + ")",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (store.reminderHistory.isNotEmpty()) {
                    item {
                        SectionTitle(tr("Reminder history", "अनुस्मारक इतिहास"))
                        store.reminderHistory.takeLast(5).reversed().forEach {
                            Text(
                                "• $it", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
        GoldButton(tr("Add document info", "दस्तावेज़ जानकारी जोड़ें"), Modifier.fillMaxWidth()) {
            creating = true
        }
        Spacer(Modifier.height(8.dp))
    }

    val pinChangedMsg = tr("Smart Info PIN changed", "स्मार्ट जानकारी PIN बदल गया")
    when (changePinStep) {
        1 -> PinDialog(
            tr("Current PIN", "वर्तमान PIN"),
            tr("Enter your current Smart Info PIN.", "अपना वर्तमान स्मार्ट जानकारी PIN डालें।"),
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin ->
                if (store.checkPin("smart", pin)) { changePinStep = 2; null }
                else "Wrong PIN."
            }
        )
        2 -> PinDialog(
            tr("New PIN", "नया PIN"), tr("Choose a new 4–6 digit PIN.", "नया 4–6 अंकों का PIN चुनें।"),
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin -> newPin = pin; changePinStep = 3; null }
        )
        3 -> PinDialog(
            tr("Confirm new PIN", "नया PIN पुष्टि करें"),
            tr("Enter the new PIN again.", "नया PIN फिर से डालें।"),
            onDismiss = { changePinStep = 0 },
            onSubmit = { pin ->
                if (pin == newPin) {
                    store.setPin("smart", pin); changePinStep = 0
                    toast(pinChangedMsg); null
                } else "PINs do not match."
            }
        )
    }
    deleting?.let { sd ->
        ConfirmDialog(
            tr("Delete this info?", "यह जानकारी हटाएँ?"),
            "“${sd.title.ifBlank { sd.type }}” " +
                tr("details will be removed.", "का विवरण हट जाएगा।"),
            onDismiss = { deleting = null },
            onConfirm = {
                store.smartPhotoFile(sd).delete()
                store.smartDocs.remove(sd); store.saveSmart()
                deleting = null; refresh++; toast("Deleted")
            }
        )
    }
}

@Composable
private fun SmartThumb(store: Store, sd: SmartDoc) {
    val bmp by produceState<Bitmap?>(null, sd.id, sd.photoExt) {
        value = if (sd.photoExt.isBlank()) null
        else withContext(Dispatchers.IO) {
            runCatching {
                ImageOps.decodeBytes(Crypto.decrypt(store.smartPhotoFile(sd).readBytes()), 300)
            }.getOrNull()
        }
    }
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(), contentDescription = sd.title,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        } else {
            Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Read-only view: document name, info and photo. Edit is a small top-right button. */
@Composable
private fun SmartDetail(
    store: Store, sd: SmartDoc,
    onBack: () -> Unit, onEdit: () -> Unit
) {
    val statusColor = when (sd.status) {
        "Expired" -> MaterialTheme.colorScheme.error
        "Expiring Soon" -> Color(0xFFD97706)
        "Active" -> Color(0xFF2E7D32)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val photo = remember(sd.id, sd.photoExt) {
        if (sd.photoExt.isBlank()) null
        else runCatching {
            ImageOps.decodeBytes(Crypto.decrypt(store.smartPhotoFile(sd).readBytes()), 1800)
        }.getOrNull()
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        SubHeader(sd.title.ifBlank { sd.type }, sd.type, onBack = onBack) {
            Box(
                Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(goldBrush)
                    .clickable { onEdit() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Edit, "Edit", tint = Color(0xFF1A1206), modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        if (photo != null) {
            Box(
                Modifier.fillMaxWidth().height(300.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = photo.asImageBitmap(), contentDescription = sd.title,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        sd.title.ifBlank { sd.type },
                        fontWeight = FontWeight.Bold, fontSize = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(sd.status, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                SmartInfoLine(tr("Document type", "दस्तावेज़ प्रकार"), sd.type)
                if (sd.number.isNotBlank())
                    SmartInfoLine(tr("Document number", "दस्तावेज़ नंबर"), sd.number)
                if (sd.issueDate > 0)
                    SmartInfoLine(tr("Issued", "जारी तिथि"), fmtDate(sd.issueDate))
                if (sd.expiryDate > 0) {
                    val d = daysUntil(sd.expiryDate)
                    SmartInfoLine(
                        tr("Expires", "समाप्ति तिथि"),
                        fmtDate(sd.expiryDate) + if (d >= 0)
                            " ($d " + tr("days left", "दिन बाकी") + ")"
                        else " (${-d} " + tr("days ago", "दिन पहले") + ")"
                    )
                } else {
                    SmartInfoLine(tr("Expires", "समाप्ति तिथि"), tr("No expiry date", "कोई समाप्ति तिथि नहीं"))
                }
                if (sd.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(tr("Notes", "टिप्पणी"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(sd.notes, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (sd.customFields.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(tr("More details", "अन्य विवरण"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(sd.customFields, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SmartInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label, Modifier.weight(1f), fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SmartEditor(
    store: Store,
    initial: SmartDoc?,
    onCancel: () -> Unit,
    onSave: (SmartDoc, ByteArray?, Boolean) -> Unit
) {
    val ctx = LocalContext.current
    var type by remember { mutableStateOf(initial?.type ?: SMART_TYPES[0]) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var number by remember { mutableStateOf(initial?.number ?: "") }
    var issue by remember { mutableStateOf(initial?.issueDate ?: 0L) }
    var expiry by remember { mutableStateOf(initial?.expiryDate ?: 0L) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var custom by remember { mutableStateOf(initial?.customFields ?: "") }
    var customType by remember { mutableStateOf("") }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoRemoved by remember { mutableStateOf(false) }
    val existingPhoto = remember(initial?.id) {
        if (initial == null || initial.photoExt.isBlank()) null
        else runCatching {
            ImageOps.decodeBytes(Crypto.decrypt(store.smartPhotoFile(initial).readBytes()), 900)
        }.getOrNull()
    }
    val reminderSel = remember {
        mutableStateOf(
            (initial?.reminderDays ?: "90,30,7,1").split(",")
                .mapNotNull { it.trim().toIntOrNull() }.toSet()
        )
    }

    // Scan an ID photo with the camera, or pick one from the gallery.
    val captureFile = remember { File(ctx.cacheDir, "smart_id_scan.jpg") }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && captureFile.exists()) {
            val bmp = ImageOps.decode(captureFile, 2000)
            if (bmp != null) {
                photoBytes = ImageOps.toJpeg(bmp, 88)
                photoRemoved = false
            }
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                    ImageOps.decodeBytes(it.readBytes(), 2000)
                }
                if (bmp != null) {
                    photoBytes = ImageOps.toJpeg(bmp, 88)
                    photoRemoved = false
                }
            }
        }
    }
    fun launchCamera() {
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "in.islam4all.documate.files", captureFile)
            cameraLauncher.launch(uri)
        }
    }

    fun pickDate(current: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance()
        if (current > 0) cal.timeInMillis = current
        DatePickerDialog(
            ctx,
            { _, y, m, d ->
                val c = Calendar.getInstance()
                c.set(y, m, d, 9, 0, 0)
                onPicked(c.timeInMillis)
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        SubHeader(
            if (initial == null) tr("Add document info", "दस्तावेज़ जानकारी जोड़ें")
            else tr("Edit document info", "दस्तावेज़ जानकारी बदलें"),
            onBack = onCancel
        )
        Spacer(Modifier.height(8.dp))

        // ID photo scan
        SectionTitle(tr("ID photo", "पहचान पत्र की तस्वीर"))
        val previewBmp = remember(photoBytes) {
            photoBytes?.let { ImageOps.decodeBytes(it, 900) }
        } ?: if (photoRemoved) null else existingPhoto
        if (previewBmp != null) {
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = previewBmp.asImageBitmap(), contentDescription = "ID photo",
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GoldButton(
                tr("Scan ID photo", "ID तस्वीर स्कैन करें"), Modifier.weight(1f)
            ) { launchCamera() }
            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Filled.PhotoLibrary, null)
                Spacer(Modifier.size(6.dp))
                Text(tr("Choose photo", "तस्वीर चुनें"))
            }
        }
        if (previewBmp != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { photoBytes = null; photoRemoved = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("Remove photo", "तस्वीर हटाएँ")) }
        }
        Text(
            tr("The photo is encrypted on this phone with the document info.",
                "तस्वीर दस्तावेज़ जानकारी के साथ इस फ़ोन पर एन्क्रिप्ट रहती है।"),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(10.dp))
        SectionTitle(tr("Document type", "दस्तावेज़ प्रकार"))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SMART_TYPES.forEach { t ->
                val sel = type == t
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(
                            if (sel) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { type = t }
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                ) {
                    Text(
                        t,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        if (type == "Other") {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = customType, onValueChange = { customType = it },
                label = { Text(tr("Custom document type", "अपना दस्तावेज़ प्रकार")) },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = title, onValueChange = { title = it },
            label = { Text(tr("Title (e.g. My Passport)", "शीर्षक (जैसे मेरा पासपोर्ट)")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = number, onValueChange = { number = it },
            label = { Text(tr("Document number (optional)", "दस्तावेज़ नंबर (वैकल्पिक)")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { pickDate(issue) { issue = it } },
                modifier = Modifier.weight(1f)
            ) { Text(tr("Issued", "जारी") + ": ${fmtDate(issue)}") }
            OutlinedButton(
                onClick = { pickDate(expiry) { expiry = it } },
                modifier = Modifier.weight(1f)
            ) { Text(tr("Expires", "समाप्ति") + ": ${fmtDate(expiry)}") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (issue > 0) OutlinedButton(onClick = { issue = 0 }) {
                Text(tr("Clear issue date", "जारी तिथि हटाएँ"))
            }
            if (expiry > 0) OutlinedButton(onClick = { expiry = 0 }) {
                Text(tr("No expiry", "कोई समाप्ति नहीं"))
            }
        }
        Spacer(Modifier.height(14.dp))
        SectionTitle(tr("Remind me before expiry", "समाप्ति से पहले याद दिलाएँ"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(90, 30, 7, 1).forEach { d ->
                val sel = d in reminderSel.value
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(
                            if (sel) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable {
                            reminderSel.value =
                                if (sel) reminderSel.value - d else reminderSel.value + d
                        }
                        .padding(horizontal = 13.dp, vertical = 8.dp)
                ) {
                    Text(
                        "$d " + tr("days", "दिन"),
                        color = if (sel) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = notes, onValueChange = { notes = it },
            label = { Text(tr("Notes", "टिप्पणी")) },
            modifier = Modifier.fillMaxWidth(), minLines = 2
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = custom, onValueChange = { custom = it },
            label = {
                Text(tr("Custom fields (one per line, e.g. Blood group: O+)",
                    "अन्य विवरण (हर पंक्ति में एक, जैसे रक्त समूह: O+)"))
            },
            modifier = Modifier.fillMaxWidth(), minLines = 2
        )
        Spacer(Modifier.height(20.dp))
        GoldButton(tr("Save securely", "सुरक्षित सहेजें"), Modifier.fillMaxWidth()) {
            val sd = initial?.copy() ?: SmartDoc()
            sd.type = if (type == "Other" && customType.isNotBlank()) customType.trim() else type
            sd.title = title.trim().ifBlank { sd.type }
            sd.number = number.trim()
            sd.issueDate = issue
            sd.expiryDate = expiry
            sd.notes = notes.trim()
            sd.customFields = custom.trim()
            sd.reminderDays = reminderSel.value.sortedDescending().joinToString(",")
            onSave(sd, photoBytes, photoRemoved)
        }
        Spacer(Modifier.height(30.dp))
    }
}
