package com.mlskin.manager.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import com.mlskin.manager.data.RootCheckResult
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.EmeraldSuccess
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.IndigoSecondary
import com.mlskin.manager.ui.theme.OutlineSubtle
import com.mlskin.manager.ui.theme.SurfaceCard
import com.mlskin.manager.ui.theme.SurfaceElevated
import com.mlskin.manager.ui.theme.TextSecondary

@Composable
fun InstallScreen(
    uiState: MainUiState,
    onRefreshRoot: () -> Unit,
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Script Installer",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Auto-extract ZIP & salin langsung ke assets MLBB via Root",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            RootStatusCard(
                rootStatus = uiState.rootStatus,
                isChecking = uiState.isCheckingRoot,
                targetPath = uiState.settings.targetAssetsPath,
                onRefresh = onRefreshRoot
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderZip,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pilih File Script Skin (.zip)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Bisa pilih 1 atau banyak file ZIP sekaligus untuk dipasang berurutan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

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
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.queue.isEmpty()) "Pilih File ZIP Skin" else "Tambah File ZIP Lagi",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (uiState.queue.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Antrean Pasang (${uiState.queue.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = onClearQueue,
                        enabled = !uiState.isInstalling,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Bersihkan")
                    }
                }
            }

            items(uiState.queue, key = { it.id }) { item ->
                QueueItemCard(
                    item = item,
                    canRemove = !uiState.isInstalling,
                    onRemove = { onRemoveQueueItem(item.id) }
                )
            }

            item {
                FilledTonalButton(
                    onClick = onStartInstall,
                    enabled = !uiState.isInstalling && pendingCount > 0 && uiState.rootStatus?.isRooted == true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = EmeraldSuccess,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (uiState.isInstalling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Sedang Memasang...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pendingCount > 0) "Install Semua ($pendingCount ZIP)" else "Semua Sudah Terpasang",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Fitur Otomatis Aktif",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = IndigoSecondary
                        )
                        Text(
                            text = "• Smart-Detect: Otomatis mencari folder Art, Audio, UI, Document, atau assets di dalam ZIP meski terbungkus folder ekstra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "• Auto-Backup: ${if (uiState.settings.autoBackup) "Aktif" else "Nonaktif"} — file asli MLBB yang tertimpa otomatis dicadangkan agar bisa di-restore 1 klik.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "• Batch Root Copy: Semua file disalin dalam sekali eksekusi root tanpa perlu bolak-balik file manager.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onLaunchMlbb,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Buka MLBB")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RootStatusCard(
    rootStatus: RootCheckResult?,
    isChecking: Boolean,
    targetPath: String,
    onRefresh: () -> Unit
) {
    val isReady = rootStatus?.isRooted == true && rootStatus.targetExists
    val accentColor = when {
        isChecking -> IndigoSecondary
        isReady -> EmeraldSuccess
        rootStatus?.isRooted == true -> GoldPrimary
        else -> CrimsonError
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = IndigoSecondary
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                isReady -> Icons.Rounded.Security
                                rootStatus?.isRooted == true -> Icons.Rounded.Warning
                                else -> Icons.Rounded.Error
                            },
                            contentDescription = null,
                            tint = accentColor
                        )
                    }
                    Column {
                        Text(
                            text = when {
                                isChecking -> "Memeriksa akses root..."
                                isReady -> "Root Aktif & Folder MLBB Siap"
                                rootStatus?.isRooted == true -> "Root Aktif, Folder MLBB Belum Ditemukan"
                                else -> "Akses Root Tidak Terdeteksi"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        if (!isChecking && rootStatus != null) {
                            Text(
                                text = if (rootStatus.isRooted) {
                                    rootStatus.suVersion
                                } else {
                                    rootStatus.errorMessage ?: "Izinkan akses root di Magisk/KernelSU"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(onClick = onRefresh, enabled = !isChecking) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Cek Ulang",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Target: $targetPath",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: QueueItem,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    val isWorking = item.status == QueueItemStatus.EXTRACTING ||
        item.status == QueueItemStatus.BACKING_UP ||
        item.status == QueueItemStatus.INSTALLING

    val statusColor = when (item.status) {
        QueueItemStatus.PENDING -> TextSecondary
        QueueItemStatus.EXTRACTING, QueueItemStatus.BACKING_UP, QueueItemStatus.INSTALLING -> IndigoSecondary
        QueueItemStatus.SUCCESS -> EmeraldSuccess
        QueueItemStatus.FAILED -> CrimsonError
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isWorking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = IndigoSecondary
                )
            } else {
                Icon(
                    imageVector = when (item.status) {
                        QueueItemStatus.SUCCESS -> Icons.Rounded.CheckCircle
                        QueueItemStatus.FAILED -> Icons.Rounded.Error
                        else -> Icons.Rounded.FolderZip
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.detectedStructure != null) {
                    Text(
                        text = "${item.detectedStructure} • ${item.fileCount} file",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary
                    )
                }
                if (item.conflictingSkins.isNotEmpty() && item.status != QueueItemStatus.SUCCESS) {
                    Text(
                        text = "Konflik file dengan: ${item.conflictingSkins.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = item.message ?: when (item.status) {
                        QueueItemStatus.PENDING -> "Siap dipasang"
                        QueueItemStatus.EXTRACTING -> "Mengekstrak..."
                        QueueItemStatus.BACKING_UP -> "Mem-backup file asli..."
                        QueueItemStatus.INSTALLING -> "Menyalin ke MLBB..."
                        QueueItemStatus.SUCCESS -> "Berhasil dipasang"
                        QueueItemStatus.FAILED -> "Gagal dipasang"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canRemove) {
                IconButton(onClick = onRemove) {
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
}
