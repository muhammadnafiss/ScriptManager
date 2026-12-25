package com.mlskin.manager.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Plagiarism
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mlskin.manager.data.LocalSkinRecipe
import com.mlskin.manager.data.ZipInspectionReport
import com.mlskin.manager.ui.MainUiState
import com.mlskin.manager.ui.components.AssetLayerProvenanceRow
import com.mlskin.manager.ui.components.ProvenancePill
import com.mlskin.manager.ui.components.VaultSectionHeader
import com.mlskin.manager.ui.components.formatVaultBytes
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
fun LocalGeneratorPane(
    uiState: MainUiState,
    onScanLocalMlbb: () -> Unit,
    onInspectZipUri: (Uri) -> Unit,
    onSearchChange: (String) -> Unit,
    onSaveRecipe: (LocalSkinRecipe) -> Unit,
    onDeleteSavedRecipe: (String) -> Unit,
    onInstallRecipe: (LocalSkinRecipe) -> Unit,
    onDismissInspectionReport: () -> Unit
) {
    val zipInspectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectZipUri(uri)
        }
    }

    val query = uiState.localSearchQuery.trim().lowercase()
    val filteredSaved = if (query.isEmpty()) {
        uiState.savedRecipes
    } else {
        uiState.savedRecipes.filter {
            it.displayName.lowercase().contains(query) || it.heroName.lowercase().contains(query)
        }
    }
    val savedIds = uiState.savedRecipes.map { it.id }.toHashSet()
    val filteredScanned = if (query.isEmpty()) {
        uiState.scannedRecipes
    } else {
        uiState.scannedRecipes.filter {
            it.displayName.lowercase().contains(query) || it.heroName.lowercase().contains(query)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCanvas),
        contentPadding = PaddingValues(bottom = 96.dp)
    ) {
        // Action Workbench Band
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceShell)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Rakit Skin Langsung dari Data MLBB di HP",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "0 MB kuota dan selalu mengikuti patch terbaru MLBB karena menyalin aset Art & Audio asli yang sudah terunduh di perangkat Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onScanLocalMlbb,
                        enabled = !uiState.isScanningLocal && !uiState.isInstalling,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentAmber,
                            contentColor = AccentOnAmber
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        if (uiState.isScanningLocal) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AccentOnAmber
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Memindai...", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        } else {
                            Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pindai MLBB", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            zipInspectLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream"
                                )
                            )
                        },
                        enabled = !uiState.isInspectingZip && !uiState.isInstalling,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        if (uiState.isInspectingZip) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AccentViolet
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Mencocokkan...", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        } else {
                            Icon(
                                Icons.Rounded.Plagiarism,
                                contentDescription = null,
                                tint = AccentViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "ZIP → Resep",
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = BorderHairline)
        }

        // Inspection Report Banner (if user just inspected a ZIP)
        val report = uiState.lastInspectionReport
        if (report != null) {
            item {
                InspectionReportStrip(
                    report = report,
                    onDismiss = onDismissInspectionReport,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Search bar when recipes are present
        if (uiState.savedRecipes.isNotEmpty() || uiState.scannedRecipes.isNotEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.localSearchQuery.isNotEmpty()) AccentAmber.copy(alpha = 0.6f) else BorderHairline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = AccentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (uiState.localSearchQuery.isEmpty()) {
                                    Text(
                                        text = "Cari hero atau resep lokal...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                                BasicTextField(
                                    value = uiState.localSearchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                                    cursorBrush = SolidColor(AccentAmber),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (uiState.localSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchChange("") },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus pencarian",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: Saved Local Recipes
        if (filteredSaved.isNotEmpty()) {
            item {
                VaultSectionHeader(
                    title = "Resep Lokal Tersimpan",
                    trailingText = "${filteredSaved.size} resep • 0 MB",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            items(filteredSaved, key = { "saved_${it.id}" }) { recipe ->
                LocalRecipeRow(
                    recipe = recipe,
                    skipUiActive = uiState.settings.skipUiFolder,
                    isSaved = true,
                    isInstalling = uiState.isInstalling,
                    onInstall = { onInstallRecipe(recipe) },
                    onSecondaryAction = { onDeleteSavedRecipe(recipe.id) }
                )
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }
        }

        // Section 2: Scanned Device MLBB Variants
        if (filteredScanned.isNotEmpty()) {
            item {
                VaultSectionHeader(
                    title = "Varian Terdeteksi dari MLBB",
                    trailingText = "${filteredScanned.size} varian",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }

            items(filteredScanned, key = { "scan_${it.id}" }) { recipe ->
                val alreadySaved = recipe.id in savedIds
                LocalRecipeRow(
                    recipe = recipe,
                    skipUiActive = uiState.settings.skipUiFolder,
                    isSaved = false,
                    alreadyInSaved = alreadySaved,
                    isInstalling = uiState.isInstalling,
                    onInstall = { onInstallRecipe(recipe) },
                    onSecondaryAction = { if (!alreadySaved) onSaveRecipe(recipe) }
                )
                HorizontalDivider(thickness = 1.dp, color = BorderHairline)
            }
        }

        // Empty State
        if (uiState.savedRecipes.isEmpty() && uiState.scannedRecipes.isEmpty() && !uiState.isScanningLocal) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        tint = AccentAmber,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Belum Ada Resep Lokal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Ketuk 'Pindai MLBB' untuk mencari varian skin yang sudah terunduh di game, atau 'ZIP → Resep' untuk mengecek asal-usul file ZIP dari SFile dan menyimpannya jadi resep permanen bebas bug patch lama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun InspectionReportStrip(
    report: ZipInspectionReport,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SurfaceContainer,
        border = BorderStroke(1.dp, AccentViolet.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Hasil Inspeksi Hash: ${report.sourceFileName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup laporan",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProvenancePill(
                    text = "${report.matchedSwaps.size} Murni MLBB",
                    color = AccentJade
                )
                if (report.uiFilesCount > 0) {
                    ProvenancePill(
                        text = "${report.uiFilesCount} File UI",
                        color = AccentAmber
                    )
                }
                if (report.unmatchedFiles.isNotEmpty()) {
                    ProvenancePill(
                        text = "${report.unmatchedFiles.size} Custom/Beda Patch",
                        color = AccentCoral
                    )
                }
            }

            Text(
                text = when {
                    report.matchedSwaps.isNotEmpty() && report.unmatchedFiles.isEmpty() ->
                        "100% aset Art/Audio cocok dengan file resmi MLBB di HP Anda dan sudah disimpan ke Resep Lokal."
                    report.matchedSwaps.isNotEmpty() ->
                        "${report.matchedSwaps.size} file cocok disimpan sebagai Resep Lokal; ${report.unmatchedFiles.size} file lainnya telah dimodifikasi header-nya atau berasal dari patch berbeda."
                    else ->
                        "Tidak ditemukan hash yang sama di folder MLBB Anda (kemungkinan skin custom modifikasi atau resource HD skin tersebut belum terunduh di game)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun LocalRecipeRow(
    recipe: LocalSkinRecipe,
    skipUiActive: Boolean,
    isSaved: Boolean,
    alreadyInSaved: Boolean = false,
    isInstalling: Boolean,
    onInstall: () -> Unit,
    onSecondaryAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCanvas)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HeroAvatar(title = "${recipe.heroName} ${recipe.displayName}", sizeDp = 44)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = recipe.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            AssetLayerProvenanceRow(
                summary = recipe.layerSummary,
                skipUiActive = skipUiActive
            )

            Text(
                text = "${recipe.originLabel} • ${recipe.swaps.size} file (${formatVaultBytes(recipe.totalBytes)})",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onSecondaryAction,
            enabled = if (isSaved) !isInstalling else (!alreadyInSaved && !isInstalling),
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Rounded.DeleteOutline else Icons.Rounded.BookmarkAdd,
                contentDescription = if (isSaved) "Hapus resep" else "Simpan resep",
                tint = when {
                    isSaved -> TextSecondary
                    alreadyInSaved -> AccentJade
                    else -> AccentAmber
                },
                modifier = Modifier.size(20.dp)
            )
        }

        FilledTonalButton(
            onClick = onInstall,
            enabled = !isInstalling,
            modifier = Modifier.height(38.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = AccentJade.copy(alpha = 0.18f),
                contentColor = AccentJade
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Pasang",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
