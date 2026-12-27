package com.reelreminder.app.ui.schedule

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.reelreminder.app.ReelReminderApplication
import com.reelreminder.app.alarm.AlarmScheduler
import com.reelreminder.app.cloud.CloudBackupScheduler
import com.reelreminder.app.data.EndType
import com.reelreminder.app.data.Reel
import com.reelreminder.app.data.ReelRepository
import com.reelreminder.app.data.RepeatUnit
import com.reelreminder.app.data.ScheduleType
import com.reelreminder.app.schedule.CalendarRule
import com.reelreminder.app.schedule.CompoundInterval
import com.reelreminder.app.schedule.DateRange
import com.reelreminder.app.schedule.DeliveryCapabilityReport
import com.reelreminder.app.schedule.LeapDayPolicy
import com.reelreminder.app.schedule.MissingDayPolicy
import com.reelreminder.app.schedule.MissedOccurrencePolicy
import com.reelreminder.app.schedule.MonthlyPatternType
import com.reelreminder.app.schedule.OccurrencePreviewItem
import com.reelreminder.app.schedule.OrdinalWeekday
import com.reelreminder.app.schedule.PlatformCapabilityChecker
import com.reelreminder.app.schedule.RecurrenceCalculator
import com.reelreminder.app.schedule.RecurrenceCodec
import com.reelreminder.app.schedule.RecurrenceEnd
import com.reelreminder.app.schedule.RecurrenceRule
import com.reelreminder.app.schedule.RecurrenceRuleType
import com.reelreminder.app.schedule.SchedulePreviewGenerator
import com.reelreminder.app.schedule.ScheduleValidationResult
import com.reelreminder.app.schedule.ScheduleValidator
import com.reelreminder.app.schedule.TimeWindow
import com.reelreminder.app.schedule.TimeWindowMode
import com.reelreminder.app.schedule.ValidationField
import com.reelreminder.app.util.LinkParser
import com.reelreminder.app.util.OEmbedClient
import com.reelreminder.app.util.ReelLifecycleLogic
import com.reelreminder.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UrlError {
    EMPTY,
    INVALID
}

enum class CustomRepeatTab(val label: String) {
    REPEAT_EVERY("Repeat Every"),
    REPEAT_ON("Repeat On")
}

data class ScheduleUiState(
    val loading: Boolean = true,
    val reelId: Long? = null,
    val url: String = "",
    val note: String = "",
    val categoryId: Long = 1L,
    val originalCoverUri: String? = null,
    val coverUri: String? = null,
    val remindEnabled: Boolean = true,
    val type: ScheduleType = ScheduleType.ONCE,
    /** UTC midnight millis, matching Material 3's DatePicker contract. Always non-blank. */
    val dateUtcMillis: Long = TimeUtils.localDateToUtcMillis(LocalDate.now()),
    val hour: Int = LocalTime.now().plusHours(1).hour,
    val minute: Int = 0,
    val second: Int = 0,
    val selectedDays: Set<Int> = emptySet(),
    val customWeekdayFilterEnabled: Boolean = false,
    val customTab: CustomRepeatTab = CustomRepeatTab.REPEAT_EVERY,
    val repeatInterval: Int = 1,
    val repeatIntervalText: String = "1",
    val repeatUnit: RepeatUnit = RepeatUnit.WEEKS,
    val useCompoundInterval: Boolean = false,
    val compoundHoursText: String = "1",
    val compoundMinutesText: String = "30",
    val compoundSecondsText: String = "0",
    // Monthly / Yearly calendar pattern state
    val monthlyPattern: MonthlyPatternType = MonthlyPatternType.SPECIFIC_DAYS,
    val monthDays: Set<Int> = emptySet(),
    val selectedMonths: Set<Int> = emptySet(),
    val ordinalValue: Int = 1,
    val ordinalWeekday: Int = 1,
    val missingDayPolicy: MissingDayPolicy = MissingDayPolicy.LAST_DAY,
    val leapDayPolicy: LeapDayPolicy = LeapDayPolicy.FEB_28,
    val specificDates: List<String> = emptyList(),
    /** Extra/multiple times of day (HH:mm or HH:mm:ss). Empty means single anchor time. */
    val timesOfDay: List<String> = emptyList(),
    // Advanced options
    val advancedExpanded: Boolean = false,
    val timeWindowEnabled: Boolean = false,
    val timeWindowStart: String = "09:00",
    val timeWindowEnd: String = "17:00",
    val timeWindowMode: TimeWindowMode = TimeWindowMode.ANCHOR,
    val excludedDates: List<String> = emptyList(),
    val excludedDateRanges: List<DateRange> = emptyList(),
    val excludedWeekdays: Set<Int> = emptySet(),
    val timezoneId: String = ZoneId.systemDefault().id,
    val missedPolicy: MissedOccurrencePolicy = MissedOccurrencePolicy.CATCH_UP_ONE,
    val weekStart: Int = 1,
    // End condition (single source of truth)
    val endType: EndType = EndType.NEVER,
    val endDateUtcMillis: Long = TimeUtils.localDateToUtcMillis(LocalDate.now().plusMonths(3)),
    val endAfterCount: Int = 5,
    val endAfterCountText: String = "5",
    // Persisted series metadata
    val paused: Boolean = false,
    val createdAt: Long? = null,
    val syncId: String? = null,
    val originalUrl: String? = null,
    val originalScheduleSignature: String? = null,
    val firedCount: Int = 0,
    val lastOccurrenceAt: Long = 0L,
    val metaTitle: String? = null,
    val metaAuthor: String? = null,
    val metaDescription: String? = null,
    val metaThumbnailUrl: String? = null,
    val metaSource: String? = null,
    // Validation & live preview
    val urlError: UrlError? = null,
    val onceInPast: Boolean = false,
    val noDaysSelected: Boolean = false,
    val validation: ScheduleValidationResult = ScheduleValidationResult(emptyList()),
    val previewAt: Long? = null,
    val intervalSentence: String = "",
    val summaryText: String = "",
    val upcomingPreview: List<OccurrencePreviewItem> = emptyList(),
    val capabilityReport: DeliveryCapabilityReport? = null,
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val needsExactAlarm: Boolean = false,
    val skippedNotice: String? = null
)

