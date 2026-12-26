package `in`.islam4all.documate

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

val Navy = Color(0xFF050D1D)
val Navy2 = Color(0xFF0E1E38)
val Gold = Color(0xFFF0C56B)
val GoldDark = Color(0xFFC99A43)
val Cream = Color(0xFFF7F5EF)
val MutedDark = Color(0xFF9FB0C9)
val AccentBlue = Color(0xFF38BDF8)
val AccentViolet = Color(0xFF818CF8)

/** App language (English / Hindi). Language preference changes the whole app UI. */
val LocalLang = staticCompositionLocalOf { "English" }

@Composable
fun tr(en: String, hi: String): String = if (LocalLang.current == "Hindi") hi else en

@Composable
fun DocuMateTheme(themePref: String, content: @Composable () -> Unit) {
    val dark = when (themePref) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) darkColorScheme(
        primary = Gold, onPrimary = Color(0xFF1A1206), secondary = AccentBlue,
        background = Navy, onBackground = Cream,
        surface = Navy2, onSurface = Cream,
        surfaceVariant = Color(0xFF16294A), onSurfaceVariant = MutedDark,
        outline = Color(0xFF2A4066)
    ) else lightColorScheme(
        primary = Color(0xFFB88A3E), onPrimary = Color.White,
        secondary = Color(0xFF2563EB),
        background = Color(0xFFF2F5FB), onBackground = Color(0xFF14213B),
        surface = Color.White, onSurface = Color(0xFF14213B),
        surfaceVariant = Color(0xFFE7EDF8), onSurfaceVariant = Color(0xFF64748F),
        outline = Color(0xFFD5DEEE)
    )
    MaterialTheme(colorScheme = colors) {
        // Root Surface sets LocalContentColor from the theme, so plain Text()
        // turns cream in dark theme and dark navy in light theme.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.onBackground
        ) { content() }
    }
}

val goldBrush: Brush get() = Brush.linearGradient(
    listOf(Color(0xFFF6D48A), Color(0xFFE8BD69), Color(0xFFC99A43))
)

/** Rich layered tech background: deep gradient + soft gold/blue glows. */
@Composable
fun TechBackground(content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.background == Navy
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                if (dark) listOf(Color(0xFF07142B), Navy, Color(0xFF0A1B36))
                else listOf(Color(0xFFEAF0FC), Color(0xFFF2F5FB), Color(0xFFFBF6EA))
            )
        )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Gold.copy(alpha = if (dark) 0.20f else 0.28f), Color.Transparent)
                ),
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 1.02f, -size.height * 0.04f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(AccentBlue.copy(alpha = if (dark) 0.16f else 0.20f), Color.Transparent)
                ),
                radius = size.minDimension * 0.95f,
                center = Offset(-size.width * 0.15f, size.height * 0.72f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(AccentViolet.copy(alpha = if (dark) 0.10f else 0.12f), Color.Transparent)
                ),
                radius = size.minDimension * 0.7f,
                center = Offset(size.width * 0.85f, size.height * 1.02f)
            )
        }
        content()
    }
}

@Composable
fun GoldButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.height(52.dp)
            .shadow(if (enabled) 10.dp else 0.dp, RoundedCornerShape(16.dp),
                ambientColor = GoldDark, spotColor = GoldDark)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) goldBrush else Brush.linearGradient(
                listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, Modifier.padding(horizontal = 18.dp),
            fontWeight = FontWeight.Bold, fontSize = 15.sp,
            color = if (enabled) Color(0xFF1A1206)
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(4.dp))
                .background(goldBrush)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val m = if (onClick != null) modifier.clickable { onClick() } else modifier
    Card(
        modifier = m.shadow(6.dp, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(
                    Gold.copy(alpha = 0.45f),
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    AccentBlue.copy(alpha = 0.30f)
                )
            )
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) { content() }
}

