package com.starboyzind.metaforgepro.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.config.AppConfig
import com.starboyzind.metaforgepro.security.StudioThemeMode
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens

@Composable
fun OnboardingScreen(
    currentTheme: StudioThemeMode,
    currentLang: String,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onSelectLang: (String) -> Unit,
    onSavePin: (String) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onComplete: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    var step by remember { mutableIntStateOf(0) }
    var termsAccepted by remember { mutableStateOf(true) }
    var pinInput by remember { mutableStateOf("") }
    var biometricChecked by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    var permsGranted by remember {
        mutableStateOf(
            requiredPerms.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permsGranted = result.values.all { it }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top step indicator bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${AppConfig.APP_NAME.uppercase()} · 0${step + 1}/04",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentCyan
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { idx ->
                        Box(
                            modifier = Modifier
                                .width(if (idx == step) 26.dp else 10.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx <= step) tokens.accentCyan else tokens.borderHairline
                                )
                        )
                    }
                }
            }

            // Main step content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                AnimatedContent(targetState = step, label = "onboarding_step") { currentStep ->
                    when (currentStep) {
                        0 -> StepOneHero()
                        1 -> StepTwoThemeAndLanguage(
                            currentTheme = currentTheme,
                            currentLang = currentLang,
                            onSelectTheme = onSelectTheme,
                            onSelectLang = onSelectLang
                        )
                        2 -> StepThreeSecurity(
                            termsAccepted = termsAccepted,
                            onTermsChanged = { termsAccepted = it },
                            pinInput = pinInput,
                            onPinChanged = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            biometricChecked = biometricChecked,
                            onBiometricChanged = {
                                biometricChecked = it
                                onToggleBiometric(it)
                            }
                        )
                        else -> StepFourPermissions(
                            permsGranted = permsGranted,
                            onRequestPermissions = { permLauncher.launch(requiredPerms) }
                        )
                    }
                }
            }

            // Bottom navigation controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    TextButton(onClick = { step-- }) {
                        Text(stringResource(R.string.onboard_back), color = tokens.textMuted)
                    }
                } else {
                    Text(
                        text = "by ${AppConfig.DEVELOPER_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                }

                Button(
                    onClick = {
                        when (step) {
                            2 -> {
                                if (pinInput.length >= 4) onSavePin(pinInput)
                                step++
                            }
                            3 -> onComplete()
                            else -> step++
                        }
                    },
                    enabled = if (step == 2) termsAccepted else true,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accentCyan,
                        contentColor = Color(0xFF031016)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (step == 3) stringResource(R.string.onboard_finish)
                        else stringResource(R.string.onboard_next),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepOneHero() {
    val tokens = LocalStudioTokens.current
    val infinite = rememberInfiniteTransition(label = "reticle")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Custom optical reticle hero graphic
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.radialGradient(
                        listOf(
                            tokens.accentCyan.copy(alpha = 0.16f),
                            tokens.surfacePanel
                        )
                    )
                )
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(150.dp)) {
                rotate(angle) {
                    drawCircle(
                        color = tokens.accentCyan.copy(alpha = 0.45f),
                        radius = size.minDimension / 2f,
                        style = Stroke(width = 2.5f)
                    )
                    for (i in 0 until 8) {
                        rotate(i * 45f) {
                            drawLine(
                                color = tokens.accentAmber.copy(alpha = 0.7f),
                                start = Offset(center.x, 12f),
                                end = Offset(center.x, 26f),
                                strokeWidth = 3f
                            )
                        }
                    }
                }
                drawCircle(
                    color = tokens.accentAmber,
                    radius = 28f,
                    style = Stroke(width = 3f)
                )
                drawCircle(
                    color = tokens.accentCyan,
                    radius = 8f
                )
            }
        }

        Surface(
            color = tokens.accentCyan.copy(alpha = 0.12f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, tokens.accentCyan.copy(alpha = 0.4f))
        ) {
            Text(
                text = stringResource(R.string.onboard_1_badge),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.accentCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        Text(
            text = stringResource(R.string.onboard_1_title),
            style = MaterialTheme.typography.headlineLarge,
            color = tokens.textPrimary
        )
        Text(
            text = stringResource(R.string.onboard_1_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textMuted
        )

        FeaturePill(Icons.Outlined.Science, stringResource(R.string.onboard_feat_1))
        FeaturePill(Icons.Outlined.AutoAwesome, stringResource(R.string.onboard_feat_2))
        FeaturePill(Icons.Outlined.Lock, stringResource(R.string.onboard_feat_3))
    }
}

@Composable
private fun FeaturePill(icon: ImageVector, label: String) {
    val tokens = LocalStudioTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.surfacePanel)
            .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, color = tokens.textPrimary, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StepTwoThemeAndLanguage(
    currentTheme: StudioThemeMode,
    currentLang: String,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onSelectLang: (String) -> Unit
) {
    val tokens = LocalStudioTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Outlined.Palette, contentDescription = null, tint = tokens.accentAmber, modifier = Modifier.size(34.dp))
        Text(stringResource(R.string.onboard_2_title), style = MaterialTheme.typography.headlineLarge, color = tokens.textPrimary)
        Text(stringResource(R.string.onboard_2_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)

        ThemeOptionCard(
            title = stringResource(R.string.theme_amoled),
            desc = stringResource(R.string.theme_amoled_desc),
            selected = currentTheme == StudioThemeMode.AMOLED,
            swatch = Color(0xFF050608),
            onClick = { onSelectTheme(StudioThemeMode.AMOLED) }
        )
        ThemeOptionCard(
            title = stringResource(R.string.theme_light),
            desc = stringResource(R.string.theme_light_desc),
            selected = currentTheme == StudioThemeMode.LIGHT,
            swatch = Color(0xFFF5F7FA),
            onClick = { onSelectTheme(StudioThemeMode.LIGHT) }
        )
        ThemeOptionCard(
            title = stringResource(R.string.theme_dynamic),
            desc = stringResource(R.string.theme_dynamic_desc),
            selected = currentTheme == StudioThemeMode.DYNAMIC,
            swatch = tokens.accentCyan,
            onClick = { onSelectTheme(StudioThemeMode.DYNAMIC) }
        )

        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.lang_label), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            LangChip(
                label = stringResource(R.string.lang_en),
                selected = currentLang == "en",
                modifier = Modifier.weight(1f),
                onClick = { onSelectLang("en") }
            )
            LangChip(
                label = stringResource(R.string.lang_hi),
                selected = currentLang == "hi",
                modifier = Modifier.weight(1f),
                onClick = { onSelectLang("hi") }
            )
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    desc: String,
    selected: Boolean,
    swatch: Color,
    onClick: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) tokens.accentCyan.copy(alpha = 0.1f) else tokens.surfacePanel)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) tokens.accentCyan else tokens.borderHairline,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(1.dp, tokens.borderHairline, CircleShape)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
            Text(desc, color = tokens.textMuted, fontSize = 12.sp)
        }
        if (selected) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = tokens.accentCyan)
        }
    }
}

