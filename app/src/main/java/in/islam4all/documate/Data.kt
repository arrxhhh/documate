package `in`.islam4all.documate

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

// ---------------- Models ----------------

data class Doc(
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var ext: String = "",
    var mime: String = "",
    var size: Long = 0,
    var created: Long = System.currentTimeMillis(),
    var modified: Long = System.currentTimeMillis(),
    var lastOpened: Long = 0,
    var fav: Boolean = false,
    var category: String = "Other",
    var folder: String = "",
    var ocrText: String = "",
    var pageCount: Int = 1
) {
    val isPdf get() = ext.equals("pdf", true)
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("ext", ext); put("mime", mime)
        put("size", size); put("created", created); put("modified", modified)
        put("lastOpened", lastOpened); put("fav", fav); put("category", category)
        put("folder", folder); put("ocrText", ocrText); put("pageCount", pageCount)
    }
    companion object {
        fun fromJson(o: JSONObject) = Doc(
            o.optString("id", UUID.randomUUID().toString()), o.optString("name"),
            o.optString("ext"), o.optString("mime"), o.optLong("size"),
            o.optLong("created"), o.optLong("modified"), o.optLong("lastOpened"),
            o.optBoolean("fav"), o.optString("category", "Other"),
            o.optString("folder"), o.optString("ocrText"), o.optInt("pageCount", 1)
        )
    }
}

data class SmartDoc(
    var id: String = UUID.randomUUID().toString(),
    var type: String = "Other",
    var title: String = "",
    var number: String = "",
    var issueDate: Long = 0,
    var expiryDate: Long = 0,
    var notes: String = "",
    var customFields: String = "",
    var reminderDays: String = "90,30,7,1",
    var photoExt: String = ""
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("type", type); put("title", title); put("number", number)
        put("issueDate", issueDate); put("expiryDate", expiryDate); put("notes", notes)
        put("customFields", customFields); put("reminderDays", reminderDays)
    }
    companion object {
        fun fromJson(o: JSONObject) = SmartDoc(
            o.optString("id", UUID.randomUUID().toString()), o.optString("type", "Other"),
            o.optString("title"), o.optString("number"), o.optLong("issueDate"),
            o.optLong("expiryDate"), o.optString("notes"), o.optString("customFields"),
            o.optString("reminderDays", "90,30,7,1")
        )
    }
    val status: String get() {
        if (expiryDate <= 0) return "No Expiry Date"
        val days = daysUntil(expiryDate)
        return when {
            days < 0 -> "Expired"
            days <= 90 -> "Expiring Soon"
            else -> "Active"
        }
    }
}

data class VaultItem(
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var ext: String = "",
    var size: Long = 0,
    var created: Long = System.currentTimeMillis()
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("ext", ext); put("size", size); put("created", created)
    }
    companion object {
        fun fromJson(o: JSONObject) = VaultItem(
            o.optString("id", UUID.randomUUID().toString()), o.optString("name"),
            o.optString("ext"), o.optLong("size"), o.optLong("created")
        )
    }
}

val DEFAULT_CATEGORIES = listOf(
    "Personal", "Identity Documents", "Education", "Financial",
    "Medical", "Professional", "Travel", "Other"
)
val SMART_TYPES = listOf(
    "Aadhaar Card", "PAN Card", "Driving Licence", "Passport",
    "Voter ID", "Education Certificates", "Insurance", "Other"
)

fun daysUntil(ts: Long): Long {
    val startOfDay = { t: Long ->
        val c = java.util.Calendar.getInstance(); c.timeInMillis = t
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        c.timeInMillis
    }
    return (startOfDay(ts) - startOfDay(System.currentTimeMillis())) / 86400000L
}

fun fmtDate(ts: Long): String =
    if (ts <= 0) "—" else SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ts))

fun fmtSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
    else -> String.format(Locale.US, "%.2f GB", bytes / 1073741824.0)
}

fun sanitizeName(name: String): String =
    name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "Document" }

// ---------------- Crypto ----------------

