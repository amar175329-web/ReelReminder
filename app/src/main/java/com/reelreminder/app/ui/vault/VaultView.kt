package com.reelreminder.app.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.reelreminder.app.R
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel
import com.reelreminder.app.ui.components.LayoutMetrics
import com.reelreminder.app.ui.components.formatPosterRepeat
import com.reelreminder.app.ui.components.formatPosterTime
import com.reelreminder.app.ui.components.glass
import com.reelreminder.app.ui.theme.DarkB2
import com.reelreminder.app.ui.theme.DarkChip
import com.reelreminder.app.ui.theme.DarkEdge
import com.reelreminder.app.ui.theme.DarkInk
import com.reelreminder.app.ui.theme.DarkMute
import com.reelreminder.app.ui.theme.LightChip
import com.reelreminder.app.ui.theme.LightEdge
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LightMute
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.TealPrimary
import com.reelreminder.app.ui.theme.parseColorPair
import com.reelreminder.app.util.LinkParser
import com.reelreminder.app.util.LinkPlatform
import com.reelreminder.app.util.VaultFilter
import com.reelreminder.app.util.VaultStatusFilter
import java.io.File

private val ErrorInk = Color(0xFFC62828)
private val LightCardOutline = Color(0xFFCFE3E1)

@Composable
fun VaultView(
    categories: List<Category>,
    reels: List<Reel>,
    selectedCategory: Category?,
    onSelectCategory: (Category?) -> Unit,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (Category, String) -> Unit = { _, _ -> },
    onDeleteCategory: (Category, Long?) -> Unit = { _, _ -> },
    onPlayReel: (Reel) -> Unit,
    onPreviewReel: (Reel) -> Unit = {},
    onToggleDone: (Reel) -> Unit = {},
    onTogglePause: (Reel) -> Unit = {},
    onDeleteReel: (Reel) -> Unit,
    onEditReel: (Reel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val dialogBg = if (isDark) DarkB2 else Color.White
    val inkColor = if (isDark) DarkInk else LightInk
    val accentInk = if (isDark) TealPrimary else TealDark

    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var renamingCategory by remember { mutableStateOf<Category?>(null) }
    var deletingCategory by remember { mutableStateOf<Category?>(null) }

    val liveSelectedCategory = selectedCategory?.let { sel ->
        categories.firstOrNull { it.id == sel.id }
    }

    if (liveSelectedCategory != null) {
        CategoryDetailView(
            category = liveSelectedCategory,
            reels = reels.filter { it.categoryId == liveSelectedCategory.id },
            canDeleteCollection = categories.size > 1,
            onBack = { onSelectCategory(null) },
            onRenameCollection = { renamingCategory = liveSelectedCategory },
            onDeleteCollection = { deletingCategory = liveSelectedCategory },
            onPlayReel = onPlayReel,
            onPreviewReel = onPreviewReel,
            onToggleDone = onToggleDone,
            onTogglePause = onTogglePause,
            onDeleteReel = onDeleteReel,
            onEditReel = onEditReel,
            modifier = modifier
        )
    } else {
        VaultCollectionsList(
            categories = categories,
            reels = reels,
            onSelectCategory = onSelectCategory,
            onOpenNewCategory = { showNewCategoryDialog = true },
            onPlayReel = onPlayReel,
            onPreviewReel = onPreviewReel,
            onToggleDone = onToggleDone,
            onTogglePause = onTogglePause,
            onDeleteReel = onDeleteReel,
            onEditReel = onEditReel,
            modifier = modifier
        )
    }

    if (showNewCategoryDialog) {
        var nameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = {
                Text(
                    text = stringResource(R.string.new_collection),
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = { Text(stringResource(R.string.collection_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCategory(trimmed)
                            showNewCategoryDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealDark,
                        contentColor = Color.White
                    )
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) {
                    Text(stringResource(R.string.cancel), color = accentInk)
                }
            }
        )
    }

    renamingCategory?.let { target ->
        var nameInput by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingCategory = null },
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = { Text("Rename collection", fontWeight = FontWeight.ExtraBold) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = nameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameCategory(target, trimmed)
                            renamingCategory = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealDark,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingCategory = null }) {
                    Text(stringResource(R.string.cancel), color = accentInk)
                }
            }
        )
    }

    deletingCategory?.let { target ->
        val other = categories.firstOrNull { it.id != target.id }
        val itemCount = reels.count { it.categoryId == target.id }
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            containerColor = dialogBg,
            titleContentColor = inkColor,
            textContentColor = inkColor,
            title = { Text("Delete \"${target.name}\"?", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (itemCount == 0) {
                            "This collection is empty."
                        } else {
                            "This collection has $itemCount saved item(s). Choose what to do with them."
                        }
                    )
                    if (itemCount > 0 && other != null) {
                        OutlinedButton(
                            onClick = {
                                onDeleteCategory(target, other.id)
                                deletingCategory = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Move items to ${other.name}", color = accentInk, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCategory(target, null)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorInk)
                ) {
                    Text(if (itemCount == 0) "Delete" else "Delete items too", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text(stringResource(R.string.cancel), color = accentInk)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultCollectionsList(
    categories: List<Category>,
    reels: List<Reel>,
    onSelectCategory: (Category) -> Unit,
    onOpenNewCategory: () -> Unit,
    onPlayReel: (Reel) -> Unit,
    onPreviewReel: (Reel) -> Unit,
    onToggleDone: (Reel) -> Unit,
    onTogglePause: (Reel) -> Unit,
    onDeleteReel: (Reel) -> Unit,
    onEditReel: (Reel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(VaultStatusFilter.ALL) }
    var platformFilter by remember { mutableStateOf<LinkPlatform?>(null) }
    val availablePlatforms = remember(reels) {
        reels.map { LinkParser.detectPlatform(it.url) }.distinct()
    }
    val isFiltering = searchQuery.isNotBlank() || statusFilter != VaultStatusFilter.ALL || platformFilter != null
    val filteredReels = remember(reels, searchQuery, statusFilter, platformFilter) {
        if (isFiltering) VaultFilter.filter(reels, searchQuery, statusFilter, platformFilter) else emptyList()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .padding(bottom = LayoutMetrics.VAULT_BOTTOM_PADDING_DP.dp)
    ) {
        Text(
            text = stringResource(R.string.tab_vault),
            color = inkColor,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 38.sp,
            letterSpacing = (-0.03).sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.vault_subtitle),
            color = muteColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        if (reels.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            VaultFilterControls(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                status = statusFilter,
                onStatusChange = { statusFilter = it },
                selectedPlatform = platformFilter,
                availablePlatforms = availablePlatforms,
                onPlatformChange = { platformFilter = it },
                isDark = isDark
            )
        }

        Spacer(Modifier.height(16.dp))

        if (isFiltering) {
            if (filteredReels.isEmpty()) {
                EmptyFilterState(
                    isDark = isDark,
                    onClear = {
                        searchQuery = ""
                        statusFilter = VaultStatusFilter.ALL
                        platformFilter = null
                    }
                )
            } else {
                Text(
                    text = "${filteredReels.size} matching ${if (filteredReels.size == 1) "item" else "items"}",
                    color = muteColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filteredReels.forEach { reel ->
                        val cat = categoryMap[reel.categoryId] ?: categories.firstOrNull()
                        if (cat != null) {
                            LightCollectionItemCard(
                                reel = reel,
                                category = cat,
                                isDark = isDark,
                                showCollectionBadge = true,
                                onPlay = { onPlayReel(reel) },
                                onPreview = { onPreviewReel(reel) },
                                onToggleDone = { onToggleDone(reel) },
                                onTogglePause = { onTogglePause(reel) },
                                onDelete = { onDeleteReel(reel) },
                                onEdit = { onEditReel(reel) }
                            )
                        }
                    }
                }
            }
        } else {
            categories.forEach { category ->
                val catReels = reels.filter { it.categoryId == category.id }
                val nextReel = catReels.filter { it.remindEnabled && !it.done && !it.paused && it.nextTriggerAt > 0L }
                    .minByOrNull { it.nextTriggerAt }

                CategoryGlassRow(
                    category = category,
                    reels = catReels,
                    nextTime = nextReel?.time,
                    isDark = isDark,
                    onClick = { onSelectCategory(category) }
                )
                Spacer(Modifier.height(12.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(if (isDark) DarkChip else LightChip)
                    .border(2.dp, if (isDark) DarkEdge else LightEdge, RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button, onClick = onOpenNewCategory)
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.new_collection),
                    color = muteColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CategoryGlassRow(
    category: Category,
    reels: List<Reel>,
    nextTime: String?,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val gradientColors = remember(category) {
        parseColorPair(category.gradientStart, category.gradientEnd)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(28.dp), isDark = isDark)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FanOfPosters(
                gradientColors = gradientColors,
                thumbs = reels.take(3).mapNotNull { coverModelFor(it) },
                modifier = Modifier.size(width = 70.dp, height = 76.dp)
            )

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    color = inkColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.02).sp
                )
                Spacer(Modifier.height(3.dp))
                val countText = if (reels.size == 1) "1 saved item" else "${reels.size} saved items"
                val nextText = if (nextTime != null) ", next at ${formatPosterTime(nextTime)}" else ""
                Text(
                    text = countText + nextText,
                    color = muteColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = muteColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FanOfPosters(
    gradientColors: List<Color>,
    thumbs: List<Any>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        MiniFanCard(gradientColors, thumbs.getOrNull(2), -14f, shape)
        MiniFanCard(gradientColors, thumbs.getOrNull(1), 12f, shape)
        MiniFanCard(gradientColors, thumbs.getOrNull(0), 0f, shape)
    }
}

@Composable
private fun MiniFanCard(
    gradientColors: List<Color>,
    model: Any?,
    rotation: Float,
    shape: RoundedCornerShape
) {
    Box(
        modifier = Modifier
            .size(46.dp, 62.dp)
            .rotate(rotation)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, Color(0x8CFFFFFF), shape)
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Issue 39: Light collection screen with clean white glass cards showing a thumbnail
 * plus title and 2-3 line description of what is inside each saved item.
 */
@Composable
private fun CategoryDetailView(
    category: Category,
    reels: List<Reel>,
    canDeleteCollection: Boolean,
    onBack: () -> Unit,
    onRenameCollection: () -> Unit,
    onDeleteCollection: () -> Unit,
    onPlayReel: (Reel) -> Unit,
    onPreviewReel: (Reel) -> Unit,
    onToggleDone: (Reel) -> Unit,
    onTogglePause: (Reel) -> Unit,
    onDeleteReel: (Reel) -> Unit,
    onEditReel: (Reel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val completedCount = remember(reels) { reels.count { it.done } }
    var colMenuOpen by remember { mutableStateOf(false) }
    var searchQuery by remember(category.id) { mutableStateOf("") }
    var statusFilter by remember(category.id) { mutableStateOf(VaultStatusFilter.ALL) }
    var platformFilter by remember(category.id) { mutableStateOf<LinkPlatform?>(null) }
    val availablePlatforms = remember(reels) {
        reels.map { LinkParser.detectPlatform(it.url) }.distinct()
    }
    val filteredReels = remember(reels, searchQuery, statusFilter, platformFilter) {
        VaultFilter.filter(reels, searchQuery, statusFilter, platformFilter)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .padding(bottom = LayoutMetrics.VAULT_BOTTOM_PADDING_DP.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .glass(shape = CircleShape, isDark = isDark)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to Vault",
                        tint = inkColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.tab_vault),
                        color = inkColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Box {
                IconButton(onClick = { colMenuOpen = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Collection options",
                        tint = inkColor
                    )
                }
                DropdownMenu(
                    expanded = colMenuOpen,
                    onDismissRequest = { colMenuOpen = false },
                    containerColor = if (isDark) DarkB2 else Color.White
                ) {
                    DropdownMenuItem(
                        text = { Text("Rename collection", color = inkColor) },
                        onClick = {
                            colMenuOpen = false
                            onRenameCollection()
                        }
                    )
                    if (canDeleteCollection) {
                        DropdownMenuItem(
                            text = { Text("Delete collection", color = ErrorInk) },
                            onClick = {
                                colMenuOpen = false
                                onDeleteCollection()
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = category.name,
            color = inkColor,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 38.sp,
            letterSpacing = (-0.03).sp
        )
        Spacer(Modifier.height(4.dp))
        val itemsUnit = if (reels.size == 1) "item" else "items"
        Text(
            text = "${reels.size} $itemsUnit · $completedCount done",
            color = muteColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(Modifier.height(16.dp))

        if (reels.isNotEmpty()) {
            VaultFilterControls(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                status = statusFilter,
                onStatusChange = { statusFilter = it },
                selectedPlatform = platformFilter,
                availablePlatforms = availablePlatforms,
                onPlatformChange = { platformFilter = it },
                isDark = isDark
            )
            Spacer(Modifier.height(14.dp))
        }

        if (reels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(shape = RoundedCornerShape(24.dp), isDark = isDark)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.collection_empty_title),
                        color = inkColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Share a link from Instagram, YouTube, X, or Pinterest and pick ${category.name}.",
                        color = muteColor,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (filteredReels.isEmpty()) {
            EmptyFilterState(
                isDark = isDark,
                onClear = {
                    searchQuery = ""
                    statusFilter = VaultStatusFilter.ALL
                    platformFilter = null
                }
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                filteredReels.forEach { reel ->
                    LightCollectionItemCard(
                        reel = reel,
                        category = category,
                        isDark = isDark,
                        onPlay = { onPlayReel(reel) },
                        onPreview = { onPreviewReel(reel) },
                        onToggleDone = { onToggleDone(reel) },
                        onTogglePause = { onTogglePause(reel) },
                        onDelete = { onDeleteReel(reel) },
                        onEdit = { onEditReel(reel) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LightCollectionItemCard(
    reel: Reel,
    category: Category,
    isDark: Boolean,
    showCollectionBadge: Boolean = false,
    onPlay: () -> Unit,
    onPreview: () -> Unit,
    onToggleDone: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val cardBg = if (isDark) DarkB2 else Color.White
    val borderColor = if (isDark) DarkEdge else LightCardOutline
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val chipBg = if (isDark) DarkChip else Color(0xFFEDF6F5)
    val gradientColors = remember(category) {
        parseColorPair(category.gradientStart, category.gradientEnd)
    }
    val platform = remember(reel.url) { LinkParser.detectPlatform(reel.url) }
    val thumbModel = remember(reel.coverUri, reel.metaThumbnailUrl) { coverModelFor(reel) }

    val titleText = remember(reel.note, reel.metaTitle, platform) {
        when {
            reel.note.isNotBlank() -> reel.note.trim()
            !reel.metaTitle.isNullOrBlank() -> reel.metaTitle.trim()
            else -> "Saved ${platform.label.lowercase()} link"
        }
    }
    val descriptionText = remember(reel.metaDescription, reel.note, reel.metaTitle, platform) {
        when {
            !reel.metaDescription.isNullOrBlank() -> reel.metaDescription.trim()
            !reel.metaTitle.isNullOrBlank() && reel.note.isNotBlank() && reel.metaTitle != reel.note -> reel.metaTitle.trim()
            else -> "Saved from ${platform.label}. Tap Play to open or tap this card to add a note or cover."
        }
    }
    var menuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x14082A29), spotColor = Color(0x14082A29))
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .clickable(onClick = onEdit)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Thumbnail (local cover -> official oEmbed thumbnail -> category gradient fallback)
            Box(
                modifier = Modifier
                    .size(width = 86.dp, height = 112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(gradientColors)),
                contentAlignment = Alignment.Center
            ) {
                if (thumbModel != null) {
                    AsyncImage(
                        model = thumbModel,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = platform.label.take(2).uppercase(),
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = platform.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) TealPrimary else TealDark
                        )
                    }
                    if (showCollectionBadge) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(chipBg)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = category.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = inkColor
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        val schedLabel = if (!reel.remindEnabled) {
                            "Saved only"
                        } else if (reel.paused) {
                            "Paused"
                        } else {
                            "${formatPosterTime(reel.time)} · ${formatPosterRepeat(reel)}"
                        }
                        Text(
                            text = schedLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = muteColor
                        )
                    }
                }

                Text(
                    text = titleText,
                    color = inkColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = descriptionText,
                    color = muteColor,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Action bar with 48dp accessible touch targets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(TealDark)
                        .clickable(role = Role.Button, onClick = onPlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Open link",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (reel.done) TealDark else chipBg)
                        .clickable(role = Role.Checkbox, onClick = onToggleDone),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = if (reel.done) "Mark not watched" else "Mark watched",
                        tint = if (reel.done) Color.White else muteColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Item options",
                        tint = inkColor
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = cardBg
                ) {
                    if (platform == LinkPlatform.INSTAGRAM) {
                        DropdownMenuItem(
                            text = { Text("Preview here", color = inkColor) },
                            onClick = {
                                menuOpen = false
                                onPreview()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Edit", color = inkColor) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        }
                    )
                    if (reel.remindEnabled) {
                        DropdownMenuItem(
                            text = { Text(if (reel.paused) "Resume reminder" else "Pause reminder", color = inkColor) },
                            onClick = {
                                menuOpen = false
                                onTogglePause()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete", color = ErrorInk) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultFilterControls(
    query: String,
    onQueryChange: (String) -> Unit,
    status: VaultStatusFilter,
    onStatusChange: (VaultStatusFilter) -> Unit,
    selectedPlatform: LinkPlatform?,
    availablePlatforms: List<LinkPlatform>,
    onPlatformChange: (LinkPlatform?) -> Unit,
    isDark: Boolean
) {
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val chipBg = if (isDark) DarkChip else Color.White
    val edgeColor = if (isDark) DarkEdge else LightCardOutline
    val activeBg = TealDark
    val accentInk = if (isDark) TealPrimary else TealDark

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search notes, titles, or creators", fontSize = 13.sp, color = muteColor) },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = accentInk, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = muteColor, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (isDark) DarkB2 else Color.White,
                unfocusedContainerColor = if (isDark) DarkB2 else Color.White,
                focusedBorderColor = accentInk,
                unfocusedBorderColor = edgeColor,
                focusedTextColor = inkColor,
                unfocusedTextColor = inkColor
            ),
            modifier = Modifier.fillMaxWidth()
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VaultStatusFilter.entries.forEach { option ->
                val selected = status == option
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = { onStatusChange(option) }),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) activeBg else chipBg)
                            .border(1.dp, if (selected) activeBg else edgeColor, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = option.label,
                            color = if (selected) Color.White else inkColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (availablePlatforms.size > 1) {
                availablePlatforms.forEach { plat ->
                    val selected = selectedPlatform == plat
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = { onPlatformChange(if (selected) null else plat) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) inkColor else chipBg)
                                .border(1.dp, if (selected) inkColor else edgeColor, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = plat.label,
                                color = if (selected) (if (isDark) DarkB2 else Color.White) else muteColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterState(
    isDark: Boolean,
    onClear: () -> Unit
) {
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val accentInk = if (isDark) TealPrimary else TealDark
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glass(shape = RoundedCornerShape(24.dp), isDark = isDark)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No matching items",
                color = inkColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Try another keyword or clear your filters.",
                color = muteColor,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onClear) {
                Text("Clear filters", color = accentInk, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun coverModelFor(reel: Reel): Any? = when {
    !reel.coverUri.isNullOrBlank() -> File(reel.coverUri)
    !reel.metaThumbnailUrl.isNullOrBlank() && reel.metaThumbnailUrl.startsWith("https://") -> reel.metaThumbnailUrl
    else -> null
}
