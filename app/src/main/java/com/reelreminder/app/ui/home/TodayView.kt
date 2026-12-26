package com.reelreminder.app.ui.home

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.reelreminder.app.R
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.ui.components.LayoutMetrics
import com.reelreminder.app.ui.components.PermissionBanner
import com.reelreminder.app.ui.components.ReelPoster
import com.reelreminder.app.ui.components.formatPosterRepeat
import com.reelreminder.app.ui.components.formatPosterTime
import com.reelreminder.app.ui.components.glass
import com.reelreminder.app.util.LinkParser
import com.reelreminder.app.util.LinkPlatform
import com.reelreminder.app.util.StreakStats
import com.reelreminder.app.util.TodayGrouping
import java.io.File
import com.reelreminder.app.ui.theme.AquaBlob
import com.reelreminder.app.ui.theme.AquaGlow
import com.reelreminder.app.ui.theme.DarkChip
import com.reelreminder.app.ui.theme.DarkInk
import com.reelreminder.app.ui.theme.DarkMute
import com.reelreminder.app.ui.theme.LightChip
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LightMute
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.SkyBlob
import com.reelreminder.app.ui.theme.TealActionEnd
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.TealPrimary
import com.reelreminder.app.ui.theme.parseColorPair
import java.util.Calendar

