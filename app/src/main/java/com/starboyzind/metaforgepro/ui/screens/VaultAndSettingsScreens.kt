package com.starboyzind.metaforgepro.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.config.AppConfig
import com.starboyzind.metaforgepro.data.db.VaultItemEntity
import com.starboyzind.metaforgepro.security.AppPreferences
import com.starboyzind.metaforgepro.security.StudioThemeMode
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

@Composable
fun VaultLockScreen(
    biometricEnabled: Boolean,
    hasPinConfigured: Boolean,
    onRequestBiometric: () -> Unit,
    onVerifyPin: (String) -> AppPreferences.PinVerifyResult
) {
    val tokens = LocalStudioTokens.current
    var pinInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(20.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(44.dp))
            Text(stringResource(R.string.vault_locked_title), style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
            Text(stringResource(R.string.vault_locked_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)

            Surface(
                color = tokens.signalEmerald.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.flag_secure_active),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.signalEmerald,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (hasPinConfigured) {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text(stringResource(R.string.enter_pin_hint)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, color = tokens.signalCrimson, fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        when (val res = onVerifyPin(pinInput)) {
                            AppPreferences.PinVerifyResult.Success -> errorMsg = null
                            is AppPreferences.PinVerifyResult.Failed ->
                                errorMsg = "Incorrect PIN. ${res.remainingAttempts} attempts left."
                            is AppPreferences.PinVerifyResult.LockedOut ->
                                errorMsg = "Too many attempts. Cooldown: ${res.remainingSeconds}s"
                            AppPreferences.PinVerifyResult.NotConfigured -> Unit
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accentCyan, contentColor = Color(0xFF031016))
                ) {
                    Text(stringResource(R.string.unlock_pin), fontWeight = FontWeight.Bold)
                }
            }

            if (biometricEnabled) {
                OutlinedButton(
                    onClick = onRequestBiometric,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, tokens.accentAmber)
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = tokens.accentAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.unlock_biometric), color = tokens.accentAmber)
                }
            }
        }
    }
}

@Composable
fun VaultScreen(
    items: List<VaultItemEntity>,
    loadThumb: suspend (VaultItemEntity) -> ByteArray?,
    loadFull: suspend (VaultItemEntity) -> ByteArray?,
    decryptName: (VaultItemEntity) -> String,
    onExportItem: (VaultItemEntity) -> Unit,
    onDeleteItem: (VaultItemEntity) -> Unit,
    onLockNow: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var inspectingItem by remember { mutableStateOf<VaultItemEntity?>(null) }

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
                Text(stringResource(R.string.vault_title), style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
                Text(stringResource(R.string.flag_secure_active), style = MaterialTheme.typography.labelSmall, color = tokens.signalEmerald)
            }
            OutlinedButton(onClick = onLockNow) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Lock")
            }
        }

        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Outlined.VisibilityOff, contentDescription = null, tint = tokens.textMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.vault_empty), color = tokens.textMuted)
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
                items(items, key = { it.id }) { item ->
                    var bitmap by remember(item.id) { mutableStateOf<ImageBitmap?>(null) }
                    LaunchedEffect(item.id) {
                        val bytes = loadThumb(item)
                        if (bytes != null) {
                            bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.surfacePanel)
                            .border(1.dp, tokens.borderHairline, RoundedCornerShape(10.dp))
                            .clickable { inspectingItem = item }
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap!!,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }

    inspectingItem?.let { item ->
        var fullBmp by remember(item.id) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(item.id) {
            val bytes = loadFull(item)
            if (bytes != null) {
                fullBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }
        AlertDialog(
            onDismissRequest = { inspectingItem = null },
            title = { Text(decryptName(item), maxLines = 1) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (fullBmp != null) {
                        Image(
                            bitmap = fullBmp!!,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Text("${item.width}×${item.height} · ${item.mimeType}", style = MaterialTheme.typography.labelSmall, color = tokens.accentCyan)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onExportItem(item)
                    inspectingItem = null
                }) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.export_from_vault))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDeleteItem(item)
                    inspectingItem = null
                }) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = tokens.signalCrimson, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.delete_from_vault), color = tokens.signalCrimson)
                }
            }
        )
    }
}

@Composable
fun SettingsDialog(
    themeMode: StudioThemeMode,
    languageCode: String,
    flagSecureGlobal: Boolean,
    appLockEnabled: Boolean,
    biometricEnabled: Boolean,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onSelectLang: (String) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSaveNewPin: (String) -> Unit,
    onOpenWelcomeTour: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var newPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Theme", fontWeight = FontWeight.Bold, color = tokens.accentCyan, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        StudioThemeMode.AMOLED to "AMOLED",
                        StudioThemeMode.LIGHT to "White",
                        StudioThemeMode.DYNAMIC to "Dynamic"
                    ).forEach { (m, label) ->
                        val sel = themeMode == m
                        Surface(
                            onClick = { onSelectTheme(m) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) tokens.accentCyan.copy(alpha = 0.2f) else tokens.surfaceElevated,
                            border = BorderStroke(1.dp, if (sel) tokens.accentCyan else tokens.borderHairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                        }
                    }
                }

                Text(stringResource(R.string.lang_label), fontWeight = FontWeight.Bold, color = tokens.accentCyan, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("en" to "English", "hi" to "हिन्दी").forEach { (code, label) ->
                        val sel = languageCode == code
                        Surface(
                            onClick = { onSelectLang(code) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (sel) tokens.accentAmber.copy(alpha = 0.2f) else tokens.surfaceElevated,
                            border = BorderStroke(1.dp, if (sel) tokens.accentAmber else tokens.borderHairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(label, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.global_flag_secure), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.global_flag_secure_desc), fontSize = 11.sp, color = tokens.textMuted)
                    }
                    Switch(checked = flagSecureGlobal, onCheckedChange = onToggleFlagSecure)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.app_lock_toggle), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = appLockEnabled, onCheckedChange = onToggleAppLock)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.enable_biometric), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = biometricEnabled, onCheckedChange = onToggleBiometric)
                }

                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("Update Vault PIN (4-6 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
                if (newPin.length >= 4) {
                    Button(onClick = {
                        onSaveNewPin(newPin)
                        newPin = ""
                    }) { Text("Save PIN") }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenWelcomeTour()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.view_welcome_tour))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Security, contentDescription = null, tint = tokens.signalEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${AppConfig.APP_NAME} v${AppConfig.VERSION_NAME} · ${stringResource(R.string.built_by, AppConfig.DEVELOPER_NAME)}",
                        fontSize = 11.sp,
                        color = tokens.textMuted
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
