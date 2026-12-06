package com.mlskin.manager.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mlskin.manager.data.ActiveDownload
import com.mlskin.manager.data.DownloadedScript
import com.mlskin.manager.data.HeroIconRepository
import com.mlskin.manager.data.SFileDetail
import com.mlskin.manager.data.SFileItem
import com.mlskin.manager.data.SFileRepository
import com.mlskin.manager.data.SFileSource
import com.mlskin.manager.data.SortOption
import com.mlskin.manager.ui.CatalogSubTab
import com.mlskin.manager.ui.SFileUiState
import com.mlskin.manager.ui.SFileViewModel
import com.mlskin.manager.ui.theme.AccentAmber
import com.mlskin.manager.ui.theme.EmeraldSuccess
import com.mlskin.manager.ui.theme.BgObsidian
import com.mlskin.manager.ui.theme.OutlineSubtle
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.GoldOnPrimary
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.PrimaryBlue
import com.mlskin.manager.ui.theme.PrimaryCyan
import com.mlskin.manager.ui.theme.SurfaceCard
import com.mlskin.manager.ui.theme.SurfaceElevated
import com.mlskin.manager.ui.theme.TextPrimary
import com.mlskin.manager.ui.theme.TextSecondary
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_TAGS = listOf(
    "Starlight",
    "Collector",
    "Legend",
    "Epic",
    "Special",
    "Neobeast",
    "KOF",
    "Aspirants",
    "Exorcist",
    "Zenith",
    "MPL"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(viewModel: SFileViewModel, onInstallDownloadedScript: (DownloadedScript) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    var showAddSourceDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
    ) {
        // Top 3-way sub-tab bar for Katalog: Jelajah | Sumber | Unduhan
        Surface(
            color = SurfaceCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BgObsidian)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val subTabs = listOf(
                    CatalogSubTab.BROWSE to "Jelajah",
                    CatalogSubTab.SOURCES to "Sumber (${state.sources.size})",
                    CatalogSubTab.DOWNLOADS to if (state.activeDownloads.isNotEmpty()) {
                        "Unduhan (${state.activeDownloads.size}↓)"
                    } else {
                        "Unduhan (${state.downloadedScripts.size})"
                    }
                )
                subTabs.forEach { (tab, label) ->
                    val selected = state.activeTab == tab
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.selectTab(tab) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) PrimaryBlue else Color.Transparent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)

        Box(modifier = Modifier.weight(1f)) {
            when (state.activeTab) {
                CatalogSubTab.BROWSE -> BrowseTab(
                    state = state,
                    onSearchChange = viewModel::onSearchQueryChange,
                    onTagSelect = viewModel::onQuickTagSelect,
                    onSourceFilterSelect = viewModel::selectSourceFilter,
                    onSortSelect = viewModel::selectSortOption,
                    onEnrichDates = viewModel::enrichVisibleDatesNow,
                    onQuickUpdate = viewModel::startQuickUpdate,
                    onFullSync = viewModel::startFullSync,
                    onStopSync = viewModel::stopSync,
                    onLoadPage = viewModel::loadPage,
                    onItemClick = viewModel::openFileDetail,
                    onDirectDownload = viewModel::openInAppDownloader,
                    onClearBanner = viewModel::clearBanner
                )

                CatalogSubTab.SOURCES -> SourcesTab(
                    sources = state.sources,
                    selectedFilterId = state.selectedSourceFilter,
                    onSelectFilter = viewModel::selectSourceFilter,
                    onDeleteSource = viewModel::deleteSource,
                    onOpenAddDialog = { showAddSourceDialog = true }
                )

                CatalogSubTab.DOWNLOADS -> DownloadsTab(
                    activeDownloads = state.activeDownloads,
                    downloads = state.downloadedScripts,
                    onRefresh = viewModel::refreshDownloads,
                    onCancelDownload = viewModel::cancelDownload,
                    onInstallScript = onInstallDownloadedScript
                )
            }
        }
    }

    // File Detail Bottom Sheet
    val detailItem = state.detailItem
    if (detailItem != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissFileDetail,
            sheetState = sheetState,
            containerColor = SurfaceCard,
            contentColor = TextPrimary
        ) {
            FileDetailSheetContent(
                item = detailItem,
                detail = state.detailData,
                isLoading = state.isLoadingDetail,
                error = state.detailError,
                onRetry = { viewModel.openFileDetail(detailItem) },
                onDownloadClick = { viewModel.openInAppDownloader(detailItem) }
            )
        }
    }

    // In-App WebView Downloader Dialog
    val downloadItem = state.downloadWebViewItem
    if (downloadItem != null) {
        WebViewDownloadDialog(
            item = downloadItem,
            onDismiss = viewModel::dismissInAppDownloader,
            onStartDirectDownload = viewModel::startDirectDownload
        )
    }

    // Add SFile Source Dialog
    if (showAddSourceDialog) {
        AddSourceDialog(
            onDismiss = { showAddSourceDialog = false },
            onAdd = { url, name ->
                val error = viewModel.addSource(url, name)
                if (error == null) {
                    showAddSourceDialog = false
                }
                error
            }
        )
    }
}

