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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import com.mlskin.manager.ui.theme.BgObsidian
import com.mlskin.manager.ui.theme.CrimsonError
import com.mlskin.manager.ui.theme.EmeraldSuccess
import com.mlskin.manager.ui.theme.GoldOnPrimary
import com.mlskin.manager.ui.theme.GoldPrimary
import com.mlskin.manager.ui.theme.OutlineSubtle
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


internal val QUICK_TAGS = listOf(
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


@Composable
internal fun BrowseTab(
    state: SFileUiState,
    onSearchChange: (String) -> Unit,
    onTagSelect: (String?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleBookmark: (SFileItem) -> Unit,
    onSourceFilterSelect: (String) -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onFullSync: () -> Unit,
    onStopSync: () -> Unit,
    onLoadPage: (Int) -> Unit,
    onItemClick: (SFileItem) -> Unit,
    onDirectDownload: (SFileItem) -> Unit
) {
    val displayed = state.displayedItems
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Slim Search + Sort + Filter Controls (~88dp total!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Single Row: Pill Search Input + Compact Sort Dropdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = BgObsidian,
                    border = BorderStroke(
                        1.dp,
                        if (state.searchQuery.isNotEmpty()) PrimaryCyan.copy(alpha = 0.6f) else OutlineSubtle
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
                            tint = PrimaryCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Cari hero atau skin...",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = TextPrimary,
                                    fontSize = 13.sp
                                ),
                                cursorBrush = SolidColor(PrimaryCyan),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus",
                                tint = TextSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onSearchChange("") }
                            )
                        }
                    }
                }

                // Compact Sort Button + Dropdown
                Box {
                    val shortSortLabel = when (state.sortOption) {
                        SortOption.NEWEST -> "Terbaru"
                        SortOption.OLDEST -> "Terlama"
                        SortOption.NAME_ASC -> "A–Z"
                        SortOption.NAME_DESC -> "Z–A"
                    }
                    Surface(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showSortMenu = true },
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, OutlineSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Sortir",
                                tint = GoldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = shortSortLabel,
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = SurfaceElevated
                    ) {
                        SortOption.entries.forEach { option ->
                            val selected = state.sortOption == option
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        color = if (selected) GoldPrimary else TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 13.sp
                                    )
                                },
                                onClick = {
                                    onSortSelect(option)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Single Slim Horizontal Filter Strip (Sources + Skin Tiers)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.sources.size > 1) {
                    SlimPill(
                        label = "Semua",
                        selected = state.isAllSourcesMode,
                        accent = EmeraldSuccess,
                        onClick = { onSourceFilterSelect(SFileRepository.ALL_SOURCES_ID) }
                    )
                    state.sources.forEach { src ->
                        SlimPill(
                            label = src.name.substringBefore("'s").substringBefore(" (").take(14),
                            selected = state.selectedSourceFilter == src.id,
                            accent = EmeraldSuccess,
                            onClick = { onSourceFilterSelect(src.id) }
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .width(1.dp)
                            .height(16.dp)
                            .background(OutlineSubtle)
                    )
                }

                val favLabel = if (state.bookmarkedIds.isNotEmpty()) "★ Favorit (${state.bookmarkedIds.size})" else "★ Favorit"
                SlimPill(
                    label = favLabel,
                    selected = state.favoritesOnly,
                    accent = GoldPrimary,
                    onClick = onToggleFavoritesOnly
                )
                QUICK_TAGS.forEach { tag ->
                    SlimPill(
                        label = tag,
                        selected = state.selectedTag == tag,
                        accent = PrimaryCyan,
                        onClick = { onTagSelect(tag) }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)

        // Slim Sync Strip (only when syncing or incomplete index)
        if (state.isSyncing && state.syncProgress != null) {
            val prog = state.syncProgress
            val fraction = if (prog.totalPages > 0) {
                (prog.completedPages.toFloat() / prog.totalPages.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Surface(
                color = PrimaryBlue.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = prog.message,
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Stop",
                            color = CrimsonError,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onStopSync)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = PrimaryCyan,
                        trackColor = SurfaceElevated
                    )
                }
            }
        } else if (state.totalPages > 1 && state.indexedPages < state.totalPages) {
            Surface(
                color = SurfaceElevated.copy(alpha = 0.75f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Indeks ${state.indexedPages}/${state.totalPages} hal • Sync agar semua file bisa dicari",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onFullSync),
                        shape = RoundedCornerShape(8.dp),
                        color = PrimaryBlue
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Sync",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Main Spacious Script List
        Box(modifier = Modifier.weight(1f)) {
            if (state.isLoadingPage && displayed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = GoldPrimary, strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Memuat katalog script...", color = TextSecondary, fontSize = 13.sp)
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
                                "Tidak ada script yang cocok"
                            } else {
                                "Belum ada daftar script"
                            },
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (state.indexedPages < state.totalPages && (state.searchQuery.isNotBlank() || state.selectedTag != null)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Ketuk 'Sync' di atas untuk mengindeks seluruh ${state.totalPages} halaman.",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp)
                ) {
                    items(items = displayed, key = { "${it.sourceId}_${it.id}" }) { item ->
                        val isBookmarked = "${item.sourceId}:${item.id}" in state.bookmarkedIds
                        FileItemCard(
                            item = item,
                            showSourceBadge = state.sources.size > 1 || state.isAllSourcesMode,
                            isBookmarked = isBookmarked,
                            onToggleBookmark = { onToggleBookmark(item) },
                            onClick = { onItemClick(item) },
                            onDownloadClick = { onDirectDownload(item) }
                        )
                    }

                    if (!state.isAllSourcesMode && state.searchQuery.isBlank() && state.selectedTag == null && state.totalPages > 1) {
                        item(key = "pagination_bar") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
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
}

@Composable
internal fun SlimPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else BgObsidian,
        border = BorderStroke(1.dp, if (selected) accent else OutlineSubtle)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) accent else TextSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun HeroAvatar(
    title: String,
    sizeDp: Int = 46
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
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (bitmap != null) GoldPrimary.copy(alpha = 0.45f) else OutlineSubtle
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
                    modifier = Modifier.size((sizeDp * 0.48f).dp)
                )
            }
        }
    }
}

@Composable
internal fun FileItemCard(
    item: SFileItem,
    showSourceBadge: Boolean,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgObsidian)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HeroAvatar(title = item.title, sizeDp = 44)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.size,
                        color = GoldPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )

                    if (showSourceBadge && item.sourceName.isNotBlank()) {
                        Surface(
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = item.sourceName.substringBefore("'s").substringBefore(" (").take(12),
                                color = TextSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                maxLines = 1
                            )
                        }
                    }

                    val dateColor: Color
                    val dateLabel: String
                    if (!item.uploadDate.isNullOrBlank()) {
                        val ageDays = if (item.uploadTimestamp > 0L) {
                            ((System.currentTimeMillis() - item.uploadTimestamp) / 86_400_000L).coerceAtLeast(0L)
                        } else 999L
                        dateColor = when {
                            ageDays <= 30L -> EmeraldSuccess
                            ageDays <= 180L -> AccentAmber
                            else -> TextSecondary
                        }
                        dateLabel = formatShortIsoDate(item.uploadDate)
                    } else {
                        dateColor = TextSecondary
                        dateLabel = "Hal. ${item.page}"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dateColor)
                        )
                        Text(
                            text = dateLabel,
                            color = dateColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleBookmark,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Hapus dari Favorit" else "Simpan ke Favorit",
                    tint = if (isBookmarked) GoldPrimary else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onDownloadClick,
                modifier = Modifier.size(48.dp)
            ) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = GoldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.4f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download",
                            tint = GoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = OutlineSubtle)
    }
}

@Composable
internal fun PaginationBar(
    currentPage: Int,
    totalPages: Int,
    isLoading: Boolean,
    onPageSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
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

