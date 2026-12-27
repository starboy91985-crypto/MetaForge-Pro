package com.starboyzind.metaforgepro.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.metadata.GalleryFilter
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.metadata.MediaType
import com.starboyzind.metaforgepro.metadata.VideoMetadataParser
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GalleryScreen(
    photos: List<GalleryPhoto>,
    isLoading: Boolean,
    searchQuery: String,
    activeFilter: GalleryFilter,
    folders: List<String>,
    selectedFolder: String?,
    onSearchChange: (String) -> Unit,
    onFilterChange: (GalleryFilter) -> Unit,
    onFolderChange: (String?) -> Unit,
    onRefresh: () -> Unit,
    onPhotoClick: (GalleryPhoto) -> Unit
) {
    val tokens = LocalStudioTokens.current
    var showFolderMenu by remember { mutableStateOf(false) }

    val todayLabel = stringResource(R.string.today_label)
    val yesterdayLabel = stringResource(R.string.yesterday_label)

    // Google Photos-style date grouping
    val groupedSections = remember(photos, todayLabel, yesterdayLabel) {
        val monthFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        photos.groupBy { item ->
            val ts = if (item.dateTakenMs > 0) item.dateTakenMs else item.dateAddedSec * 1000L
            when {
                DateUtils.isToday(ts) -> todayLabel
                DateUtils.isToday(ts + DateUtils.DAY_IN_MILLIS) -> yesterdayLabel
                ts > 0 -> monthFmt.format(Date(ts))
                else -> "Earlier"
            }
        }.toList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
    ) {
        // Google Photos-style Pill Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(CircleShape)
                .background(tokens.surfaceElevated)
                .border(1.dp, tokens.borderHairline, CircleShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_hint),
                        color = tokens.textMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = tokens.textPrimary, fontSize = 14.sp),
                    cursorBrush = SolidColor(tokens.accentCyan),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                }
            }
            Box {
                IconButton(onClick = { showFolderMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = if (selectedFolder != null) tokens.accentAmber else tokens.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(
                    expanded = showFolderMenu,
                    onDismissRequest = { showFolderMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.filter_all)) },
                        onClick = {
                            onFolderChange(null)
                            showFolderMenu = false
                        }
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder) },
                            onClick = {
                                onFolderChange(folder)
                                showFolderMenu = false
                            }
                        )
                    }
                }
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(19.dp))
            }
        }

        // Google Photos-style Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                GalleryFilter.ALL to stringResource(R.string.filter_all),
                GalleryFilter.PHOTOS to stringResource(R.string.filter_photos),
                GalleryFilter.VIDEOS to stringResource(R.string.filter_videos),
                GalleryFilter.EDITED to stringResource(R.string.filter_edited),
                GalleryFilter.HAS_GPS to stringResource(R.string.filter_gps),
                GalleryFilter.HAS_AI_TAGS to stringResource(R.string.filter_ai),
                GalleryFilter.JPG to stringResource(R.string.filter_jpg),
                GalleryFilter.PNG to stringResource(R.string.filter_png),
                GalleryFilter.WEBP to stringResource(R.string.filter_webp),
                GalleryFilter.RAW to stringResource(R.string.filter_raw),
                GalleryFilter.HEAVY_META to stringResource(R.string.filter_heavy)
            )
            chips.forEach { (filter, label) ->
                val selected = activeFilter == filter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) tokens.accentCyan.copy(alpha = 0.18f) else tokens.surfacePanel)
                        .border(
                            1.dp,
                            if (selected) tokens.accentCyan else tokens.borderHairline,
                            CircleShape
                        )
                        .clickable { onFilterChange(filter) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) tokens.accentCyan else tokens.textMuted,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (isLoading) {
            StudioLoadingScreen(message = stringResource(R.string.loading_scanning))
        } else if (photos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.no_photos_title), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text(stringResource(R.string.no_photos_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                groupedSections.forEach { (dateHeader, itemsInDate) ->
                    item(span = { GridItemSpan(maxLineSpan) }, key = "header_$dateHeader") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateHeader,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.textPrimary
                            )
                            Text(
                                text = "${itemsInDate.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted
                            )
                        }
                    }
                    items(itemsInDate, key = { it.id }) { photo ->
                        GooglePhotosTile(photo = photo, onClick = { onPhotoClick(photo) })
                    }
                }
            }
        }
    }
}

@Composable
private fun GooglePhotosTile(
    photo: GalleryPhoto,
    onClick: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val context = LocalContext.current
    val ext = photo.displayName.substringAfterLast('.', "IMG").uppercase().take(4)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(tokens.surfacePanel)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(photo.uri)
                .size(320)
                .crossfade(true)
                .build(),
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Bottom subtle scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                    )
                )
        )

        // Video duration pill top-right (Google Photos style)
        if (photo.mediaType == MediaType.VIDEO) {
            Row(
                modifier = Modifier
                    .padding(5.dp)
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(2.dp))
                Text(
                    text = VideoMetadataParser.formatDuration(photo.durationMs),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            // Telemetry dots top-right for Photos
            Row(
                modifier = Modifier
                    .padding(5.dp)
                    .align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (photo.hasGps) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(11.dp))
                    }
                }
                if (photo.hasAiTags) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = tokens.accentAmber, modifier = Modifier.size(11.dp))
                    }
                }
                if (photo.isEdited) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = tokens.signalEmerald, modifier = Modifier.size(10.dp))
                    }
                }
            }
        }

        // Format badge top-left
        Box(
            modifier = Modifier
                .padding(5.dp)
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(ext, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }

        // Edit Tool / Camera label bottom-left
        val bottomText = when {
            photo.editToolSummary.isNotBlank() -> photo.editToolSummary
            photo.cameraModel.isNotBlank() -> photo.cameraModel
            else -> photo.displayName
        }
        Text(
            text = bottomText,
            color = Color.White,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 5.dp, vertical = 3.dp)
        )
    }
}
