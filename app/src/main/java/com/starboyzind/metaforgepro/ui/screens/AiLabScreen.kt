package com.starboyzind.metaforgepro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starboyzind.metaforgepro.R
import com.starboyzind.metaforgepro.metadata.AiFindingSeverity
import com.starboyzind.metaforgepro.metadata.FullPhotoInspection
import com.starboyzind.metaforgepro.ui.theme.LocalStudioTokens
import kotlin.math.roundToInt

@Composable
fun AiLabScreen(
    inspection: FullPhotoInspection?,
    onStripAiOnly: () -> Unit,
    onNuclearScrub: (Int) -> Unit
) {
    val tokens = LocalStudioTokens.current
    var quality by remember { mutableFloatStateOf(96f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bgDeep)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.ai_lab_title), style = MaterialTheme.typography.headlineMedium, color = tokens.textPrimary)
        Text(stringResource(R.string.ai_lab_subtitle), style = MaterialTheme.typography.bodyMedium, color = tokens.textMuted)

        if (inspection == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.surfacePanel)
                    .border(1.dp, tokens.borderHairline, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.select_photo_prompt), color = tokens.textMuted)
            }
            return
        }

        val findings = inspection.aiFindings
        val hasAi = findings.isNotEmpty()

        inspection.editProvenance?.let { prov ->
            EditProvenanceCard(prov)
        }

        // Report Verdict Banner
        Surface(
            color = if (hasAi) tokens.accentAmber.copy(alpha = 0.14f) else tokens.signalEmerald.copy(alpha = 0.14f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, if (hasAi) tokens.accentAmber else tokens.signalEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasAi) Icons.Outlined.WarningAmber else Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = if (hasAi) tokens.accentAmber else tokens.signalEmerald,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (hasAi) stringResource(R.string.ai_detected_badge)
                        else stringResource(R.string.ai_clean_badge),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (hasAi) tokens.accentAmber else tokens.signalEmerald
                    )
                    Text(
                        text = "${inspection.photo.displayName} · ${findings.size} signals",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                }
            }
        }

        // Detailed AI Findings Cards
        if (findings.isNotEmpty()) {
            findings.forEach { finding ->
                val badgeColor = when (finding.severity) {
                    AiFindingSeverity.AI_MARKER -> tokens.signalCrimson
                    AiFindingSeverity.PROVENANCE_C2PA -> tokens.accentAmber
                    AiFindingSeverity.SOFTWARE_EDIT -> tokens.accentCyan
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(tokens.surfacePanel)
                        .border(1.dp, tokens.borderHairline, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(finding.fieldName, fontWeight = FontWeight.Bold, color = tokens.textPrimary, fontSize = 13.sp)
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = finding.source,
                                color = badgeColor,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = finding.rawValue,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = tokens.textMuted
                    )
                }
            }
        }

        // Option A: Strip AI & Software Tags Only
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.borderHairline, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.strip_ai_only), fontWeight = FontWeight.Bold, color = tokens.textPrimary)
            Text(stringResource(R.string.strip_ai_desc), fontSize = 12.sp, color = tokens.textMuted)
            OutlinedButton(
                onClick = onStripAiOnly,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, tokens.accentCyan)
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = tokens.accentCyan)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.strip_ai_only), color = tokens.accentCyan)
            }
        }

        // Option B: Nuclear Privacy Scrub
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.surfacePanel)
                .border(1.dp, tokens.signalCrimson.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.nuclear_scrub), fontWeight = FontWeight.Bold, color = tokens.signalCrimson)
            Text(stringResource(R.string.nuclear_scrub_desc), fontSize = 12.sp, color = tokens.textMuted)

            Text(
                text = stringResource(R.string.export_quality, quality.roundToInt()),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textPrimary
            )
            Slider(
                value = quality,
                onValueChange = { quality = it },
                valueRange = 90f..100f,
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = tokens.accentAmber,
                    activeTrackColor = tokens.accentAmber
                )
            )

            Button(
                onClick = { onNuclearScrub(quality.roundToInt()) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.signalCrimson,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.nuclear_scrub), fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(92.dp))
    }
}
