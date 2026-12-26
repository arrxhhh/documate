package `in`.islam4all.documate

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DocuMateApp : Application() {
    override fun onCreate() {
        super.onCreate()
        runCatching { scheduleReminders(this) }
    }
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DocuMateRoot() }
    }
}

@Composable
fun DocuMateRoot() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var refresh by remember { mutableIntStateOf(0) }
    var themePref by remember {
        mutableStateOf(store.prefs.getString("theme", "system") ?: "system")
    }
    var language by remember {
        mutableStateOf(store.prefs.getString("language", "English") ?: "English")
    }
    var onboarded by remember {
        mutableStateOf(store.prefs.getBoolean("onboarded", false))
    }
    var tab by remember { mutableIntStateOf(0) }
    var viewerDoc by remember { mutableStateOf<Doc?>(null) }
    var toolId by remember { mutableStateOf<String?>(null) }
    var secure by remember { mutableStateOf<String?>(null) } // vault | smart
    var showGuide by remember { mutableStateOf(false) }
    var ocrDoc by remember { mutableStateOf<Doc?>(null) }
    var docQuery by remember { mutableStateOf("") }
    var docCategory by remember { mutableStateOf("All") }

    val toast: (String) -> Unit = { msg ->
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }
    val changed: () -> Unit = { refresh++ }

    DocuMateTheme(themePref) {
      CompositionLocalProvider(LocalLang provides language) {
        TechBackground {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            when {
                !onboarded -> OnboardingScreen(
                    onFinish = {
                        store.prefs.edit().putBoolean("onboarded", true).apply()
                        onboarded = true
                    }
                )
                showGuide -> {
                    BackHandler { showGuide = false }
                    GuideScreen(onBack = { showGuide = false })
                }
                secure == "vault" -> {
                    BackHandler { secure = null }
                    VaultScreen(store, onBack = { secure = null }, toast)
                }
                secure == "smart" -> {
                    BackHandler { secure = null }
                    SmartScreen(store, onBack = { secure = null }, toast)
                }
                ocrDoc != null -> {
                    BackHandler { ocrDoc = null }
                    OcrScreen(
                        store, onBack = { ocrDoc = null }, changed, toast,
                        initialDoc = ocrDoc
                    )
                }
                toolId != null -> {
                    BackHandler { toolId = null }
                    ToolScreen(
                        store, toolId!!, refresh,
                        onBack = { toolId = null }, changed, toast
                    )
                }
                viewerDoc != null -> {
                    BackHandler { viewerDoc = null }
                    ViewerScreen(
                        store, viewerDoc!!,
                        onBack = { viewerDoc = null },
                        onOcr = { ocrDoc = viewerDoc; viewerDoc = null },
                        changed, toast
                    )
                }
                else -> {
                    Scaffold(
                        containerColor = Color.Transparent,
                        bottomBar = {
                            BottomBar(tab) { tab = it }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding).fillMaxSize()) {
                            when (tab) {
                                0 -> HomeScreen(
                                    store, refresh,
                                    onScan = { tab = 2 },
                                    onDocuments = { q, cat ->
                                        docQuery = q; docCategory = cat; tab = 1
                                    },
                                    onOpenDoc = { viewerDoc = it },
                                    onTool = { toolId = it },
                                    onSecure = { secure = it },
                                    changed, toast
                                )
                                1 -> DocumentsScreen(
                                    store, refresh, docQuery, docCategory,
                                    onQueryChange = { docQuery = it },
                                    onCategoryChange = { docCategory = it },
                                    onOpenDoc = { viewerDoc = it },
                                    onOcr = { ocrDoc = it },
                                    changed, toast
                                )
                                2 -> ScanScreen(
                                    store,
                                    onSaved = { changed(); tab = 1 },
                                    toast
                                )
                                3 -> ToolsScreen(store, refresh) { toolId = it }
                                else -> SettingsScreen(
                                    store, refresh, themePref,
                                    onTheme = {
                                        themePref = it
                                        store.prefs.edit().putString("theme", it).apply()
                                    },
                                    onSecure = { secure = it },
                                    onGuide = { showGuide = true },
                                    language = language,
                                    onLanguage = {
                                        language = it
                                        store.prefs.edit().putString("language", it).apply()
                                    },
                                    changed, toast
                                )
                            }
                        }
                    }
                }
            }
        }
        }
      }
    }
}

