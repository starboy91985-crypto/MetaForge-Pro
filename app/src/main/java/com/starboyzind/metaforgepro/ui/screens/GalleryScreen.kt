package com.starboyzind.metaforgepro.ui.screens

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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.metadata.GalleryFilter
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .padding(horizontal = 12.dp)
    ) {
        // Search & Folder bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_hint), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = tokens.accentCyan) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = tokens.textMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tokens.accentCyan,
                    unfocusedBorderColor = tokens.borderHairline,
                    focusedContainerColor = tokens.surfacePanel,
                    unfocusedContainerColor = tokens.surfacePanel
                ),
                modifier = Modifier.weight(1f)
            )

            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(tokens.surfacePanel)
                        .border(1.dp, if (selectedFolder != null) tokens.accentAmber else tokens.borderHairline, RoundedCornerShape(14.dp))
                        .clickable { showFolderMenu = true }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Folder,
                        contentDescription = null,
                        tint = if (selectedFolder != null) tokens.accentAmber else tokens.textMuted,
                        modifier = Modifier.size(18.dp)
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

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfacePanel)
                    .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = tokens.accentCyan)
            }
        }

        // Smart filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chips = listOf(
                GalleryFilter.ALL to stringResource(R.string.filter_all),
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
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) tokens.accentCyan.copy(alpha = 0.16f) else tokens.surfacePanel)
                        .border(
                            1.dp,
                            if (selected) tokens.accentCyan else tokens.borderHairline,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onFilterChange(filter) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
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

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = tokens.accentCyan)
            }
        } else if (photos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.no_photos_title), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
                    Text(stringResource(R.string.no_photos_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(photos, key = { it.id }) { photo ->
                    GalleryPhotoTile(photo = photo, onClick = { onPhotoClick(photo) })
                }
            }
        }
    }
}

@Composable
private fun GalleryPhotoTile(
    photo: GalleryPhoto,
    onClick: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    val context = LocalContext.current
    val ext = photo.displayName.substringAfterLast('.', "IMG").uppercase().take(4)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(tokens.surfacePanel)
            .border(0.8.dp, tokens.borderHairline, RoundedCornerShape(10.dp))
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

        // Subtle bottom gradient for telemetry badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
        )

        // Format badge top-left
        Box(
            modifier = Modifier
                .padding(5.dp)
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Text(ext, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }

        // Telemetry icons top-right
        Row(
            modifier = Modifier
                .padding(5.dp)
                .align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (photo.hasGps) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(12.dp))
                }
            }
            if (photo.hasAiTags) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = tokens.accentAmber, modifier = Modifier.size(12.dp))
                }
            }
        }

        // Camera model or filename bottom
        Text(
            text = photo.cameraModel.ifBlank { photo.displayName },
            color = Color.White,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}
