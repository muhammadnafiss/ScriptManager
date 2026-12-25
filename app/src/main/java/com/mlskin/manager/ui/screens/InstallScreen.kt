package com.mlskin.manager.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mlskin.manager.data.QueueItem
import com.mlskin.manager.data.QueueItemStatus
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.components.AssetLayerProvenanceRow
import com.mlskin.manager.ui.components.UiSafetyToggleBanner
import com.mlskin.manager.ui.components.VaultSectionHeader
import com.mlskin.manager.ui.components.VaultTopBar
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.AccentCoral
import com.mlskin.manager.ui.theme.AccentJade
import com.mlskin.manager.ui.theme.AccentOnAmber
import com.mlskin.manager.ui.theme.AccentViolet
import com.mlskin.manager.ui.theme.BgCanvas
import com.mlskin.manager.ui.theme.BorderHairline
import com.mlskin.manager.ui.theme.SurfaceContainer
import com.mlskin.manager.ui.theme.SurfaceShell
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary

@Composable
fun InstallScreen(
    uiState: MainUiState,
    onRefreshRoot: () -> Unit,
    onToggleSkipUi: (Boolean) -> Unit,
    onAddZips: (List<Uri>) -> Unit,
    onRemoveQueueItem: (String) -> Unit,
    onClearQueue: () -> Unit,
    onStartInstall: () -> Unit,
    onLaunchMlbb: () -> Unit
) {
    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddZips(uris)
        }
    }

    val pendingCount = uiState.queue.count {
        it.status == QueueItemStatus.PENDING || it.status == QueueItemStatus.FAILED
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCanvas)
    ) {
        VaultTopBar(
            title = "Pasang Script",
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
            // Workbench: Target Path + UI Protection + Add ZIP Button
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UiSafetyToggleBanner(
                        skipUiFolder = uiState.settings.skipUiFolder,
                        onToggle = onToggleSkipUi
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                zipPickerLauncher.launch(
                                    arrayOf(
                                        "application/zip",
                                        "application/x-zip-compressed",
                                        "application/octet-stream"
                                    )
                                )
                            },
                            enabled = !uiState.isInstalling,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentAmber,
                                contentColor = AccentOnAmber
                            )
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.queue.isEmpty()) "Pilih File ZIP Skin" else "Tambah ZIP Lagi",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (uiState.queue.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearQueue,
                                enabled = !uiState.isInstalling,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Bersihkan Antrean",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Bersihkan", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Text(
                        text = "Target: ${uiState.settings.targetAssetsPath}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            if (uiState.queue.isNotEmpty()) {
                item {
                    VaultSectionHeader(
                        title = "Manifest Antrean",
                        trailingText = "${uiState.queue.size} paket",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    HorizontalDivider(thickness = 1.dp, color = BorderHairline)
                }

                items(uiState.queue, key = { it.id }) { item ->
                    QueueManifestRow(
                        item = item,
                        skipUiActive = uiState.settings.skipUiFolder,
                        canRemove = !uiState.isInstalling,
                        onRemove = { onRemoveQueueItem(item.id) }
                    )
                    HorizontalDivider(thickness = 1.dp, color = BorderHairline)
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                    ) {
                        Button(
                            onClick = onStartInstall,
                            enabled = !uiState.isInstalling && pendingCount > 0 && uiState.rootStatus?.isRooted == true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentJade,
                                contentColor = AccentOnAmber
                            )
                        ) {
                            if (uiState.isInstalling) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentOnAmber
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Sedang Memasang ke MLBB...",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (pendingCount > 0) {
                                        "Pasang Sekarang ($pendingCount Paket)"
                                    } else {
                                        "Semua Paket Sudah Terpasang"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Antrean Pasang Kosong",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Pilih satu atau beberapa file .zip dari penyimpanan HP, atau kirim langsung dari tab Sumber Script. Struktur folder assets akan terdeteksi otomatis dan file asli dicadangkan sebelum ditimpa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueManifestRow(
    item: QueueItem,
    skipUiActive: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    val isWorking = item.status == QueueItemStatus.EXTRACTING ||
        item.status == QueueItemStatus.BACKING_UP ||
        item.status == QueueItemStatus.INSTALLING

    val statusColor = when (item.status) {
        QueueItemStatus.PENDING -> TextSecondary
        QueueItemStatus.EXTRACTING, QueueItemStatus.BACKING_UP, QueueItemStatus.INSTALLING -> AccentViolet
        QueueItemStatus.SUCCESS -> AccentJade
        QueueItemStatus.FAILED -> AccentCoral
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCanvas)
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeroAvatar(title = item.fileName, sizeDp = 44)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.fileName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val summary = item.layerSummary
            if (summary != null && summary.totalCount > 0) {
                AssetLayerProvenanceRow(
                    summary = summary,
                    skipUiActive = skipUiActive
                )
            }

            if (item.conflictingSkins.isNotEmpty() && item.status != QueueItemStatus.SUCCESS) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AccentAmber.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Menimpa: ${item.conflictingSkins.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentAmber,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.75.dp,
                        color = AccentViolet
                    )
                } else if (item.status == QueueItemStatus.SUCCESS || item.status == QueueItemStatus.FAILED) {
                    Icon(
                        imageVector = if (item.status == QueueItemStatus.SUCCESS) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.Error
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = item.message ?: when (item.status) {
                        QueueItemStatus.PENDING -> "Siap dipasang"
                        QueueItemStatus.EXTRACTING -> "Mengekstrak arsip..."
                        QueueItemStatus.BACKING_UP -> "Mem-backup file asli..."
                        QueueItemStatus.INSTALLING -> "Menyalin ke assets MLBB..."
                        QueueItemStatus.SUCCESS -> "Berhasil dipasang"
                        QueueItemStatus.FAILED -> "Gagal dipasang"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (canRemove) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus dari antrean",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
