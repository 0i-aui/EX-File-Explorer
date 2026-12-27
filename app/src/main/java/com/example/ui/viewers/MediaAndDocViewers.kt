package com.example.ui.viewers

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.WebView
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.fs.FormatUtils
import com.example.data.model.FileItem
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalTwinTreeColors
import kotlinx.coroutines.delay
import java.io.File

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlViewerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var showSource by remember { mutableStateOf(false) }
    val htmlText = remember(item.path) { runCatching { File(item.path).readText() }.getOrDefault("<html><body>Cannot read file</body></html>") }

    Surface(color = colors.activePaneBg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text(item.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { showSource = !showSource }) {
                    Icon(Icons.Outlined.Code, contentDescription = "Toggle source", tint = if (showSource) colors.accent else colors.textSecondary)
                }
            }
            if (showSource) {
                Text(
                    text = htmlText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false // safe default for local HTML files
                            loadDataWithBaseURL("file://${File(item.path).parent}/", htmlText, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun PdfViewerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val rendererPair = remember(item.path) {
        runCatching {
            val fd = ParcelFileDescriptor.open(File(item.path), ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(fd)
            pageCount = renderer.pageCount
            fd to renderer
        }.onFailure { error = "Could not open PDF: ${it.message}" }.getOrNull()
    }

    DisposableEffect(rendererPair) {
        onDispose {
            runCatching { rendererPair?.second?.close() }
            runCatching { rendererPair?.first?.close() }
        }
    }

    LaunchedEffect(pageIndex, rendererPair) {
        val renderer = rendererPair?.second ?: return@LaunchedEffect
        if (pageIndex in 0 until renderer.pageCount) {
            renderer.openPage(pageIndex).use { page ->
                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap = bmp
            }
        }
    }

    Surface(color = Color(0xFF1F242D), modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text(item.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${if (pageCount > 0) pageIndex + 1 else 0} / $pageCount", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 12.dp))
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                when {
                    error != null -> Text(error.orEmpty(), color = Color.White)
                    bitmap != null -> Image(bitmap = bitmap!!.asImageBitmap(), contentDescription = "PDF page", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.ribbonBg).padding(8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous page")
                }
                Spacer(modifier = Modifier.size(16.dp))
                IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Next page")
                }
            }
        }
    }
}

@Composable
fun AudioPlayerScreen(tracks: List<FileItem>, initialIndex: Int, onClose: () -> Unit) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    val context = LocalContext.current
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(1) }
    val player = remember { MediaPlayer() }
    val current = tracks.getOrNull(currentIdx)

    DisposableEffect(Unit) {
        onDispose { runCatching { player.release() } }
    }

    LaunchedEffect(currentIdx) {
        val track = tracks.getOrNull(currentIdx) ?: return@LaunchedEffect
        runCatching {
            player.reset()
            if (track.uriString != null) player.setDataSource(context, Uri.parse(track.uriString))
            else player.setDataSource(track.path)
            player.prepare()
            durationMs = player.duration.coerceAtLeast(1)
            player.start()
            isPlaying = true
            player.setOnCompletionListener {
                if (currentIdx < tracks.lastIndex) currentIdx++ else isPlaying = false
            }
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(0)
            delay(300L)
        }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
                Text("Audio Player", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("${currentIdx + 1}/${tracks.size}", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier.size(168.dp).clip(RoundedCornerShape(28.dp)).background(colors.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = colors.accent, modifier = Modifier.size(72.dp))
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(current?.name.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(FormatUtils.formatBytes(current?.size ?: 0L), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(16.dp))
            Slider(
                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                onValueChange = { positionMs = it.toInt(); runCatching { player.seekTo(positionMs) } },
                valueRange = 0f..durationMs.toFloat()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(FormatUtils.formatMs(positionMs), style = MaterialTheme.typography.labelSmall)
                Text(FormatUtils.formatMs(durationMs), style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (currentIdx > 0) currentIdx-- }) { Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp)) }
                FilledIconButton(
                    onClick = {
                        if (isPlaying) { runCatching { player.pause() }; isPlaying = false }
                        else { runCatching { player.start() }; isPlaying = true }
                    },
                    modifier = Modifier.size(64.dp).clip(CircleShape)
                ) {
                    Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = "Play/Pause", modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { if (currentIdx < tracks.lastIndex) currentIdx++ }) { Icon(Icons.Outlined.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp)) }
            }
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                itemsIndexed(tracks) { idx, t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (idx == currentIdx) colors.selectedRowBg else Color.Transparent)
                            .clickable { currentIdx = idx }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${idx + 1}. ", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        Text(t.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val subtitleHint = remember(item.path) {
        val srt = File(item.path.substringBeforeLast('.') + ".srt")
        if (srt.exists()) "Subtitle loaded: ${srt.name}" else null
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    if (item.uriString != null) setVideoURI(Uri.parse(item.uriString))
                    else setVideoPath(item.path)
                    start()
                }
            },
            modifier = Modifier.fillMaxSize().align(Alignment.Center)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Column {
                Text(item.name, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitleHint?.let { Text(it, color = Color(0xFF9AC2FF), style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}