object Crypto {
    private const val ALIAS = "documate_master_key"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** Returns IV(12) + ciphertext. */
    fun encrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(data)
    }

    fun decrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data.copyOfRange(0, 12)))
        return cipher.doFinal(data.copyOfRange(12, data.size))
    }

    fun hashPin(pin: String, saltB64: String): String {
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val spec = PBEKeySpec(pin.toCharArray(), salt, 60000, 256)
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun newSalt(): String =
        Base64.encodeToString(ByteArray(16).also { SecureRandom().nextBytes(it) }, Base64.NO_WRAP)

    fun pinMatches(pin: String, saltB64: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(
            hashPin(pin, saltB64).toByteArray(), expectedHash.toByteArray()
        )

    private fun passwordKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120000, 256)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }

    /** Backup format: salt(16) + iv(12) + AES-GCM ciphertext of a zip. */
    fun encryptWithPassword(data: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, passwordKey(password, salt))
        return salt + cipher.iv + cipher.doFinal(data)
    }

    fun decryptWithPassword(data: ByteArray, password: String): ByteArray {
        val salt = data.copyOfRange(0, 16)
        val iv = data.copyOfRange(16, 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, passwordKey(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(data.copyOfRange(28, data.size))
    }
}

// ---------------- Store ----------------

class Store(val ctx: Context) {
    val prefs: SharedPreferences = ctx.getSharedPreferences("documate", Context.MODE_PRIVATE)
    val docsDir = File(ctx.filesDir, "docs").apply { mkdirs() }
    val vaultDir = File(ctx.filesDir, "vault").apply { mkdirs() }
    val smartDir = File(ctx.filesDir, "smart").apply { mkdirs() }
    private val metaFile = File(ctx.filesDir, "meta.json")
    private val smartFile = File(ctx.filesDir, "smart.enc")
    private val vaultMetaFile = File(ctx.filesDir, "vaultmeta.enc")

    var docs: MutableList<Doc> = mutableListOf()
    var folders: MutableList<String> = mutableListOf()
    var customCategories: MutableList<String> = mutableListOf()
    var smartDocs: MutableList<SmartDoc> = mutableListOf()
    var vaultItems: MutableList<VaultItem> = mutableListOf()
    var reminderHistory: MutableList<String> = mutableListOf()

    init { load() }

    fun load() {
        runCatching {
            if (metaFile.exists()) {
                val o = JSONObject(metaFile.readText())
                docs = jsonList(o.optJSONArray("docs")) { Doc.fromJson(it) }.toMutableList()
                folders = stringList(o.optJSONArray("folders")).toMutableList()
                customCategories = stringList(o.optJSONArray("categories")).toMutableList()
                reminderHistory = stringList(o.optJSONArray("reminderHistory")).toMutableList()
            }
        }
        runCatching {
            if (smartFile.exists()) {
                val o = JSONObject(String(Crypto.decrypt(smartFile.readBytes()), Charsets.UTF_8))
                smartDocs = jsonList(o.optJSONArray("smart")) { SmartDoc.fromJson(it) }.toMutableList()
            }
        }
        runCatching {
            if (vaultMetaFile.exists()) {
                val o = JSONObject(String(Crypto.decrypt(vaultMetaFile.readBytes()), Charsets.UTF_8))
                vaultItems = jsonList(o.optJSONArray("vault")) { VaultItem.fromJson(it) }.toMutableList()
            }
        }
        // Drop metadata whose file vanished (integrity check).
        docs.removeAll { !docFile(it).exists() }
        vaultItems.removeAll { !vaultFile(it).exists() }
    }

    private fun <T> jsonList(arr: JSONArray?, f: (JSONObject) -> T): List<T> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { f(arr.getJSONObject(it)) }
    }
    private fun stringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.optString(it) }
    }

    fun save() {
        val o = JSONObject().apply {
            put("docs", JSONArray().apply { docs.forEach { put(it.toJson()) } })
            put("folders", JSONArray(folders))
            put("categories", JSONArray(customCategories))
            put("reminderHistory", JSONArray(reminderHistory.takeLast(100)))
        }
        metaFile.writeText(o.toString())
    }

    fun saveSmart() {
        val o = JSONObject().apply {
            put("smart", JSONArray().apply { smartDocs.forEach { put(it.toJson()) } })
        }
        smartFile.writeBytes(Crypto.encrypt(o.toString().toByteArray(Charsets.UTF_8)))
    }

    fun saveVaultMeta() {
        val o = JSONObject().apply {
            put("vault", JSONArray().apply { vaultItems.forEach { put(it.toJson()) } })
        }
        vaultMetaFile.writeBytes(Crypto.encrypt(o.toString().toByteArray(Charsets.UTF_8)))
    }

    fun docFile(doc: Doc) = File(docsDir, "${doc.id}.${doc.ext}")
    fun vaultFile(item: VaultItem) = File(vaultDir, "${item.id}.enc")
    fun smartPhotoFile(sd: SmartDoc) = File(smartDir, "${sd.id}.enc")
    val allCategories get() = DEFAULT_CATEGORIES + customCategories
    fun storageBytes(): Long =
        docsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
            vaultDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } +
            smartDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun queryName(uri: Uri): String {
        var name = "Document"
        runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
        }
        return name
    }

    suspend fun importUri(uri: Uri, category: String = "Other", folder: String = ""): Doc? =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawName = queryName(uri)
                val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
                    .ifBlank { mimeToExt(ctx.contentResolver.getType(uri)) }
                val mime = ctx.contentResolver.getType(uri) ?: extToMime(ext)
                val doc = Doc(
                    name = sanitizeName(rawName.substringBeforeLast('.')),
                    ext = ext.ifBlank { "bin" }, mime = mime,
                    category = category, folder = folder
                )
                val out = docFile(doc)
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(out).use { input.copyTo(it) }
                } ?: return@runCatching null
                doc.size = out.length()
                doc.pageCount = if (doc.isPdf) PdfOps.pageCount(out) else 1
                docs.add(0, doc); save(); doc
            }.getOrNull()
        }

    fun addLocalFile(file: File, name: String, ext: String, category: String = "Other", folder: String = ""): Doc {
        val doc = Doc(
            name = sanitizeName(name), ext = ext.lowercase(Locale.US),
            mime = extToMime(ext), category = category, folder = folder
        )
        val out = docFile(doc)
        file.copyTo(out, overwrite = true)
        doc.size = out.length()
        doc.pageCount = if (doc.isPdf) PdfOps.pageCount(out) else 1
        docs.add(0, doc); save()
        return doc
    }

    fun deleteDoc(doc: Doc) {
        docFile(doc).delete(); docs.remove(doc); save()
    }

    fun copyDoc(doc: Doc): Doc {
        val copy = doc.copy(
            id = UUID.randomUUID().toString(), name = doc.name + " copy",
            created = System.currentTimeMillis(), modified = System.currentTimeMillis()
        )
        docFile(doc).copyTo(docFile(copy), overwrite = true)
        copy.size = docFile(copy).length()
        docs.add(0, copy); save()
        return copy
    }

    // PIN helpers: kind = "vault" or "smart"
    fun hasPin(kind: String) = prefs.contains("${kind}_pin_hash")
    fun setPin(kind: String, pin: String) {
        val salt = Crypto.newSalt()
        prefs.edit()
            .putString("${kind}_pin_salt", salt)
            .putString("${kind}_pin_hash", Crypto.hashPin(pin, salt))
            .apply()
    }
    fun checkPin(kind: String, pin: String): Boolean {
        val salt = prefs.getString("${kind}_pin_salt", null) ?: return false
        val hash = prefs.getString("${kind}_pin_hash", null) ?: return false
        return Crypto.pinMatches(pin, salt, hash)
    }
}

