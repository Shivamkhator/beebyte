package com.BeeByte.app.core.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

data class CachedShortcutApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

/**
 * Process-wide in-memory icon & label cache for installed launcher apps so both the
 * Settings app picker and expanded App Shortcuts capsule render instantaneously without lag.
 */
object AppShortcutIconCache {
    private val iconByPackage = ConcurrentHashMap<String, ImageBitmap>()

    fun put(packageName: String, icon: ImageBitmap?) {
        if (icon != null) {
            iconByPackage[packageName] = icon
        }
    }

    fun getCachedIcon(context: Context, packageName: String): ImageBitmap? {
        iconByPackage[packageName]?.let { return it }
        val loaded = runCatching {
            drawableToImageBitmap(context.packageManager.getApplicationIcon(packageName), 96)
        }.getOrNull()
        if (loaded != null) {
            iconByPackage[packageName] = loaded
        }
        return loaded
    }

    internal fun drawableToImageBitmap(drawable: Drawable, targetPx: Int): ImageBitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val bmp = drawable.bitmap
            if (bmp.width <= targetPx && bmp.height <= targetPx) {
                return bmp.asImageBitmap()
            }
            val ratio = minOf(targetPx.toFloat() / bmp.width, targetPx.toFloat() / bmp.height)
            return Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * ratio).toInt().coerceAtLeast(1),
                (bmp.height * ratio).toInt().coerceAtLeast(1),
                true
            ).asImageBitmap()
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetPx) ?: targetPx
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetPx) ?: targetPx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }
}

@Singleton
class AppShortcutCatalog @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _apps = MutableStateFlow<List<CachedShortcutApp>>(emptyList())
    val apps: StateFlow<List<CachedShortcutApp>> = _apps.asStateFlow()

    @Volatile
    private var loaded = false

    fun preload() {
        if (loaded) return
        scope.launch {
            refreshNow()
        }
    }

    suspend fun refreshNow() {
        val list = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = runCatching {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            }.getOrDefault(emptyList())

            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                    val icon = runCatching {
                        AppShortcutIconCache.drawableToImageBitmap(info.loadIcon(pm), 96)
                    }.getOrNull()
                    AppShortcutIconCache.put(pkg, icon)
                    CachedShortcutApp(packageName = pkg, label = label, icon = icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }
        loaded = true
        _apps.value = list
    }
}