/** Gradient icon badge used across the redesigned UI (no app logo inside the app). */
@Composable
fun IconBadge(
    icon: ImageVector, size: Int = 48,
    colors: List<Color> = listOf(Color(0xFFF6D48A), Color(0xFFC99A43)),
    iconTint: Color = Color(0xFF1A1206)
) {
    Box(
        Modifier.size(size.dp).shadow(8.dp, RoundedCornerShape(15.dp))
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size((size * 0.52f).dp))
    }
}

/** Sub-page header: back button + title + subtitle, below the status bar. */
@Composable
fun SubHeader(
    title: String, subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (subtitle != null) Text(
                subtitle, fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
            )
        }
        actions()
    }
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(86.dp).shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Description, null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, fontSize = 13.sp
        )
    }
}

@Composable
fun LoadingOverlay(text: String = "Working…") {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(
                Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(14.dp))
                Text(text)
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String, message: String, confirmText: String = "Delete",
    onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "रद्द करें")) } }
    )
}

@Composable
fun InputDialog(
    title: String, label: String, initial: String = "",
    confirmText: String = "Save", password: Boolean = false,
    onDismiss: () -> Unit, onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = value, onValueChange = { value = it },
                label = { Text(label) }, singleLine = !password,
                visualTransformation = if (password) PasswordVisualTransformation()
                else androidx.compose.ui.text.input.VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (password) KeyboardType.Password else KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onConfirm(value.trim()) }) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "रद्द करें")) } }
    )
}

/** PIN entry / setup dialog. onSubmit returns error string or null on success. */
@Composable
fun PinDialog(
    title: String, subtitle: String,
    allowBiometric: Boolean = false,
    onDismiss: () -> Unit,
    onBiometric: (() -> Unit)? = null,
    onSubmit: (String) -> String?
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(6) { i ->
                        Box(
                            Modifier.padding(horizontal = 5.dp).size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i < pin.length) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
                keys.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { key ->
                            Box(
                                Modifier.size(62.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = key.isNotEmpty()) {
                                        when {
                                            key == "⌫" -> pin = pin.dropLast(1)
                                            pin.length < 6 -> pin += key
                                        }
                                        error = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(key, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                if (allowBiometric && onBiometric != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = onBiometric, modifier = Modifier.fillMaxWidth()) {
                        Text("Use fingerprint / face")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = pin.length >= 4,
                onClick = {
                    val err = onSubmit(pin)
                    if (err != null) { error = err; pin = "" }
                }
            ) { Text("Unlock", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun biometricAvailable(ctx: Context): Boolean =
    BiometricManager.from(ctx).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    ) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometric(ctx: Context, title: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
    val activity = ctx.findActivity() as? FragmentActivity
    if (activity == null) { onError("Biometric unavailable"); return }
    val prompt = BiometricPrompt(
        activity, ContextCompat.getMainExecutor(ctx),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) onError(errString.toString())
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle("Confirm it's you")
        .setAllowedAuthenticators(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        .build()
    runCatching { prompt.authenticate(info) }
        .onFailure { onError(it.message ?: "Biometric unavailable") }
}

private val thumbCache = LruCache<String, Bitmap>(120)

@Composable
fun DocThumb(store: Store, doc: Doc, size: Int = 56) {
    // Thumbnails load off the main thread and are cached, so lists scroll smoothly.
    val bmp by produceState<Bitmap?>(thumbCache.get(doc.id), doc.id, doc.modified) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    if (doc.isPdf) PdfOps.renderPage(store.docFile(doc), 0, 300)
                    else ImageOps.decode(store.docFile(doc), 300)
                }.getOrNull()?.also { thumbCache.put(doc.id, it) }
            }
        }
    }
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(), contentDescription = doc.name,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
        } else {
            Text(
                doc.ext.uppercase().take(4), fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary, fontSize = 12.sp
            )
        }
    }
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { opt ->
            val sel = opt == selected
            Surface(
                shape = RoundedCornerShape(50),
                color = if (sel) Color.Transparent
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(if (sel) goldBrush else Brush.linearGradient(
                        listOf(Color.Transparent, Color.Transparent)))
                    .clickable { onSelect(opt) }
            ) {
                Text(
                    opt, Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (sel) Color(0xFF1A1206)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 13.sp
                )
            }
        }
    }
}