@Composable
private fun BottomBar(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf(
        Triple(Icons.Filled.Home, tr("Home", "होम"), 0),
        Triple(Icons.Filled.Description, tr("Documents", "दस्तावेज़"), 1),
        Triple(Icons.Filled.CameraAlt, "Scan", 2),
        Triple(Icons.Filled.Build, tr("Tools", "टूल्स"), 3),
        Triple(Icons.Filled.Settings, tr("Settings", "सेटिंग्स"), 4)
    )
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.97f)
                        )
                    )
                )
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (icon, label, index) ->
                if (index == 2) {
                    // Centre scan button: camera icon only, no text below it.
                    Box(
                        Modifier.size(58.dp)
                            .shadow(12.dp, CircleShape, ambientColor = GoldDark, spotColor = GoldDark)
                            .clip(CircleShape).background(goldBrush)
                            .clickable { onTab(2) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, label, tint = Color(0xFF1A1206), modifier = Modifier.size(28.dp))
                    }
                } else {
                    val sel = tab == index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp))
                            .background(
                                if (sel) goldBrush
                                else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                            .clickable { onTab(index) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            icon, label,
                            tint = if (sel) Color(0xFF1A1206)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            label, fontSize = 10.sp, maxLines = 1,
                            color = if (sel) Color(0xFF1A1206)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun catLabel(cat: String): String = when (cat) {
    "All" -> tr("All", "सभी")
    "Personal" -> tr(cat, "व्यक्तिगत")
    "Identity Documents" -> tr(cat, "पहचान दस्तावेज़")
    "Education" -> tr(cat, "शिक्षा")
    "Financial" -> tr(cat, "वित्तीय")
    "Medical" -> tr(cat, "चिकित्सा")
    "Professional" -> tr(cat, "पेशेवर")
    "Travel" -> tr(cat, "यात्रा")
    "Other" -> tr(cat, "अन्य")
    else -> cat
}

// ---------------- Onboarding & Guide ----------------

data class OnboardPage(val title: String, val titleHi: String, val body: String, val bodyHi: String)

val ONBOARD_PAGES = listOf(
    OnboardPage(
        "Welcome to DocuMate", "DocuMate में स्वागत है",
        "Your Documents. Organized, Protected.\n\nScan, organize and protect your important documents — completely offline, with no account and no subscription.",
        "आपके दस्तावेज़। व्यवस्थित, सुरक्षित।\n\nअपने ज़रूरी दस्तावेज़ स्कैन, व्यवस्थित और सुरक्षित करें — पूरी तरह ऑफ़लाइन, बिना खाते और बिना सब्सक्रिप्शन के।"
    ),
    OnboardPage(
        "Scan Documents", "दस्तावेज़ स्कैन करें",
        "Use the camera to scan any document. DocuMate detects edges, corrects perspective, and lets you crop, rotate and apply filters. Scan many pages and save them as one PDF.",
        "कैमरे से कोई भी दस्तावेज़ स्कैन करें। DocuMate किनारे पहचानता है, क्रॉप, रोटेट और फ़िल्टर देता है। कई पेज स्कैन करके एक PDF बनाएँ।"
    ),
    OnboardPage(
        "Manage Documents", "दस्तावेज़ संभालें",
        "Imported PDFs and images appear in Documents. Organize them into folders and categories, search by name or extracted text, and mark favourites.",
        "आयात की गई PDF और तस्वीरें दस्तावेज़ों में दिखती हैं। फ़ोल्डर और श्रेणियों में रखें, नाम या निकाले गए टेक्स्ट से खोजें, पसंदीदा चिह्नित करें।"
    ),
    OnboardPage(
        "PDF Toolkit", "PDF टूलकिट",
        "Merge, split, compress, rotate, reorder and sign PDFs, or extract text with offline OCR — all on this phone, originals untouched.",
        "PDF जोड़ें, बाँटें, छोटी करें, घुमाएँ, क्रम बदलें, हस्ताक्षर करें या ऑफ़लाइन OCR से टेक्स्ट निकालें — सब इसी फ़ोन पर, असली फ़ाइल सुरक्षित।"
    ),
    OnboardPage(
        "Privacy and Security", "गोपनीयता और सुरक्षा",
        "Private Vault keeps sensitive documents encrypted behind a PIN and fingerprint. Smart Document Info protects document numbers and expiry dates with its own PIN.",
        "प्राइवेट वॉल्ट संवेदनशील दस्तावेज़ PIN और फ़िंगरप्रिंट के पीछे एन्क्रिप्ट रखता है। स्मार्ट जानकारी दस्तावेज़ नंबर और समाप्ति तिथियाँ अपने PIN से सुरक्षित रखती है।"
    ),
    OnboardPage(
        "Backup and Restore", "बैकअप और पुनर्स्थापना",
        "Create a password-protected encrypted backup whenever you like, and restore it on this or a new phone. Keep the backup and its password safe — without them, documents cannot be recovered.",
        "जब चाहें पासवर्ड-सुरक्षित एन्क्रिप्टेड बैकअप बनाएँ और इसी या नए फ़ोन पर वापस लाएँ। बैकअप और पासवर्ड सुरक्षित रखें — इनके बिना दस्तावेज़ वापस नहीं मिलेंगे।"
    )
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(26.dp))
        IconBadge(Icons.Filled.Shield, 92)
        Spacer(Modifier.height(14.dp))
        Text("DocuMate", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            tr("Scan. Organize. Protect.", "स्कैन। व्यवस्थित। सुरक्षित।"),
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(30.dp))
        AppCard(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    tr(ONBOARD_PAGES[page].title, ONBOARD_PAGES[page].titleHi),
                    fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    tr(ONBOARD_PAGES[page].body, ONBOARD_PAGES[page].bodyHi),
                    fontSize = 14.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ONBOARD_PAGES.indices.forEach { i ->
                Box(
                    Modifier.size(if (i == page) 22.dp else 8.dp, 8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (i == page) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page > 0) {
                OutlinedButton(onClick = { page-- }) { Text(tr("Back", "पीछे")) }
            } else {
                TextButton(onClick = onFinish) { Text(tr("Skip", "छोड़ें")) }
            }
            GoldButton(
                if (page == ONBOARD_PAGES.lastIndex) tr("Get Started", "शुरू करें") else tr("Next", "आगे")
            ) {
                if (page == ONBOARD_PAGES.lastIndex) onFinish() else page++
            }
        }
    }
}

@Composable
fun GuideScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        SubHeader(tr("User Guide", "उपयोग मार्गदर्शिका"), onBack = onBack)
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconBadge(Icons.Filled.Shield, 72)
                    Spacer(Modifier.height(10.dp))
                    Text("DocuMate", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        tr("Your Documents. Organized, Protected.", "आपके दस्तावेज़। व्यवस्थित, सुरक्षित।"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(ONBOARD_PAGES) { p ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr(p.title, p.titleHi), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr(p.body, p.bodyHi), fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                SectionTitle(tr("Frequently Asked Questions", "अक्सर पूछे जाने वाले प्रश्न"))
            }
            items(
                listOf(
                    "Does DocuMate need internet?" to
                        "No. Scanning, PDF tools, OCR, Vault and reminders all work offline. No account is needed.",
                    "Where are my documents stored?" to
                        "Only inside DocuMate on this phone. Nothing is uploaded anywhere.",
                    "What if I forget my Vault PIN?" to
                        "Vault documents are encrypted. Without the PIN (or fingerprint, if enabled) they cannot be opened. Keep an encrypted backup with a password you remember.",
                    "Why does a compressed PDF lose selectable text?" to
                        "Compression recompresses pages as images to save space. The result stays readable, but text can no longer be selected. Your original is never changed.",
                    "How do expiry reminders work?" to
                        "Add expiry dates in Smart Document Info. DocuMate reminds you 90, 30, 7 and 1 day before, without showing document numbers in notifications."
                )
            ) { (q, a) ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(q, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            a, fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------------- Home ----------------

@Composable
fun HomeScreen(
    store: Store, refresh: Int,
    onScan: () -> Unit,
    onDocuments: (String, String) -> Unit,
    onOpenDoc: (Doc) -> Unit,
    onTool: (String) -> Unit,
    onSecure: (String) -> Unit,
    changed: () -> Unit, toast: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val docs = remember(refresh) { store.docs.toList() }
    val recent = docs.filter { it.lastOpened > 0 }
        .sortedByDescending { it.lastOpened }.take(5)
        .ifEmpty { docs.take(5) }
    val favs = docs.filter { it.fav }.take(5)
    val storageUsed = remember(refresh) { store.storageBytes() }
    val expiring = remember(refresh) {
        store.smartDocs.filter {
            it.expiryDate > 0 && daysUntil(it.expiryDate) in -30..90
        }.sortedBy { it.expiryDate }.take(4)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                var added = 0
                uris.forEach { if (store.importUri(it) != null) added++ }
                busy = false; changed()
                toast("$added document(s) imported")
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("DocuMate", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Scan. Organize. Protect.", "स्कैन। व्यवस्थित। सुरक्षित।"),
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    placeholder = { Text(tr("Search documents…", "दस्तावेज़ खोजें…")) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            TextButton(onClick = { onDocuments(search, "All") }) {
                                Text(tr("Search", "खोजें"))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GoldButton(tr("Quick Scan", "त्वरित स्कैन"), Modifier.weight(1f)) { onScan() }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, null)
                        Spacer(Modifier.size(6.dp)); Text(tr("Import", "आयात करें"))
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatBox("${docs.size}", tr("Documents", "दस्तावेज़"), Modifier.weight(1f))
                        StatDivider()
                        StatBox(
                            fmtSize(storageUsed),
                            tr("Storage used", "उपयोग किया स्टोरेज"), Modifier.weight(1.2f)
                        )
                        StatDivider()
                        StatBox("🔒", tr("In Vault", "वॉल्ट में"), Modifier.weight(1f))
                    }
                }
            }
            if (expiring.isNotEmpty()) {
                item { SectionTitle(tr("Expiring Soon", "जल्द समाप्त होने वाले")) }
                items(expiring) { sd ->
                    val d = daysUntil(sd.expiryDate)
                    AppCard(Modifier.fillMaxWidth(), onClick = { onSecure("smart") }) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Description, null,
                                tint = if (d < 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(sd.type, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (d < 0) "Expired ${-d} day(s) ago"
                                    else "Expires in $d day(s) • ${fmtDate(sd.expiryDate)}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { SectionTitle(tr("Categories", "श्रेणियाँ")) }
            item {
                val rows = (store.allCategories.size + 3) / 4
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth().height((rows * 108).dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    userScrollEnabled = false
                ) {
                    items(store.allCategories) { cat ->
                        val count = docs.count { it.category == cat }
                        AppCard(
                            Modifier.fillMaxWidth().height(98.dp),
                            onClick = { onDocuments("", cat) }
                        ) {
                            Column(
                                Modifier.fillMaxSize().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                IconBadge(Icons.Filled.Folder, 36)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    catLabel(cat), fontSize = 10.sp, maxLines = 2,
                                    minLines = 2, lineHeight = 12.sp,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "$count", fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            if (recent.isNotEmpty()) {
                item { SectionTitle(tr("Recently Opened", "हाल में खोले गए")) }
                items(recent) { doc -> DocRow(store, doc) { onOpenDoc(doc) } }
            }
            if (favs.isNotEmpty()) {
                item { SectionTitle(tr("Favourites", "पसंदीदा")) }
                items(favs) { doc -> DocRow(store, doc) { onOpenDoc(doc) } }
            }
            item { SectionTitle(tr("PDF Tools", "PDF टूल्स")) }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TOOLS.take(6).forEach { tool ->
                        AppCard(onClick = { onTool(tool.id) }) {
                            Column(
                                Modifier.padding(14.dp).size(width = 104.dp, height = 74.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                IconBadge(toolIcon(tool.id), 40, toolColors(tool.id), Color.White)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    toolTitle(tool), fontSize = 11.sp, maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppCard(Modifier.weight(1f), onClick = { onSecure("vault") }) {
                        Column(Modifier.padding(16.dp)) {
                            IconBadge(Icons.Filled.Lock, 44)
                            Spacer(Modifier.height(10.dp))
                            Text(tr("Private Vault", "प्राइवेट वॉल्ट"), fontWeight = FontWeight.Bold)
                            Text(
                                tr("Encrypted documents", "एन्क्रिप्टेड दस्तावेज़"),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AppCard(Modifier.weight(1f), onClick = { onSecure("smart") }) {
                        Column(Modifier.padding(16.dp)) {
                            IconBadge(
                                Icons.Filled.VerifiedUser, 44,
                                listOf(AccentBlue, Color(0xFF2563EB)), Color.White
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(tr("Smart Info", "स्मार्ट जानकारी"), fontWeight = FontWeight.Bold)
                            Text(
                                tr("IDs & expiry dates", "पहचान पत्र व समाप्ति तिथियाँ"),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(width = 44.dp, height = 3.dp)
                            .clip(RoundedCornerShape(4.dp)).background(goldBrush)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "By BitsLeap Technologies",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
        if (busy) LoadingOverlay(tr("Importing…", "आयात हो रहा है…"))
    }
}

@Composable
private fun StatBox(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            value, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1,
            color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            label, fontSize = 11.sp, maxLines = 2, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier.size(width = 1.dp, height = 42.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    )
}

@Composable
fun DocRow(store: Store, doc: Doc, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DocThumb(store, doc, 50)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    "${doc.ext.uppercase()} • ${fmtSize(doc.size)} • ${fmtDate(doc.modified)}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (doc.fav) Icon(
                Icons.Filled.Star, "Favourite",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DocActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

// ---------------- Documents ----------------

@Composable
fun DocumentsScreen(
    store: Store, refresh: Int,
    query: String, category: String,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onOpenDoc: (Doc) -> Unit,
    onOcr: (Doc) -> Unit,
    changed: () -> Unit, toast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("Date") }
    var typeFilter by remember { mutableStateOf("All") }
    var grid by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var menuDoc by remember { mutableStateOf<Doc?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            busy = true
            scope.launch {
                var added = 0
                uris.forEach {
                    if (store.importUri(
                            it,
                            if (category == "All") "Other" else category,
                            folder
                        ) != null
                    ) added++
                }
                busy = false; changed()
                toast("$added document(s) imported")
            }
        }
    }

    val allDocs = remember(refresh) { store.docs.toList() }
    val visible = allDocs.filter { doc ->
        (folder.isBlank() || doc.folder == folder || doc.folder.startsWith("$folder/")) &&
            (category == "All" || doc.category == category) &&
            (typeFilter == "All" ||
                (typeFilter == "PDF" && doc.isPdf) ||
                (typeFilter == "Images" && !doc.isPdf)) &&
            (query.isBlank() || doc.name.contains(query, true) ||
                doc.ocrText.contains(query, true))
    }.let { list ->
        when (sort) {
            "Name" -> list.sortedBy { it.name.lowercase() }
            "Size" -> list.sortedByDescending { it.size }
            else -> list.sortedByDescending { it.modified }
        }
    }
    val subFolders = store.folders.filter {
        if (folder.isBlank()) !it.contains("/")
        else it.startsWith("$folder/") && !it.removePrefix("$folder/").contains("/")
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Documents", "दस्तावेज़"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (folder.isBlank())
                                tr("${visible.size} documents • ${fmtSize(allDocs.sumOf { it.size })}",
                                    "${visible.size} दस्तावेज़ • ${fmtSize(allDocs.sumOf { it.size })}")
                            else "Folder: $folder",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DocActionChip(Icons.Filled.CreateNewFolder, "New folder") { newFolder = true }
                    Spacer(Modifier.size(8.dp))
                    DocActionChip(
                        if (grid) Icons.Filled.ViewList else Icons.Filled.GridView, "Toggle view"
                    ) { grid = !grid }
                    Spacer(Modifier.size(8.dp))
                    Box {
                        DocActionChip(Icons.Filled.MoreVert, "Sort and filter") { sortMenu = true }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        listOf("Date", "Name", "Size").forEach { s ->
                            DropdownMenuItem(
                                text = { Text("Sort by $s" + if (sort == s) " ✓" else "") },
                                onClick = { sort = s; sortMenu = false }
                            )
                        }
                        listOf("All", "PDF", "Images").forEach { t ->
                            DropdownMenuItem(
                                text = { Text("Show $t" + if (typeFilter == t) " ✓" else "") },
                                onClick = { typeFilter = t; sortMenu = false }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("New category") },
                            onClick = { sortMenu = false; newCategory = true }
                        )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = onQueryChange,
                placeholder = { Text(tr("Search by name or text…", "नाम या टेक्स्ट से खोजें…")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("All") + store.allCategories).forEach { cat ->
                    val sel = category == cat
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(
                                if (sel) goldBrush
                                else Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            )
                            .clickable { onCategoryChange(cat) }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            catLabel(cat), fontSize = 12.sp,
                            color = if (sel) Color(0xFF1A1206)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (folder.isNotBlank()) {
                OutlinedButton(onClick = {
                    folder = folder.substringBeforeLast("/", "")
                }) { Text("← Back to ${folder.substringBeforeLast("/", "All folders").ifBlank { "All folders" }}") }
                Spacer(Modifier.height(8.dp))
            }
            if (subFolders.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    subFolders.forEach { f ->
                        AppCard(onClick = { folder = f }) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconBadge(Icons.Filled.Folder, 38)
                                Spacer(Modifier.size(10.dp))
                                Column {
                                    Text(
                                        f.substringAfterLast("/"),
                                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                                    )
                                    Text(
                                        "${allDocs.count { it.folder == f || it.folder.startsWith("$f/") }} docs",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            GoldButton(tr("Import PDF / Images", "PDF / तस्वीरें आयात करें"), Modifier.fillMaxWidth()) {
                importLauncher.launch(arrayOf("application/pdf", "image/*"))
            }
            Spacer(Modifier.height(12.dp))
            if (visible.isEmpty()) {
                EmptyState(
                    tr("No documents here", "यहाँ कोई दस्तावेज़ नहीं"),
                    tr("Import a PDF or image, or scan one from the Scan tab.",
                        "PDF या तस्वीर आयात करें, या स्कैन टैब से स्कैन करें।")
                )
            } else if (grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visible, key = { it.id }) { doc ->
                        AppCard(onClick = { onOpenDoc(doc) }) {
                            Column(
                                Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                DocThumb(store, doc, 78)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    doc.name, fontSize = 11.sp, maxLines = 2, minLines = 2,
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(
                                            if (doc.isPdf) Color(0xFFE5484D).copy(alpha = 0.16f)
                                            else AccentBlue.copy(alpha = 0.16f)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        "${doc.ext.uppercase()} • ${fmtSize(doc.size)}",
                                        fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        color = if (doc.isPdf) Color(0xFFE5484D) else AccentBlue
                                    )
                                }
                                IconButton(onClick = { menuDoc = doc }) {
                                    Icon(Icons.Filled.MoreVert, "Options")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visible, key = { it.id }) { doc ->
                        AppCard(Modifier.fillMaxWidth(), onClick = { onOpenDoc(doc) }) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DocThumb(store, doc, 54)
                                Spacer(Modifier.size(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(doc.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Spacer(Modifier.height(5.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.clip(RoundedCornerShape(50))
                                                .background(
                                                    if (doc.isPdf) Color(0xFFE5484D).copy(alpha = 0.16f)
                                                    else AccentBlue.copy(alpha = 0.16f)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                doc.ext.uppercase(), fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (doc.isPdf) Color(0xFFE5484D)
                                                else AccentBlue
                                            )
                                        }
                                        Spacer(Modifier.size(7.dp))
                                        Text(
                                            "${catLabel(doc.category)} • ${fmtSize(doc.size)} • ${fmtDate(doc.modified)}",
                                            fontSize = 11.sp, maxLines = 1,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (doc.folder.isNotBlank()) Text(
                                        doc.folder, fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (doc.fav) Icon(
                                    Icons.Filled.Favorite, "Favourite",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                IconButton(onClick = { menuDoc = doc }) {
                                    Icon(Icons.Filled.MoreVert, "Options")
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
        if (busy) LoadingOverlay("Importing…")
    }

    if (newFolder) {
        InputDialog(
            title = if (folder.isBlank()) "New folder" else "New subfolder in $folder",
            label = "Folder name",
            onDismiss = { newFolder = false },
            onConfirm = { name ->
                val path = if (folder.isBlank()) sanitizeName(name)
                else "$folder/${sanitizeName(name)}"
                if (path !in store.folders) {
                    store.folders.add(path); store.save(); changed()
                    toast("Folder created")
                } else toast("Folder already exists")
                newFolder = false
            }
        )
    }
    if (newCategory) {
        InputDialog(
            title = "New category", label = "Category name",
            onDismiss = { newCategory = false },
            onConfirm = { name ->
                if (name !in store.allCategories) {
                    store.customCategories.add(name); store.save(); changed()
                    toast("Category created")
                }
                newCategory = false
            }
        )
    }
    menuDoc?.let { doc ->
        DocActionsDialog(
            store, doc,
            onDismiss = { menuDoc = null },
            onOpen = { menuDoc = null; onOpenDoc(doc) },
            onOcr = { menuDoc = null; onOcr(doc) },
            changed, toast
        )
    }
}

@Composable
fun DocActionsDialog(
    store: Store, doc: Doc,
    onDismiss: () -> Unit, onOpen: () -> Unit, onOcr: () -> Unit,
    changed: () -> Unit, toast: (String) -> Unit
) {
    val ctx = LocalContext.current
    var action by remember { mutableStateOf<String?>(null) }
    var exportDoc by remember { mutableStateOf<Doc?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(doc.mime)
    ) { uri: Uri? ->
        val d = exportDoc
        if (uri != null && d != null) {
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    store.docFile(d).inputStream().use { it.copyTo(out) }
                }
                toast("Exported")
            }.onFailure { toast("Export failed") }
        }
        exportDoc = null
    }

    when (action) {
        "rename" -> InputDialog(
            "Rename", "New name", doc.name,
            onDismiss = { action = null; onDismiss() },
            onConfirm = {
                doc.name = sanitizeName(it); doc.modified = System.currentTimeMillis()
                store.save(); changed(); toast("Renamed")
                action = null; onDismiss()
            }
        )
        "move" -> {
            val options = listOf("") + store.folders
            AlertDialog(
                onDismissRequest = { action = null; onDismiss() },
                title = { Text("Move to folder", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn {
                        items(options) { f ->
                            Text(
                                if (f.isBlank()) "No folder (root)" else f,
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        doc.folder = f
                                        doc.modified = System.currentTimeMillis()
                                        store.save(); changed()
                                        toast("Moved")
                                        action = null; onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                fontWeight = if (doc.folder == f) FontWeight.Bold
                                else FontWeight.Normal
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { action = null; onDismiss() }) { Text("Cancel") }
                }
            )
        }
        "category" -> {
            AlertDialog(
                onDismissRequest = { action = null; onDismiss() },
                title = { Text("Category", fontWeight = FontWeight.Bold) },
                text = {
                    LazyColumn {
                        items(store.allCategories) { cat ->
                            Text(
                                cat,
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        doc.category = cat
                                        doc.modified = System.currentTimeMillis()
                                        store.save(); changed()
                                        action = null; onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                fontWeight = if (doc.category == cat) FontWeight.Bold
                                else FontWeight.Normal
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { action = null; onDismiss() }) { Text("Cancel") }
                }
            )
        }
        "delete" -> ConfirmDialog(
            "Delete document?",
            "“${doc.name}” will be permanently deleted from DocuMate.",
            onDismiss = { action = null; onDismiss() },
            onConfirm = {
                store.deleteDoc(doc); changed(); toast("Deleted")
                action = null; onDismiss()
            }
        )
        "info" -> AlertDialog(
            onDismissRequest = { action = null; onDismiss() },
            title = { Text(doc.name, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    InfoLine("Type", doc.ext.uppercase())
                    InfoLine("Size", fmtSize(doc.size))
                    if (doc.isPdf) InfoLine("Pages", "${doc.pageCount}")
                    InfoLine("Category", doc.category)
                    InfoLine("Folder", doc.folder.ifBlank { "—" })
                    InfoLine("Created", fmtDate(doc.created))
                    InfoLine("Modified", fmtDate(doc.modified))
                    InfoLine("OCR text", if (doc.ocrText.isBlank()) "Not extracted" else "Extracted")
                }
            },
            confirmButton = {
                TextButton(onClick = { action = null; onDismiss() }) { Text("Close") }
            }
        )
        else -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(doc.name, fontWeight = FontWeight.Bold, maxLines = 2) },
                text = {
                    Column {
                        ActionItem("Open") { onOpen() }
                        ActionItem(if (doc.fav) "Remove from favourites" else "Add to favourites") {
                            doc.fav = !doc.fav; store.save(); changed(); onDismiss()
                        }
                        ActionItem("Rename") { action = "rename" }
                        ActionItem("Move to folder") { action = "move" }
                        ActionItem("Change category") { action = "category" }
                        ActionItem("Make a copy") {
                            store.copyDoc(doc); changed(); toast("Copy created"); onDismiss()
                        }
                        ActionItem("Extract text (OCR)") { onOcr() }
                        ActionItem("Share") {
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    ctx, "in.islam4all.documate.files", store.docFile(doc)
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = doc.mime
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                ctx.startActivity(Intent.createChooser(intent, "Share document"))
                            }.onFailure { toast("Share failed") }
                            onDismiss()
                        }
                        ActionItem("Export to phone storage") {
                            exportDoc = doc
                            exportLauncher.launch("${doc.name}.${doc.ext}")
                            onDismiss()
                        }
                        ActionItem("Document information") { action = "info" }
                        ActionItem("Delete", danger = true) { action = "delete" }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun ActionItem(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        color = if (danger) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurface,
        fontSize = 15.sp
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label, Modifier.weight(1f), fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------- Viewer ----------------

@Composable
fun ViewerScreen(
    store: Store, doc: Doc,
    onBack: () -> Unit, onOcr: () -> Unit,
    changed: () -> Unit, toast: (String) -> Unit
) {
    var page by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var fav by remember { mutableStateOf(doc.fav) }
    remember(doc.id) {
        doc.lastOpened = System.currentTimeMillis(); store.save(); true
    }
    val file = store.docFile(doc)
    val pageCount = if (doc.isPdf) remember { PdfOps.pageCount(file) } else 1
    val bmp = remember(doc.id, page) {
        if (doc.isPdf) PdfOps.renderPage(file, page, 1800)
        else ImageOps.decode(file, 1800)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        SubHeader(
            doc.name,
            "${doc.ext.uppercase()} • ${fmtSize(doc.size)}" +
                if (doc.isPdf) " • $pageCount " + tr("pages", "पेज") else "",
            onBack = onBack
        ) {
            IconButton(onClick = {
                fav = !fav; doc.fav = fav; store.save(); changed()
            }) {
                Icon(
                    Icons.Filled.Star, "Favourite",
                    tint = if (fav) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOcr) {
                Icon(Icons.Filled.Search, "OCR")
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                        offset = if (scale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2.2f
                        offset = Offset.Zero
                    })
                },
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(), contentDescription = doc.name,
                    modifier = Modifier.fillMaxSize().graphicsLayer(
                        scaleX = scale, scaleY = scale,
                        translationX = offset.x, translationY = offset.y
                    ),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text("Preview not available for this file")
            }
        }
        if (doc.isPdf && pageCount > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(enabled = page > 0, onClick = { page--; scale = 1f; offset = Offset.Zero }) {
                    Text("Previous")
                }
                Text("Page ${page + 1} of $pageCount", fontSize = 13.sp)
                OutlinedButton(
                    enabled = page < pageCount - 1,
                    onClick = { page++; scale = 1f; offset = Offset.Zero }
                ) { Text("Next") }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (i in 0 until pageCount) {
                    val thumb = remember(doc.id, i) { PdfOps.renderPage(file, i, 200) }
                    Box(
                        Modifier.size(48.dp, 64.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { page = i; scale = 1f; offset = Offset.Zero },
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = "Page ${i + 1}",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (i == page) {
                            Box(
                                Modifier.fillMaxSize()
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                            )
                        }
                    }
                }
            }
        }
        if (doc.ocrText.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            AppCard(Modifier.fillMaxWidth().height(110.dp)) {
                Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) {
                    Text("Extracted text", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(doc.ocrText, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Pinch to zoom • Double-tap to reset",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

// ---------------- Settings ----------------

@Composable
fun SettingsScreen(
    store: Store, refresh: Int, themePref: String,
    onTheme: (String) -> Unit,
    onSecure: (String) -> Unit,
    onGuide: () -> Unit,
    language: String,
    onLanguage: (String) -> Unit,
    changed: () -> Unit, toast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var hapticOn by remember {
        mutableStateOf(store.prefs.getBoolean("haptics", true))
    }
    var biometricOn by remember {
        mutableStateOf(store.prefs.getBoolean("biometric_enabled", true))
    }
    var remindersOn by remember {
        mutableStateOf(store.prefs.getBoolean("reminders_enabled", true))
    }
    var busy by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf<String?>(null) }
    var restorePasswordFor by remember { mutableStateOf<Uri?>(null) }
    var pendingRestore by remember { mutableStateOf<Pair<Uri, String>?>(null) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val password = backupPassword
        backupPassword = null
        if (uri != null && password != null) {
            busy = true
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val data = Backup.create(store, password)
                        ctx.contentResolver.openOutputStream(uri)?.use { it.write(data) }
                            ?: throw IllegalStateException("Cannot write there")
                        true
                    }.getOrDefault(false)
                }
                busy = false
                toast(if (ok) "Encrypted backup saved" else "Backup failed")
            }
        }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) restorePasswordFor = uri
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(tr("Settings", "सेटिंग्स"), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "DocuMate v1.2.0",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { SectionTitle(tr("Appearance", "रूप")) }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr("Theme", "थीम"), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        ChipRow(
                            listOf("Dark", "Light", "System"),
                            themePref.replaceFirstChar { it.uppercase() }
                        ) { onTheme(it.lowercase()) }
                        Spacer(Modifier.height(16.dp))
                        Text(tr("App language", "ऐप की भाषा"), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        ChipRow(listOf("English", "हिन्दी"), if (language == "Hindi") "हिन्दी" else "English") {
                            val lang = if (it == "हिन्दी") "Hindi" else "English"
                            onLanguage(lang)
                            toast(if (lang == "Hindi") "ऐप की भाषा: हिन्दी" else "App language: English")
                        }
                        Text(
                            tr("Changes the language of the whole app and all tools.",
                                "पूरी ऐप और सभी टूल्स की भाषा बदलती है।"),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("Haptic feedback", "हैप्टिक फ़ीडबैक"), Modifier.weight(1f))
                            Switch(checked = hapticOn, onCheckedChange = {
                                hapticOn = it
                                store.prefs.edit().putBoolean("haptics", it).apply()
                                if (it) haptics.performHapticFeedback(
                                    HapticFeedbackType.LongPress
                                )
                            })
                        }
                    }
                }
            }
            item { SectionTitle(tr("Security & Privacy", "सुरक्षा और गोपनीयता")) }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SettingRow(
                            tr("Private Vault", "प्राइवेट वॉल्ट"),
                            if (store.hasPin("vault")) tr("PIN set 🔒", "PIN सेट है 🔒")
                            else tr("Set up PIN-protected encrypted storage",
                                "PIN-सुरक्षित एन्क्रिप्टेड स्टोरेज सेट करें")
                        ) { onSecure("vault") }
                        SettingRow(
                            tr("Smart Document Info", "स्मार्ट दस्तावेज़ जानकारी"),
                            if (store.hasPin("smart")) tr("PIN set 🔒", "PIN सेट है 🔒")
                            else tr("Set up PIN-protected document details",
                                "PIN-सुरक्षित दस्तावेज़ विवरण सेट करें")
                        ) { onSecure("smart") }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tr("Biometric unlock", "बायोमेट्रिक अनलॉक"), fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (biometricAvailable(ctx))
                                        tr("Fingerprint / face for Vault & Smart Info",
                                            "वॉल्ट और स्मार्ट जानकारी के लिए फ़िंगरप्रिंट / चेहरा")
                                    else tr("Not available on this phone", "इस फ़ोन पर उपलब्ध नहीं"),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = biometricOn,
                                enabled = biometricAvailable(ctx),
                                onCheckedChange = { want ->
                                    // Turning biometric lock on or off both need biometric confirmation.
                                    showBiometric(
                                        ctx,
                                        if (want) "Enable biometric unlock" else "Disable biometric unlock",
                                        onSuccess = {
                                            biometricOn = want
                                            store.prefs.edit()
                                                .putBoolean("biometric_enabled", want).apply()
                                            toast(
                                                if (want) "Biometric unlock on"
                                                else "Biometric unlock off"
                                            )
                                        },
                                        onError = { toast(it) }
                                    )
                                }
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tr("Expiry reminders", "समाप्ति अनुस्मारक"), fontWeight = FontWeight.SemiBold)
                                Text(
                                    tr("Local notifications, no document numbers shown",
                                        "स्थानीय सूचनाएँ, दस्तावेज़ नंबर नहीं दिखते"),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = remindersOn, onCheckedChange = {
                                remindersOn = it
                                store.prefs.edit()
                                    .putBoolean("reminders_enabled", it).apply()
                                if (it) scheduleReminders(ctx)
                            })
                        }
                    }
                }
            }
            item { SectionTitle(tr("Storage", "स्टोरेज")) }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        InfoLine(tr("Documents", "दस्तावेज़"), "${store.docs.size}")
                        InfoLine(tr("Storage used", "उपयोग किया स्टोरेज"), fmtSize(store.storageBytes()))
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val freed = ctx.cacheDir.walkTopDown()
                                    .filter { it.isFile }.sumOf { it.length() }
                                ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                toast("Cache cleared (${fmtSize(freed)})")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("Clear cache", "कैश साफ़ करें")) }
                    }
                }
            }
            item { SectionTitle(tr("Backup & Restore", "बैकअप और पुनर्स्थापना")) }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Backups are encrypted with your password and saved where you choose. " +
                                "Smart Info and Private Vault are stored with their current PIN, " +
                                "so the same PIN opens them after restore. " +
                                "If this phone is lost without a backup, documents cannot be recovered. " +
                                "Keep the backup file and password safe — a forgotten password cannot be reset.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        GoldButton(tr("Create encrypted backup", "एन्क्रिप्टेड बैकअप बनाएँ"), Modifier.fillMaxWidth()) {
                            backupPassword = "" // triggers password dialog
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                openBackupLauncher.launch(arrayOf("*/*"))
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(tr("Restore from backup", "बैकअप से वापस लाएँ")) }
                    }
                }
            }
            item { SectionTitle(tr("Help", "सहायता")) }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        SettingRow(tr("User Guide & FAQ", "उपयोग मार्गदर्शिका"), tr("How every feature works", "हर सुविधा कैसे काम करती है")) { onGuide() }
                        SettingRow(tr("About DocuMate", "DocuMate के बारे में"), "Scan. Organize. Protect. • v1.2.0") {
                            toast("DocuMate — Your Documents. Organized, Protected.")
                        }
                        SettingRow(
                            tr("Privacy", "गोपनीयता"),
                            tr("No account, no ads, no tracking. Documents never leave this phone.",
                                "कोई खाता नहीं, कोई विज्ञापन नहीं। दस्तावेज़ इस फ़ोन से बाहर नहीं जाते।")
                        ) { onGuide() }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
        if (busy) LoadingOverlay("Working…")
    }

    if (backupPassword == "") {
        InputDialog(
            title = "Backup password",
            label = "Password (remember it — it cannot be recovered)",
            confirmText = "Continue", password = true,
            onDismiss = { backupPassword = null },
            onConfirm = { pw ->
                if (pw.length < 6) {
                    toast("Use at least 6 characters")
                } else {
                    backupPassword = pw
                    createBackupLauncher.launch("DocuMate-backup.dmate")
                }
            }
        )
    }
    restorePasswordFor?.let { uri ->
        InputDialog(
            title = "Restore backup",
            label = "Backup password",
            confirmText = "Continue", password = true,
            onDismiss = { restorePasswordFor = null },
            onConfirm = { pw ->
                restorePasswordFor = null
                pendingRestore = uri to pw
            }
        )
    }
    pendingRestore?.let { (uri, pw) ->
        ConfirmDialog(
            title = "Restore this backup?",
            message = "Documents from the backup will be added. " +
                "Duplicates already on this phone will be skipped. " +
                "Smart Info and Private Vault will open with the PIN saved in the backup.",
            confirmText = "Restore",
            onDismiss = { pendingRestore = null },
            onConfirm = {
                pendingRestore = null
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val data = ctx.contentResolver.openInputStream(uri)
                                ?.use { it.readBytes() }
                                ?: throw IllegalStateException("Cannot read backup")
                            Backup.restore(store, data, pw, replace = false)
                        }
                    }
                    busy = false
                    result.onSuccess {
                        changed()
                        toast(
                            "Restored ${it.docsAdded} document(s), " +
                                "${it.smartAdded} smart record(s), ${it.vaultAdded} vault file(s)" +
                                if (it.docsSkipped > 0) ", skipped ${it.docsSkipped} duplicate(s)" else ""
                        )
                    }.onFailure {
                        toast("Restore failed — wrong password or invalid backup")
                    }
                }
            }
        )
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
