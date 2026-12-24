package com.mlskin.manager.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.mlskin.manager.data.InstalledSkinRecord
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.components.GlassConfirmDialog
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.EmeraldSuccess
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.IndigoSecondary
import com.mlskin.manager.ui.theme.OutlineSubtle
import com.mlskin.manager.ui.theme.SurfaceCard
import com.mlskin.manager.ui.theme.SurfaceElevated
import com.mlskin.manager.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    uiState: MainUiState,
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
            message = "File cadangan restore untuk \"${target.displayName}\" akan dihapus permanen untuk menghemat ruang. Skin tetap terpasang, tetapi tidak bisa di-restore ke file asli dari aplikasi ini.",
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
            message = "Semua file backup (${formatBytes(uiState.backupSizeBytes)}) akan dihapus permanen. Semua skin tetap terpasang, tetapi file asli tidak bisa di-restore lagi dari aplikasi ini.",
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
            title = "Restore / Hapus Script?",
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
            message = "Semua ${uiState.history.size} script terpasang akan dikembalikan ke file asli MLBB secara berurutan (dari yang terbaru ke terlama).",
            confirmText = "Restore Semua",
            onDismiss = { showRestoreAllDialog = false },
            onConfirm = {
                showRestoreAllDialog = false
                onRestoreAll()
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Script Terpasang",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.history.size} skin • Backup: ${formatBytes(uiState.backupSizeBytes)}",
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
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteForever,
                                    contentDescription = "Hapus Semua Backup",
                                    tint = GoldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showRestoreAllDialog = true },
                            enabled = !uiState.isRestoring && !uiState.isInstalling,
                            border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Restore Semua",
                                color = CrimsonError,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (uiState.isRestoring) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = GoldPrimary
                        )
                        Text(
                            text = uiState.restoreProgressText ?: "Sedang me-restore...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }

        if (uiState.history.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Belum ada script terpasang",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Script yang kamu pasang lewat tab Pasang akan muncul di sini lengkap dengan daftar file & opsi 1-tap Restore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(uiState.history, key = { it.id }) { record ->
                InstalledSkinCard(
                    record = record,
                    enabled = !uiState.isRestoring && !uiState.isInstalling,
                    onRestoreClick = { skinToRestore = record },
                    onDeleteBackupClick = { skinToDeleteBackup = record }
                )
            }
        }
    }
}

@Composable
private fun InstalledSkinCard(
    record: InstalledSkinRecord,
    enabled: Boolean,
    onRestoreClick: () -> Unit,
    onDeleteBackupClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${formatDate(record.installedAtMillis)} • ${record.totalFiles} file (${formatBytes(record.totalBytes)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Lihat detail file",
                    tint = TextSecondary
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (record.hasBackup) EmeraldSuccess.copy(alpha = 0.16f) else IndigoSecondary.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = null,
                            tint = if (record.hasBackup) EmeraldSuccess else IndigoSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (record.hasBackup) "Backup Asli Tersimpan" else "File Baru / Tanpa Backup",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (record.hasBackup) EmeraldSuccess else IndigoSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (record.hasBackup) {
                        IconButton(
                            onClick = onDeleteBackupClick,
                            enabled = enabled,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = "Hapus file backup",
                                tint = GoldPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRestoreClick,
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestoreFromTrash,
                            contentDescription = null,
                            tint = CrimsonError,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Restore", style = MaterialTheme.typography.labelMedium, color = CrimsonError)
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = OutlineSubtle)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Struktur: ${record.detectedRootLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPrimary
                    )
                    Spacer(Modifier.height(6.dp))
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
                            color = IndigoSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDate(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.2f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
