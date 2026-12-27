package com.starboyzind.metaforgepro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.LocationSearching
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.metadata.EditProvenanceReport
import com.starboyzind.metaforgepro.metadata.EditStatus
import com.starboyzind.metaforgepro.metadata.EditableMetadata
import com.starboyzind.metaforgepro.metadata.ForensicsReport
import com.starboyzind.metaforgepro.metadata.FullPhotoInspection
import com.starboyzind.metaforgepro.metadata.GalleryPhoto
import com.starboyzind.metaforgepro.metadata.MediaType
import com.starboyzind.metaforgepro.metadata.MetadataDiffItem
import com.starboyzind.metaforgepro.metadata.MetadataEngine
import com.starboyzind.metaforgepro.metadata.VideoMetadataInfo
import com.starboyzind.metaforgepro.ui.DecryptedPreset
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

@Composable
fun InspectorScreen(
    photo: GalleryPhoto?,
    inspection: FullPhotoInspection?,
    isInspecting: Boolean,
    edited: EditableMetadata,
    diffs: List<MetadataDiffItem>,
    presets: List<DecryptedPreset>,
    onEditChange: ((EditableMetadata) -> EditableMetadata) -> Unit,
    onReverseGeocode: () -> Unit,
    onRandomizeGps: () -> Unit,
    onEraseGps: () -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (DecryptedPreset) -> Unit,
    onSaveAsCopy: () -> Unit,
    onOverwriteOriginal: () -> Unit,
    onMoveToVault: (GalleryPhoto) -> Unit
) {
    val tokens = LocalStudioTokens.current
    var activeTab by remember { mutableIntStateOf(0) }
    var showDiffDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showApplyPresetDialog by remember { mutableStateOf(false) }

    if (photo == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.bgDeep)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.Science, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.select_photo_prompt), color = tokens.textMuted)
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Photo Hero Header Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(16.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = photo.displayName,
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${inspection?.forensics?.megapixels ?: "—"} · ${inspection?.forensics?.fileSizeFormatted ?: ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentCyan
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniActionChip(Icons.Outlined.Bookmarks, stringResource(R.string.apply_preset)) {
                        showApplyPresetDialog = true
                    }
                    MiniActionChip(Icons.Outlined.BookmarkAdd, stringResource(R.string.save_preset)) {
                        showSavePresetDialog = true
                    }
                    MiniActionChip(Icons.Outlined.EnhancedEncryption, stringResource(R.string.move_to_vault)) {
                        onMoveToVault(photo)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 5 Categorized Tabs
        val tabTitles = listOf(
            stringResource(R.string.tab_camera),
            stringResource(R.string.tab_datetime),
            stringResource(R.string.tab_gps),
            stringResource(R.string.tab_forensics),
            stringResource(R.string.tab_rights)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabTitles.forEachIndexed { idx, title ->
                val selected = activeTab == idx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) tokens.accentCyan.copy(alpha = 0.16f) else tokens.surfacePanel)
                        .border(1.dp, if (selected) tokens.accentCyan else tokens.borderHairline, RoundedCornerShape(10.dp))
                        .clickable { activeTab = idx }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = title,
                        color = if (selected) tokens.accentCyan else tokens.textMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (isInspecting || inspection == null) {
            StudioLoadingScreen(
                message = stringResource(R.string.loading_scanning),
                modifier = Modifier.height(340.dp)
            )
        } else {
            inspection.editProvenance?.let { prov ->
                EditProvenanceCard(prov)
                Spacer(Modifier.height(12.dp))
            }

            when (activeTab) {
                0 -> CameraTab(edited, onEditChange)
                1 -> DateTimeTab(edited, onEditChange)
                2 -> GpsTab(edited, onEditChange, onReverseGeocode, onRandomizeGps, onEraseGps)
                3 -> ForensicsTab(inspection)
                4 -> RightsTab(edited, onEditChange)
            }

            Spacer(Modifier.height(16.dp))

            // Diff Preview & Save Bar (for Photos)
            if (photo.mediaType == MediaType.PHOTO) {
                Button(
                    onClick = { showDiffDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accentCyan,
                        contentColor = Color(0xFF031016)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.CompareArrows, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.diff_preview)} (${diffs.size})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(96.dp))
    }

    if (showDiffDialog) {
        AlertDialog(
            onDismissRequest = { showDiffDialog = false },
            title = { Text(stringResource(R.string.diff_preview)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (diffs.isEmpty()) {
                        Text(stringResource(R.string.no_changes), color = tokens.textMuted)
                    } else {
                        diffs.forEach { d ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(tokens.surfaceElevated)
                                    .padding(8.dp)
                            ) {
                                Text(d.fieldLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = tokens.accentCyan)
                                Text("${stringResource(R.string.before_label)}: ${d.beforeValue}", fontSize = 11.sp, color = tokens.signalCrimson)
                                Text("${stringResource(R.string.after_label)}: ${d.afterValue}", fontSize = 11.sp, color = tokens.signalEmerald)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showDiffDialog = false
                    onSaveAsCopy()
                }) {
                    Text(stringResource(R.string.save_copy))
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    showDiffDialog = false
                    onOverwriteOriginal()
                }) {
                    Text(stringResource(R.string.overwrite_original))
                }
            }
        )
    }

    if (showSavePresetDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text(stringResource(R.string.save_preset)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSavePreset(presetName)
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showApplyPresetDialog) {
        AlertDialog(
            onDismissRequest = { showApplyPresetDialog = false },
            title = { Text(stringResource(R.string.apply_preset)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (presets.isEmpty()) {
                        Text("No saved presets yet.", color = tokens.textMuted)
                    } else {
                        presets.forEach { p ->
                            Surface(
                                onClick = {
                                    onApplyPreset(p)
                                    showApplyPresetDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.surfaceElevated,
                                border = BorderStroke(1.dp, tokens.borderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(p.entity.name, modifier = Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showApplyPresetDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MiniActionChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val tokens = LocalStudioTokens.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tokens.surfaceElevated)
            .border(0.8.dp, tokens.borderHairline, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 10.sp, color = tokens.textPrimary, maxLines = 1)
    }
}

@Composable
private fun MetaField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp)
    )
}

@Composable
private fun CameraTab(edited: EditableMetadata, onEdit: ((EditableMetadata) -> EditableMetadata) -> Unit) {
    Column {
        MetaField("Make", edited.make) { v -> onEdit { it.copy(make = v) } }
        MetaField("Model", edited.model) { v -> onEdit { it.copy(model = v) } }
        MetaField("Lens Model", edited.lensModel) { v -> onEdit { it.copy(lensModel = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("Focal Length", edited.focalLength) { v -> onEdit { it.copy(focalLength = v) } } }
            Box(Modifier.weight(1f)) { MetaField("Aperture (f/)", edited.fNumber) { v -> onEdit { it.copy(fNumber = v) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("Shutter Speed", edited.exposureTime) { v -> onEdit { it.copy(exposureTime = v) } } }
            Box(Modifier.weight(1f)) { MetaField("ISO", edited.iso) { v -> onEdit { it.copy(iso = v) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("Flash", edited.flash) { v -> onEdit { it.copy(flash = v) } } }
            Box(Modifier.weight(1f)) { MetaField("White Balance", edited.whiteBalance) { v -> onEdit { it.copy(whiteBalance = v) } } }
        }
        MetaField("Metering Mode", edited.meteringMode) { v -> onEdit { it.copy(meteringMode = v) } }
    }
}

@Composable
private fun DateTimeTab(edited: EditableMetadata, onEdit: ((EditableMetadata) -> EditableMetadata) -> Unit) {
    Column {
        MetaField("DateTimeOriginal (yyyy:MM:dd HH:mm:ss)", edited.dateTimeOriginal) { v ->
            onEdit { it.copy(dateTimeOriginal = v) }
        }
        MetaField("DateTimeDigitized", edited.dateTimeDigitized) { v ->
            onEdit { it.copy(dateTimeDigitized = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("SubSecTime", edited.subSecTime) { v -> onEdit { it.copy(subSecTime = v) } } }
            Box(Modifier.weight(1f)) { MetaField("Timezone Offset", edited.offsetTimeOriginal) { v -> onEdit { it.copy(offsetTimeOriginal = v) } } }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val shifted = MetadataEngine.shiftExifDateTime(edited.dateTimeOriginal, -1)
                    onEdit { it.copy(dateTimeOriginal = shifted, dateTimeDigitized = shifted) }
                },
                modifier = Modifier.weight(1f)
            ) { Text("-1 Hour") }
            OutlinedButton(
                onClick = {
                    val shifted = MetadataEngine.shiftExifDateTime(edited.dateTimeOriginal, 1)
                    onEdit { it.copy(dateTimeOriginal = shifted, dateTimeDigitized = shifted) }
                },
                modifier = Modifier.weight(1f)
            ) { Text("+1 Hour") }
        }
    }
}

@Composable
private fun GpsTab(
    edited: EditableMetadata,
    onEdit: ((EditableMetadata) -> EditableMetadata) -> Unit,
    onReverseGeocode: () -> Unit,
    onRandomizeGps: () -> Unit,
    onEraseGps: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("Latitude", edited.latitude) { v -> onEdit { it.copy(latitude = v) } } }
            Box(Modifier.weight(1f)) { MetaField("Longitude", edited.longitude) { v -> onEdit { it.copy(longitude = v) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { MetaField("Altitude (m)", edited.altitude) { v -> onEdit { it.copy(altitude = v) } } }
            Box(Modifier.weight(1f)) { MetaField("GPS Timestamp", edited.gpsTimestamp) { v -> onEdit { it.copy(gpsTimestamp = v) } } }
        }
        if (edited.resolvedPlaceName.isNotBlank()) {
            Surface(
                color = tokens.accentCyan.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
            ) {
                Text(
                    text = "📍 ${edited.resolvedPlaceName}",
                    color = tokens.accentCyan,
                    modifier = Modifier.padding(10.dp),
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onReverseGeocode, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.LocationSearching, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.lookup_place), fontSize = 11.sp, maxLines = 1)
            }
            OutlinedButton(onClick = onRandomizeGps, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.randomize_gps), fontSize = 11.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onEraseGps,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, tokens.signalCrimson)
        ) {
            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = tokens.signalCrimson)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.erase_gps), color = tokens.signalCrimson)
        }
    }
}

@Composable
private fun ForensicsTab(inspection: FullPhotoInspection) {
    val tokens = LocalStudioTokens.current
    val f = inspection.forensics
    val clipboard = LocalClipboardManager.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Video & Audio Telemetry (when inspecting a video)
        inspection.videoInfo?.let { v ->
            VideoTelemetryCard(v)
        }

        // Specs Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ForensicsRow("Resolution", "${f.width} × ${f.height} (${f.megapixels})")
            ForensicsRow("Aspect Ratio", f.aspectRatio)
            ForensicsRow("Color Space", f.colorSpace)
            ForensicsRow("MIME / Size", "${f.mimeType} · ${f.fileSizeFormatted}")
            HorizontalDivider(color = tokens.borderHairline)
            Text("SHA-256", style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
            Text(
                text = f.sha256,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = tokens.textMuted,
                modifier = Modifier.clickable { clipboard.setText(AnnotatedString(f.sha256)) }
            )
        }

        // Live RGB Histogram Canvas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Text("RGB LUMINANCE HISTOGRAM", style = MaterialTheme.typography.labelSmall, color = tokens.accentAmber)
            Spacer(Modifier.height(8.dp))
            RgbHistogramCanvas(f, modifier = Modifier.fillMaxWidth().height(110.dp))
        }

        // Dominant Color Palette HEX Swatches
        if (f.dominantHexColors.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tokens.surfacePanel)
                    .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Text("DOMINANT PALETTE (TAP TO COPY)", style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    f.dominantHexColors.forEach { hex ->
                        val parsedColor = Color(android.graphics.Color.parseColor(hex))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { clipboard.setText(AnnotatedString(hex)) },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parsedColor)
                                    .border(0.8.dp, tokens.borderHairline, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(hex, fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = tokens.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForensicsRow(label: String, value: String) {
    val tokens = LocalStudioTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = tokens.textMuted, fontSize = 12.sp)
        Text(value, color = tokens.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RgbHistogramCanvas(forensics: ForensicsReport, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val bins = forensics.redHistogram.size
        val maxVal = maxOf(
            forensics.redHistogram.maxOrNull() ?: 1,
            forensics.greenHistogram.maxOrNull() ?: 1,
            forensics.blueHistogram.maxOrNull() ?: 1,
            1
        ).toFloat()

        fun drawChannel(data: IntArray, color: Color) {
            val path = Path()
            val stepX = size.width / (bins - 1).coerceAtLeast(1)
            data.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = size.height - (v / maxVal) * size.height
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = color, style = Stroke(width = 3f))
        }

        drawChannel(forensics.redHistogram, Color(0xFFFF4D6A))
        drawChannel(forensics.greenHistogram, Color(0xFF10B981))
        drawChannel(forensics.blueHistogram, Color(0xFF00E5FF))
    }
}

@Composable
private fun RightsTab(edited: EditableMetadata, onEdit: ((EditableMetadata) -> EditableMetadata) -> Unit) {
    Column {
        MetaField("Artist", edited.artist) { v -> onEdit { it.copy(artist = v) } }
        MetaField("Copyright", edited.copyright) { v -> onEdit { it.copy(copyright = v) } }
        MetaField("Software", edited.software) { v -> onEdit { it.copy(software = v) } }
        MetaField("UserComment", edited.userComment) { v -> onEdit { it.copy(userComment = v) } }
        MetaField("ImageDescription", edited.imageDescription) { v -> onEdit { it.copy(imageDescription = v) } }
        MetaField("Orientation (1-8)", edited.orientation) { v -> onEdit { it.copy(orientation = v) } }
    }
}

@Composable
fun EditProvenanceCard(prov: EditProvenanceReport) {
    val tokens = LocalStudioTokens.current
    val (statusLabel, statusColor) = when (prov.status) {
        EditStatus.ORIGINAL_CAPTURE -> stringResource(R.string.edit_status_original) to tokens.signalEmerald
        EditStatus.EDITED_OR_REENCODED -> stringResource(R.string.edit_status_edited) to tokens.accentAmber
        EditStatus.AI_GENERATED -> stringResource(R.string.edit_status_ai) to tokens.signalCrimson
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surfacePanel)
            .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.edit_provenance_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textMuted
            )
            Surface(
                color = statusColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = statusLabel,
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        ForensicsRow(stringResource(R.string.detected_tool), prov.detectedTool)
        ForensicsRow(stringResource(R.string.edit_platform), prov.platformOrigin)
        ForensicsRow("Confidence", prov.confidence)

        if (prov.signals.isNotEmpty()) {
            HorizontalDivider(color = tokens.borderHairline)
            prov.signals.forEach { sig ->
                Text("• $sig", fontSize = 11.sp, color = tokens.textMuted, fontFamily = FontFamily.Monospace)
            }
        }

        if (prov.xmpHistorySteps.isNotEmpty()) {
            HorizontalDivider(color = tokens.borderHairline)
            Text(
                text = stringResource(R.string.edit_history_timeline),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentCyan
            )
            prov.xmpHistorySteps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. [${step.action}] ${step.softwareAgent.ifBlank { "Editor" }} ${step.timestamp}",
                    fontSize = 11.sp,
                    color = tokens.textPrimary,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun VideoTelemetryCard(v: VideoMetadataInfo) {
    val tokens = LocalStudioTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surfacePanel)
            .border(1.dp, tokens.accentCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.video_telemetry).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.accentCyan
        )
        ForensicsRow("Duration", v.durationFormatted)
        ForensicsRow("Video Codec", v.videoCodec)
        ForensicsRow("Frame Rate", v.frameRate)
        ForensicsRow("Bitrate", v.bitrateFormatted)
        ForensicsRow("Audio Codec", v.audioCodec)
        ForensicsRow("Audio Format", "${v.audioSampleRate} · ${v.audioChannels}")
        ForensicsRow("Container Brand", v.containerBrand)
        ForensicsRow("Rotation", "${v.rotation}°")
        if (v.encoderTool.isNotBlank()) {
            ForensicsRow("Encoder / Muxer", v.encoderTool)
        }
        if (v.atomTags.isNotEmpty()) {
            HorizontalDivider(color = tokens.borderHairline)
            v.atomTags.forEach { (k, value) ->
                ForensicsRow(k, value)
            }
        }
    }
}