fun mimeToExt(mime: String?): String = when (mime) {
    "application/pdf" -> "pdf"
    "image/jpeg" -> "jpg"
    "image/png" -> "png"
    "image/webp" -> "webp"
    "image/gif" -> "gif"
    "image/bmp" -> "bmp"
    else -> ""
}

fun extToMime(ext: String): String = when (ext.lowercase(Locale.US)) {
    "pdf" -> "application/pdf"
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "bmp" -> "image/bmp"
    else -> "application/octet-stream"
}

// ---------------- Image ops ----------------

object ImageOps {
    fun decode(file: File, maxDim: Int = 2400): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        return BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    fun decodeBytes(bytes: ByteArray, maxDim: Int = 2400): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        return BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    fun rotate(bmp: Bitmap, degrees: Float): Bitmap {
        if (degrees % 360f == 0f) return bmp
        val m = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    /** filter: original | grayscale | bw | enhanced ; brightness/contrast -100..100 */
    fun applyFilter(src: Bitmap, filter: String, brightness: Float, contrast: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint()
        val cm = ColorMatrix()
        when (filter) {
            "grayscale" -> cm.setSaturation(0f)
            "bw" -> {
                cm.setSaturation(0f)
                val t = ColorMatrix(
                    floatArrayOf(
                        3f, 0f, 0f, 0f, -320f,
                        0f, 3f, 0f, 0f, -320f,
                        0f, 0f, 3f, 0f, -320f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(t)
            }
            "enhanced" -> {
                cm.setSaturation(1.25f)
                val t = ColorMatrix(
                    floatArrayOf(
                        1.18f, 0f, 0f, 0f, -18f,
                        0f, 1.18f, 0f, 0f, -18f,
                        0f, 0f, 1.18f, 0f, -18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                cm.postConcat(t)
            }
        }
        val c = 1f + contrast / 100f
        val b = brightness * 1.2f
        val bc = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, b + (1 - c) * 128f,
                0f, c, 0f, 0f, b + (1 - c) * 128f,
                0f, 0f, c, 0f, b + (1 - c) * 128f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(bc)
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /** Perspective-correct quad (fractions 0..1, TL TR BR BL) into a rectangle. */
    fun warp(src: Bitmap, quad: FloatArray): Bitmap {
        val w = src.width.toFloat(); val h = src.height.toFloat()
        val srcPts = floatArrayOf(
            quad[0] * w, quad[1] * h, quad[2] * w, quad[3] * h,
            quad[4] * w, quad[5] * h, quad[6] * w, quad[7] * h
        )
        fun dist(x1: Float, y1: Float, x2: Float, y2: Float) =
            Math.hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat()
        val outW = max(
            dist(srcPts[0], srcPts[1], srcPts[2], srcPts[3]),
            dist(srcPts[6], srcPts[7], srcPts[4], srcPts[5])
        ).toInt().coerceIn(50, 3000)
        val outH = max(
            dist(srcPts[0], srcPts[1], srcPts[6], srcPts[7]),
            dist(srcPts[2], srcPts[3], srcPts[4], srcPts[5])
        ).toInt().coerceIn(50, 4000)
        val dstPts = floatArrayOf(
            0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat()
        )
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) return src
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * Lightweight automatic document-edge estimate: downscale, find the
     * bounding box of pixels that differ strongly from the border colour.
     * Returns quad fractions TL TR BR BL, or a safe inset if unsure.
     */
    fun estimateQuad(src: Bitmap): FloatArray {
        val fallback = floatArrayOf(0.06f, 0.06f, 0.94f, 0.06f, 0.94f, 0.94f, 0.06f, 0.94f)
        return runCatching {
            val sw = 160
            val sh = max(1, src.height * sw / src.width)
            val small = Bitmap.createScaledBitmap(src, sw, sh, true)
            val px = IntArray(sw * sh)
            small.getPixels(px, 0, sw, 0, 0, sw, sh)
            fun lum(c: Int) = (0.299 * ((c shr 16) and 255) +
                0.587 * ((c shr 8) and 255) + 0.114 * (c and 255))
            val border = ArrayList<Double>()
            for (x in 0 until sw) { border.add(lum(px[x])); border.add(lum(px[(sh - 1) * sw + x])) }
            for (y in 0 until sh) { border.add(lum(px[y * sw])); border.add(lum(px[y * sw + sw - 1])) }
            val borderAvg = border.average()
            var minX = sw; var minY = sh; var maxX = 0; var maxY = 0; var hits = 0
            for (y in 0 until sh) for (x in 0 until sw) {
                if (kotlin.math.abs(lum(px[y * sw + x]) - borderAvg) > 38) {
                    hits++
                    if (x < minX) minX = x; if (x > maxX) maxX = x
                    if (y < minY) minY = y; if (y > maxY) maxY = y
                }
            }
            if (hits < sw * sh / 20 || maxX - minX < sw / 3 || maxY - minY < sh / 3) fallback
            else floatArrayOf(
                minX.toFloat() / sw, minY.toFloat() / sh,
                maxX.toFloat() / sw, minY.toFloat() / sh,
                maxX.toFloat() / sw, maxY.toFloat() / sh,
                minX.toFloat() / sw, maxY.toFloat() / sh
            )
        }.getOrDefault(fallback)
    }

    fun toJpeg(bmp: Bitmap, quality: Int = 90): ByteArray =
        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) }
            .toByteArray()
}

// ---------------- PDF ops (framework PdfRenderer + PdfDocument) ----------------

object PdfOps {
    fun pageCount(file: File): Int = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { it.pageCount }
        }
    }.getOrDefault(0)

    fun renderPage(file: File, index: Int, maxDim: Int = 1600): Bitmap? = runCatching {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                if (index !in 0 until renderer.pageCount) return null
                renderer.openPage(index).use { page ->
                    val scale = min(1f, maxDim.toFloat() / max(page.width, page.height))
                    val w = max(1, (page.width * scale).toInt())
                    val h = max(1, (page.height * scale).toInt())
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }
        }
    }.getOrNull()

    fun renderAllPages(file: File, maxDim: Int = 2000): List<Bitmap> {
        val count = pageCount(file)
        return (0 until count).mapNotNull { renderPage(file, it, maxDim) }
    }

    /** A4-ish pages from bitmaps. */
    fun imagesToPdf(bitmaps: List<Bitmap>, out: File, jpegQuality: Int = 88) {
        val doc = PdfDocument()
        bitmaps.forEachIndexed { i, bmp ->
            val pageW = 595; val pageH = 842
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
            val canvas = page.canvas
            canvas.drawColor(android.graphics.Color.WHITE)
            val scale = min(pageW.toFloat() / bmp.width, pageH.toFloat() / bmp.height)
            val dw = bmp.width * scale; val dh = bmp.height * scale
            val left = (pageW - dw) / 2; val top = (pageH - dh) / 2
            // Re-encode through JPEG to control file size.
            val jpg = ImageOps.toJpeg(bmp, jpegQuality)
            val decoded = BitmapFactory.decodeByteArray(jpg, 0, jpg.size) ?: bmp
            canvas.drawBitmap(
                decoded, null,
                Rect(left.toInt(), top.toInt(), (left + dw).toInt(), (top + dh).toInt()),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            doc.finishPage(page)
        }
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
    }

    fun merge(files: List<File>, out: File) {
        val pages = files.flatMap { renderAllPages(it) }
        require(pages.isNotEmpty()) { "No pages found" }
        imagesToPdf(pages, out)
    }

    fun selectPages(file: File, indices: List<Int>, out: File, rotateDegrees: Int = 0) {
        val pages = indices.mapNotNull { renderPage(file, it) }
            .map { if (rotateDegrees != 0) ImageOps.rotate(it, rotateDegrees.toFloat()) else it }
        require(pages.isNotEmpty()) { "No pages selected" }
        imagesToPdf(pages, out)
    }

    fun compress(file: File, out: File, quality: Int): Long {
        val pages = renderAllPages(file, maxDim = 1400)
        require(pages.isNotEmpty()) { "No pages found" }
        imagesToPdf(pages, out, jpegQuality = quality)
        return out.length()
    }

    fun addText(file: File, text: String, out: File) {
        val pages = renderAllPages(file).toMutableList()
        require(pages.isNotEmpty()) { "No pages found" }
        val first = pages[0].copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(first)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK
            textSize = max(28f, first.width / 28f)
        }
        val lines = text.lines().filter { it.isNotBlank() }
        lines.forEachIndexed { i, line ->
            canvas.drawText(line, 48f, first.height - 48f - (lines.size - 1 - i) * paint.textSize * 1.3f, paint)
        }
        pages[0] = first
        imagesToPdf(pages, out)
    }

    fun addSignature(file: File, signature: Bitmap, out: File) {
        val pages = renderAllPages(file).toMutableList()
        require(pages.isNotEmpty()) { "No pages found" }
        val last = pages.last().copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(last)
        val sigW = last.width / 3
        val sigH = sigW * signature.height / max(1, signature.width)
        val dst = Rect(
            last.width - sigW - 48, last.height - sigH - 64,
            last.width - 48, last.height - 64
        )
        canvas.drawBitmap(signature, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
        pages[pages.lastIndex] = last
        imagesToPdf(pages, out)
    }
}

// ---------------- OCR ----------------

object Ocr {
    suspend fun recognize(bitmap: Bitmap, hindi: Boolean): String {
        val recognizer = if (hindi) {
            TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        } else {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        }
        return try {
            suspendCancellableCoroutine { cont ->
                recognizer.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { cont.resume(it.text) }
                    .addOnFailureListener { cont.resumeWithException(it) }
            }
        } finally {
            recognizer.close()
        }
    }
}

// ---------------- Backup ----------------

object Backup {
    fun create(store: Store, password: String): ByteArray {
        val zipBytes = ByteArrayOutputStream()
        ZipOutputStream(zipBytes).use { zip ->
            fun add(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
            }
            val manifest = JSONObject().apply {
                put("app", "DocuMate"); put("version", 1)
                put("created", System.currentTimeMillis())
                put("docs", JSONArray().apply { store.docs.forEach { put(it.toJson()) } })
                put("folders", JSONArray(store.folders))
                put("categories", JSONArray(store.customCategories))
                put("smart", JSONArray().apply { store.smartDocs.forEach { put(it.toJson()) } })
                put("vault", JSONArray().apply { store.vaultItems.forEach { put(it.toJson()) } })
                // Smart Info and Private Vault travel with their current PIN
                // (salt + hash only, never the PIN itself), inside this
                // password-encrypted backup. Restore sets the same PINs back,
                // so the same PIN opens them on the new phone.
                put("pins", JSONObject().apply {
                    listOf("vault", "smart").forEach { kind ->
                        val salt = store.prefs.getString("${kind}_pin_salt", null)
                        val hash = store.prefs.getString("${kind}_pin_hash", null)
                        if (salt != null && hash != null) put(kind, JSONObject().apply {
                            put("salt", salt); put("hash", hash)
                        })
                    }
                })
                put(
                    "prefs", JSONObject().apply {
                        listOf("theme", "language", "haptics", "reminders_enabled", "auto_lock_min")
                            .forEach { k -> store.prefs.all[k]?.let { put(k, it) } }
                    }
                )
            }
            add("manifest.json", manifest.toString().toByteArray(Charsets.UTF_8))
            store.docs.forEach { doc ->
                val f = store.docFile(doc)
                if (f.exists()) add("docs/${doc.id}.${doc.ext}", f.readBytes())
            }
            // Smart Info photos and Vault files are stored inside the
            // password-encrypted backup together with their PIN credentials
            // (see manifest "pins"), so they stay protected by their own
            // current PIN after restore.
            store.smartDocs.forEach { sd ->
                val f = store.smartPhotoFile(sd)
                if (sd.photoExt.isNotBlank() && f.exists()) {
                    runCatching { add("smart/${sd.id}.${sd.photoExt}", Crypto.decrypt(f.readBytes())) }
                }
            }
            store.vaultItems.forEach { item ->
                val f = store.vaultFile(item)
                if (f.exists()) {
                    runCatching { add("vault/${item.id}.${item.ext}", Crypto.decrypt(f.readBytes())) }
                }
            }
        }
        return Crypto.encryptWithPassword(zipBytes.toByteArray(), password)
    }

    data class RestoreResult(val docsAdded: Int, val docsSkipped: Int, val smartAdded: Int, val vaultAdded: Int)

    fun restore(store: Store, data: ByteArray, password: String, replace: Boolean): RestoreResult {
        val zipBytes = Crypto.decryptWithPassword(data, password)
        var manifest: JSONObject? = null
        val files = HashMap<String, ByteArray>()
        ZipInputStream(zipBytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val bytes = zip.readBytes()
                if (entry.name == "manifest.json") manifest = JSONObject(String(bytes, Charsets.UTF_8))
                else files[entry.name] = bytes
                entry = zip.nextEntry
            }
        }
        val m = manifest ?: throw IllegalArgumentException("Invalid backup file")
        if (m.optString("app") != "DocuMate") throw IllegalArgumentException("Not a DocuMate backup")

        var added = 0; var skipped = 0; var smartAdded = 0; var vaultAdded = 0
        val docsArr = m.optJSONArray("docs")
        if (docsArr != null) for (i in 0 until docsArr.length()) {
            val doc = Doc.fromJson(docsArr.getJSONObject(i))
            val bytes = files["docs/${doc.id}.${doc.ext}"] ?: continue
            val existing = store.docs.firstOrNull { it.id == doc.id }
            if (existing != null && !replace) { skipped++; continue }
            if (existing != null) store.docs.remove(existing)
            store.docFile(doc).writeBytes(bytes)
            doc.size = bytes.size.toLong()
            store.docs.add(doc); added++
        }
        m.optJSONArray("folders")?.let { arr ->
            for (i in 0 until arr.length()) {
                val f = arr.optString(i)
                if (f.isNotBlank() && f !in store.folders) store.folders.add(f)
            }
        }
        m.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val c = arr.optString(i)
                if (c.isNotBlank() && c !in store.allCategories) store.customCategories.add(c)
            }
        }
        m.optJSONArray("smart")?.let { arr ->
            for (i in 0 until arr.length()) {
                val sd = SmartDoc.fromJson(arr.getJSONObject(i))
                if (store.smartDocs.none { it.id == sd.id }) {
                    store.smartDocs.add(sd); smartAdded++
                    val photo = files["smart/${sd.id}.${sd.photoExt}"]
                    if (photo != null && sd.photoExt.isNotBlank()) {
                        store.smartPhotoFile(sd).writeBytes(Crypto.encrypt(photo))
                    }
                }
            }
        }
        m.optJSONArray("vault")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = VaultItem.fromJson(arr.getJSONObject(i))
                val bytes = files["vault/${item.id}.${item.ext}"] ?: continue
                if (store.vaultItems.any { it.id == item.id } && !replace) continue
                store.vaultItems.removeAll { it.id == item.id }
                store.vaultFile(item).writeBytes(Crypto.encrypt(bytes))
                store.vaultItems.add(item); vaultAdded++
            }
        }
        // Restore the Smart Info / Private Vault PINs saved with the backup,
        // so their files keep opening with the same current PIN.
        m.optJSONObject("pins")?.let { pins ->
            val editor = store.prefs.edit()
            listOf("vault", "smart").forEach { kind ->
                pins.optJSONObject(kind)?.let { cred ->
                    val salt = cred.optString("salt"); val hash = cred.optString("hash")
                    if (salt.isNotBlank() && hash.isNotBlank()) {
                        editor.putString("${kind}_pin_salt", salt)
                        editor.putString("${kind}_pin_hash", hash)
                    }
                }
            }
            editor.apply()
        }
        store.save(); store.saveSmart(); store.saveVaultMeta()
        return RestoreResult(added, skipped, smartAdded, vaultAdded)
    }
}

