package com.starboyzind.metaforgepro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Copyright
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

@Composable
fun BatchScreen(
    photos: List<GalleryPhoto>,
    selectedIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onStampCopyright: (String, String) -> Unit,
    onTimeShift: (Int) -> Unit,
    onBulkScrub: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var showCopyrightDialog by remember { mutableStateOf(false) }
    var showTimeShiftDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.batch_title), style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                Text(stringResource(R.string.batch_selected, selectedIds.size), style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onSelectAll) { Text(stringResource(R.string.batch_select_all)) }
                TextButton(onClick = onClear) { Text(stringResource(R.string.batch_clear)) }
            }
        }

        // Action Console
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showCopyrightDialog = true },
                    enabled = selectedIds.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Copyright, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.batch_copyright_stamp), fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showTimeShiftDialog = true },
                    enabled = selectedIds.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.batch_time_shift), fontSize = 11.sp, maxLines = 1)
                }
            }
            Button(
                onClick = onBulkScrub,
                enabled = selectedIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.signalCrimson,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.batch_privacy_scrub), fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(photos, key = { it.id }) { photo ->
                val isSelected = photo.id in selectedIds
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            width = if (isSelected) 2.dp else 0.8.dp,
                            color = if (isSelected) tokens.accentCyan else tokens.borderHairline,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onToggleSelect(photo.id) }
                ) {
                    AsyncImage(
                        model = photo.uri,
                        contentDescription = photo.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tokens.accentCyan.copy(alpha = 0.25f))
                        )
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = tokens.accentCyan,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(18.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        )
                    }
                }
            }
        }
    }

    if (showCopyrightDialog) {
        var artist by remember { mutableStateOf("") }
        var copyright by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCopyrightDialog = false },
            title = { Text(stringResource(R.string.batch_copyright_stamp)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
                    OutlinedTextField(value = copyright, onValueChange = { copyright = it }, label = { Text("Copyright") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onStampCopyright(artist, copyright)
                    showCopyrightDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCopyrightDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showTimeShiftDialog) {
        var hoursText by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showTimeShiftDialog = false },
            title = { Text(stringResource(R.string.batch_time_shift)) },
            text = {
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it },
                    label = { Text("Hours (e.g. -5 or +2)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val delta = hoursText.toIntOrNull() ?: 0
                    onTimeShift(delta)
                    showTimeShiftDialog = false
                }) { Text("Shift") }
            },
            dismissButton = {
                TextButton(onClick = { showTimeShiftDialog = false }) { Text("Cancel") }
            }
        )
    }
}
