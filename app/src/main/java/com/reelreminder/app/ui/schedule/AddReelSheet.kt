package com.reelreminder.app.ui.schedule

import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelreminder.app.R
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.schedule.DateRange
import com.reelreminder.app.schedule.LeapDayPolicy
import com.reelreminder.app.schedule.MissingDayPolicy
import com.reelreminder.app.schedule.MissedOccurrencePolicy
import com.reelreminder.app.schedule.MonthlyPatternType
import com.reelreminder.app.schedule.TimeWindowMode
import com.reelreminder.app.schedule.ValidationField
import com.reelreminder.app.ui.components.ReelPoster
import com.reelreminder.app.ui.theme.DarkB1
import com.reelreminder.app.ui.theme.DarkB2
import com.reelreminder.app.ui.theme.DarkChip
import com.reelreminder.app.ui.theme.DarkEdge
import com.reelreminder.app.ui.theme.DarkInk
import com.reelreminder.app.ui.theme.DarkMute
import com.reelreminder.app.ui.theme.LightB1
import com.reelreminder.app.ui.theme.LightChip
import com.reelreminder.app.ui.theme.LightEdge
import com.reelreminder.app.ui.theme.LightInk
import com.reelreminder.app.ui.theme.LightMute
import com.reelreminder.app.ui.theme.LocalAppDarkTheme
import com.reelreminder.app.ui.theme.RedDot
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.TealPrimary
import com.reelreminder.app.ui.theme.parseColorPair
import com.reelreminder.app.util.CoverStorage
import com.reelreminder.app.util.DuplicateDetector
import com.reelreminder.app.util.TimeUtils
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddReelSheet(
    state: ScheduleUiState,
    categories: List<Category>,
    existingReels: List<Reel> = emptyList(),
    selectedCategoryId: Long,
    onCategoryChange: (Long) -> Unit,
    onAddNewCategory: (String) -> Unit,
    onCoverChanged: (String?) -> Unit,
    onRemindEnabledChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onUrlChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onTypeChange: (ScheduleType) -> Unit,
    onCustomTabChange: (CustomRepeatTab) -> Unit,
    onDateSelected: (Long) -> Unit,
    onTimeSelected: (Int, Int) -> Unit,
    onSecondChange: (Int) -> Unit,
    onQuickInOneHour: () -> Unit,
    onQuickTonight8Pm: () -> Unit,
    onQuickTomorrow7Am: () -> Unit,
    onRepeatIntervalTextChange: (String) -> Unit,
    onStepInterval: (Int) -> Unit,
    onRepeatUnitChange: (RepeatUnit) -> Unit,
    onCustomPreset: (Int, RepeatUnit) -> Unit,
    onToggleCompound: (Boolean) -> Unit,
    onCompoundFieldsChange: (String, String, String) -> Unit,
    onSetWeekdaysPreset: (Set<Int>) -> Unit,
    onMonthlyPatternChange: (MonthlyPatternType) -> Unit,
    onToggleMonthDay: (Int) -> Unit,
    onToggleMonth: (Int) -> Unit,
    onOrdinalChange: (Int, Int) -> Unit,
    onMissingDayPolicyChange: (MissingDayPolicy) -> Unit,
    onLeapDayPolicyChange: (LeapDayPolicy) -> Unit,
    onAddSpecificDate: (Long) -> Unit,
    onRemoveSpecificDate: (String) -> Unit,
    onAddTimeOfDay: (Int, Int, Int) -> Unit,
    onRemoveTimeOfDay: (String) -> Unit,
    onToggleAdvancedExpanded: () -> Unit,
    onTimeWindowEnabled: (Boolean) -> Unit,
    onTimeWindowStart: (String) -> Unit,
    onTimeWindowEnd: (String) -> Unit,
    onTimeWindowMode: (TimeWindowMode) -> Unit,
    onAddExcludedDate: (Long) -> Unit,
    onRemoveExcludedDate: (String) -> Unit,
    onAddExcludedRange: (Long, Long) -> Unit,
    onRemoveExcludedRange: (DateRange) -> Unit,
    onToggleExcludedWeekday: (Int) -> Unit,
    onTimezoneChange: (String) -> Unit,
    onMissedPolicyChange: (MissedOccurrencePolicy) -> Unit,
    onEndTypeChange: (EndType) -> Unit,
    onEndDateSelected: (Long) -> Unit,
    onEndAfterCountTextChange: (String) -> Unit,
    onEndAfterCountChange: (Int) -> Unit,
    onToggleDay: (Int) -> Unit,
    onSkipNextDate: () -> Unit,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalAppDarkTheme.current
    val sheetBg = if (isDark) DarkB1 else LightB1
    val cardBg = if (isDark) DarkChip else Color.White.copy(alpha = 0.72f)
    val inkColor = if (isDark) DarkInk else LightInk
    val muteColor = if (isDark) DarkMute else LightMute
    val chipBg = if (isDark) DarkChip else LightChip
    val edgeColor = if (isDark) DarkEdge else Color(0xFFD5E6E4)
    val iconAccent = if (isDark) TealPrimary else TealDark

    val currentCategory = categories.find { it.id == selectedCategoryId } ?: categories.firstOrNull()

    var showDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showNewCategoryInput by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val attemptDismiss: () -> Unit = {
        if (state.isDirty && !state.isSaving) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val copied = CoverStorage.copyFromUri(context, uri)
            if (copied != null) {
                onCoverChanged(copied)
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val showSecondsControl = state.type == ScheduleType.CUSTOM && (
        (state.repeatUnit == RepeatUnit.SECONDS && !state.useCompoundInterval) ||
            (state.useCompoundInterval && (state.compoundSecondsText.trim().toIntOrNull() ?: 0) > 0) ||
            state.second != 0
        )
    val previewTimeStr = remember(state.hour, state.minute, state.second, showSecondsControl) {
        TimeUtils.formatTimeValue(state.hour, state.minute, state.second, showSecondsControl)
    }
    val dateText = remember(state.dateUtcMillis) {
        TimeUtils.utcMillisToLocalDate(state.dateUtcMillis)
            .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))
    }
    val endDateText = remember(state.endDateUtcMillis) {
        TimeUtils.utcMillisToLocalDate(state.endDateUtcMillis)
            .format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))
    }
    val timeText = remember(state.hour, state.minute, state.second, showSecondsControl) {
        val pattern = if (showSecondsControl || state.second != 0) "h:mm:ss a" else "h:mm a"
        LocalTime.of(state.hour, state.minute, state.second)
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
            .lowercase(Locale.getDefault())
    }

    val previewReel = remember(state, previewTimeStr) {
        Reel(
            id = state.reelId ?: 0L,
            url = state.url,
            note = state.note.ifBlank { "Your note shows here" },
            categoryId = state.categoryId,
            scheduleType = state.type,
            time = previewTimeStr,
            daysOfWeek = state.selectedDays.sorted().joinToString(","),
            repeatInterval = state.repeatInterval,
            repeatUnit = state.repeatUnit,
            coverUri = state.coverUri,
            remindEnabled = state.remindEnabled,
            metaThumbnailUrl = state.metaThumbnailUrl
        )
    }

    ModalBottomSheet(
        onDismissRequest = attemptDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        scrimColor = Color(0x6604201F),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = if (isDark) DarkEdge else Color(0xFFCFE3E1)
            )
        },
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            if (state.loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = iconAccent)
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Preview + Link + Note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ReelPoster(
                        reel = previewReel,
                        category = currentCategory,
                        aspectRatio = 3f / 4f,
                        cornerRadius = 20.dp,
                        headlineSize = 13.sp,
                        playButtonSize = 0.dp,
                        modifier = Modifier.width(100.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.url,
                            onValueChange = onUrlChange,
                            placeholder = { Text("Paste link (Instagram, YouTube, X, Pinterest…)", fontSize = 13.sp, color = muteColor) },
                            singleLine = true,
                            isError = state.urlError != null,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TealDark,
                                unfocusedBorderColor = edgeColor,
                                focusedTextColor = inkColor,
                                unfocusedTextColor = inkColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (state.urlError != null) {
                            Text(
                                text = if (state.urlError == UrlError.EMPTY) {
                                    "Paste a valid HTTPS link"
                                } else {
                                    "Only valid HTTPS links work (Instagram, YouTube, X, Pinterest, web)"
                                },
                                color = RedDot,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            val duplicate = remember(state.url, existingReels, state.reelId) {
                                DuplicateDetector.findDuplicate(
                                    candidateUrl = state.url,
                                    existingReels = existingReels,
                                    excludeReelId = state.reelId
                                )
                            }
                            if (duplicate != null) {
                                val dupCollection = categories.firstOrNull { it.id == duplicate.categoryId }?.name ?: "Vault"
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "Already saved in $dupCollection. Saving will add a second copy.",
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = state.note,
                            onValueChange = onNoteChange,
                            placeholder = { Text("Why did you save it?", fontSize = 13.sp, color = muteColor) },
                            maxLines = 2,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TealDark,
                                unfocusedBorderColor = edgeColor,
                                focusedTextColor = inkColor,
                                unfocusedTextColor = inkColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.coverUri == null) "Add cover" else "Change cover", fontSize = 12.sp)
                            }
                            if (state.coverUri != null) {
                                TextButton(onClick = { onCoverChanged(null) }) {
                                    Text("Remove", fontSize = 12.sp, color = RedDot)
                                }
                            }
                        }
                    }
                }

                // Category Chips
                Text("Category", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = inkColor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        val selected = cat.id == selectedCategoryId
                        val colors = parseColorPair(cat.gradientStart, cat.gradientEnd)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) inkColor else chipBg)
                                .clickable { onCategoryChange(cat.id) }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(colors))
                            )
                            Text(
                                text = cat.name,
                                color = if (selected) sheetBg else inkColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .clickable { showNewCategoryInput = !showNewCategoryInput }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("+ New", color = inkColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }

                if (showNewCategoryInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            placeholder = { Text("Collection name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Button(
                            onClick = {
                                if (newCategoryName.isNotBlank()) {
                                    onAddNewCategory(newCategoryName.trim())
                                    newCategoryName = ""
                                    showNewCategoryInput = false
                                }
                            },
                            enabled = newCategoryName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TealDark,
                                contentColor = Color.White
                            )
                        ) { Text("Add") }
                    }
                }

                // Remind me switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(chipBg)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Remind me", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = inkColor)
                        Text(
                            text = if (state.remindEnabled) {
                                "Send a notification at the chosen time."
                            } else {
                                "Save to collection only — no alarm or repeat."
                            },
                            fontSize = 12.sp,
                            color = muteColor
                        )
                    }
                    Switch(
                        checked = state.remindEnabled,
                        onCheckedChange = onRemindEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = TealDark
                        )
                    )
                }

                if (state.remindEnabled) {
                    // A. Date and Time (with optional second precision when Seconds is selected)
                    Text("When", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = inkColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickChip("In 1 hour", chipBg, inkColor, onQuickInOneHour)
                        QuickChip("Tonight 8 pm", chipBg, inkColor, onQuickTonight8Pm)
                        QuickChip("Tomorrow 7 am", chipBg, inkColor, onQuickTomorrow7Am)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(1.dp, edgeColor, RoundedCornerShape(16.dp))
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = "Pick date", tint = iconAccent, modifier = Modifier.size(18.dp))
                            Text(dateText, color = inkColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(1.dp, edgeColor, RoundedCornerShape(16.dp))
                                .clickable { showTimePicker = true }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = "Pick time", tint = iconAccent, modifier = Modifier.size(18.dp))
                            Text(timeText, color = inkColor, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }

                    if (showSecondsControl) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(chipBg)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Start second (0–59)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = inkColor)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onSecondChange((state.second - 1).coerceAtLeast(0)) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Decrease start second", tint = inkColor)
                                }
                                Text(
                                    text = String.format(Locale.US, "%02ds", state.second),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    color = iconAccent,
                                    modifier = Modifier.width(42.dp),
                                    textAlign = TextAlign.Center
                                )
                                IconButton(
                                    onClick = { onSecondChange((state.second + 1).coerceAtMost(59)) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Increase start second", tint = inkColor)
                                }
                            }
                        }
                    }

                    if (state.onceInPast) {
                        Text(
                            text = state.validation.messageFor(ValidationField.START_TIME)
                                ?: "Pick a future date and time for a one-time reminder.",
                            color = RedDot,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // B. Repeat Presets (all shortcuts into the unified recurrence engine)
                    Text("Repeat", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = inkColor)
                    val repeatTypes = listOf(
                        ScheduleType.ONCE to "Once (no repeat)",
                        ScheduleType.DAILY to "Daily",
                        ScheduleType.WEEKLY to "Weekly",
                        ScheduleType.MONTHLY to "Monthly",
                        ScheduleType.YEARLY to "Yearly",
                        ScheduleType.CUSTOM to "Custom"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeatTypes.forEach { (type, label) ->
                            val on = state.type == type
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(CircleShape)
                                    .background(if (on) TealDark else chipBg)
                                    .clickable { onTypeChange(type) }
                                    .padding(horizontal = 15.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (on) Color.White else inkColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    if (state.type == ScheduleType.WEEKLY) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickChip("Every day", chipBg, inkColor) { onSetWeekdaysPreset((1..7).toSet()) }
                            QuickChip("Weekdays", chipBg, inkColor) { onSetWeekdaysPreset(setOf(1, 2, 3, 4, 5)) }
                            QuickChip("Weekends", chipBg, inkColor) { onSetWeekdaysPreset(setOf(6, 7)) }
                        }
                        WeekdayChipRow(
                            selectedDays = state.selectedDays,
                            sheetBg = chipBg,
                            inkColor = inkColor,
                            onToggle = onToggleDay
                        )
                        if (state.noDaysSelected) {
                            Text("Select at least one weekday.", color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // C. Expandable Custom Repeat Card
                    if (state.type == ScheduleType.CUSTOM) {
                        CustomRepeatCard(
                            state = state,
                            isDark = isDark,
                            sheetBg = sheetBg,
                            cardBg = cardBg,
                            inkColor = inkColor,
                            muteColor = muteColor,
                            edgeColor = edgeColor,
                            accent = iconAccent,
                            onTabChange = onCustomTabChange,
                            onIntervalTextChange = onRepeatIntervalTextChange,
                            onStepInterval = onStepInterval,
                            onUnitChange = onRepeatUnitChange,
                            onPreset = onCustomPreset,
                            onToggleCompound = onToggleCompound,
                            onCompoundFieldsChange = onCompoundFieldsChange,
                            onToggleDay = onToggleDay,
                            onSetWeekdaysPreset = onSetWeekdaysPreset,
                            onMonthlyPatternChange = onMonthlyPatternChange,
                            onToggleMonthDay = onToggleMonthDay,
                            onToggleMonth = onToggleMonth,
                            onOrdinalChange = onOrdinalChange,
                            onMissingDayPolicyChange = onMissingDayPolicyChange,
                            onLeapDayPolicyChange = onLeapDayPolicyChange,
                            onAddSpecificDate = onAddSpecificDate,
                            onRemoveSpecificDate = onRemoveSpecificDate,
                            onAddTimeOfDay = onAddTimeOfDay,
                            onRemoveTimeOfDay = onRemoveTimeOfDay
                        )
                    }

                    // D. Advanced Options (collapsed by default)
                    if (state.type != ScheduleType.ONCE) {
                        AdvancedOptionsSection(
                            state = state,
                            isDark = isDark,
                            sheetBg = sheetBg,
                            cardBg = cardBg,
                            inkColor = inkColor,
                            muteColor = muteColor,
                            edgeColor = edgeColor,
                            accent = iconAccent,
                            onToggleExpanded = onToggleAdvancedExpanded,
                            onTimeWindowEnabled = onTimeWindowEnabled,
                            onTimeWindowStart = onTimeWindowStart,
                            onTimeWindowEnd = onTimeWindowEnd,
                            onTimeWindowMode = onTimeWindowMode,
                            onAddExcludedDate = onAddExcludedDate,
                            onRemoveExcludedDate = onRemoveExcludedDate,
                            onAddExcludedRange = onAddExcludedRange,
                            onRemoveExcludedRange = onRemoveExcludedRange,
                            onToggleExcludedWeekday = onToggleExcludedWeekday,
                            onTimezoneChange = onTimezoneChange,
                            onMissedPolicyChange = onMissedPolicyChange
                        )
                    }

                    // E. Single source of truth: Ends section
                    if (state.type != ScheduleType.ONCE) {
                        Text("Ends", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = inkColor)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EndType.entries.forEach { endType ->
                                val on = state.endType == endType
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(CircleShape)
                                        .background(if (on) TealDark else chipBg)
                                        .clickable { onEndTypeChange(endType) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = endType.label,
                                        color = if (on) Color.White else inkColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        if (state.endType == EndType.ON_DATE) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(chipBg)
                                    .clickable { showEndDatePicker = true }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = iconAccent, modifier = Modifier.size(16.dp))
                                Text("End date: $endDateText (inclusive)", color = inkColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            state.validation.messageFor(ValidationField.END_DATE)?.let {
                                Text(it, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else if (state.endType == EndType.AFTER_COUNT) {
                            val endCountErr = state.validation.messageFor(ValidationField.END_COUNT)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("Stop after", color = inkColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    IconButton(
                                        onClick = { onEndAfterCountChange((state.endAfterCount - 1).coerceAtLeast(1)) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Outlined.Remove, contentDescription = "Decrease count", tint = inkColor)
                                    }
                                    OutlinedTextField(
                                        value = state.endAfterCountText,
                                        onValueChange = onEndAfterCountTextChange,
                                        singleLine = true,
                                        isError = endCountErr != null,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = androidx.compose.ui.text.TextStyle(
                                            textAlign = TextAlign.Center,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            color = inkColor
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .width(76.dp)
                                            .semantics { contentDescription = "Total occurrence count" }
                                    )
                                    IconButton(
                                        onClick = { onEndAfterCountChange(state.endAfterCount + 1) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = "Increase count", tint = inkColor)
                                    }
                                    Text("times", color = inkColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(
                                    text = "Start occurrence counts as #1.",
                                    color = muteColor,
                                    fontSize = 11.sp
                                )
                                if (endCountErr != null) {
                                    Text(endCountErr, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Single-occurrence skip action when editing an existing recurring reminder
                        if (state.reelId != null && state.previewAt != null) {
                            OutlinedButton(
                                onClick = onSkipNextDate,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, edgeColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp), tint = iconAccent)
                                Spacer(Modifier.width(6.dp))
                                Text("Skip next occurrence only (keep series)", fontSize = 12.sp, color = inkColor, fontWeight = FontWeight.SemiBold)
                            }
                            state.skippedNotice?.let {
                                Text(it, fontSize = 12.sp, color = iconAccent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // F. Live Schedule Summary & Expandable Upcoming Occurrences Preview
                SchedulePreviewCard(
                    state = state,
                    cardBg = cardBg,
                    sheetBg = sheetBg,
                    inkColor = inkColor,
                    muteColor = muteColor,
                    edgeColor = edgeColor,
                    accent = iconAccent
                )
            }

            HorizontalDivider(color = edgeColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetBg)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = attemptDismiss,
                    border = BorderStroke(1.dp, edgeColor),
                    modifier = Modifier
                        .weight(0.38f)
                        .height(52.dp),
                    shape = CircleShape
                ) {
                    Text("Cancel", fontWeight = FontWeight.Bold, color = inkColor)
                }
                Button(
                    onClick = onSave,
                    enabled = !state.isSaving && (!state.remindEnabled || state.validation.isValid),
                    modifier = Modifier
                        .weight(0.62f)
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealDark,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = when {
                            state.reelId != null -> stringResource(R.string.save_edit)
                            !state.remindEnabled -> "Save to Vault"
                            else -> stringResource(R.string.save_new)
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                }
            }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = if (isDark) DarkB2 else Color.White,
            title = { Text("Discard changes?", fontWeight = FontWeight.ExtraBold, color = inkColor) },
            text = { Text("Your schedule edits haven't been saved yet.", color = muteColor) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    }
                ) { Text("Discard", color = RedDot, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing", color = iconAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showDatePicker) {
        ThemedDatePickerDialog(
            initialMillis = state.dateUtcMillis,
            isDark = isDark,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                onDateSelected(it)
                showDatePicker = false
            }
        )
    }

    if (showEndDatePicker) {
        ThemedDatePickerDialog(
            initialMillis = state.endDateUtcMillis,
            isDark = isDark,
            onDismiss = { showEndDatePicker = false },
            onConfirm = {
                onEndDateSelected(it)
                showEndDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        ThemedTimePickerDialog(
            title = "Pick time",
            initialHour = state.hour,
            initialMinute = state.minute,
            is24Hour = DateFormat.is24HourFormat(context),
            isDark = isDark,
            inkColor = inkColor,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                onTimeSelected(h, m)
                showTimePicker = false
            }
        )
    }
}

@Composable
private fun QuickChip(
    label: String,
    bg: Color,
    ink: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = ink,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    }
}
