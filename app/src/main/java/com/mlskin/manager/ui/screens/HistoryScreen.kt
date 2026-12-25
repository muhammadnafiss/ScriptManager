package com.mlskin.manager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mlskin.manager.data.AssetLayerSummary
import com.mlskin.manager.data.InstalledSkinRecord
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.components.GlassConfirmDialog
import com.mlskin.manager.ui.components.ProvenancePill
import com.mlskin.manager.ui.components.VaultTopBar
import com.mlskin.manager.ui.components.formatVaultBytes
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.AccentCoral
import com.mlskin.manager.ui.theme.AccentJade
import com.mlskin.manager.ui.theme.AccentViolet
import com.mlskin.manager.ui.theme.BgCanvas
import com.mlskin.manager.ui.theme.BorderHairline
import com.mlskin.manager.ui.theme.SurfaceContainer
import com.mlskin.manager.ui.theme.SurfaceShell
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onRefreshRoot: () -> Unit,
    onLaunchMlbb: () -> Unit,
    onRestoreSkin: (InstalledSkinRecord) -> Unit,
    onRestoreAll: () -> Unit,
    onDeleteBackup: (InstalledSkinRecord) -> Unit,
    onDeleteAllBackups: () -> Unit
) {
    var skinToRestore by remember { mutableStateOf<InstalledSkinRecord?>(null) }
    var showRestoreAllDialog by remember { mutableStateOf(false) }
    var skinToDeleteBackup by remember { mutableStateOf<InstalledSkinRecord?>(null) }
    var showDeleteAllBackupsDialog by remember { mutableStateOf(false) }

    val hasAnyBackup = uiState.history.any { it.hasBackup } || uiState.backupSizeBytes > 0L

    if (skinToDeleteBackup != null) {
        val target = skinToDeleteBackup!!
        GlassConfirmDialog(
            title = "Hapus File Backup?",
            message = "File cadangan restore untuk \"${target.displayName}\" akan dihapus permanen untuk menghemat ruang. Skin tetap aktif, tetapi tidak bisa di-restore ke file asli dari aplikasi ini.",
            confirmText = "Hapus Backup",
            onDismiss = { skinToDeleteBackup = null },
            onConfirm = {
                skinToDeleteBackup = null
                onDeleteBackup(target)
            }
        )
    }

    if (showDeleteAllBackupsDialog) {
        GlassConfirmDialog(
            title = "Hapus Semua File Backup?",
            message = "Semua file backup (${formatBytes(uiState.backupSizeBytes)}) akan dihapus permanen. Semua skin tetap aktif, tetapi file asli tidak bisa di-restore lagi dari aplikasi ini.",
            confirmText = "Hapus Semua",
            onDismiss = { showDeleteAllBackupsDialog = false },
            onConfirm = {
                showDeleteAllBackupsDialog = false
                onDeleteAllBackups()
            }
        )
    }

    if (skinToRestore != null) {
        val target = skinToRestore!!
        GlassConfirmDialog(
            title = "Restore Script Ini?",
            message = "File asli untuk \"${target.displayName}\" akan dikembalikan dari backup, dan file tambahan baru akan dihapus dari assets MLBB.",
            confirmText = "Restore",
            onDismiss = { skinToRestore = null },
            onConfirm = {
                skinToRestore = null
                onRestoreSkin(target)
            }
        )
    }

    if (showRestoreAllDialog) {
        GlassConfirmDialog(
            title = "Restore Semua Script?",
            message = "Semua ${uiState.history.size} script aktif akan dikembalikan ke file asli MLBB secara berurutan (dari yang terbaru ke terlama).",
            confirmText = "Restore Semua",
            onDismiss = { showRestoreAllDialog = false },
            onConfirm = {
                showRestoreAllDialog = false
                onRestoreAll()
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCanvas)
    ) {
        VaultTopBar(
            title = "Koleksi Terpasang",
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
            // Summary & Bulk Action Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceShell)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.history.size} Script Aktif",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Ruang backup privat: ${formatBytes(uiState.backupSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (uiState.history.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (hasAnyBackup) {
                                IconButton(
                                    onClick = { showDeleteAllBackupsDialog = true },
                                    enabled = !uiState.isRestoring && !uiState.isInstalling,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteForever,
                                        contentDescription = "Hapus Semua Backup",
                                        tint = AccentAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { showRestoreAllDialog = true },
                                enabled = !uiState.isRestoring && !uiState.isInstalling,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AccentCoral.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Restore,
                                    contentDescription = null,
                                    tint = AccentCoral,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Restore Semua",
                                    color = AccentCoral,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            if (uiState.isRestoring) {
                item {
                    Surface(
                        color = SurfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AccentAmber
                            )
                            Text(
                                text = uiState.restoreProgressText ?: "Sedang memulihkan file asli...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = BorderHairline)
                }
            }

            if (uiState.history.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Belum Ada Script Terpasang",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Script ZIP maupun Resep Lokal MLBB yang aktif akan tercatat di sini lengkap dengan rincian lapisan file dan tombol 1-tap Restore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(uiState.history, key = { it.id }) { record ->
                    InstalledSkinRow(
                        record = record,
                        enabled = !uiState.isRestoring && !uiState.isInstalling,
                        onRestoreClick = { skinToRestore = record },
                        onDeleteBackupClick = { skinToDeleteBackup = record }
                    )
                    HorizontalDivider(thickness = 1.dp, color = BorderHairline)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledSkinRow(
    record: InstalledSkinRecord,
    enabled: Boolean,
    onRestoreClick: () -> Unit,
    onDeleteBackupClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val layerSummary = remember(record.id, record.files.size) {
        AssetLayerSummary.fromPaths(record.files.map { it.relativePath })
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCanvas)
            .clickable { expanded = !expanded }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroAvatar(title = record.displayName, sizeDp = 44)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = record.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatDate(record.installedAtMillis)} • ${record.totalFiles} file (${formatBytes(record.totalBytes)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Rincian file",
                tint = TextSecondary
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProvenancePill(
                    text = if (record.isLocalRecipe) "MURNI LOKAL" else "ARSIP ZIP",
                    color = if (record.isLocalRecipe) AccentJade else AccentViolet
                )
                ProvenancePill(
                    text = if (record.hasBackup) "BACKUP AMAN" else "TANPA BACKUP",
                    color = if (record.hasBackup) AccentJade else TextSecondary
                )
                if (layerSummary.artCount > 0) {
                    ProvenancePill(text = "ART ${layerSummary.artCount}", color = AccentAmber)
                }
                if (layerSummary.audioCount > 0) {
                    ProvenancePill(text = "SFX ${layerSummary.audioCount}", color = AccentViolet)
                }
                if (record.skippedUiFiles > 0) {
                    ProvenancePill(text = "UI DILEWATI", color = AccentJade)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (record.hasBackup) {
                    IconButton(
                        onClick = onDeleteBackupClick,
                        enabled = enabled,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = "Hapus file backup",
                            tint = AccentAmber,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRestoreClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, AccentCoral.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = null,
                        tint = AccentCoral,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Restore", style = MaterialTheme.typography.labelMedium, color = AccentCoral)
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .background(SurfaceContainer, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Sumber: ${record.detectedRootLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentAmber
                )
                Spacer(Modifier.height(2.dp))
                record.files.take(25).forEach { entry ->
                    val tag = if (entry.existedBefore) "[Timpa]" else "[Baru]"
                    Text(
                        text = "$tag ${entry.relativePath}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (record.files.size > 25) {
                    Text(
                        text = "...dan ${record.files.size - 25} file lainnya",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentViolet,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

private fun formatDate(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}

internal fun formatBytes(bytes: Long): String = formatVaultBytes(bytes)