@Composable
private fun BrowseTab(
    state: SFileUiState,
    onSearchChange: (String) -> Unit,
    onTagSelect: (String?) -> Unit,
    onSourceFilterSelect: (String) -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onEnrichDates: () -> Unit,
    onQuickUpdate: () -> Unit,
    onFullSync: () -> Unit,
    onStopSync: () -> Unit,
    onLoadPage: (Int) -> Unit,
    onItemClick: (SFileItem) -> Unit,
    onDirectDownload: (SFileItem) -> Unit,
    onClearBanner: () -> Unit
) {
    val displayed = state.displayedItems
    val headerTitle = if (state.isAllSourcesMode) {
        "Semua Sumber (${state.sources.size})"
    } else {
        state.activeSource?.name ?: "SFile Script Downloader"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val totalStr = formatNumber(maxOf(state.totalFilesRemote, state.mergedItems.size))
                    val indexedStr = formatNumber(displayed.size)
                    Text(
                        text = "Ditampilkan: $indexedStr / $totalStr file (${state.indexedPages}/${state.totalPages} hal)",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    IconButton(
                        onClick = { if (state.isSyncing) onStopSync() else onQuickUpdate() },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isSyncing) Icons.Rounded.Stop else Icons.Rounded.Refresh,
                            contentDescription = if (state.isSyncing) "Hentikan Sync" else "Update Terbaru",
                            tint = if (state.isSyncing) CrimsonError else PrimaryCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        "Cari script di semua sumber...",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = PrimaryCyan)
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryCyan,
                    unfocusedBorderColor = OutlineSubtle,
                    focusedContainerColor = BgObsidian,
                    unfocusedContainerColor = BgObsidian,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )

            // Source Filter Chips (when multiple sources exist)
            if (state.sources.size > 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.isAllSourcesMode,
                        onClick = { onSourceFilterSelect(SFileRepository.ALL_SOURCES_ID) },
                        label = { Text("Semua (${state.sources.size})", fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldSuccess.copy(alpha = 0.2f),
                            selectedLabelColor = EmeraldSuccess,
                            containerColor = SurfaceElevated,
                            labelColor = TextSecondary
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (state.isAllSourcesMode) EmeraldSuccess else OutlineSubtle
                        )
                    )
                    state.sources.forEach { src ->
                        val selected = state.selectedSourceFilter == src.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSourceFilterSelect(src.id) },
                            label = {
                                Text(
                                    src.name.substringBefore(" (").take(18),
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSuccess.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldSuccess,
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (selected) EmeraldSuccess else OutlineSubtle
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Symmetrical 4-Column Segmented Sort Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = BgObsidian,
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sortLabels = listOf(
                        SortOption.NEWEST to "Terbaru",
                        SortOption.OLDEST to "Terlama",
                        SortOption.NAME_ASC to "A–Z",
                        SortOption.NAME_DESC to "Z–A"
                    )
                    sortLabels.forEach { (option, shortLabel) ->
                        val selected = state.sortOption == option
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSortSelect(option) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) PrimaryBlue else Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = shortLabel,
                                    color = if (selected) Color.White else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUICK_TAGS.forEach { tag ->
                    val selected = state.selectedTag == tag
                    FilterChip(
                        selected = selected,
                        onClick = { onTagSelect(tag) },
                        label = { Text(tag, fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryCyan,
                            containerColor = SurfaceElevated,
                            labelColor = TextSecondary
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) PrimaryCyan else OutlineSubtle
                        )
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)

        // Sync Banner / Progress
        if (state.isSyncing && state.syncProgress != null) {
            val prog = state.syncProgress
            val fraction = if (prog.totalPages > 0) {
                (prog.completedPages.toFloat() / prog.totalPages.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Surface(
                color = PrimaryBlue.copy(alpha = 0.18f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = prog.message,
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onStopSync,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Stop", color = CrimsonError, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PrimaryCyan,
                        trackColor = SurfaceElevated
                    )
                }
            }
        } else if (state.totalPages > 1 && state.indexedPages < state.totalPages) {
            Surface(
                color = SurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Indeks belum lengkap (${state.indexedPages}/${state.totalPages} hal)",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Sync semua halaman agar pencarian mencakup seluruh ${formatNumber(state.totalFilesRemote)} file.",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onFullSync,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync Semua", fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }

        // Status / Error Banner
        val bannerText = state.errorMessage ?: state.statusBanner
        val isError = state.errorMessage != null
        if (bannerText != null) {
            Surface(
                color = if (isError) CrimsonError.copy(alpha = 0.16f) else EmeraldSuccess.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = bannerText,
                        color = if (isError) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearBanner, modifier = Modifier.size(24.dp)) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Tutup",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Results count row when searching
        if (state.searchQuery.isNotBlank() || state.selectedTag != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Ditemukan ${formatNumber(displayed.size)} file",
                    color = PrimaryCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (state.selectedTag != null) {
                    Text(
                        text = "Filter: ${state.selectedTag}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Table Column Header Bar (aligned pixel-for-pixel with FileItemCard columns)
        Surface(
            color = SurfaceElevated.copy(alpha = 0.75f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "NAMA SCRIPT & SUMBER",
                    color = TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .width(78.dp)
                        .clickable(onClick = onEnrichDates),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (state.isEnrichingDates) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(10.dp),
                            strokeWidth = 1.5.dp,
                            color = PrimaryCyan
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "TGL UPLOAD",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier.width(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "UNDUH",
                        color = TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Main File List
        Box(modifier = Modifier.weight(1f)) {
            if (state.isLoadingPage && displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PrimaryCyan)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Memuat daftar script...", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            } else if (displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (state.searchQuery.isNotBlank() || state.selectedTag != null) {
                                "Tidak ada file cocok di indeks lokal."
                            } else {
                                "Belum ada daftar file."
                            },
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (state.indexedPages < state.totalPages && (state.searchQuery.isNotBlank() || state.selectedTag != null)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ketuk 'Sync Semua' di atas untuk mencari di seluruh ${state.totalPages} halaman.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = displayed, key = { "${it.sourceId}_${it.id}" }) { item ->
                        FileItemCard(
                            item = item,
                            showSourceBadge = state.sources.size > 1 || state.isAllSourcesMode,
                            onClick = { onItemClick(item) },
                            onDownloadClick = { onDirectDownload(item) }
                        )
                    }

                    // Show pagination controls when browsing a single source without search
                    if (!state.isAllSourcesMode && state.searchQuery.isBlank() && state.selectedTag == null && state.totalPages > 1) {
                        item(key = "pagination_bar") {
                            PaginationBar(
                                currentPage = state.currentPage,
                                totalPages = state.totalPages,
                                isLoading = state.isLoadingPage,
                                onPageSelected = onLoadPage
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroAvatar(
    title: String,
    sizeDp: Int = 40
) {
    val context = LocalContext.current
    val heroMatch = remember(title) { HeroIconRepository.matchHero(context, title) }
    var bitmap by remember(heroMatch?.heroName) {
        mutableStateOf<ImageBitmap?>(
            heroMatch?.let { HeroIconRepository.getCachedBitmap(it.heroName) }
        )
    }

    LaunchedEffect(heroMatch?.heroName) {
        if (heroMatch != null && bitmap == null) {
            bitmap = HeroIconRepository.loadHeroIcon(context, heroMatch)
        }
    }

    Surface(
        modifier = Modifier.size(sizeDp.dp),
        shape = RoundedCornerShape(10.dp),
        color = PrimaryBlue.copy(alpha = 0.2f),
        border = BorderStroke(
            width = 1.dp,
            color = if (bitmap != null) PrimaryCyan.copy(alpha = 0.45f) else OutlineSubtle
        )
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = heroMatch?.heroName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.FolderZip,
                    contentDescription = null,
                    tint = PrimaryCyan,
                    modifier = Modifier.size((sizeDp * 0.52f).dp)
                )
            }
        }
    }
}

@Composable
private fun FileItemCard(
    item: SFileItem,
    showSourceBadge: Boolean,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeroAvatar(title = item.title, sizeDp = 40)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.size,
                        color = PrimaryCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (showSourceBadge && item.sourceName.isNotBlank()) {
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.sourceName.substringBefore("'s").substringBefore(" (").take(14),
                                color = TextSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Upload Date Column
            Column(
                modifier = Modifier.width(78.dp),
                horizontalAlignment = Alignment.End
            ) {
                if (!item.uploadDate.isNullOrBlank()) {
                    val ageDays = if (item.uploadTimestamp > 0L) {
                        ((System.currentTimeMillis() - item.uploadTimestamp) / 86_400_000L).coerceAtLeast(0L)
                    } else 999L
                    val badgeColor = when {
                        ageDays <= 30L -> EmeraldSuccess
                        ageDays <= 180L -> AccentAmber
                        else -> TextSecondary
                    }
                    Text(
                        text = formatShortIsoDate(item.uploadDate),
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            ageDays <= 7L -> "Baru"
                            ageDays <= 30L -> "< 1 bln"
                            else -> "Hal. ${item.page}"
                        },
                        color = badgeColor.copy(alpha = 0.8f),
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                } else {
                    Text(
                        text = "Hal. ${item.page}",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (item.page <= 2) "Terbaru" else "Indeks",
                        color = TextSecondary.copy(alpha = 0.7f),
                        fontSize = 9.sp
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDownloadClick),
                color = PrimaryBlue,
                shape = CircleShape
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    isLoading: Boolean,
    onPageSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = { onPageSelected(currentPage - 1) },
            enabled = currentPage > 1 && !isLoading,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, OutlineSubtle)
        ) {
            Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Prev", fontSize = 12.sp)
        }

        Text(
            text = if (isLoading) "Memuat..." else "Halaman $currentPage / $totalPages",
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )

        OutlinedButton(
            onClick = { onPageSelected(currentPage + 1) },
            enabled = currentPage < totalPages && !isLoading,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, OutlineSubtle)
        ) {
            Text("Next", fontSize = 12.sp)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FileDetailSheetContent(
    item: SFileItem,
    detail: SFileDetail?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroAvatar(title = detail?.fileName ?: item.title, sizeDp = 50)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail?.fileName ?: item.title,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.url,
                    color = PrimaryCyan,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = PrimaryCyan)
                Text("Mengambil detail & isi arsip...", color = TextSecondary, fontSize = 13.sp)
            }
        } else if (error != null) {
            Text(error, color = CrimsonError, fontSize = 12.sp)
            TextButton(onClick = onRetry) {
                Text("Coba lagi", color = PrimaryCyan)
            }
        } else if (detail != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailRow("Ukuran", detail.size)
                    DetailRow("Uploader", detail.uploader)
                    DetailRow("Tanggal Upload", detail.uploadDate)
                    DetailRow("Total Unduhan", "${detail.downloads} kali")
                    if (!detail.archiveSummary.isNullOrBlank()) {
                        DetailRow("Isi Arsip", detail.archiveSummary)
                    }
                    if (!detail.sha256.isNullOrBlank()) {
                        Text(
                            text = "SHA-256: ${detail.sha256}",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            if (detail.archiveEntries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Preview Isi ZIP (${detail.archiveEntries.size} file ditampilkan):",
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = BgObsidian),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        detail.archiveEntries.forEach { entry ->
                            Text(
                                text = "• $entry",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
            onClick = onDownloadClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
        ) {
            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Download File Ini", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun SourcesTab(
    sources: List<SFileSource>,
    selectedFilterId: String,
    onSelectFilter: (String) -> Unit,
    onDeleteSource: (String) -> Unit,
    onOpenAddDialog: () -> Unit
) {
    val isAllSelected = selectedFilterId == SFileRepository.ALL_SOURCES_ID
    Column(modifier = Modifier.fillMaxSize()) {
        // Symmetrical Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sumber Link SFile",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Otomatis digabung di tabel utama",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onOpenAddDialog,
                modifier = Modifier.height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Tambah",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "all_sources_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFilter(SFileRepository.ALL_SOURCES_ID) },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isAllSelected) EmeraldSuccess.copy(alpha = 0.14f) else SurfaceCard
                    ),
                    border = BorderStroke(1.dp, if (isAllSelected) EmeraldSuccess else OutlineSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EmeraldSuccess.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Semua Sumber (Gabungan)",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Gabungkan seluruh file dari ${sources.size} sumber ke satu tabel",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isAllSelected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Aktif",
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            items(sources, key = { it.id }) { source ->
                val isActive = source.id == selectedFilterId
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFilter(source.id) },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) PrimaryBlue.copy(alpha = 0.16f) else SurfaceCard
                    ),
                    border = BorderStroke(1.dp, if (isActive) PrimaryCyan else OutlineSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = PrimaryCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.name,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = source.baseUrl,
                                color = PrimaryCyan,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            val metaText = if (source.totalFiles > 0) {
                                "${formatNumber(source.totalFiles)} file • Terindeks ${source.indexedPages}/${source.totalPages} hal"
                            } else {
                                "Belum disinkronkan"
                            }
                            Text(metaText, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }

                        if (isActive) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Aktif",
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (!source.isDefault) {
                            IconButton(
                                onClick = { onDeleteSource(source.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Hapus",
                                    tint = CrimsonError,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "add_source_cta_card") {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onOpenAddDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PrimaryCyan.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = PrimaryCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tambah Link User SFile Baru",
                        color = PrimaryCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSourceDialog(
    onDismiss: () -> Unit,
    onAdd: (url: String, name: String) -> String?
) {
    var urlInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PrimaryCyan,
        unfocusedBorderColor = OutlineSubtle,
        focusedContainerColor = BgObsidian,
        unfocusedContainerColor = BgObsidian,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = PrimaryCyan,
        unfocusedLabelColor = TextSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = PrimaryCyan,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Tambah Link User SFile",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Tempel link halaman file user SFile (contoh: https://sfile.co/user/6926871705141054/files) atau cukup ID user-nya.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        errorMsg = null
                    },
                    label = { Text("Link atau User ID SFile", fontSize = 12.sp) },
                    placeholder = { Text("https://sfile.co/user/.../files", fontSize = 12.sp, color = TextSecondary.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Label (opsional)", fontSize = 12.sp) },
                    placeholder = { Text("Contoh: Script Hero Lain", fontSize = 12.sp, color = TextSecondary.copy(alpha = 0.6f)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = CrimsonError,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onAdd(urlInput, nameInput)
                    if (err != null) {
                        errorMsg = err
                    }
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("Simpan", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Text("Batal", color = TextSecondary, fontSize = 13.sp)
            }
        }
    )
}

@Composable
private fun DownloadsTab(
    activeDownloads: List<ActiveDownload>,
    downloads: List<DownloadedScript>,
    onRefresh: () -> Unit,
    onCancelDownload: (Long) -> Unit,
    onInstallScript: (DownloadedScript) -> Unit
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "File Terunduh",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ketuk 'Pasang' untuk langsung install ke MLBB",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = PrimaryCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)

        if (activeDownloads.isEmpty() && downloads.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Belum ada file yang diunduh",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "File yang diunduh lewat aplikasi ini akan muncul di sini.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeDownloads.isNotEmpty()) {
                    item(key = "active_header") {
                        Text(
                            text = "Sedang Mengunduh (${activeDownloads.size})",
                            color = PrimaryCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    items(activeDownloads, key = { "active_${it.downloadId}" }) { active ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PrimaryBlue.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, PrimaryCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = active.fileName,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val pctText = active.progressFraction?.let { "${(it * 100).toInt()}%" } ?: active.statusText
                                    Text(
                                        text = pctText,
                                        color = PrimaryCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                val frac = active.progressFraction
                                if (frac != null) {
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = PrimaryCyan,
                                        trackColor = SurfaceElevated
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = PrimaryCyan,
                                        trackColor = SurfaceElevated
                                    )
                                }
                                val speedStr = if (active.speedBytesPerSec > 0L) {
                                    " • ${formatCatalogBytes(active.speedBytesPerSec)}/s"
                                } else ""
                                val sizeInfo = if (active.totalBytes > 0L) {
                                    "${formatCatalogBytes(active.bytesDownloaded)} / ${formatCatalogBytes(active.totalBytes)}$speedStr"
                                } else {
                                    "${formatCatalogBytes(active.bytesDownloaded)} • ${active.statusText}$speedStr"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(sizeInfo, color = TextSecondary, fontSize = 11.sp)
                                    TextButton(
                                        onClick = { onCancelDownload(active.downloadId) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("Batal", color = CrimsonError, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (downloads.isNotEmpty() && activeDownloads.isNotEmpty()) {
                    item(key = "completed_header") {
                        Text(
                            text = "Selesai Diunduh (${downloads.size})",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                        )
                    }
                }

                items(downloads, key = { it.filePath }) { script ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroAvatar(title = script.name, sizeDp = 40)

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = script.name,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatCatalogBytes(script.sizeBytes)} • ${formatDate(script.lastModified)}",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Button(
                                onClick = { onInstallScript(script) },
                                modifier = Modifier.height(34.dp),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = GoldOnPrimary
                                )
                            ) {
                                Icon(
                                    Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Pasang",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            IconButton(
                                onClick = { shareDownloadedFile(context, script.filePath) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Share,
                                    contentDescription = "Bagikan",
                                    tint = PrimaryCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shareDownloadedFile(context: Context, filePath: String) {
    runCatching {
        val file = File(filePath)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Buka / Kirim Script"))
    }.onFailure {
        Toast.makeText(context, "Tidak dapat membagikan file: ${it.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun formatNumber(value: Int): String =
    NumberFormat.getNumberInstance(Locale("id", "ID")).format(value)

private fun formatCatalogBytes(bytes: Long): String {
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

private fun formatDate(millis: Long): String {
    if (millis <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(millis))
}

private fun formatShortIsoDate(isoDate: String): String {
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate.substringBefore("T"))
        if (parsed != null) {
            SimpleDateFormat("d MMM yy", Locale("id", "ID")).format(parsed)
        } else isoDate
    }.getOrDefault(isoDate)
}
