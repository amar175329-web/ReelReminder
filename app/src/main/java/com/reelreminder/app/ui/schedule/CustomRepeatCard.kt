package com.reelreminder.app.ui.schedule

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.schedule.DateRange
import com.reelreminder.app.schedule.DeliveryCapabilityReport
import com.reelreminder.app.schedule.DeliveryTier
import com.reelreminder.app.schedule.LeapDayPolicy
import com.reelreminder.app.schedule.MissingDayPolicy
import com.reelreminder.app.schedule.MissedOccurrencePolicy
import com.reelreminder.app.schedule.MonthlyPatternType
import com.reelreminder.app.schedule.OrdinalWeekday
import com.reelreminder.app.schedule.TimeWindowMode
import com.reelreminder.app.schedule.ValidationField
import com.reelreminder.app.ui.theme.DarkB2
import com.reelreminder.app.ui.theme.RedDot
import com.reelreminder.app.ui.theme.ReelReminderTheme
import com.reelreminder.app.ui.theme.TealDark
import com.reelreminder.app.ui.theme.TealPrimary
import com.reelreminder.app.ui.theme.ThemeMode
import com.reelreminder.app.util.TimeUtils
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val WEEKDAY_ITEMS = listOf(
    1 to ("M" to "Monday"),
    2 to ("T" to "Tuesday"),
    3 to ("W" to "Wednesday"),
    4 to ("T" to "Thursday"),
    5 to ("F" to "Friday"),
    6 to ("S" to "Saturday"),
    7 to ("S" to "Sunday")
)

private val ORDINAL_ITEMS = listOf(
    1 to "1st",
    2 to "2nd",
    3 to "3rd",
    4 to "4th",
    5 to "5th",
    OrdinalWeekday.LAST to "Last"
)

