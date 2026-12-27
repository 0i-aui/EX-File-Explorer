package com.ahmed.exfileexplorer.ui.viewers

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.ahmed.exfileexplorer.data.fs.FormatUtils
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.ui.theme.LocalTwinTreeColors
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryGridScreen(
    title: String,
    items: List<FileItem>,
    onClose: () -> Unit,
    onOpenImage: (List<FileItem>, Int) -> Unit,
    onShare: (List<FileItem>) -> Unit,
    onDelete: (List<FileItem>) -> Unit,
    onCopyOther: (List<FileItem>) -> Unit
) {
    BackHandler { onClose() }
    val colors = LocalTwinTreeColors.current
    var columns by remember { mutableIntStateOf(3) }
    var selectedPaths by remember { mutableStateOf(emptySet<String>()) }
    val inSelectMode = selectedPaths.isNotEmpty()

    val grouped = remember(items) {
        items.groupBy { FormatUtils.formatDay(it.lastModified) }
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.ribbonBg)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (inSelectMode) selectedPaths = emptySet() else onClose()
                }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (inSelectMode) "${selectedPaths.size} selected" else title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("${items.size} media items", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
                if (inSelectMode) {
                    val chosen = items.filter { it.path in selectedPaths }
                    IconButton(onClick = { onCopyOther(chosen); selectedPaths = emptySet() }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy selected")
                    }
                    IconButton(onClick = { onShare(chosen) }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share selected")
                    }
                    IconButton(onClick = { onDelete(chosen); selectedPaths = emptySet() }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete selected", tint = MaterialTheme.colorScheme.error)
                    }
                } else {
                    IconButton(onClick = { columns = if (columns >= 5) 2 else columns + 1 }) {
                        Icon(Icons.Outlined.GridView, contentDescription = "Change grid columns ($columns)")
                    }
                }
            }

            if (items.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("No images found in this folder", color = colors.textSecondary)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    grouped.forEach { (dateLabel, groupItems) ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                        itemsIndexed(groupItems, key = { _, it -> it.id }) { _, img ->
                            val isSelected = img.path in selectedPaths
                            val model: Any = img.uriString?.let { Uri.parse(it) } ?: File(img.path)
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 0.dp,
                                        color = if (isSelected) colors.accent else Color.Transparent,
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelectMode) {
                                                selectedPaths = if (isSelected) selectedPaths - img.path else selectedPaths + img.path
                                            } else {
                                                val idx = items.indexOfFirst { it.id == img.id }.coerceAtLeast(0)
                                                onOpenImage(items, idx)
                                            }
                                        },
                                        onLongClick = {
                                            selectedPaths = selectedPaths + img.path
                                        }
                                    )
                            ) {
                                AsyncImage(
                                    model = model,
                                    contentDescription = img.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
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
