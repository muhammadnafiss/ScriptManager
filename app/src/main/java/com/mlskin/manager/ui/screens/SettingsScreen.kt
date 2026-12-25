package com.mlskin.manager.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mlskin.manager.BuildConfig
import com.mlskin.manager.data.AppSettings
import com.mlskin.manager.data.ExecutionBackend
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.components.VaultSectionHeader
import com.mlskin.manager.ui.components.VaultTopBar
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.AccentJade
import com.mlskin.manager.ui.theme.AccentOnAmber
import com.mlskin.manager.ui.theme.BgCanvas
import com.mlskin.manager.ui.theme.BorderHairline
import com.mlskin.manager.ui.theme.SurfaceContainer
import com.mlskin.manager.ui.theme.SurfaceContainerHigh
import com.mlskin.manager.ui.theme.SurfaceShell
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onUpdateTargetPath: (String) -> Unit,
    onSelectExecutionBackend: (ExecutionBackend) -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onToggleSkipUi: (Boolean) -> Unit,
    onToggleGlobalMount: (Boolean) -> Unit,
    onToggleMirrorDownloads: (Boolean) -> Unit,
    onToggleAutoQueue: (Boolean) -> Unit,
    onToggleSilentRootUpdate: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onRefreshRoot: () -> Unit,
    onLaunchMlbb: () -> Unit,
    onCheckUpdate: () -> Unit
) {
    var pathDraft by remember { mutableStateOf(uiState.settings.targetAssetsPath) }
    val context = LocalContext.current

    LaunchedEffect(uiState.settings.targetAssetsPath) {
        pathDraft = uiState.settings.targetAssetsPath
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCanvas)
    ) {
        VaultTopBar(
            title = "Setelan",
            backend = uiState.settings.executionBackend,
            rootStatus = uiState.rootStatus,
            isCheckingRoot = uiState.isCheckingRoot,
            onRefreshAccess = onRefreshRoot,
            onLaunchMlbb = onLaunchMlbb
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Section 1: Target MLBB Path
            item {
                VaultSectionHeader(
                    title = "Direktori Target MLBB",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = pathDraft,
                        onValueChange = { pathDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Path Assets") },
                        singleLine = false,
                        maxLines = 3
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppSettings.PRESET_PATHS.forEach { (label, presetPath) ->
                            val selected = pathDraft.trimEnd('/') == presetPath
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    pathDraft = presetPath
                                    onUpdateTargetPath(presetPath)
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentAmber.copy(alpha = 0.2f),
                                    selectedLabelColor = AccentAmber
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onUpdateTargetPath(pathDraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentAmber,
                                contentColor = AccentOnAmber
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Text("Simpan Path", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onRefreshRoot,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Tes Akses", color = TextPrimary)
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            // Section 2: Execution & Safety
            item {
                VaultSectionHeader(
                    title = "Eksekusi & Proteksi Game",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Backend Eksekusi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Gunakan Root (su) untuk perangkat Magisk/KernelSU, atau Shizuku untuk akses non-root.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExecutionBackend.entries.forEach { backend ->
                                FilterChip(
                                    selected = uiState.settings.executionBackend == backend,
                                    onClick = { onSelectExecutionBackend(backend) },
                                    label = { Text(backend.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AccentAmber.copy(alpha = 0.2f),
                                        selectedLabelColor = AccentAmber
                                    )
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = BorderHairline)

                    SettingToggleRow(
                        title = "Lindungi Icon Hero (Skip Folder UI/)",
                        subtitle = "Otomatis melewati folder UI/ dari ZIP pihak ketiga agar sprite atlas icon hero baru tidak hilang.",
                        checked = uiState.settings.skipUiFolder,
                        accentTrack = AccentJade,
                        onCheckedChange = onToggleSkipUi
                    )

                    HorizontalDivider(color = BorderHairline)

                    SettingToggleRow(
                        title = "Auto-Backup File Asli Terverifikasi",
                        subtitle = "Simpan salinan file asli MLBB di ruang internal terisolasi dengan verifikasi ukuran byte.",
                        checked = uiState.settings.autoBackup,
                        onCheckedChange = onToggleAutoBackup
                    )

                    HorizontalDivider(color = BorderHairline)

                    SettingToggleRow(
                        title = "Global Mount Namespace (su -mm)",
                        subtitle = "Disarankan aktif di Android 11+ agar path Android/data selalu terbaca oleh root.",
                        checked = uiState.settings.useGlobalMountNamespace,
                        onCheckedChange = onToggleGlobalMount
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            // Section 3: Downloads & Updates
            item {
                VaultSectionHeader(
                    title = "Unduhan & Pembaruan",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                ) {
                    SettingToggleRow(
                        title = "Auto-Antre Setelah Unduhan Selesai",
                        subtitle = "Otomatis memasukkan file .zip hasil unduhan SFile ke antrean tab Pasang.",
                        checked = uiState.settings.autoQueueAfterDownload,
                        onCheckedChange = onToggleAutoQueue
                    )

                    HorizontalDivider(color = BorderHairline)

                    SettingToggleRow(
                        title = "Salin Unduhan ke Folder Publik",
                        subtitle = "Simpan salinan ekstra di Download/SFileScripts agar terlihat di File Manager.",
                        checked = uiState.settings.mirrorDownloadsToPublic,
                        onCheckedChange = onToggleMirrorDownloads
                    )

                    HorizontalDivider(color = BorderHairline)

                    SettingToggleRow(
                        title = "Install Update Senyap via Root",
                        subtitle = "Gunakan pm install -r otomatis saat memasang pembaruan versi stabil.",
                        checked = uiState.settings.silentRootUpdateInstall,
                        onCheckedChange = onToggleSilentRootUpdate
                    )

                    HorizontalDivider(color = BorderHairline)

                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Versi v${BuildConfig.VERSION_NAME} • Backup tersimpan: ${formatBytes(uiState.backupSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onClearCache,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Text("Bersihkan Cache", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = onCheckUpdate,
                                enabled = !uiState.isCheckingUpdate,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                if (uiState.isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentAmber
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mengecek...", color = TextPrimary)
                                } else {
                                    Text("Cek Rilis Stabil", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            // Section 4: Developer
            item {
                val developerGithubUrl = "https://github.com/muhammadnafiss"
                VaultSectionHeader(
                    title = "Pengembang",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(developerGithubUrl))
                                )
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Muhammad Nafis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "@muhammadnafiss • GitHub",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Buka GitHub Developer",
                        tint = AccentAmber,
                        modifier = Modifier.size(19.dp)
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentTrack: androidx.compose.ui.graphics.Color = AccentAmber,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AccentOnAmber,
                checkedTrackColor = accentTrack,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceContainerHigh
            )
        )
    }
}