// ---------------- Reminders ----------------

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        if (!store.prefs.getBoolean("reminders_enabled", true)) return
        checkExpiries(context, store)
    }
}

fun checkExpiries(context: Context, store: Store) {
    val today = System.currentTimeMillis()
    val due = store.smartDocs.filter { sd ->
        sd.expiryDate > 0 && sd.reminderDays.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .any { daysUntil(sd.expiryDate) == it || daysUntil(sd.expiryDate) == 0L }
    }
    if (due.isEmpty()) return
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    nm.createNotificationChannel(
        NotificationChannel("expiry", "Document expiry", NotificationManager.IMPORTANCE_DEFAULT)
    )
    val pi = PendingIntent.getActivity(
        context, 7,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    // No document names/numbers in the notification itself.
    val notif = NotificationCompat.Builder(context, "expiry")
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("DocuMate reminder")
        .setContentText("${due.size} document(s) need attention. Open DocuMate to view.")
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    runCatching { nm.notify(1001, notif) }
    store.reminderHistory.add("${fmtDate(today)} — ${due.size} document(s) reminded")
    store.save()
}

class ExpiryWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { checkExpiries(applicationContext, Store(applicationContext)) }
        return Result.success()
    }
}

fun scheduleReminders(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "documate-expiry",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<ExpiryWorker>(1, TimeUnit.DAYS).build()
    )
    // Also a daily alarm as a second trigger.
    runCatching {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 42,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + 60_000,
            AlarmManager.INTERVAL_DAY, pi
        )
    }
}