@Composable
fun TodayView(
    reels: List<Reel>,
    categories: List<Category>,
    streakStats: StreakStats,
    watchedTodayReelIds: Set<Long> = emptySet(),
    clipboardUrl: String?,
    onDismissClipboard: () -> Unit,
    onSaveClipboard: (String) -> Unit,
    onPlayReel: (Reel) -> Unit,
    onPreviewReel: (Reel) -> Unit = {},
    onToggleDone: (Reel) -> Unit,
    onTogglePause: (Reel) -> Unit,
    onDeleteReel: (Reel) -> Unit,
    onEditReel: (Reel) -> Unit,
    onOpenAdd: () -> Unit,
    onOpenStats: () -> Unit,
    exactAlarmsEnabled: Boolean,
    notificationsEnabled: Boolean,
    onRequestExactAlarms: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppDarkTheme.current
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val chipColor = if (isDark) DarkChip else LightChip

    val categoryMap = remember(categories) { categories.associateBy { it.id } }

    val sections = remember(reels, watchedTodayReelIds) {
        TodayGrouping.group(reels, watchedTodayReelIds = watchedTodayReelIds)
    }
    val pendingReels = sections.carousel
    val todaysPlan = sections.todaysPlan
    val comingUp = sections.comingUp
    val watchedCount = remember(todaysPlan, watchedTodayReelIds) {
        todaysPlan.count { it.id in watchedTodayReelIds }
    }
    val totalCount = todaysPlan.size

    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val greeting = when {
        hour < 12 -> stringResource(R.string.greeting_morning)
        hour < 17 -> stringResource(R.string.greeting_afternoon)
        else -> stringResource(R.string.greeting_evening)
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val carouselPosterWidth = screenWidth * 0.78f

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = LayoutMetrics.TODAY_BOTTOM_PADDING_DP.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // In-app header uses assets/logo.png at 42dp, 12dp corners
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .shadow(8.dp, RoundedCornerShape(12.dp), ambientColor = Color(0x660A7F86), spotColor = Color(0x660A7F86))
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    color = inkColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.02).sp,
                    modifier = Modifier.weight(1f)
                )

                // Streak Chip (Issue 15: real streak, 0 on new install, opens Stats sheet; 48dp touch target)
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenStats)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipColor)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = "Open stats",
                                tint = if (isDark) TealPrimary else TealDark,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${streakStats.currentStreakDays} ${if (streakStats.currentStreakDays == 1) "day" else "days"}",
                                color = inkColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = inkColor
                    )
                }
            }

            // Permissions banners
            if (!notificationsEnabled) {
                Box(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    PermissionBanner(
                        title = stringResource(R.string.notifications_off_title),
                        body = stringResource(R.string.notifications_off_body),
                        actionLabel = stringResource(R.string.enable),
                        onAction = onOpenNotificationSettings
                    )
                }
            }
            if (!exactAlarmsEnabled) {
                Box(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    PermissionBanner(
                        title = stringResource(R.string.exact_alarms_off_title),
                        body = stringResource(R.string.exact_alarms_off_body),
                        actionLabel = stringResource(R.string.allow),
                        onAction = onRequestExactAlarms
                    )
                }
            }

            // Clipboard fallback alert
            if (clipboardUrl != null) {
                Box(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    ClipboardBanner(
                        url = clipboardUrl,
                        onSave = { onSaveClipboard(clipboardUrl) },
                        onDismiss = onDismissClipboard
                    )
                }
            }

            // Greeting
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                Text(
                    text = greeting,
                    color = inkColor,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 38.sp,
                    letterSpacing = (-0.03).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.today_subtitle),
                    color = muteColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // In-app tip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(chipColor)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.in_app_tip),
                    color = muteColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(10.dp))

            // Snap Carousel of upcoming posters
            if (pendingReels.isNotEmpty()) {
                val lazyListState = rememberLazyListState()
                LazyRow(
                    state = lazyListState,
                    flingBehavior = rememberSnapFlingBehavior(lazyListState),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(pendingReels, key = { _, r -> r.id }) { index, reel ->
                        ReelPoster(
                            reel = reel,
                            category = categoryMap[reel.categoryId],
                            modifier = Modifier.width(carouselPosterWidth),
                            aspectRatio = 4f / 5f,
                            headlineSize = 28.sp,
                            playButtonSize = 58.dp,
                            showCountdown = index == 0,
                            onPlay = { onPlayReel(reel) },
                            onPreview = { onPreviewReel(reel) },
                            onToggleDone = { onToggleDone(reel) },
                            onTogglePause = { onTogglePause(reel) },
                            onDelete = { onDeleteReel(reel) },
                            onClick = { onEditReel(reel) }
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            // "Today's plan" Glass Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .glass(shape = RoundedCornerShape(30.dp), isDark = isDark)
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = stringResource(R.string.todays_plan),
                            color = inkColor,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.02).sp
                        )
                        Text(
                            text = stringResource(R.string.watched_count, watchedCount, totalCount),
                            color = muteColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Progress bar
                    val progressFraction = if (totalCount > 0) watchedCount.toFloat() / totalCount else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(chipColor)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(TealDark, Color(0xFF0D9488))
                                    )
                                )
                                .shadow(8.dp, RoundedCornerShape(9.dp), ambientColor = AquaGlow, spotColor = AquaGlow)
                        )
                    }

                    if (todaysPlan.isEmpty()) {
                        // Empty state inside card
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = muteColor,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.empty_title),
                                color = inkColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_body),
                                color = muteColor,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onOpenAdd,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TealDark,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(stringResource(R.string.empty_cta))
                            }
                        }
                    } else {
                        // Vertical timeline (Today's plan)
                        todaysPlan.forEach { reel ->
                            val cat = categoryMap[reel.categoryId]
                            val catColors = remember(cat) {
                                if (cat != null) parseColorPair(cat.gradientStart, cat.gradientEnd)
                                else listOf(TealDark, TealActionEnd)
                            }
                            TimelineItemRow(
                                reel = reel,
                                category = cat,
                                categoryColors = catColors,
                                isWatchedToday = reel.id in watchedTodayReelIds,
                                isDark = isDark,
                                onToggleDone = { onToggleDone(reel) },
                                onPlay = { onPlayReel(reel) },
                                onEdit = { onEditReel(reel) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Issue 16: "Coming up" Glass Card (tomorrow or later, today excluded)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .glass(shape = RoundedCornerShape(30.dp), isDark = isDark)
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "Coming up",
                        color = inkColor,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.02).sp
                    )
                    Text(
                        text = "Reels scheduled for tomorrow and later, nearest first.",
                        color = muteColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(12.dp))
                    if (comingUp.isEmpty()) {
                        Text(
                            text = "Nothing scheduled after today.",
                            color = muteColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            comingUp.forEach { reel ->
                                val cat = categoryMap[reel.categoryId]
                                val colors = if (cat != null) parseColorPair(cat.gradientStart, cat.gradientEnd) else listOf(TealDark, TealActionEnd)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditReel(reel) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp, 52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(colors))
                                    ) {
                                        val thumbModel: Any? = when {
                                            !reel.coverUri.isNullOrBlank() -> File(reel.coverUri)
                                            !reel.metaThumbnailUrl.isNullOrBlank() && reel.metaThumbnailUrl.startsWith("https://") -> reel.metaThumbnailUrl
                                            else -> null
                                        }
                                        if (thumbModel != null) {
                                            AsyncImage(
                                                model = thumbModel,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        val comingUpFallback = platformSavedLabel(reel.url)
                                        Text(
                                            text = reel.note.ifBlank { comingUpFallback },
                                            color = inkColor,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = TodayGrouping.formatComingUpLabel(reel.nextTriggerAt),
                                            color = muteColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { onPlayReel(reel) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(TealDark, TealActionEnd))),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Open saved link",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineItemRow(
    reel: Reel,
    category: Category?,
    categoryColors: List<Color>,
    isWatchedToday: Boolean,
    isDark: Boolean,
    onToggleDone: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit
) {
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val chipColor = if (isDark) DarkChip else LightChip

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Time
        Text(
            text = formatPosterTime(reel.time),
            color = muteColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(62.dp)
        )

        // Rail dot
        Box(
            modifier = Modifier
                .width(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(if (isWatchedToday) TealDark else chipColor)
                    .border(2.dp, if (isDark) TealPrimary else TealDark, CircleShape)
            )
        }

        Spacer(Modifier.width(8.dp))

        // Note and Category tag
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reel.note.ifBlank { platformSavedLabel(reel.url) },
                color = if (isWatchedToday) muteColor else inkColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (isWatchedToday) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(categoryColors))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${category?.name ?: "Reel"}, ${formatPosterRepeat(reel)}",
                    color = muteColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Check and Play buttons (48dp touch targets)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleDone),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isWatchedToday) TealDark else chipColor)
                        .border(1.5.dp, if (isWatchedToday) TealDark else muteColor.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = if (isWatchedToday) "Mark not watched" else "Mark watched",
                        tint = if (isWatchedToday) Color.White else Color.Transparent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(6.dp, CircleShape, ambientColor = Color(0x660A7F86), spotColor = Color(0x660A7F86))
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(TealDark, TealActionEnd))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Open saved link",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClipboardBanner(
    url: String,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val platform = remember(url) { LinkParser.detectPlatform(url) }
    val bannerTitle = if (platform == LinkPlatform.INSTAGRAM) {
        stringResource(R.string.clipboard_banner_title)
    } else {
        "Save copied ${platform.label} link?"
    }
    val bannerSubtitle = when (platform) {
        LinkPlatform.INSTAGRAM -> "Instagram reel link ready to save"
        LinkPlatform.YOUTUBE -> "YouTube link ready to save"
        LinkPlatform.X -> "X post link ready to save"
        LinkPlatform.PINTEREST -> "Pinterest pin ready to save"
        LinkPlatform.WEB -> "Web link ready to save"
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFE6FFFA)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, TealDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bannerTitle,
                    color = Color(0xFF042F2E),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = bannerSubtitle,
                    color = TealDark,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealDark,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(stringResource(R.string.clipboard_save))
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = Color(0xFF042F2E)
                )
            }
        }
    }
}

private fun platformSavedLabel(url: String): String = when (LinkParser.detectPlatform(url)) {
    LinkPlatform.INSTAGRAM -> "Saved Instagram reel"
    LinkPlatform.YOUTUBE -> "Saved YouTube video"
    LinkPlatform.X -> "Saved X post"
    LinkPlatform.PINTEREST -> "Saved Pinterest pin"
    LinkPlatform.WEB -> "Saved link"
}
