package com.ahmed.exfileexplorer.ui.viewers

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Rational
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.outlined.PictureInPictureAlt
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.JetBrainsMono
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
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
                            settings.javaScriptEnabled = false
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

/**
 * Real Media3 ExoPlayer video player with .srt subtitle loading, PiP button,
 * and gestures for seek (horizontal), brightness (left vertical), and volume (right vertical).
 */
@Composable
fun VideoPlayerScreen(item: FileItem, onClose: () -> Unit) {
    BackHandler { onClose() }
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var hudText by remember { mutableStateOf<String?>(null) }

    val srtFile = remember(item.path) {
        val f = File(item.path.substringBeforeLast('.') + ".srt")
        if (f.exists()) f else null
    }

    val exoPlayer = remember(item.path) {
        ExoPlayer.Builder(context).build().apply {
            val uri = item.uriString?.let { Uri.parse(it) } ?: Uri.fromFile(File(item.path))
            val builder = MediaItem.Builder().setUri(uri)
            if (srtFile != null) {
                val sub = MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(srtFile))
                    .setMimeType(MimeTypes.APPLICATION_SUBRIP)
                    .setLanguage("en")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                builder.setSubtitleConfigurations(listOf(sub))
            }
            setMediaItem(builder.build())
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(hudText) {
        if (hudText != null) {
            delay(900L)
            hudText = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(exoPlayer) {
                detectHorizontalDragGestures { _, dragAmount ->
                    val deltaMs = (dragAmount * 120f).toLong()
                    val next = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, exoPlayer.duration.coerceAtLeast(1L))
                    exoPlayer.seekTo(next)
                    hudText = "Seek ${FormatUtils.formatMs(next.toInt())}"
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    val isRight = change.position.x > size.width / 2f
                    if (isRight) {
                        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val next = (cur + if (dragAmount < 0) 1 else -1).coerceIn(0, max)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                        hudText = "Volume ${(next * 100 / max)}%"
                    } else {
                        val win = activity?.window ?: return@detectVerticalDragGestures
                        val lp = win.attributes
                        val cur = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                        val next = (cur - dragAmount / 500f).coerceIn(0.05f, 1f)
                        lp.screenBrightness = next
                        win.attributes = lp
                        hudText = "Brightness ${(next * 100).toInt()}%"
                    }
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            modifier = Modifier.fillMaxSize()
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
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (srtFile != null) Text("SRT: ${srtFile.name}", color = Color(0xFF9AC2FF), style = MaterialTheme.typography.labelSmall)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                IconButton(onClick = {
                    val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                    runCatching { activity.enterPictureInPictureMode(params) }
                }) {
                    Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Picture in picture", tint = Color.White)
                }
            }
        }

        hudText?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(msg, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