private val COMMON_TIMEZONES = listOf(
    "UTC",
    "Asia/Kolkata",
    "Asia/Dubai",
    "Asia/Singapore",
    "Asia/Tokyo",
    "Europe/London",
    "Europe/Paris",
    "Europe/Berlin",
    "America/New_York",
    "America/Chicago",
    "America/Denver",
    "America/Los_Angeles",
    "Australia/Sydney"
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CustomRepeatCard(
    state: ScheduleUiState,
    isDark: Boolean,
    sheetBg: Color,
    cardBg: Color,
    inkColor: Color,
    muteColor: Color,
    edgeColor: Color,
    accent: Color,
    onTabChange: (CustomRepeatTab) -> Unit,
    onIntervalTextChange: (String) -> Unit,
    onStepInterval: (Int) -> Unit,
    onUnitChange: (RepeatUnit) -> Unit,
    onPreset: (Int, RepeatUnit) -> Unit,
    onToggleCompound: (Boolean) -> Unit,
    onCompoundFieldsChange: (String, String, String) -> Unit,
    onToggleDay: (Int) -> Unit,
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
    onRemoveTimeOfDay: (String) -> Unit
) {
    val context = LocalContext.current
    var showSpecificDatePicker by remember { mutableStateOf(false) }
    var showAddTimePicker by remember { mutableStateOf(false) }
    var compoundExpanded by remember { mutableStateOf(state.useCompoundInterval) }
    LaunchedEffect(state.useCompoundInterval) {
        if (state.useCompoundInterval) compoundExpanded = true
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, edgeColor, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Custom Repeat",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = inkColor
            )
            Text(
                text = "Create your own schedule — any time, any way!",
                fontSize = 12.sp,
                color = muteColor
            )
        }

        // Segmented tabs: Repeat Every | Repeat On
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(sheetBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CustomRepeatTab.entries.forEach { tab ->
                val selected = state.customTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .background(if (selected) TealDark else Color.Transparent)
                        .clickable(role = Role.Tab) { onTabChange(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) Color.White else inkColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        when (state.customTab) {
            CustomRepeatTab.REPEAT_EVERY -> {
                val intervalError = state.validation.messageFor(ValidationField.INTERVAL)
                val compoundError = state.validation.messageFor(ValidationField.COMPOUND)

                // [ − ] [ editable number ] [ + ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    IconButton(
                        onClick = { onStepInterval(-1) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(sheetBg)
                    ) {
                        Icon(
                            Icons.Outlined.Remove,
                            contentDescription = "Decrease interval",
                            tint = inkColor
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = state.repeatIntervalText,
                        onValueChange = onIntervalTextChange,
                        singleLine = true,
                        isError = intervalError != null && !state.useCompoundInterval,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            color = inkColor
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealDark,
                            unfocusedBorderColor = edgeColor,
                            errorBorderColor = RedDot,
                            focusedContainerColor = sheetBg,
                            unfocusedContainerColor = sheetBg
                        ),
                        modifier = Modifier
                            .width(96.dp)
                            .semantics { contentDescription = "Repeat interval number" }
                    )
                    Spacer(Modifier.width(10.dp))
                    IconButton(
                        onClick = { onStepInterval(1) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(sheetBg)
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "Increase interval",
                            tint = inkColor
                        )
                    }
                }

                if (intervalError != null && !state.useCompoundInterval) {
                    Text(
                        text = intervalError,
                        color = RedDot,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // 8 Units in 2 clean rows of 4
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatUnit.entries.chunked(4).forEach { rowUnits ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowUnits.forEach { unit ->
                                val selected = !state.useCompoundInterval && state.repeatUnit == unit
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) TealDark else sheetBg)
                                        .border(
                                            1.dp,
                                            if (selected) TealDark else edgeColor,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onUnitChange(unit) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.label,
                                        color = if (selected) Color.White else inkColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Live interval sentence
                if (state.intervalSentence.isNotBlank() && intervalError == null && compoundError == null) {
                    Text(
                        text = state.intervalSentence,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                // Optional quick picks
                Text("Quick picks", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = muteColor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmallPill("17 sec", false, sheetBg, inkColor) { onPreset(17, RepeatUnit.SECONDS) }
                    SmallPill("5 min", false, sheetBg, inkColor) { onPreset(5, RepeatUnit.MINUTES) }
                    SmallPill("2 hr", false, sheetBg, inkColor) { onPreset(2, RepeatUnit.HOURS) }
                    SmallPill("2 wk", false, sheetBg, inkColor) { onPreset(2, RepeatUnit.WEEKS) }
                    SmallPill("3 mo", false, sheetBg, inkColor) { onPreset(3, RepeatUnit.MONTHS) }
                    SmallPill("5 yr", false, sheetBg, inkColor) { onPreset(5, RepeatUnit.YEARS) }
                    SmallPill("1 decade", false, sheetBg, inkColor) { onPreset(1, RepeatUnit.DECADES) }
                }

                // Optional Compound Interval builder
                HorizontalDivider(color = edgeColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { compoundExpanded = !compoundExpanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Compound interval (e.g. 1h 30m)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = inkColor
                    )
                    Icon(
                        if (compoundExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = muteColor
                    )
                }
                AnimatedVisibility(visible = compoundExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Use compound interval", fontSize = 12.sp, color = inkColor)
                            Switch(
                                checked = state.useCompoundInterval,
                                onCheckedChange = onToggleCompound,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = TealDark
                                )
                            )
                        }
                        if (state.useCompoundInterval) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.compoundHoursText,
                                    onValueChange = { onCompoundFieldsChange(it, state.compoundMinutesText, state.compoundSecondsText) },
                                    label = { Text("Hrs", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = state.compoundMinutesText,
                                    onValueChange = { onCompoundFieldsChange(state.compoundHoursText, it, state.compoundSecondsText) },
                                    label = { Text("Min", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = state.compoundSecondsText,
                                    onValueChange = { onCompoundFieldsChange(state.compoundHoursText, state.compoundMinutesText, it) },
                                    label = { Text("Sec", fontSize = 11.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            if (compoundError != null) {
                                Text(compoundError, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            CustomRepeatTab.REPEAT_ON -> {
                // Weekly / Day filtering
                if (state.repeatUnit != RepeatUnit.MONTHS &&
                    state.repeatUnit != RepeatUnit.YEARS &&
                    state.repeatUnit != RepeatUnit.DECADES
                ) {
                    Text("Days of week", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmallPill(
                            "Every day",
                            state.selectedDays.size == 7,
                            sheetBg,
                            inkColor
                        ) { onSetWeekdaysPreset((1..7).toSet()) }
                        SmallPill(
                            "Weekdays",
                            state.selectedDays == setOf(1, 2, 3, 4, 5),
                            sheetBg,
                            inkColor
                        ) { onSetWeekdaysPreset(setOf(1, 2, 3, 4, 5)) }
                        SmallPill(
                            "Weekends",
                            state.selectedDays == setOf(6, 7),
                            sheetBg,
                            inkColor
                        ) { onSetWeekdaysPreset(setOf(6, 7)) }
                        if (state.repeatUnit != RepeatUnit.WEEKS) {
                            SmallPill(
                                "Any day",
                                !state.customWeekdayFilterEnabled || state.selectedDays.isEmpty(),
                                sheetBg,
                                inkColor
                            ) { onSetWeekdaysPreset(emptySet()) }
                        }
                    }
                    WeekdayChipRow(
                        selectedDays = state.selectedDays,
                        sheetBg = sheetBg,
                        inkColor = inkColor,
                        onToggle = onToggleDay
                    )
                    state.validation.messageFor(ValidationField.WEEKDAYS)?.let {
                        Text(it, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Monthly pattern controls
                if (state.repeatUnit == RepeatUnit.MONTHS) {
                    Text("Monthly pattern", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonthlyPatternType.entries.forEach { pattern ->
                            SmallPill(
                                pattern.label,
                                state.monthlyPattern == pattern,
                                sheetBg,
                                inkColor
                            ) { onMonthlyPatternChange(pattern) }
                        }
                    }
                    when (state.monthlyPattern) {
                        MonthlyPatternType.SPECIFIC_DAYS -> {
                            MonthDayGrid(
                                selectedDays = state.monthDays,
                                sheetBg = sheetBg,
                                inkColor = inkColor,
                                onToggle = onToggleMonthDay
                            )
                            if (state.monthDays.any { it >= 29 }) {
                                Text("If month has fewer days:", fontSize = 12.sp, color = muteColor, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MissingDayPolicy.entries.forEach { policy ->
                                        SmallPill(
                                            policy.label,
                                            state.missingDayPolicy == policy,
                                            sheetBg,
                                            inkColor
                                        ) { onMissingDayPolicyChange(policy) }
                                    }
                                }
                            }
                        }
                        MonthlyPatternType.ORDINAL_WEEKDAY -> {
                            OrdinalWeekdayPicker(
                                selectedOrdinal = state.ordinalValue,
                                selectedWeekday = state.ordinalWeekday,
                                sheetBg = sheetBg,
                                inkColor = inkColor,
                                onChange = onOrdinalChange
                            )
                        }
                        MonthlyPatternType.LAST_DAY_OF_MONTH -> {
                            Text(
                                "Repeats on the final calendar day of each matching month (28/29/30/31).",
                                fontSize = 12.sp,
                                color = muteColor
                            )
                        }
                    }
                }

                // Yearly / Decades pattern controls
                if (state.repeatUnit == RepeatUnit.YEARS || state.repeatUnit == RepeatUnit.DECADES) {
                    Text("Months", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Month.entries.forEach { m ->
                            val label = m.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                            SmallPill(label, m.value in state.selectedMonths, sheetBg, inkColor) {
                                onToggleMonth(m.value)
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonthlyPatternType.entries.forEach { pattern ->
                            SmallPill(
                                if (pattern == MonthlyPatternType.SPECIFIC_DAYS) "Day of month" else pattern.label,
                                state.monthlyPattern == pattern,
                                sheetBg,
                                inkColor
                            ) { onMonthlyPatternChange(pattern) }
                        }
                    }
                    when (state.monthlyPattern) {
                        MonthlyPatternType.SPECIFIC_DAYS -> {
                            MonthDayGrid(
                                selectedDays = state.monthDays,
                                sheetBg = sheetBg,
                                inkColor = inkColor,
                                onToggle = onToggleMonthDay
                            )
                            if (2 in state.selectedMonths && 29 in state.monthDays) {
                                Text("In non-leap years (Feb 29):", fontSize = 12.sp, color = muteColor, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LeapDayPolicy.entries.forEach { policy ->
                                        SmallPill(
                                            policy.label,
                                            state.leapDayPolicy == policy,
                                            sheetBg,
                                            inkColor
                                        ) { onLeapDayPolicyChange(policy) }
                                    }
                                }
                            }
                        }
                        MonthlyPatternType.ORDINAL_WEEKDAY -> {
                            OrdinalWeekdayPicker(
                                selectedOrdinal = state.ordinalValue,
                                selectedWeekday = state.ordinalWeekday,
                                sheetBg = sheetBg,
                                inkColor = inkColor,
                                onChange = onOrdinalChange
                            )
                        }
                        MonthlyPatternType.LAST_DAY_OF_MONTH -> {
                            Text("Runs on the last day of each selected month.", fontSize = 12.sp, color = muteColor)
                        }
                    }
                }

                // Specific calendar dates
                HorizontalDivider(color = edgeColor)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Specific dates (optional)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                    TextButton(onClick = { showSpecificDatePicker = true }) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                        Spacer(Modifier.width(4.dp))
                        Text("Add date", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                if (state.specificDates.isNotEmpty()) {
                    Text(
                        text = "Specific dates override the Repeat Every interval.",
                        fontSize = 11.sp,
                        color = muteColor
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.specificDates.forEach { iso ->
                            RemovableChip(iso, sheetBg, inkColor) { onRemoveSpecificDate(iso) }
                        }
                    }
                }

                // Multiple times of day (calendar-based rules)
                if (!state.useCompoundInterval && !state.repeatUnit.isElapsedTime) {
                    HorizontalDivider(color = edgeColor)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Times of day", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                        TextButton(onClick = { showAddTimePicker = true }) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Add time", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    val shownTimes = state.timesOfDay.ifEmpty {
                        listOf(TimeUtils.formatTimeValue(state.hour, state.minute, state.second, state.second != 0))
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        shownTimes.forEach { t ->
                            val removable = state.timesOfDay.size > 1
                            if (removable) {
                                RemovableChip(formatFriendlyTime(t), sheetBg, inkColor) { onRemoveTimeOfDay(t) }
                            } else {
                                SmallPill(formatFriendlyTime(t), true, sheetBg, inkColor) {}
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpecificDatePicker) {
        ThemedDatePickerDialog(
            initialMillis = state.dateUtcMillis,
            isDark = isDark,
            onDismiss = { showSpecificDatePicker = false },
            onConfirm = {
                onAddSpecificDate(it)
                showSpecificDatePicker = false
            }
        )
    }

    if (showAddTimePicker) {
        val pickerBg = if (isDark) DarkB2 else Color.White
        val pickerAction = if (isDark) TealPrimary else TealDark
        ReelReminderTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
            val timeState = rememberTimePickerState(
                initialHour = state.hour,
                initialMinute = state.minute,
                is24Hour = DateFormat.is24HourFormat(context)
            )
            AlertDialog(
                onDismissRequest = { showAddTimePicker = false },
                containerColor = pickerBg,
                title = { Text("Add time of day", fontWeight = FontWeight.ExtraBold, color = inkColor) },
                text = { TimePicker(state = timeState) },
                confirmButton = {
                    TextButton(onClick = {
                        onAddTimeOfDay(timeState.hour, timeState.minute, 0)
                        showAddTimePicker = false
                    }) { Text("Add", fontWeight = FontWeight.Bold, color = pickerAction) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddTimePicker = false }) {
                        Text("Cancel", color = pickerAction)
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AdvancedOptionsSection(
    state: ScheduleUiState,
    isDark: Boolean,
    sheetBg: Color,
    cardBg: Color,
    inkColor: Color,
    muteColor: Color,
    edgeColor: Color,
    accent: Color,
    onToggleExpanded: () -> Unit,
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
    onMissedPolicyChange: (MissedOccurrencePolicy) -> Unit
) {
    val context = LocalContext.current
    var showExcludeDatePicker by remember { mutableStateOf(false) }
    var rangeStartMillis by remember { mutableStateOf<Long?>(null) }
    var showRangeStartPicker by remember { mutableStateOf(false) }
    var showRangeEndPicker by remember { mutableStateOf(false) }
    var showWinStartPicker by remember { mutableStateOf(false) }
    var showWinEndPicker by remember { mutableStateOf(false) }
    var showTzDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(1.dp, edgeColor, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Advanced Options (Optional)",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = inkColor
            )
            Icon(
                if (state.advancedExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (state.advancedExpanded) "Collapse advanced options" else "Expand advanced options",
                tint = muteColor
            )
        }

        AnimatedVisibility(visible = state.advancedExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = edgeColor)

                // A. Time Window
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Time window", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                        Text("Restrict reminders to a daily time range.", fontSize = 11.sp, color = muteColor)
                    }
                    Switch(
                        checked = state.timeWindowEnabled,
                        onCheckedChange = onTimeWindowEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = TealDark)
                    )
                }
                if (state.timeWindowEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showWinStartPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, edgeColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("From ${formatFriendlyTime(state.timeWindowStart)}", fontSize = 12.sp, color = inkColor)
                        }
                        OutlinedButton(
                            onClick = { showWinEndPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, edgeColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("To ${formatFriendlyTime(state.timeWindowEnd)}", fontSize = 12.sp, color = inkColor)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimeWindowMode.entries.forEach { mode ->
                            SmallPill(mode.label, state.timeWindowMode == mode, sheetBg, inkColor) {
                                onTimeWindowMode(mode)
                            }
                        }
                    }
                    state.validation.messageFor(ValidationField.TIME_WINDOW)?.let {
                        Text(it, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                HorizontalDivider(color = edgeColor)

                // B. Exclusion Dates & Ranges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Excluded dates", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                    Row {
                        TextButton(onClick = { showExcludeDatePicker = true }) {
                            Text("+ Date", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { showRangeStartPicker = true }) {
                            Text("+ Range", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (state.excludedDates.isNotEmpty() || state.excludedDateRanges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.excludedDates.forEach { iso ->
                            RemovableChip(iso, sheetBg, inkColor) { onRemoveExcludedDate(iso) }
                        }
                        state.excludedDateRanges.forEach { r ->
                            RemovableChip("${r.startDateIso} → ${r.endDateIso}", sheetBg, inkColor) {
                                onRemoveExcludedRange(r)
                            }
                        }
                    }
                }

                // C. Excluded Weekdays
                Text("Exclude weekdays", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                WeekdayChipRow(
                    selectedDays = state.excludedWeekdays,
                    sheetBg = sheetBg,
                    inkColor = inkColor,
                    onToggle = onToggleExcludedWeekday
                )
                state.validation.messageFor(ValidationField.EXCLUSIONS)?.let {
                    Text(it, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                HorizontalDivider(color = edgeColor)

                // E. Timezone
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(sheetBg)
                        .clickable { showTzDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Public, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Column {
                            Text("Timezone", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = inkColor)
                            Text(state.timezoneId, fontSize = 12.sp, color = muteColor)
                        }
                    }
                    Text("Change", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                // F. Missed occurrence policy
                Text("If device was off (missed occurrences)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = inkColor)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MissedOccurrencePolicy.entries.forEach { policy ->
                        SmallPill(policy.label, state.missedPolicy == policy, sheetBg, inkColor) {
                            onMissedPolicyChange(policy)
                        }
                    }
                }
            }
        }
    }

    if (showExcludeDatePicker) {
        ThemedDatePickerDialog(
            initialMillis = state.dateUtcMillis,
            isDark = isDark,
            onDismiss = { showExcludeDatePicker = false },
            onConfirm = {
                onAddExcludedDate(it)
                showExcludeDatePicker = false
            }
        )
    }

    if (showRangeStartPicker) {
        ThemedDatePickerDialog(
            initialMillis = state.dateUtcMillis,
            isDark = isDark,
            onDismiss = { showRangeStartPicker = false },
            onConfirm = {
                rangeStartMillis = it
                showRangeStartPicker = false
                showRangeEndPicker = true
            }
        )
    }

    if (showRangeEndPicker) {
        val start = rangeStartMillis ?: state.dateUtcMillis
        ThemedDatePickerDialog(
            initialMillis = start,
            isDark = isDark,
            onDismiss = { showRangeEndPicker = false },
            onConfirm = {
                onAddExcludedRange(start, it)
                showRangeEndPicker = false
            }
        )
    }

    if (showWinStartPicker) {
        val parsed = TimeUtils.parseTime(state.timeWindowStart) ?: LocalTime.of(9, 0)
        ThemedTimePickerDialog(
            title = "Window start",
            initialHour = parsed.hour,
            initialMinute = parsed.minute,
            is24Hour = DateFormat.is24HourFormat(context),
            isDark = isDark,
            inkColor = inkColor,
            onDismiss = { showWinStartPicker = false },
            onConfirm = { h, m ->
                onTimeWindowStart(TimeUtils.formatTimeValue(h, m))
                showWinStartPicker = false
            }
        )
    }

    if (showWinEndPicker) {
        val parsed = TimeUtils.parseTime(state.timeWindowEnd) ?: LocalTime.of(17, 0)
        ThemedTimePickerDialog(
            title = "Window end",
            initialHour = parsed.hour,
            initialMinute = parsed.minute,
            is24Hour = DateFormat.is24HourFormat(context),
            isDark = isDark,
            inkColor = inkColor,
            onDismiss = { showWinEndPicker = false },
            onConfirm = { h, m ->
                onTimeWindowEnd(TimeUtils.formatTimeValue(h, m))
                showWinEndPicker = false
            }
        )
    }

    if (showTzDialog) {
        var search by remember { mutableStateOf("") }
        val deviceZone = ZoneId.systemDefault().id
        val allZones = remember(deviceZone) {
            (listOf(deviceZone) + COMMON_TIMEZONES + ZoneId.getAvailableZoneIds().sorted()).distinct()
        }
        val filtered = remember(search, allZones) {
            val q = search.trim()
            if (q.isEmpty()) allZones.take(40)
            else allZones.filter { it.contains(q, ignoreCase = true) }.take(40)
        }
        AlertDialog(
            onDismissRequest = { showTzDialog = false },
            containerColor = if (isDark) DarkB2 else Color.White,
            title = { Text("Choose timezone", fontWeight = FontWeight.ExtraBold, color = inkColor) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search city or zone…", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        filtered.forEach { tz ->
                            val selected = tz == state.timezoneId
                            val label = if (tz == deviceZone) "$tz (Device)" else tz
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) TealDark.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        onTimezoneChange(tz)
                                        showTzDialog = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) accent else inkColor,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTzDialog = false }) {
                    Text("Close", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun SchedulePreviewCard(
    state: ScheduleUiState,
    cardBg: Color,
    sheetBg: Color,
    inkColor: Color,
    muteColor: Color,
    edgeColor: Color,
    accent: Color
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(cardBg)
            .border(1.dp, edgeColor, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.summaryText.isNotBlank()) {
            Text(
                text = state.summaryText,
                color = inkColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        if (!state.validation.isValid && state.remindEnabled) {
            state.validation.errors.forEach { err ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = RedDot, modifier = Modifier.size(16.dp))
                    Text(err.message, color = RedDot, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        state.capabilityReport?.let { report ->
            CapabilityNoticeBanner(report = report, sheetBg = sheetBg, inkColor = inkColor, muteColor = muteColor, accent = accent)
        }

        if (state.upcomingPreview.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Next ${state.upcomingPreview.size} occurrence${if (state.upcomingPreview.size == 1) "" else "s"}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Icon(
                    if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Hide upcoming occurrences" else "Show upcoming occurrences",
                    tint = accent
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.upcomingPreview.forEach { item ->
                        Text(
                            text = "${item.number}. ${item.formatted}",
                            fontSize = 12.sp,
                            color = inkColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityNoticeBanner(
    report: DeliveryCapabilityReport,
    sheetBg: Color,
    inkColor: Color,
    muteColor: Color,
    accent: Color
) {
    val isDark = com.reelreminder.app.ui.theme.LocalAppDarkTheme.current
    val warningColor = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val iconColor = when (report.tier) {
        DeliveryTier.EXACT_ALARM_SUPPORTED -> accent
        DeliveryTier.EXACT_FOREGROUND_ONLY,
        DeliveryTier.INEXACT_BEST_EFFORT -> warningColor
        DeliveryTier.NOTIFICATIONS_BLOCKED -> RedDot
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(sheetBg)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (report.tier == DeliveryTier.EXACT_ALARM_SUPPORTED) Icons.Outlined.Info else Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(16.dp).padding(top = 1.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(report.headline, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = inkColor)
            Text(report.detail, fontSize = 11.sp, color = muteColor)
            report.warnings.forEach { warning ->
                Text("• $warning", fontSize = 11.sp, color = warningColor)
            }
        }
    }
}

@Composable
fun WeekdayChipRow(
    selectedDays: Set<Int>,
    sheetBg: Color,
    inkColor: Color,
    onToggle: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        WEEKDAY_ITEMS.forEach { (dayNum, pair) ->
            val (shortLabel, fullName) = pair
            val on = dayNum in selectedDays
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (on) TealDark else sheetBg)
                    .clickable(onClick = { onToggle(dayNum) })
                    .semantics { contentDescription = "$fullName, ${if (on) "selected" else "not selected"}" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = shortLabel,
                    color = if (on) Color.White else inkColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthDayGrid(
    selectedDays: Set<Int>,
    sheetBg: Color,
    inkColor: Color,
    onToggle: (Int) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        (1..31).forEach { day ->
            val on = day in selectedDays
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (on) TealDark else sheetBg)
                    .clickable { onToggle(day) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$day",
                    color = if (on) Color.White else inkColor,
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrdinalWeekdayPicker(
    selectedOrdinal: Int,
    selectedWeekday: Int,
    sheetBg: Color,
    inkColor: Color,
    onChange: (Int, Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ORDINAL_ITEMS.forEach { (ord, label) ->
                SmallPill(label, selectedOrdinal == ord, sheetBg, inkColor) {
                    onChange(ord, selectedWeekday)
                }
            }
        }
        WeekdayChipRow(
            selectedDays = setOf(selectedWeekday),
            sheetBg = sheetBg,
            inkColor = inkColor,
            onToggle = { wd -> onChange(selectedOrdinal, wd) }
        )
    }
}

@Composable
private fun SmallPill(
    label: String,
    selected: Boolean,
    bg: Color,
    ink: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .background(if (selected) TealDark else bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else ink,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun RemovableChip(
    label: String,
    bg: Color,
    ink: Color,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(start = 11.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, color = ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Icon(
            Icons.Outlined.Close,
            contentDescription = "Remove $label",
            tint = ink,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemove)
                .padding(2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemedDatePickerDialog(
    initialMillis: Long,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val pickerBg = if (isDark) DarkB2 else Color.White
    val pickerAction = if (isDark) TealPrimary else TealDark
    ReelReminderTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = onDismiss,
            colors = DatePickerDefaults.colors(containerColor = pickerBg),
            confirmButton = {
                TextButton(onClick = { pickerState.selectedDateMillis?.let(onConfirm) }) {
                    Text("OK", fontWeight = FontWeight.Bold, color = pickerAction)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = pickerAction)
                }
            }
        ) {
            DatePicker(state = pickerState, colors = DatePickerDefaults.colors(containerColor = pickerBg))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemedTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    is24Hour: Boolean,
    isDark: Boolean,
    inkColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    val pickerBg = if (isDark) DarkB2 else Color.White
    val pickerAction = if (isDark) TealPrimary else TealDark
    ReelReminderTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
        val timeState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = pickerBg,
            title = { Text(title, fontWeight = FontWeight.ExtraBold, color = inkColor) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = { onConfirm(timeState.hour, timeState.minute) }) {
                    Text("OK", fontWeight = FontWeight.Bold, color = pickerAction)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = pickerAction)
                }
            }
        )
    }
}

private fun formatFriendlyTime(raw: String): String {
    val parsed = TimeUtils.parseTime(raw) ?: return raw
    val pattern = if (parsed.second != 0) "h:mm:ss a" else "h:mm a"
    return parsed.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)).lowercase(Locale.ENGLISH)
}
