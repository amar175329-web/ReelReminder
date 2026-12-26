package com.reelreminder.app.ui.schedule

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
import com.reelreminder.app.data.daySet
import com.reelreminder.app.util.LinkParser
import com.reelreminder.app.util.NextTriggerCalculator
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
    val selectedDays: Set<Int> = emptySet(),
    val repeatInterval: Int = 1,
    val repeatUnit: RepeatUnit = RepeatUnit.WEEKS,
    val endType: EndType = EndType.NEVER,
    val endDateUtcMillis: Long = TimeUtils.localDateToUtcMillis(LocalDate.now().plusMonths(3)),
    val endAfterCount: Int = 5,
    val paused: Boolean = false,
    val createdAt: Long? = null,
    val syncId: String? = null,
    val originalUrl: String? = null,
    val firedCount: Int = 0,
    val metaTitle: String? = null,
    val metaAuthor: String? = null,
    val metaDescription: String? = null,
    val metaThumbnailUrl: String? = null,
    val metaSource: String? = null,
    val urlError: UrlError? = null,
    val onceInPast: Boolean = false,
    val noDaysSelected: Boolean = false,
    val previewAt: Long? = null,
    val summaryText: String = "",
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val needsExactAlarm: Boolean = false
)

class ScheduleViewModel(
    private val repository: ReelRepository,
    private val scheduler: AlarmScheduler,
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

                val time = TimeUtils.parseTime(reel.time) ?: defaultDateTime().toLocalTime()
                val dateUtcMillis = if (reel.nextTriggerAt > 0) {
                    TimeUtils.localDateToUtcMillis(TimeUtils.localDateFromEpoch(reel.nextTriggerAt))
                } else {
                    TimeUtils.localDateToUtcMillis(defaultDateTime().toLocalDate())
                }
                val endDateMillis = reel.endDateIso
                    ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?.let { TimeUtils.localDateToUtcMillis(it) }
                    ?: TimeUtils.localDateToUtcMillis(LocalDate.now().plusMonths(3))

                _state.value = ScheduleUiState(
                    loading = false,
                    reelId = reel.id,
                    url = reel.url,
                    note = reel.note,
                    categoryId = reel.categoryId,
                    originalCoverUri = reel.coverUri,
                    coverUri = reel.coverUri,
                    remindEnabled = reel.remindEnabled,
                    type = reel.scheduleType,
                    dateUtcMillis = dateUtcMillis,
                    hour = time.hour,
                    minute = time.minute,
                    selectedDays = reel.daySet(),
                    repeatInterval = reel.repeatInterval.coerceAtLeast(1),
                    repeatUnit = reel.repeatUnit,
                    endType = reel.endType,
                    endDateUtcMillis = endDateMillis,
                    endAfterCount = (reel.endAfterCount ?: 5).coerceAtLeast(1),
                    paused = reel.paused,
                    createdAt = reel.createdAt,
                    syncId = reel.syncId,
                    originalUrl = reel.url,
                    firedCount = reel.firedCount,
                    metaTitle = reel.metaTitle,
                    metaAuthor = reel.metaAuthor,
                    metaDescription = reel.metaDescription,
                    metaThumbnailUrl = reel.metaThumbnailUrl,
                    metaSource = reel.metaSource
                )
            } else {
                val default = defaultDateTime()
                _state.value = ScheduleUiState(
                    loading = false,
                    url = sharedUrl.orEmpty(),
                    categoryId = defaultCategory,
                    type = ScheduleType.ONCE,
                    dateUtcMillis = TimeUtils.localDateToUtcMillis(default.toLocalDate()),
                    hour = default.hour,
                    minute = default.minute,
                    selectedDays = setOf(default.toLocalDate().dayOfWeek.value),
                    repeatInterval = 1,
                    repeatUnit = RepeatUnit.WEEKS,
                    endType = EndType.NEVER,
                    endDateUtcMillis = TimeUtils.localDateToUtcMillis(default.toLocalDate().plusMonths(3)),
                    endAfterCount = 5
                )
            }
            recomputePreview()
        }
    }

    fun updateUrl(value: String) {
        _state.update { it.copy(url = value, urlError = null) }
    }

    fun updateNote(value: String) {
        _state.update { it.copy(note = value) }
    }

    fun updateCategory(categoryId: Long) {
        _state.update { it.copy(categoryId = categoryId) }
    }

    fun updateCoverUri(path: String?) {
        val current = _state.value
        val previous = current.coverUri
        if (path != null && path != current.originalCoverUri) {
            sessionPickedCovers.add(path)
        }
        // Only remove superseded covers picked during this unsaved session; never delete originalCoverUri before Save.
        if (previous != null && previous != path && previous != current.originalCoverUri && previous in sessionPickedCovers) {
            com.reelreminder.app.util.CoverStorage.deleteFile(previous)
            sessionPickedCovers.remove(previous)
        }
        _state.update { it.copy(coverUri = path) }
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
                noDaysSelected = if (enabled) it.noDaysSelected else false
            )
        }
        recomputePreview()
    }

    fun updateType(type: ScheduleType) {
        _state.update { current ->
            current.copy(
                type = type,
                noDaysSelected = false,
                selectedDays = if (type == ScheduleType.WEEKLY && current.selectedDays.isEmpty()) {
                    setOf(LocalDate.now().dayOfWeek.value)
                } else {
                    current.selectedDays
                }
            )
        }
        recomputePreview()
    }

    fun updateDate(dateUtcMillis: Long) {
        _state.update { it.copy(dateUtcMillis = dateUtcMillis) }
        recomputePreview()
    }

    fun updateTime(hour: Int, minute: Int) {
        _state.update { it.copy(hour = hour, minute = minute) }
        recomputePreview()
    }

    fun applyQuickInOneHour() {
        val target = LocalDateTime.now(ZoneId.systemDefault()).plusHours(1).truncatedTo(ChronoUnit.MINUTES)
        _state.update {
            it.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target.toLocalDate()),
                hour = target.hour,
                minute = target.minute
            )
        }
        recomputePreview()
    }

    fun applyQuickTonight8Pm() {
        val now = LocalDateTime.now(ZoneId.systemDefault())
        val tonight = now.toLocalDate().atTime(20, 0)
        val target = if (tonight.isAfter(now)) tonight else tonight.plusDays(1)
        _state.update {
            it.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target.toLocalDate()),
                hour = 20,
                minute = 0
            )
        }
        recomputePreview()
    }

    fun applyQuickTomorrow7Am() {
        val target = LocalDate.now(ZoneId.systemDefault()).plusDays(1)
        _state.update {
            it.copy(
                dateUtcMillis = TimeUtils.localDateToUtcMillis(target),
                hour = 7,
                minute = 0
            )
        }
        recomputePreview()
    }

    fun updateRepeatInterval(interval: Int) {
        _state.update { it.copy(repeatInterval = interval.coerceAtLeast(1)) }
        recomputePreview()
    }

    fun updateRepeatUnit(unit: RepeatUnit) {
        _state.update { it.copy(repeatUnit = unit) }
        recomputePreview()
    }

    fun applyCustomPreset(interval: Int, unit: RepeatUnit) {
        _state.update {
            it.copy(
                type = ScheduleType.CUSTOM,
                repeatInterval = interval.coerceAtLeast(1),
                repeatUnit = unit
            )
        }
        recomputePreview()
    }

    fun updateEndType(endType: EndType) {
        _state.update { it.copy(endType = endType) }
        recomputePreview()
    }

    fun updateEndDate(dateUtcMillis: Long) {
        _state.update { it.copy(endDateUtcMillis = dateUtcMillis) }
        recomputePreview()
    }

    fun updateEndAfterCount(count: Int) {
        _state.update { it.copy(endAfterCount = count.coerceAtLeast(1)) }
        recomputePreview()
    }

    fun toggleDay(day: Int) {
        _state.update { current ->
            val days = if (day in current.selectedDays) {
                current.selectedDays - day
            } else {
                current.selectedDays + day
            }
            current.copy(selectedDays = days, noDaysSelected = false)
        }
        recomputePreview()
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

        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startDate = TimeUtils.utcMillisToLocalDate(current.dateUtcMillis)
        val endDate = if (current.endType == EndType.ON_DATE) {
            TimeUtils.utcMillisToLocalDate(current.endDateUtcMillis)
        } else {
            null
        }
        val time = LocalTime.of(current.hour, current.minute)
        val next = if (current.remindEnabled) {
            NextTriggerCalculator.nextTriggerFor(
                type = current.type,
                time = time,
                days = current.selectedDays,
                onceDate = startDate,
                now = now,
                zone = zone,
                repeatInterval = current.repeatInterval,
                repeatUnit = current.repeatUnit,
                endType = current.endType,
                endDate = endDate,
                endAfterCount = if (current.endType == EndType.AFTER_COUNT) current.endAfterCount else null
            )
        } else {
            0L
        }

        val onceInPast = current.remindEnabled && current.type == ScheduleType.ONCE &&
            (next == null || next <= now.toEpochMilli())
        val noDays = current.remindEnabled && current.type == ScheduleType.WEEKLY && current.selectedDays.isEmpty()

        if (urlError != null || onceInPast || noDays || (current.remindEnabled && next == null)) {
            _state.update {
                it.copy(
                    urlError = urlError,
                    onceInPast = onceInPast,
                    noDaysSelected = noDays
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
                val reel = Reel(
                    id = current.reelId ?: 0L,
                    url = canonicalUrl,
                    note = current.note.trim(),
                    categoryId = safeCategoryId,
                    scheduleType = current.type,
                    time = TimeUtils.formatTimeValue(current.hour, current.minute),
                    daysOfWeek = if (current.type == ScheduleType.WEEKLY) {
                        current.selectedDays.sorted().joinToString(",")
                    } else {
                        ""
                    },
                    nextTriggerAt = next ?: 0L,
                    done = false,
                    paused = false,
                    createdAt = current.createdAt ?: nowMillis,
                    repeatInterval = current.repeatInterval.coerceAtLeast(1),
                    repeatUnit = current.repeatUnit,
                    endType = current.endType,
                    endDateIso = if (current.remindEnabled) endDate?.toString() else null,
                    endAfterCount = if (current.remindEnabled && current.endType == EndType.AFTER_COUNT) current.endAfterCount else null,
                    firedCount = current.firedCount,
                    coverUri = current.coverUri,
                    remindEnabled = current.remindEnabled,
                    metaTitle = if (keepMeta) current.metaTitle else null,
                    metaAuthor = if (keepMeta) current.metaAuthor else null,
                    metaDescription = if (keepMeta) current.metaDescription else null,
                    metaThumbnailUrl = if (keepMeta) current.metaThumbnailUrl else null,
                    metaSource = if (keepMeta) current.metaSource else null,
                    syncId = current.syncId ?: java.util.UUID.randomUUID().toString(),
                    updatedAt = nowMillis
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

                // Clean up replaced/removed original cover and any abandoned picks only AFTER DB save succeeds.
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
                        needsExactAlarm = saved.remindEnabled && !scheduler.canScheduleExact()
                    )
                }
                onDataChanged()

                // Issue 37: Fetch optional preview metadata from official public oEmbed (never blocks save).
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

    fun consumeSaved() {
        _state.update { it.copy(saved = false) }
    }

    private fun recomputePreview() {
        val current = _state.value
        if (current.loading) return

        if (!current.remindEnabled) {
            _state.update {
                it.copy(
                    previewAt = null,
                    summaryText = "Saved without a reminder. You can find it anytime in Vault.",
                    onceInPast = false,
                    noDaysSelected = false
                )
            }
            return
        }

        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startDate = TimeUtils.utcMillisToLocalDate(current.dateUtcMillis)
        val endDate = if (current.endType == EndType.ON_DATE) {
            TimeUtils.utcMillisToLocalDate(current.endDateUtcMillis)
        } else {
            null
        }
        val time = LocalTime.of(current.hour, current.minute)
        val preview = NextTriggerCalculator.nextTriggerFor(
            type = current.type,
            time = time,
            days = current.selectedDays,
            onceDate = startDate,
            now = now,
            zone = zone,
            repeatInterval = current.repeatInterval,
            repeatUnit = current.repeatUnit,
            endType = current.endType,
            endDate = endDate,
            endAfterCount = if (current.endType == EndType.AFTER_COUNT) current.endAfterCount else null
        )
        val summary = NextTriggerCalculator.formatSummary(
            startDate = startDate,
            time = time,
            type = current.type,
            days = current.selectedDays,
            repeatInterval = current.repeatInterval,
            repeatUnit = current.repeatUnit,
            endType = current.endType,
            endDate = endDate,
            endAfterCount = if (current.endType == EndType.AFTER_COUNT) current.endAfterCount else null
        )

        _state.update {
            it.copy(
                previewAt = preview,
                summaryText = summary,
                onceInPast = current.type == ScheduleType.ONCE &&
                    (preview == null || preview <= now.toEpochMilli()),
                noDaysSelected = current.type == ScheduleType.WEEKLY &&
                    current.selectedDays.isEmpty()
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
                onDataChanged = { CloudBackupScheduler.enqueueIfEnabled(app) }
            ) as T
        }
    }

    companion object {
        private const val TAG = "ScheduleViewModel"
    }
}