class ScheduleViewModel(
    private val repository: ReelRepository,
    private val scheduler: AlarmScheduler,
    private val appContext: Context? = null,
    private val onDataChanged: () -> Unit = {}
) : ViewModel() {

    private val _state = MutableStateFlow(ScheduleUiState())
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var saveJob: Job? = null
    private val sessionPickedCovers = mutableSetOf<String>()

    fun start(editingId: Long?, sharedUrl: String?, defaultCategory: Long = 1L) {
        loadJob?.cancel()
        saveJob?.cancel()
        _state.value = ScheduleUiState(loading = true)

        loadJob = viewModelScope.launch {
            if (editingId != null) {
                val reel = repository.get(editingId)
                if (reel == null) {
                    _state.value = ScheduleUiState(loading = false)
                    return@launch
                }

                val zone = RecurrenceRule.resolveZone(reel)
                val rule = RecurrenceRule.fromReel(reel, defaultZone = zone)
                val anchorInstant = RecurrenceRule.resolveAnchorInstant(reel, zone = zone)
                val anchorZdt = anchorInstant.atZone(zone)
                val parsedTime = TimeUtils.parseTime(reel.time) ?: anchorZdt.toLocalTime()
                val startDate = anchorZdt.toLocalDate()

                val endDateMillis = (rule.end.untilDateIso ?: reel.endDateIso)
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.let { TimeUtils.localDateToUtcMillis(it) }
                    ?: TimeUtils.localDateToUtcMillis(startDate.plusMonths(3))

                val compound = rule.compoundInterval
                val firstOrd = rule.calendar.ordinalWeekdays.firstOrNull()
                val effectiveEndType = if (reel.scheduleType == ScheduleType.ONCE) EndType.NEVER else rule.end.type
                val effectiveEndCount = (rule.end.count ?: reel.endAfterCount ?: 5).coerceAtLeast(1)

                val hasActiveAdvanced = rule.timeWindow != null ||
                    rule.excludedDates.isNotEmpty() ||
                    rule.excludedDateRanges.isNotEmpty() ||
                    rule.excludedWeekdays.isNotEmpty() ||
                    rule.missedPolicy != MissedOccurrencePolicy.CATCH_UP_ONE ||
                    zone.id != ZoneId.systemDefault().id
                val opensOnRepeatOn = reel.scheduleType == ScheduleType.CUSTOM && (
                    rule.calendar.specificDates.isNotEmpty() ||
                        rule.calendar.ordinalWeekdays.isNotEmpty() ||
                        (rule.calendar.monthlyPattern != null && rule.calendar.monthlyPattern != MonthlyPatternType.SPECIFIC_DAYS)
                    )
                val hasCustomWeekdayFilter = reel.scheduleType == ScheduleType.CUSTOM &&
                    rule.intervalUnit != RepeatUnit.WEEKS &&
                    rule.calendar.weekdays.isNotEmpty()

                val loaded = ScheduleUiState(
                    loading = false,
                    reelId = reel.id,
                    url = reel.url,
                    note = reel.note,
                    categoryId = reel.categoryId,
                    originalCoverUri = reel.coverUri,
                    coverUri = reel.coverUri,
                    remindEnabled = reel.remindEnabled,
                    type = reel.scheduleType,
                    dateUtcMillis = TimeUtils.localDateToUtcMillis(startDate),
                    hour = parsedTime.hour,
                    minute = parsedTime.minute,
                    second = parsedTime.second,
                    selectedDays = rule.calendar.weekdays.toSet(),
                    customWeekdayFilterEnabled = hasCustomWeekdayFilter,
                    customTab = if (opensOnRepeatOn) CustomRepeatTab.REPEAT_ON else CustomRepeatTab.REPEAT_EVERY,
                    repeatInterval = rule.intervalValue.coerceAtLeast(1),
                    repeatIntervalText = rule.intervalValue.coerceAtLeast(1).toString(),
                    repeatUnit = rule.intervalUnit,
                    useCompoundInterval = compound?.isActive == true,
                    compoundHoursText = (compound?.hours ?: 1).toString(),
                    compoundMinutesText = (compound?.minutes ?: 30).toString(),
                    compoundSecondsText = (compound?.seconds ?: 0).toString(),
                    monthlyPattern = rule.calendar.monthlyPattern
                        ?: if (rule.calendar.ordinalWeekdays.isNotEmpty()) MonthlyPatternType.ORDINAL_WEEKDAY
                        else MonthlyPatternType.SPECIFIC_DAYS,
                    monthDays = rule.calendar.monthDays.ifEmpty { listOf(startDate.dayOfMonth) }.toSet(),
                    selectedMonths = rule.calendar.months.ifEmpty { listOf(startDate.monthValue) }.toSet(),
                    ordinalValue = firstOrd?.ordinal ?: 1,
                    ordinalWeekday = firstOrd?.weekday ?: startDate.dayOfWeek.value,
                    missingDayPolicy = rule.calendar.missingDayPolicy,
                    leapDayPolicy = rule.calendar.leapDayPolicy,
                    specificDates = rule.calendar.specificDates,
                    timesOfDay = rule.calendar.timesOfDay,
                    advancedExpanded = hasActiveAdvanced,
                    timeWindowEnabled = rule.timeWindow != null,
                    timeWindowStart = rule.timeWindow?.startTime ?: "09:00",
                    timeWindowEnd = rule.timeWindow?.endTime ?: "17:00",
                    timeWindowMode = rule.timeWindow?.mode ?: TimeWindowMode.ANCHOR,
                    excludedDates = rule.excludedDates,
                    excludedDateRanges = rule.excludedDateRanges,
                    excludedWeekdays = rule.excludedWeekdays.toSet(),
                    timezoneId = zone.id,
                    missedPolicy = rule.missedPolicy,
                    weekStart = rule.calendar.weekStart,
                    endType = effectiveEndType,
                    endDateUtcMillis = endDateMillis,
                    endAfterCount = effectiveEndCount,
                    endAfterCountText = effectiveEndCount.toString(),
                    paused = reel.paused,
                    createdAt = reel.createdAt,
                    syncId = reel.syncId,
                    originalUrl = reel.url,
                    firedCount = reel.firedCount,
                    lastOccurrenceAt = reel.lastOccurrenceAt,
                    metaTitle = reel.metaTitle,
                    metaAuthor = reel.metaAuthor,
                    metaDescription = reel.metaDescription,
                    metaThumbnailUrl = reel.metaThumbnailUrl,
                    metaSource = reel.metaSource,
                    isDirty = false
                )
                _state.value = loaded.copy(originalScheduleSignature = scheduleSignature(loaded))
            } else {
                val default = defaultDateTime()
                val defDate = default.toLocalDate()
                val loaded = ScheduleUiState(
                    loading = false,
                    url = sharedUrl.orEmpty(),
                    categoryId = defaultCategory,
                    type = ScheduleType.ONCE,
                    dateUtcMillis = TimeUtils.localDateToUtcMillis(defDate),
                    hour = default.hour,
                    minute = default.minute,
                    second = 0,
                    selectedDays = emptySet(),
                    customWeekdayFilterEnabled = false,
                    monthDays = setOf(defDate.dayOfMonth),
                    selectedMonths = setOf(defDate.monthValue),
                    ordinalWeekday = defDate.dayOfWeek.value,
                    repeatInterval = 1,
                    repeatIntervalText = "1",
                    repeatUnit = RepeatUnit.WEEKS,
                    endType = EndType.NEVER,
                    endDateUtcMillis = TimeUtils.localDateToUtcMillis(defDate.plusMonths(3)),
                    endAfterCount = 5,
                    endAfterCountText = "5",
                    timezoneId = ZoneId.systemDefault().id,
                    isDirty = !sharedUrl.isNullOrBlank()
                )
                _state.value = loaded
            }
            recomputePreview()
        }
    }

    fun updateUrl(value: String) {
        _state.update { it.copy(url = value, urlError = null, isDirty = true) }
    }

    fun updateNote(value: String) {
        _state.update { it.copy(note = value, isDirty = true) }
    }

    fun updateCategory(categoryId: Long) {
        _state.update { it.copy(categoryId = categoryId, isDirty = true) }
    }

    fun updateCoverUri(path: String?) {
        val current = _state.value
        val previous = current.coverUri
        if (path != null && path != current.originalCoverUri) {
            sessionPickedCovers.add(path)
        }
        if (previous != null && previous != path && previous != current.originalCoverUri && previous in sessionPickedCovers) {
            com.reelreminder.app.util.CoverStorage.deleteFile(previous)
            sessionPickedCovers.remove(previous)
        }
        _state.update { it.copy(coverUri = path, isDirty = true) }
    }

    fun discardUnsavedCovers() {
        val orig = _state.value.originalCoverUri
        sessionPickedCovers.forEach { path ->
            if (path != orig) {
                com.reelreminder.app.util.CoverStorage.deleteFile(path)
            }
        }
        sessionPickedCovers.clear()
    }

    fun updateRemindEnabled(enabled: Boolean) {
        _state.update {
            it.copy(
                remindEnabled = enabled,
                onceInPast = if (enabled) it.onceInPast else false,
                noDaysSelected = if (enabled) it.noDaysSelected else false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateType(type: ScheduleType) {
        _state.update { current ->
            if (current.type == type) return@update current
            val startDate = TimeUtils.utcMillisToLocalDate(current.dateUtcMillis)
            val leavingCustom = current.type == ScheduleType.CUSTOM && type != ScheduleType.CUSTOM
            val nextSelectedDays = when {
                type == ScheduleType.WEEKLY -> current.selectedDays.ifEmpty { setOf(startDate.dayOfWeek.value) }
                type == ScheduleType.CUSTOM && current.repeatUnit == RepeatUnit.WEEKS ->
                    current.selectedDays.ifEmpty { setOf(startDate.dayOfWeek.value) }
                type == ScheduleType.CUSTOM -> emptySet()
                else -> emptySet()
            }
            current.copy(
                type = type,
                noDaysSelected = false,
                selectedDays = nextSelectedDays,
                customWeekdayFilterEnabled = false,
                timesOfDay = if (leavingCustom) emptyList() else current.timesOfDay,
                specificDates = if (leavingCustom) emptyList() else current.specificDates,
                useCompoundInterval = if (leavingCustom) false else current.useCompoundInterval,
                monthDays = if (current.monthDays.isEmpty()) setOf(startDate.dayOfMonth) else current.monthDays,
                selectedMonths = if (current.selectedMonths.isEmpty()) setOf(startDate.monthValue) else current.selectedMonths,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateCustomTab(tab: CustomRepeatTab) {
        _state.update { it.copy(customTab = tab) }
    }

    fun updateDate(dateUtcMillis: Long) {
        _state.update { current ->
            val newDate = TimeUtils.utcMillisToLocalDate(dateUtcMillis)
            current.copy(
                dateUtcMillis = dateUtcMillis,
                monthDays = if (current.type != ScheduleType.CUSTOM && current.monthDays.size <= 1) setOf(newDate.dayOfMonth) else current.monthDays,
                selectedMonths = if (current.type != ScheduleType.CUSTOM && current.selectedMonths.size <= 1) setOf(newDate.monthValue) else current.selectedMonths,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateTime(hour: Int, minute: Int, second: Int = _state.value.second) {
        val clampedSec = second.coerceIn(0, 59)
        _state.update { current ->
            val newPrimary = TimeUtils.formatTimeValue(hour, minute, clampedSec, current.repeatUnit == RepeatUnit.SECONDS)
            val updatedTimes = if (current.timesOfDay.size <= 1) listOf(newPrimary) else current.timesOfDay
            current.copy(hour = hour.coerceIn(0, 23), minute = minute.coerceIn(0, 59), second = clampedSec, timesOfDay = updatedTimes, isDirty = true)
        }
        recomputePreview()
    }

    fun updateSecond(second: Int) {
        val clamped = second.coerceIn(0, 59)
        _state.update { current ->
            val newPrimary = TimeUtils.formatTimeValue(current.hour, current.minute, clamped, true)
            val updatedTimes = if (current.timesOfDay.size <= 1) listOf(newPrimary) else current.timesOfDay
            current.copy(second = clamped, timesOfDay = updatedTimes, isDirty = true)
        }
        recomputePreview()
    }

    fun applyQuickInOneHour() {
        _state.update { current ->
            val target = ScheduleStateLogic.quickInOneHour(current.timezoneId)
            current.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target.toLocalDate()),
                hour = target.hour,
                minute = target.minute,
                second = 0,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun applyQuickTonight8Pm() {
        _state.update { current ->
            val target = ScheduleStateLogic.quickTonight8Pm(current.timezoneId)
            current.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target.toLocalDate()),
                hour = 20,
                minute = 0,
                second = 0,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun applyQuickTomorrow7Am() {
        _state.update { current ->
            val target = ScheduleStateLogic.quickTomorrow7Am(current.timezoneId)
            current.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target),
                hour = 7,
                minute = 0,
                second = 0,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateRepeatIntervalText(raw: String) {
        val unit = _state.value.repeatUnit
        val (parsed, _) = ScheduleValidator.parseAndValidateInterval(raw, unit)
        _state.update {
            it.copy(
                repeatIntervalText = raw,
                repeatInterval = parsed ?: it.repeatInterval,
                useCompoundInterval = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun stepRepeatInterval(delta: Int) {
        val current = _state.value
        val max = RecurrenceRule.maxIntervalFor(current.repeatUnit)
        val base = current.repeatIntervalText.trim().toIntOrNull() ?: current.repeatInterval
        val next = (base + delta).coerceIn(1, max)
        _state.update {
            it.copy(
                repeatInterval = next,
                repeatIntervalText = next.toString(),
                useCompoundInterval = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateRepeatUnit(unit: RepeatUnit) {
        _state.update { current ->
            if (current.repeatUnit == unit && !current.useCompoundInterval) return@update current
            val startDate = TimeUtils.utcMillisToLocalDate(current.dateUtcMillis)
            val days = when {
                unit == RepeatUnit.WEEKS -> current.selectedDays.ifEmpty { setOf(startDate.dayOfWeek.value) }
                current.repeatUnit == RepeatUnit.WEEKS -> emptySet()
                else -> current.selectedDays
            }
            val filterEnabled = when {
                unit == RepeatUnit.WEEKS -> false
                current.repeatUnit == RepeatUnit.WEEKS -> false
                else -> current.customWeekdayFilterEnabled
            }
            val months = if ((unit == RepeatUnit.YEARS || unit == RepeatUnit.DECADES) && current.selectedMonths.isEmpty()) {
                setOf(startDate.monthValue)
            } else {
                current.selectedMonths
            }
            val mDays = if ((unit == RepeatUnit.MONTHS || unit == RepeatUnit.YEARS || unit == RepeatUnit.DECADES) && current.monthDays.isEmpty()) {
                setOf(startDate.dayOfMonth)
            } else {
                current.monthDays
            }
            current.copy(
                repeatUnit = unit,
                selectedDays = days,
                customWeekdayFilterEnabled = filterEnabled,
                selectedMonths = months,
                monthDays = mDays,
                useCompoundInterval = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun applyCustomPreset(interval: Int, unit: RepeatUnit) {
        val clamped = interval.coerceIn(1, RecurrenceRule.maxIntervalFor(unit))
        _state.update { current ->
            val startDate = TimeUtils.utcMillisToLocalDate(current.dateUtcMillis)
            current.copy(
                type = ScheduleType.CUSTOM,
                repeatInterval = clamped,
                repeatIntervalText = clamped.toString(),
                repeatUnit = unit,
                selectedDays = if (unit == RepeatUnit.WEEKS) {
                    current.selectedDays.ifEmpty { setOf(startDate.dayOfWeek.value) }
                } else {
                    emptySet()
                },
                customWeekdayFilterEnabled = false,
                useCompoundInterval = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun setUseCompoundInterval(enabled: Boolean) {
        _state.update { it.copy(useCompoundInterval = enabled, isDirty = true) }
        recomputePreview()
    }

    fun updateCompoundFields(hours: String, minutes: String, seconds: String) {
        _state.update {
            it.copy(
                useCompoundInterval = true,
                compoundHoursText = hours,
                compoundMinutesText = minutes,
                compoundSecondsText = seconds,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun toggleDay(day: Int) {
        _state.update { current ->
            val days = if (day in current.selectedDays) current.selectedDays - day else current.selectedDays + day
            val filterOn = current.type == ScheduleType.CUSTOM && current.repeatUnit != RepeatUnit.WEEKS && days.isNotEmpty()
            current.copy(
                selectedDays = days,
                customWeekdayFilterEnabled = filterOn,
                noDaysSelected = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun setWeekdaysPreset(days: Set<Int>) {
        _state.update { current ->
            val filterOn = current.type == ScheduleType.CUSTOM && current.repeatUnit != RepeatUnit.WEEKS && days.isNotEmpty()
            current.copy(
                selectedDays = days,
                customWeekdayFilterEnabled = filterOn,
                noDaysSelected = false,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateMonthlyPattern(pattern: MonthlyPatternType) {
        _state.update { it.copy(monthlyPattern = pattern, isDirty = true) }
        recomputePreview()
    }

    fun toggleMonthDay(day: Int) {
        if (day !in 1..31) return
        _state.update { current ->
            val next = if (day in current.monthDays) current.monthDays - day else current.monthDays + day
            val safe = if (next.isEmpty()) setOf(day) else next
            current.copy(monthDays = safe, isDirty = true)
        }
        recomputePreview()
    }

    fun toggleMonth(month: Int) {
        if (month !in 1..12) return
        _state.update { current ->
            val next = if (month in current.selectedMonths) current.selectedMonths - month else current.selectedMonths + month
            val safe = if (next.isEmpty()) setOf(month) else next
            current.copy(selectedMonths = safe, isDirty = true)
        }
        recomputePreview()
    }

    fun updateOrdinal(ordinal: Int, weekday: Int) {
        _state.update { it.copy(ordinalValue = ordinal, ordinalWeekday = weekday, isDirty = true) }
        recomputePreview()
    }

    fun updateMissingDayPolicy(policy: MissingDayPolicy) {
        _state.update { it.copy(missingDayPolicy = policy, isDirty = true) }
        recomputePreview()
    }

    fun updateLeapDayPolicy(policy: LeapDayPolicy) {
        _state.update { it.copy(leapDayPolicy = policy, isDirty = true) }
        recomputePreview()
    }

    fun addSpecificDate(dateUtcMillis: Long) {
        val iso = TimeUtils.utcMillisToLocalDate(dateUtcMillis).toString()
        _state.update { it.copy(specificDates = (it.specificDates + iso).distinct().sorted(), isDirty = true) }
        recomputePreview()
    }

    fun removeSpecificDate(iso: String) {
        _state.update { it.copy(specificDates = it.specificDates - iso, isDirty = true) }
        recomputePreview()
    }

    fun addTimeOfDay(hour: Int, minute: Int, second: Int = 0) {
        val value = TimeUtils.formatTimeValue(hour, minute, second, _state.value.repeatUnit == RepeatUnit.SECONDS || second != 0)
        _state.update { current ->
            val base = if (current.timesOfDay.isEmpty()) {
                listOf(TimeUtils.formatTimeValue(current.hour, current.minute, current.second, current.repeatUnit == RepeatUnit.SECONDS || current.second != 0))
            } else {
                current.timesOfDay
            }
            current.copy(timesOfDay = (base + value).distinct().sorted(), isDirty = true)
        }
        recomputePreview()
    }

    fun removeTimeOfDay(value: String) {
        _state.update { current ->
            val next = (current.timesOfDay - value).distinct().sorted()
            current.copy(timesOfDay = next, isDirty = true)
        }
        recomputePreview()
    }

    fun toggleAdvancedExpanded() {
        _state.update { it.copy(advancedExpanded = !it.advancedExpanded) }
    }

    fun updateTimeWindowEnabled(enabled: Boolean) {
        _state.update { it.copy(timeWindowEnabled = enabled, isDirty = true) }
        recomputePreview()
    }

    fun updateTimeWindowStart(value: String) {
        _state.update { it.copy(timeWindowStart = value, isDirty = true) }
        recomputePreview()
    }

    fun updateTimeWindowEnd(value: String) {
        _state.update { it.copy(timeWindowEnd = value, isDirty = true) }
        recomputePreview()
    }

    fun updateTimeWindowMode(mode: TimeWindowMode) {
        _state.update { it.copy(timeWindowMode = mode, isDirty = true) }
        recomputePreview()
    }

    fun addExcludedDate(dateUtcMillis: Long) {
        val iso = TimeUtils.utcMillisToLocalDate(dateUtcMillis).toString()
        _state.update { it.copy(excludedDates = (it.excludedDates + iso).distinct().sorted(), isDirty = true) }
        recomputePreview()
    }

    fun removeExcludedDate(iso: String) {
        _state.update { it.copy(excludedDates = it.excludedDates - iso, isDirty = true) }
        recomputePreview()
    }

    fun addExcludedDateRange(startUtcMillis: Long, endUtcMillis: Long) {
        val s = TimeUtils.utcMillisToLocalDate(startUtcMillis)
        val e = TimeUtils.utcMillisToLocalDate(endUtcMillis)
        val range = if (e.isBefore(s)) DateRange(e.toString(), s.toString()) else DateRange(s.toString(), e.toString())
        _state.update {
            it.copy(excludedDateRanges = (it.excludedDateRanges + range).distinct(), isDirty = true)
        }
        recomputePreview()
    }

    fun removeExcludedDateRange(range: DateRange) {
        _state.update { it.copy(excludedDateRanges = it.excludedDateRanges - range, isDirty = true) }
        recomputePreview()
    }

    fun toggleExcludedWeekday(day: Int) {
        _state.update { current ->
            val next = if (day in current.excludedWeekdays) current.excludedWeekdays - day else current.excludedWeekdays + day
            current.copy(excludedWeekdays = next, isDirty = true)
        }
        recomputePreview()
    }

    fun updateTimezone(zoneId: String) {
        if (runCatching { ZoneId.of(zoneId) }.isFailure) return
        _state.update { it.copy(timezoneId = zoneId, isDirty = true) }
        recomputePreview()
    }

    fun updateMissedPolicy(policy: MissedOccurrencePolicy) {
        _state.update { it.copy(missedPolicy = policy, isDirty = true) }
        recomputePreview()
    }

    fun updateEndType(endType: EndType) {
        _state.update { it.copy(endType = endType, isDirty = true) }
        recomputePreview()
    }

    fun updateEndDate(dateUtcMillis: Long) {
        _state.update { it.copy(endDateUtcMillis = dateUtcMillis, isDirty = true) }
        recomputePreview()
    }

    fun updateEndAfterCountText(raw: String) {
        val (parsed, _) = ScheduleValidator.parseAndValidateEndCount(raw)
        _state.update {
            it.copy(
                endAfterCountText = raw,
                endAfterCount = parsed ?: it.endAfterCount,
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun updateEndAfterCount(count: Int) {
        val safe = count.coerceIn(1, ScheduleValidator.MAX_END_COUNT)
        _state.update { it.copy(endAfterCount = safe, endAfterCountText = safe.toString(), isDirty = true) }
        recomputePreview()
    }

    /**
     * Single-occurrence action inside editor: adds the next scheduled date to excludedDates.
     */
    fun skipNextOccurrenceDate() {
        val current = _state.value
        val preview = current.previewAt ?: return
        val zone = TimeUtils.safeZoneId(current.timezoneId)
        val date = Instant.ofEpochMilli(preview).atZone(zone).toLocalDate()
        val iso = date.toString()
        _state.update {
            it.copy(
                excludedDates = (it.excludedDates + iso).distinct().sorted(),
                skippedNotice = "Skipped $iso (save to apply to series).",
                isDirty = true
            )
        }
        recomputePreview()
    }

    fun consumeSaved() {
        _state.update { it.copy(saved = false, skippedNotice = null) }
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.isSaving) return

        val trimmedUrl = current.url.trim()
        val parsedLink = LinkParser.parse(trimmedUrl)
        val urlError = when {
            trimmedUrl.isEmpty() -> UrlError.EMPTY
            parsedLink == null -> UrlError.INVALID
            else -> null
        }

        val now = Instant.now()
        val startAnchor = buildAnchorInstant(current)
        val rule = buildRule(current)

        val validation = if (current.remindEnabled) {
            ScheduleValidator.validate(
                startAnchor = startAnchor,
                scheduleType = current.type,
                rule = rule,
                now = now,
                rawIntervalText = if (current.type == ScheduleType.CUSTOM && !current.useCompoundInterval) {
                    current.repeatIntervalText
                } else null,
                rawEndCountText = if (current.type != ScheduleType.ONCE && current.endType == EndType.AFTER_COUNT) {
                    current.endAfterCountText
                } else null
            )
        } else {
            ScheduleValidationResult(emptyList())
        }

        val onceInPast = current.remindEnabled && validation.messageFor(ValidationField.START_TIME) != null
        val noDays = current.remindEnabled && validation.messageFor(ValidationField.WEEKDAYS) != null

        if (urlError != null || !validation.isValid) {
            _state.update {
                it.copy(
                    urlError = urlError,
                    validation = validation,
                    onceInPast = onceInPast,
                    noDaysSelected = noDays
                )
            }
            return
        }

        val next = if (current.remindEnabled) {
            val isUnchangedSeries = current.reelId != null &&
                current.originalScheduleSignature == scheduleSignature(current)
            val effectiveFired = if (isUnchangedSeries) current.firedCount else 0
            RecurrenceCalculator.nextOccurrence(
                startAnchor = startAnchor,
                scheduleType = current.type,
                rule = rule,
                after = now,
                inclusive = false,
                firedCount = effectiveFired
            )?.toEpochMilli() ?: 0L
        } else {
            0L
        }

        if (current.remindEnabled && next <= 0L) {
            _state.update {
                it.copy(
                    validation = ScheduleValidationResult(
                        listOf(
                            com.reelreminder.app.schedule.ValidationError(
                                ValidationField.NO_OCCURRENCE,
                                "No future occurrence exists for this schedule."
                            )
                        )
                    )
                )
            }
            return
        }

        _state.update {
            it.copy(
                isSaving = true,
                urlError = null,
                onceInPast = false,
                noDaysSelected = false
            )
        }

        saveJob = viewModelScope.launch {
            try {
                val canonicalUrl = parsedLink?.canonicalUrl ?: trimmedUrl
                val keepMeta = ReelLifecycleLogic.shouldPreserveMetadataOnEdit(
                    originalCanonicalUrl = current.originalUrl,
                    newCanonicalUrl = canonicalUrl
                )
                val validCategories = repository.getAllCategories()
                val safeCategoryId = validCategories.firstOrNull { it.id == current.categoryId }?.id
                    ?: validCategories.firstOrNull()?.id
                    ?: current.categoryId
                val nowMillis = System.currentTimeMillis()
                val isUnchangedSeries = current.reelId != null &&
                    current.originalScheduleSignature == scheduleSignature(current)
                val includeSeconds = current.second != 0 || rule.requiresSecondsPrecision()
                val effectiveTime = TimeUtils.formatTimeValue(current.hour, current.minute, current.second, includeSeconds)
                val serializedRule = if (current.remindEnabled) RecurrenceCodec.encode(rule) else null
                val endDateIso = if (current.remindEnabled && current.endType == EndType.ON_DATE) {
                    TimeUtils.utcMillisToLocalDate(current.endDateUtcMillis).toString()
                } else null

                val reel = Reel(
                    id = current.reelId ?: 0L,
                    url = canonicalUrl,
                    note = current.note.trim(),
                    categoryId = safeCategoryId,
                    scheduleType = current.type,
                    time = effectiveTime,
                    daysOfWeek = if (current.type == ScheduleType.WEEKLY || (current.type == ScheduleType.CUSTOM && current.repeatUnit == RepeatUnit.WEEKS)) {
                        current.selectedDays.sorted().joinToString(",")
                    } else "",
                    nextTriggerAt = next,
                    done = false,
                    paused = false,
                    createdAt = current.createdAt ?: nowMillis,
                    repeatInterval = if (current.type == ScheduleType.CUSTOM) rule.intervalValue else 1,
                    repeatUnit = if (current.type == ScheduleType.CUSTOM) rule.intervalUnit else RepeatUnit.DAYS,
                    endType = if (current.type == ScheduleType.ONCE) EndType.NEVER else current.endType,
                    endDateIso = endDateIso,
                    endAfterCount = if (current.remindEnabled && current.type != ScheduleType.ONCE && current.endType == EndType.AFTER_COUNT) {
                        current.endAfterCount
                    } else null,
                    firedCount = if (isUnchangedSeries) current.firedCount else 0,
                    coverUri = current.coverUri,
                    remindEnabled = current.remindEnabled,
                    metaTitle = if (keepMeta) current.metaTitle else null,
                    metaAuthor = if (keepMeta) current.metaAuthor else null,
                    metaDescription = if (keepMeta) current.metaDescription else null,
                    metaThumbnailUrl = if (keepMeta) current.metaThumbnailUrl else null,
                    metaSource = if (keepMeta) current.metaSource else null,
                    syncId = current.syncId ?: java.util.UUID.randomUUID().toString(),
                    updatedAt = nowMillis,
                    recurrenceRuleJson = serializedRule,
                    startAnchorAt = if (current.remindEnabled) startAnchor.toEpochMilli() else 0L,
                    startZoneId = if (current.remindEnabled) rule.timezone else null,
                    lastOccurrenceAt = if (isUnchangedSeries) current.lastOccurrenceAt else 0L
                )

                val savedId = if (current.reelId == null) {
                    repository.saveReelByUser(reel)
                } else {
                    repository.update(reel)
                    current.reelId
                }

                val saved = repository.get(savedId)
                if (saved == null) {
                    _state.update { it.copy(isSaving = false) }
                    return@launch
                }

                val origCover = current.originalCoverUri
                if (origCover != null && origCover != saved.coverUri) {
                    com.reelreminder.app.util.CoverStorage.deleteFile(origCover)
                }
                sessionPickedCovers.forEach { picked ->
                    if (picked != saved.coverUri) {
                        com.reelreminder.app.util.CoverStorage.deleteFile(picked)
                    }
                }
                sessionPickedCovers.clear()

                scheduler.cancel(saved.id)
                if (saved.remindEnabled && !saved.done && !saved.paused && saved.nextTriggerAt > 0L) {
                    scheduler.schedule(saved, saved.nextTriggerAt)
                }

                _state.update {
                    it.copy(
                        isSaving = false,
                        saved = true,
                        isDirty = false,
                        needsExactAlarm = saved.remindEnabled && !scheduler.canScheduleExact()
                    )
                }
                onDataChanged()

                val urlForMeta = saved.url
                val idForMeta = saved.id
                viewModelScope.launch {
                    val meta = OEmbedClient.fetch(urlForMeta) ?: return@launch
                    repository.updateMetadata(
                        id = idForMeta,
                        title = meta.title,
                        author = meta.author,
                        description = meta.description,
                        thumbnailUrl = meta.thumbnailUrl,
                        source = meta.source
                    )
                }
            } catch (throwable: Throwable) {
                Log.e(TAG, "Unable to save reminder", throwable)
                _state.update { it.copy(isSaving = false) }
            }
        }
    }

    private fun buildAnchorInstant(s: ScheduleUiState): Instant {
        val zone = TimeUtils.safeZoneId(s.timezoneId)
        val startDate = TimeUtils.utcMillisToLocalDate(s.dateUtcMillis)
        val startTime = LocalTime.of(s.hour.coerceIn(0, 23), s.minute.coerceIn(0, 59), s.second.coerceIn(0, 59))
        return startDate.atTime(startTime).atZone(zone).toInstant()
    }

    private fun buildRule(s: ScheduleUiState): RecurrenceRule = ScheduleStateLogic.buildRule(s)

    private fun scheduleSignature(s: ScheduleUiState): String {
        val anchor = buildAnchorInstant(s).toEpochMilli()
        val ruleJson = RecurrenceCodec.encode(buildRule(s))
        return "${s.type.name}|$anchor|$ruleJson|${s.remindEnabled}"
    }

    private fun recomputePreview() {
        val current = _state.value
        if (current.loading) return

        if (!current.remindEnabled) {
            _state.update {
                it.copy(
                    previewAt = null,
                    intervalSentence = "",
                    summaryText = "Saved without a reminder. You can find it anytime in Vault.",
                    upcomingPreview = emptyList(),
                    validation = ScheduleValidationResult(emptyList()),
                    capabilityReport = null,
                    onceInPast = false,
                    noDaysSelected = false
                )
            }
            return
        }

        val now = Instant.now()
        val startAnchor = buildAnchorInstant(current)
        val rule = buildRule(current)
        val validation = ScheduleValidator.validate(
            startAnchor = startAnchor,
            scheduleType = current.type,
            rule = rule,
            now = now,
            rawIntervalText = if (current.type == ScheduleType.CUSTOM && !current.useCompoundInterval) {
                current.repeatIntervalText
            } else null,
            rawEndCountText = if (current.type != ScheduleType.ONCE && current.endType == EndType.AFTER_COUNT) {
                current.endAfterCountText
            } else null
        )

        val intervalSentence = SchedulePreviewGenerator.formatIntervalSentence(rule)
        val summary = SchedulePreviewGenerator.formatSummary(
            startAnchor = startAnchor,
            scheduleType = current.type,
            rule = rule
        )

        val effectiveFired = ScheduleStateLogic.effectiveFiredCountForPreview(
            state = current,
            currentSignature = scheduleSignature(current)
        )
        val upcoming = if (validation.isValid) {
            SchedulePreviewGenerator.generateUpcomingPreview(
                startAnchor = startAnchor,
                scheduleType = current.type,
                rule = rule,
                from = if (current.type == ScheduleType.ONCE) startAnchor else now,
                limit = 10,
                firedCount = effectiveFired
            )
        } else {
            emptyList()
        }

        val preview = upcoming.firstOrNull()?.instant?.toEpochMilli()
        val capability = appContext?.let {
            PlatformCapabilityChecker.inspect(it, current.type, rule)
        }

        _state.update {
            it.copy(
                previewAt = preview,
                intervalSentence = intervalSentence,
                summaryText = summary,
                upcomingPreview = upcoming,
                validation = validation,
                capabilityReport = capability,
                onceInPast = validation.messageFor(ValidationField.START_TIME) != null,
                noDaysSelected = validation.messageFor(ValidationField.WEEKDAYS) != null
            )
        }
    }

    /** Issue 9: Default = next full hour, never blank. */
    private fun defaultDateTime(): LocalDateTime {
        return LocalDateTime.now(ZoneId.systemDefault())
            .plusHours(1)
            .truncatedTo(ChronoUnit.HOURS)
    }

    class Factory(
        private val app: ReelReminderApplication
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScheduleViewModel(
                repository = app.repository,
                scheduler = AlarmScheduler(app),
                appContext = app.applicationContext,
                onDataChanged = { CloudBackupScheduler.enqueueIfEnabled(app) }
            ) as T
        }
    }

    companion object {
        private const val TAG = "ScheduleViewModel"
    }
}

/**
 * Pure JVM-testable state mapping logic shared by ScheduleViewModel and unit tests.
 */
object ScheduleStateLogic {
    fun parseCompoundField(raw: String): Int {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0
        val parsed = trimmed.toIntOrNull() ?: return -1
        return if (parsed >= 0) parsed else -1
    }

    fun quickInOneHour(timezoneId: String, nowInstant: Instant = Instant.now()): LocalDateTime =
        nowInstant.atZone(TimeUtils.safeZoneId(timezoneId)).toLocalDateTime()
            .plusHours(1)
            .truncatedTo(ChronoUnit.MINUTES)

    fun quickTonight8Pm(timezoneId: String, nowInstant: Instant = Instant.now()): LocalDateTime {
        val now = nowInstant.atZone(TimeUtils.safeZoneId(timezoneId)).toLocalDateTime()
        val tonight = now.toLocalDate().atTime(20, 0)
        return if (tonight.isAfter(now)) tonight else tonight.plusDays(1)
    }

    fun quickTomorrow7Am(timezoneId: String, nowInstant: Instant = Instant.now()): LocalDate =
        nowInstant.atZone(TimeUtils.safeZoneId(timezoneId)).toLocalDate().plusDays(1)

    fun effectiveFiredCountForPreview(state: ScheduleUiState, currentSignature: String): Int {
        val isUnchangedSeries = state.reelId != null && state.originalScheduleSignature == currentSignature
        return if (isUnchangedSeries) state.firedCount else 0
    }

    fun buildRule(s: ScheduleUiState): RecurrenceRule {
        val startDate = TimeUtils.utcMillisToLocalDate(s.dateUtcMillis)
        val startTime = LocalTime.of(s.hour.coerceIn(0, 23), s.minute.coerceIn(0, 59), s.second.coerceIn(0, 59))
        val endDateIso = if (s.endType == EndType.ON_DATE) {
            TimeUtils.utcMillisToLocalDate(s.endDateUtcMillis).toString()
        } else null
        val endCount = if (s.endType == EndType.AFTER_COUNT) s.endAfterCount else null

        val timeWindow = if (s.timeWindowEnabled) {
            TimeWindow(
                startTime = s.timeWindowStart,
                endTime = s.timeWindowEnd,
                mode = s.timeWindowMode
            )
        } else null

        if (s.type != ScheduleType.CUSTOM) {
            val base = RecurrenceRule.forPreset(
                scheduleType = s.type,
                weekdays = s.selectedDays,
                endType = s.endType,
                endDateIso = endDateIso,
                endAfterCount = endCount,
                zoneId = s.timezoneId,
                anchorDate = startDate,
                anchorTime = startTime
            )
            return base.copy(
                calendar = base.calendar.copy(
                    timesOfDay = if (s.timesOfDay.size > 1) s.timesOfDay else base.calendar.timesOfDay,
                    weekStart = s.weekStart
                ),
                timeWindow = timeWindow,
                excludedDates = s.excludedDates,
                excludedDateRanges = s.excludedDateRanges,
                excludedWeekdays = s.excludedWeekdays.sorted(),
                missedPolicy = s.missedPolicy
            )
        }

        val compound = if (s.useCompoundInterval) {
            CompoundInterval(
                hours = parseCompoundField(s.compoundHoursText),
                minutes = parseCompoundField(s.compoundMinutesText),
                seconds = parseCompoundField(s.compoundSecondsText)
            )
        } else null

        val isElapsed = (compound?.isActive == true) || s.repeatUnit.isElapsedTime
        val usesMonthOrYearPattern = s.repeatUnit == RepeatUnit.MONTHS ||
            s.repeatUnit == RepeatUnit.YEARS ||
            s.repeatUnit == RepeatUnit.DECADES
        val effectiveOrdinal = if (usesMonthOrYearPattern && s.monthlyPattern == MonthlyPatternType.ORDINAL_WEEKDAY) {
            listOf(OrdinalWeekday(s.ordinalValue, s.ordinalWeekday))
        } else emptyList()

        val effectiveWeekdays = when {
            s.repeatUnit == RepeatUnit.WEEKS -> s.selectedDays.sorted()
            s.customWeekdayFilterEnabled && s.selectedDays.size in 1..6 -> s.selectedDays.sorted()
            else -> emptyList()
        }

        val calendar = CalendarRule(
            weekdays = effectiveWeekdays,
            monthlyPattern = if (usesMonthOrYearPattern) s.monthlyPattern else null,
            monthDays = if (usesMonthOrYearPattern) {
                s.monthDays.ifEmpty { setOf(startDate.dayOfMonth) }.sorted()
            } else emptyList(),
            months = if (s.repeatUnit == RepeatUnit.YEARS || s.repeatUnit == RepeatUnit.DECADES) {
                s.selectedMonths.ifEmpty { setOf(startDate.monthValue) }.sorted()
            } else emptyList(),
            ordinalWeekdays = effectiveOrdinal,
            specificDates = s.specificDates,
            timesOfDay = if (isElapsed) emptyList() else s.timesOfDay.ifEmpty {
                listOf(TimeUtils.formatTimeValue(startTime))
            },
            weekStart = s.weekStart,
            missingDayPolicy = s.missingDayPolicy,
            leapDayPolicy = s.leapDayPolicy
        )

        return RecurrenceRule(
            type = if (isElapsed) RecurrenceRuleType.INTERVAL else RecurrenceRuleType.CALENDAR,
            intervalValue = s.repeatInterval.coerceAtLeast(1),
            intervalUnit = s.repeatUnit,
            compoundInterval = compound,
            calendar = calendar,
            timezone = s.timezoneId,
            timeWindow = timeWindow,
            excludedDates = s.excludedDates,
            excludedDateRanges = s.excludedDateRanges,
            excludedWeekdays = s.excludedWeekdays.sorted(),
            missedPolicy = s.missedPolicy,
            end = RecurrenceEnd(
                type = s.endType,
                untilDateIso = endDateIso,
                count = endCount
            )
        )
    }
}