@Composable
private fun LangChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tokens = LocalStudioTokens.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) tokens.accentAmber.copy(alpha = 0.16f) else tokens.surfacePanel)
            .border(
                1.dp,
                if (selected) tokens.accentAmber else tokens.borderHairline,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) tokens.accentAmber else tokens.textPrimary,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StepThreeSecurity(
    termsAccepted: Boolean,
    onTermsChanged: (Boolean) -> Unit,
    pinInput: String,
    onPinChanged: (String) -> Unit,
    biometricChecked: Boolean,
    onBiometricChanged: (Boolean) -> Unit
) {
    val tokens = LocalStudioTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = tokens.signalEmerald, modifier = Modifier.size(34.dp))
        Text(stringResource(R.string.onboard_3_title), style = MaterialTheme.typography.headlineLarge, color = tokens.textPrimary)
        Text(stringResource(R.string.onboard_3_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                .clickable { onTermsChanged(!termsAccepted) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = termsAccepted, onCheckedChange = onTermsChanged)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.accept_terms), color = tokens.textPrimary, fontSize = 13.sp)
        }

        Text(stringResource(R.string.setup_pin_optional), style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
        OutlinedTextField(
            value = pinInput,
            onValueChange = onPinChanged,
            label = { Text(stringResource(R.string.enter_pin_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = tokens.accentCyan)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.enable_biometric), color = tokens.textPrimary)
            }
            Switch(checked = biometricChecked, onCheckedChange = onBiometricChanged)
        }
    }
}

@Composable
private fun StepFourPermissions(
    permsGranted: Boolean,
    onRequestPermissions: () -> Unit
) {
    val tokens = LocalStudioTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = tokens.accentCyan, modifier = Modifier.size(34.dp))
        Text(stringResource(R.string.onboard_4_title), style = MaterialTheme.typography.headlineLarge, color = tokens.textPrimary)
        Text(stringResource(R.string.onboard_4_desc), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)

        FeaturePill(Icons.Outlined.FolderOpen, "${stringResource(R.string.perm_read_images)} — ${stringResource(R.string.perm_read_images_desc)}")
        FeaturePill(Icons.Outlined.LocationOn, "${stringResource(R.string.perm_media_location)} — ${stringResource(R.string.perm_media_location_desc)}")

        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = onRequestPermissions,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, if (permsGranted) tokens.signalEmerald else tokens.accentCyan),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = if (permsGranted) Icons.Outlined.CheckCircle else Icons.Outlined.Shield,
                contentDescription = null,
                tint = if (permsGranted) tokens.signalEmerald else tokens.accentCyan
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (permsGranted) stringResource(R.string.permissions_granted)
                else stringResource(R.string.grant_permissions),
                color = if (permsGranted) tokens.signalEmerald else tokens.accentCyan,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
