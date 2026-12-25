package com.mlskin.manager.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mlskin.manager.data.AcquisitionMode
import com.mlskin.manager.data.AssetLayerSummary
import com.mlskin.manager.data.ExecutionBackend
import com.mlskin.manager.data.RootCheckResult
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.AccentCoral
import com.mlskin.manager.ui.theme.AccentJade
import com.mlskin.manager.ui.theme.AccentOnAmber
import com.mlskin.manager.ui.theme.AccentViolet
import com.mlskin.manager.ui.theme.BgCanvas
import com.mlskin.manager.ui.theme.BorderHairline
import com.mlskin.manager.ui.theme.SurfaceContainer
import com.mlskin.manager.ui.theme.SurfaceContainerHigh
import com.mlskin.manager.ui.theme.SurfaceShell
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun VaultTopBar(
    title: String,
    backend: ExecutionBackend,
    rootStatus: RootCheckResult?,
    isCheckingRoot: Boolean,
    onRefreshAccess: () -> Unit,
    onLaunchMlbb: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContent: (@Composable () -> Unit)? = null
) {
    val isReady = rootStatus?.isRooted == true && rootStatus.targetExists
    val statusColor = when {
        isCheckingRoot -> AccentViolet
        isReady -> AccentJade
        rootStatus?.isRooted == true -> AccentAmber
        else -> AccentCoral
    }
    val statusLabel = when {
        isCheckingRoot -> "Cek..."
        isReady -> if (backend == ExecutionBackend.SHIZUKU) "Shizuku Siap" else "Root Siap"
        rootStatus?.isRooted == true -> "Path?"
        else -> if (backend == ExecutionBackend.SHIZUKU) "Shizuku Off" else "Root Off"
    }

    Surface(
        color = SurfaceShell,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AccentViolet.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "BETA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AccentViolet,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isCheckingRoot, onClick = onRefreshAccess)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onLaunchMlbb,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SportsEsports,
                        contentDescription = "Buka Mobile Legends",
                        tint = AccentAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (bottomContent != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                ) {
                    bottomContent()
                }
            }

            HorizontalDivider(thickness = 1.dp, color = BorderHairline)
        }
    }
}

@Composable
fun AcquisitionModeSwitch(
    selectedMode: AcquisitionMode,
    onSelectMode: (AcquisitionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(12.dp),
        color = BgCanvas,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val modes = listOf(
                Triple(AcquisitionMode.CLOUD_SFILE, "Download SFile", Icons.Rounded.CloudDownload),
                Triple(AcquisitionMode.LOCAL_GENERATOR, "Buat Otomatis", Icons.Rounded.AutoFixHigh)
            )
            modes.forEach { (mode, label, icon) ->
                val selected = selectedMode == mode
                val bg by animateColorAsState(
                    targetValue = if (selected) AccentAmber else Color.Transparent,
                    animationSpec = tween(180),
                    label = "modeSwitchBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) AccentOnAmber else TextSecondary,
                    animationSpec = tween(180),
                    label = "modeSwitchFg"
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssetLayerProvenanceRow(
    summary: AssetLayerSummary,
    skipUiActive: Boolean,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (summary.artCount > 0) {
            ProvenancePill(
                text = "ART ${summary.artCount}",
                color = AccentAmber
            )
        }
        if (summary.audioCount > 0) {
            ProvenancePill(
                text = "SFX ${summary.audioCount}",
                color = AccentViolet
            )
        }
        if (summary.uiCount > 0) {
            if (skipUiActive) {
                ProvenancePill(
                    text = "UI DILEWATI (${summary.uiCount})",
                    color = AccentJade
                )
            } else {
                ProvenancePill(
                    text = "UI ${summary.uiCount}",
                    color = AccentCoral
                )
            }
        }
        if (summary.otherCount > 0) {
            ProvenancePill(
                text = "DATA ${summary.otherCount}",
                color = TextSecondary
            )
        }
    }
}

@Composable
fun ProvenancePill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.32f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1
        )
    }
}

@Composable
fun UiSafetyToggleBanner(
    skipUiFolder: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SurfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (skipUiFolder) AccentJade.copy(alpha = 0.35f) else BorderHairline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = if (skipUiFolder) AccentJade else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lindungi Icon Hero (Skip Folder UI/)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    text = if (skipUiFolder) {
                        "Aktif — hanya memasang model 3D, efek, dan suara agar atlas icon hero baru tetap aman."
                    } else {
                        "Nonaktif — semua file termasuk folder UI/ di dalam script akan ikut dipasang."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = skipUiFolder,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AccentOnAmber,
                    checkedTrackColor = AccentJade,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceContainerHigh
                )
            )
        }
    }
}

@Composable
fun VaultSectionHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}

fun formatVaultBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
        else -> "$bytes B"
    }
}
