package com.ahmed.exfileexplorer.ui.viewers

import android.app.WallpaperManager
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageViewerScreen(
    items: List<FileItem>,
    initialIndex: Int,
    onClose: () -> Unit,
    onShare: (FileItem) -> Unit,
    onDelete: (FileItem) -> Unit,
    onCopyOther: (FileItem) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeInitial = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    val filmState = rememberLazyListState()

    var chromeVisible by remember { mutableStateOf(true) }
    var slideshowPlaying by remember { mutableStateOf(false) }
    var showExif by remember { mutableStateOf(false) }
    var extraRotation by remember { mutableFloatStateOf(0f) }

    val currentItem = items.getOrNull(pagerState.currentPage)

    LaunchedEffect(pagerState.currentPage) {
        extraRotation = 0f
        if (items.isNotEmpty()) {
            filmState.animateScrollToItem(pagerState.currentPage)
        }
    }

    LaunchedEffect(slideshowPlaying, pagerState.currentPage) {
        if (slideshowPlaying && items.size > 1) {
            delay(3200L)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val imgItem = items[page]
            var scale by remember(page) { mutableFloatStateOf(1f) }
            var offset by remember(page) { mutableStateOf(Offset.Zero) }
            val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                val next = (scale * zoomChange).coerceIn(1f, 5f)
                scale = next
                offset = if (next > 1f) offset + panChange else Offset.Zero
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(page) {
                        detectTapGestures(
                            onTap = { chromeVisible = !chromeVisible },
                            onDoubleTap = {
                                scale = if (scale > 1.2f) 1f else 2.5f
                                if (scale == 1f) offset = Offset.Zero
                            }
                        )
                    }
                    .transformable(state = transformState, enabled = scale > 1f || true),
                contentAlignment = Alignment.Center
            ) {
                val model: Any = imgItem.uriString?.let { Uri.parse(it) } ?: File(imgItem.path)
                AsyncImage(
                    model = model,
                    contentDescription = imgItem.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                            rotationZ = if (page == pagerState.currentPage) extraRotation else 0f
                        }
                )
            }
        }

        // Top Chrome
        AnimatedVisibility(
            visible = chromeVisible && currentItem != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close viewer", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentItem?.name.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${pagerState.currentPage + 1} / ${items.size}  •  ${FormatUtils.formatBytes(currentItem?.size ?: 0L)}",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = { slideshowPlaying = !slideshowPlaying }) {
                    Icon(
                        if (slideshowPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = "Slideshow",
                        tint = Color.White
                    )
                }
                IconButton(onClick = { showExif = true }) {
                    Icon(Icons.Outlined.Info, contentDescription = "EXIF details", tint = Color.White)
                }
            }
        }

        // Bottom Filmstrip + Action Bar
        AnimatedVisibility(
            visible = chromeVisible && currentItem != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .navigationBarsPadding()
            ) {
                if (items.size > 1) {
                    LazyRow(
                        state = filmState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(items) { idx, thumb ->
                            val selected = idx == pagerState.currentPage
                            val model: Any = thumb.uriString?.let { Uri.parse(it) } ?: File(thumb.path)
                            AsyncImage(
                                model = model,
                                contentDescription = thumb.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (selected) 52.dp else 44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(
                                        width = if (selected) 2.dp else 0.5.dp,
                                        color = if (selected) Color(0xFF5B9DFF) else Color.White.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    currentItem?.let { item ->
                        IconButton(onClick = { onShare(item) }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = Color.White)
                        }
                        IconButton(onClick = { onCopyOther(item) }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy to other pane", tint = Color.White)
                        }
                        IconButton(onClick = {
                            extraRotation = (extraRotation + 90f) % 360f
                            // Save rotated copy when local file
                            scope.launch(Dispatchers.IO) {
                                runCatching {
                                    val f = File(item.path)
                                    if (f.exists() && f.canWrite()) {
                                        val bmp = BitmapFactory.decodeFile(f.absolutePath) ?: return@runCatching
                                        val matrix = Matrix().apply { postRotate(90f) }
                                        val rot = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                                        FileOutputStream(f).use {
                                            rot.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it)
                                        }
                                        withContext(Dispatchers.Main) { onToast("Rotated & saved") }
                                    }
                                }
                            }
                        }) {
                            Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate", tint = Color.White)
                        }
                        IconButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                runCatching {
                                    val bmp = BitmapFactory.decodeFile(item.path)
                                    if (bmp != null) {
                                        WallpaperManager.getInstance(context).setBitmap(bmp)
                                        withContext(Dispatchers.Main) { onToast("Wallpaper updated") }
                                    }
                                }.onFailure {
                                    withContext(Dispatchers.Main) { onToast("Could not set wallpaper") }
                                }
                            }
                        }) {
                            Icon(Icons.Outlined.Wallpaper, contentDescription = "Set wallpaper", tint = Color.White)
                        }
                        IconButton(onClick = { onDelete(item); onClose() }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFFF7A7A))
                        }
                    }
                }
            }
        }
    }

    if (showExif && currentItem != null) {
        val exifLines = remember(currentItem.path) { readExifDetails(currentItem) }
        AlertDialog(
            onDismissRequest = { showExif = false },
            title = { Text("Image Details (EXIF)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    exifLines.forEach { (k, v) ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("$k: ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(v, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showExif = false }) { Text("Close") } }
        )
    }
}

private fun readExifDetails(item: FileItem): List<Pair<String, String>> {
    val lines = mutableListOf(
        "Name" to item.name,
        "Size" to FormatUtils.formatBytes(item.size),
        "Modified" to FormatUtils.formatDate(item.lastModified),
        "Path" to item.path
    )
    runCatching {
        val f = File(item.path)
        if (!f.exists()) return lines
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, opts)
        if (opts.outWidth > 0) lines.add("Dimensions" to "${opts.outWidth} × ${opts.outHeight} px")
        val exif = ExifInterface(f.absolutePath)
        exif.getAttribute(ExifInterface.TAG_MAKE)?.let { lines.add("Camera Make" to it) }
        exif.getAttribute(ExifInterface.TAG_MODEL)?.let { lines.add("Camera Model" to it) }
        exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { lines.add("Date Taken" to it) }
        exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { lines.add("Aperture" to "f/$it") }
        exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)?.let { lines.add("ISO" to it) }
        val latLong = FloatArray(2)
        @Suppress("DEPRECATION")
        if (exif.getLatLong(latLong)) {
            lines.add("GPS" to "${latLong[0]}, ${latLong[1]}")
        }
    }
    return lines
}
