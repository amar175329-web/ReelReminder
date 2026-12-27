package com.reelreminder.app.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.reelreminder.app.ReelReminderApplication
import com.reelreminder.app.alarm.AlarmScheduler
import com.reelreminder.app.cloud.CloudBackupScheduler
import com.reelreminder.app.data.Category
import com.reelreminder.app.data.Reel
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.ui.components.AppTab
import com.reelreminder.app.util.BackupCodec
import com.reelreminder.app.util.BackupWatchLog
import com.reelreminder.app.util.CoverStorage
import com.reelreminder.app.util.LinkParser
import com.reelreminder.app.util.NetscapeBookmarkExporter
import com.reelreminder.app.util.NextTriggerCalculator
import com.reelreminder.app.util.ReelLifecycleLogic
import com.reelreminder.app.util.RestoreMode
import com.reelreminder.app.util.ShareDiagnosticsStore
import com.reelreminder.app.util.StreakCalculator
import com.reelreminder.app.util.StreakStats
import com.reelreminder.app.util.SyncMergeEngine
import com.reelreminder.app.util.TodayGrouping
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ReelReminderApplication
    private val repository = app.repository
    private val scheduler = AlarmScheduler(app)

    val reels: StateFlow<List<Reel>> = repository.reels.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val categories: StateFlow<List<Category>> = repository.categories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val streakStats: StateFlow<StreakStats> = repository.watchLogs
        .map { logs -> StreakCalculator.compute(logs.map { it.watchedAt }) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StreakStats(0, List(7) { false })
        )

    val watchedTodayReelIds: StateFlow<Set<Long>> = repository.watchLogs
        .map { logs -> TodayGrouping.watchedTodayIds(logs.map { it.reelId to it.watchedAt }) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    private val _currentTab = MutableStateFlow(AppTab.TODAY)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _selectedCategory = MutableStateFlow<Category?>(null)
    val selectedCategory: StateFlow<Category?> = _selectedCategory.asStateFlow()

    private val _pendingShareUrl = MutableStateFlow<String?>(null)
    val pendingShareUrl: StateFlow<String?> = _pendingShareUrl.asStateFlow()

    private val _clipboardUrl = MutableStateFlow<String?>(null)
    val clipboardUrl: StateFlow<String?> = _clipboardUrl.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private var lastDismissedClipboardUrl: String? = null
    private var foregroundTickJob: kotlinx.coroutines.Job? = null

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
        if (tab == AppTab.TODAY) {
            _selectedCategory.value = null
        }
    }

    fun selectCategory(category: Category?) {
        _selectedCategory.value = category
    }

    fun onSharedUrl(url: String) {
        _pendingShareUrl.value = url
    }

    fun consumeSharedUrl() {
        _pendingShareUrl.value = null
    }

    fun showUiMessage(message: String) {
        _uiMessage.value = message
    }

    fun consumeUiMessage() {
        _uiMessage.value = null
    }

    fun checkClipboard(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        if (!clipboard.hasPrimaryClip()) return
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0) return
        val text = clip.getItemAt(0)?.text?.toString() ?: return
        val parsed = LinkParser.extractFromText(text) ?: return
        val alreadySaved = reels.value.any { existing ->
            LinkParser.parse(existing.url)?.canonicalUrl == parsed.canonicalUrl
        }
        if (!alreadySaved && parsed.canonicalUrl != lastDismissedClipboardUrl && _pendingShareUrl.value == null) {
            _clipboardUrl.value = parsed.canonicalUrl
        }
    }

    fun dismissClipboardUrl() {
        lastDismissedClipboardUrl = _clipboardUrl.value
        _clipboardUrl.value = null
    }

    fun toggleDone(reel: Reel) {
        viewModelScope.launch {
            val latest = repository.get(reel.id) ?: return@launch
            val wasWatchedToday = latest.id in watchedTodayReelIds.value
            val transition = ReelLifecycleLogic.onToggleDone(latest, watchedToday = wasWatchedToday)
            val todayStart = LocalDate.now(ZoneId.systemDefault())
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            repository.applyDoneTransition(
                id = latest.id,
                done = transition.newDone,
                nextTriggerAt = transition.newNextTriggerAt,
                logWatch = transition.logWatch,
                clearTodayWatchSince = if (!transition.logWatch && !transition.newDone) todayStart else null
            )
            if (transition.shouldCancelAlarm) {
                scheduler.cancel(latest.id)
                NotificationHelper.cancel(app, latest.id)
            }
            if (transition.shouldScheduleAlarm && transition.newNextTriggerAt > 0L) {
                scheduler.schedule(
                    reel = latest.copy(
                        done = transition.newDone,
                        nextTriggerAt = transition.newNextTriggerAt
                    ),
                    triggerAt = transition.newNextTriggerAt
                )
            }
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    fun togglePause(reel: Reel) {
        val shouldPause = !reel.paused
        viewModelScope.launch {
            repository.setPaused(reel.id, shouldPause)
            if (shouldPause) {
                scheduler.cancel(reel.id)
            } else {
                val updated = repository.get(reel.id) ?: return@launch
                if (updated.done || !updated.remindEnabled) return@launch
                val next = NextTriggerCalculator.nextAfter(
                    reel = updated,
                    from = Instant.now().plusSeconds(1)
                )
                if (next > 0L) {
                    repository.updateNextTrigger(updated.id, next)
                    scheduler.schedule(updated.copy(nextTriggerAt = next), next)
                } else {
                    repository.updateNextTrigger(updated.id, 0L)
                    _uiMessage.value = "Time already passed — edit to pick a new time."
                }
            }
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    /**
     * Skips only the next scheduled date of a recurring reminder without breaking the rest of the series.
     */
    fun skipNextOccurrence(reel: Reel) {
        if (reel.scheduleType == com.reelreminder.app.data.ScheduleType.ONCE || reel.nextTriggerAt <= 0L) return
        viewModelScope.launch {
            val latest = repository.get(reel.id) ?: return@launch
            if (latest.nextTriggerAt <= 0L) return@launch
            val zone = com.reelreminder.app.schedule.RecurrenceRule.resolveZone(latest)
            val rule = com.reelreminder.app.schedule.RecurrenceRule.fromReel(latest, defaultZone = zone)
            val anchor = com.reelreminder.app.schedule.RecurrenceRule.resolveAnchorInstant(latest, zone = zone)
            val skipDate = Instant.ofEpochMilli(latest.nextTriggerAt).atZone(zone).toLocalDate()
            val updatedRule = rule.copy(
                excludedDates = (rule.excludedDates + skipDate.toString()).distinct().sorted()
            )
            val updatedJson = com.reelreminder.app.schedule.RecurrenceCodec.encode(updatedRule)
            val next = com.reelreminder.app.schedule.RecurrenceCalculator.nextOccurrence(
                startAnchor = anchor,
                scheduleType = latest.scheduleType,
                rule = updatedRule,
                after = Instant.now(),
                inclusive = false,
                firedCount = latest.firedCount
            )?.toEpochMilli() ?: 0L
            val updatedReel = latest.copy(
                recurrenceRuleJson = updatedJson,
                nextTriggerAt = next,
                done = next == 0L,
                updatedAt = System.currentTimeMillis()
            )
            repository.update(updatedReel)
            scheduler.cancel(latest.id)
            if (next > 0L && !updatedReel.paused && updatedReel.remindEnabled) {
                scheduler.schedule(updatedReel, next)
            }
            _uiMessage.value = "Skipped $skipDate"
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    /**
     * Fires due active sub-minute repeating reminders while the app is open in the foreground.
     */
    fun tickForegroundSubMinuteReminders() {
        if (foregroundTickJob?.isActive == true) return
        val now = Instant.now()
        val nowMs = now.toEpochMilli()
        val due = reels.value.filter { r ->
            !r.done && !r.paused && r.remindEnabled &&
                r.scheduleType != com.reelreminder.app.data.ScheduleType.ONCE &&
                r.nextTriggerAt in 1L..nowMs &&
                com.reelreminder.app.schedule.RecurrenceRule.fromReel(r).isSubMinute()
        }
        if (due.isEmpty()) return
        foregroundTickJob = viewModelScope.launch {
            due.forEach { stale ->
                val reel = repository.get(stale.id) ?: return@forEach
                if (reel.done || reel.paused || !reel.remindEnabled) return@forEach
                if (reel.nextTriggerAt <= 0L || reel.nextTriggerAt > nowMs) return@forEach
                if (reel.lastOccurrenceAt == reel.nextTriggerAt) return@forEach

                val collectionName = repository.getCategory(reel.categoryId)?.name
                runCatching { NotificationHelper.showReminder(app, reel, collectionName) }

                val zone = com.reelreminder.app.schedule.RecurrenceRule.resolveZone(reel)
                val rule = com.reelreminder.app.schedule.RecurrenceRule.fromReel(reel, defaultZone = zone)
                val anchor = com.reelreminder.app.schedule.RecurrenceRule.resolveAnchorInstant(reel, zone = zone)
                val occInstant = Instant.ofEpochMilli(reel.nextTriggerAt)
                val newFired = reel.firedCount + 1
                val next = com.reelreminder.app.schedule.RecurrenceCalculator.nextOccurrence(
                    startAnchor = anchor,
                    scheduleType = reel.scheduleType,
                    rule = rule,
                    after = if (now.isAfter(occInstant)) now else occInstant,
                    inclusive = false,
                    firedCount = newFired
                )?.toEpochMilli() ?: 0L
                repository.recordOccurrenceAndNext(
                    id = reel.id,
                    lastOccurrenceAt = occInstant.toEpochMilli(),
                    firedCount = newFired,
                    nextTriggerAt = next,
                    done = next == 0L
                )
                if (next > 0L) {
                    scheduler.schedule(
                        reel.copy(
                            nextTriggerAt = next,
                            firedCount = newFired,
                            lastOccurrenceAt = occInstant.toEpochMilli()
                        ),
                        next
                    )
                } else {
                    scheduler.cancel(reel.id)
                }
            }
        }
    }

    fun delete(reel: Reel) {
        viewModelScope.launch {
            scheduler.cancel(reel.id)
            NotificationHelper.cancel(app, reel.id)
            repository.delete(reel)
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    fun cleanupCoverFile(path: String?) {
        CoverStorage.deleteFile(path)
    }

    /** Issue 13: Restore deleted reel on Undo, clear its tombstone, and reschedule its alarm. */
    fun restoreReel(reel: Reel) {
        viewModelScope.launch {
            val id = repository.restoreReel(reel)
            val restored = repository.get(id) ?: return@launch
            if (!restored.done && !restored.paused && restored.remindEnabled && restored.nextTriggerAt > System.currentTimeMillis()) {
                scheduler.schedule(restored, restored.nextTriggerAt)
            }
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    fun createDebugReelWithoutLink() {
        viewModelScope.launch {
            val fallbackCatId = repository.getAllCategories().firstOrNull()?.id ?: 1L
            val nextTrigger = Instant.now().plusSeconds(3600).toEpochMilli()
            repository.insert(
                Reel(
                    url = "",
                    note = "Debug reel (no link)",
                    categoryId = fallbackCatId,
                    nextTriggerAt = nextTrigger
                )
            )
        }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) return@launch
            val existing = repository.getAllCategories()
            val (start, end) = Category.nextGradientPair(existing.size)
            val newCat = Category(
                name = trimmed,
                gradientStart = start,
                gradientEnd = end,
                isDefault = false
            )
            repository.createCategoryByUser(newCat)
            CloudBackupScheduler.enqueueIfEnabled(app)
        }
    }

    fun renameCategory(category: Category, newName: String) {
        viewModelScope.launch {
            if (repository.renameCategory(category.id, newName)) {
                if (_selectedCategory.value?.id == category.id) {
                    _selectedCategory.value = category.copy(name = newName.trim())
                }
                CloudBackupScheduler.enqueueIfEnabled(app)
            }
        }
    }

    fun deleteCategory(category: Category, moveToCategoryId: Long? = null) {
        viewModelScope.launch {
            val reelsInCategory = if (moveToCategoryId == null) {
                repository.getReelsByCategory(category.id)
            } else {
                emptyList()
            }
            val deleted = repository.deleteCategory(category, moveToCategoryId)
            if (deleted) {
                reelsInCategory.forEach { reel ->
                    scheduler.cancel(reel.id)
                    NotificationHelper.cancel(app, reel.id)
                    CoverStorage.deleteFile(reel.coverUri)
                }
                if (_selectedCategory.value?.id == category.id) {
                    _selectedCategory.value = null
                }
                CloudBackupScheduler.enqueueIfEnabled(app)
            }
        }
    }

    /** Issue 17: Wipe all local data (Room, covers, alarms, share diagnostics). */
    fun deleteAllData(context: Context, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            CloudBackupScheduler.cancel(app)
            repository.getAllReels().forEach { reel ->
                scheduler.cancel(reel.id)
                NotificationHelper.cancel(app, reel.id)
            }
            CoverStorage.deleteAll(context)
            ShareDiagnosticsStore.clear(context)
            repository.deleteAllData()
            _selectedCategory.value = null
            onComplete()
        }
    }

    suspend fun exportBackupJson(): String {
        val allReels = repository.getAllReels()
        val syncIdByReelId = allReels.associate { it.id to it.syncId }
        val watchLogs = repository.getAllWatchLogs().mapNotNull { w ->
            val sid = syncIdByReelId[w.reelId] ?: return@mapNotNull null
            BackupWatchLog(reelSyncId = sid, watchedAt = w.watchedAt)
        }
        return BackupCodec.encode(
            categories = repository.getAllCategories(),
            reels = allReels,
            deletedItems = repository.getAllDeletedItems(),
            watchLogs = watchLogs
        )
    }

    suspend fun exportBookmarksHtml(): String {
        return NetscapeBookmarkExporter.export(
            categories = repository.getAllCategories(),
            reels = repository.getAllReels()
        )
    }

    data class BackupImportResult(
        val imported: Int,
        val skippedDuplicates: Int,
        val skippedDeleted: Int = 0
    )

    suspend fun importBackupJson(json: String): BackupImportResult? {
        val payload = BackupCodec.decode(json) ?: return null
        val plan = SyncMergeEngine.plan(
            mode = RestoreMode.MERGE,
            localCategories = repository.getAllCategories(),
            localReels = repository.getAllReels(),
            localTombstones = repository.getAllDeletedItems(),
            incomingCategories = payload.categories,
            incomingReels = payload.reels,
            incomingTombstones = payload.deletedItems
        )
        val applied = repository.applyMergePlan(plan)
        applied.deletedReels.forEach { reel ->
            scheduler.cancel(reel.id)
            NotificationHelper.cancel(app, reel.id)
            CoverStorage.deleteFile(reel.coverUri)
        }
        val now = System.currentTimeMillis()
        applied.insertedOrUpdatedReels.forEach { saved ->
            scheduler.cancel(saved.id)
            if (!saved.done && !saved.paused && saved.remindEnabled && saved.nextTriggerAt > now) {
                scheduler.schedule(saved, saved.nextTriggerAt)
            }
        }
        if (payload.watchLogs.isNotEmpty()) {
            val reelIdBySyncId = repository.getAllReels().associate { it.syncId to it.id }
            val logs = payload.watchLogs.mapNotNull { wl ->
                val rid = reelIdBySyncId[wl.reelSyncId] ?: return@mapNotNull null
                com.reelreminder.app.data.WatchLog(reelId = rid, watchedAt = wl.watchedAt)
            }
            repository.insertWatchLogs(logs)
        }
        val sel = _selectedCategory.value
        if (sel != null && repository.getCategory(sel.id) == null) {
            _selectedCategory.value = null
        }
        CloudBackupScheduler.enqueueIfEnabled(app)
        return BackupImportResult(
            imported = applied.preview.reelsToAdd + applied.preview.reelsToUpdate,
            skippedDuplicates = applied.preview.duplicatesSkipped,
            skippedDeleted = applied.preview.deletedSkipped
        )
    }

    fun rescheduleAll() {
        viewModelScope.launch {
            val now = Instant.now()
            val nowMs = now.toEpochMilli()
            repository.getActive().forEach { reel ->
                val zone = com.reelreminder.app.schedule.RecurrenceRule.resolveZone(reel)
                val rule = com.reelreminder.app.schedule.RecurrenceRule.fromReel(reel, defaultZone = zone)
                val anchor = com.reelreminder.app.schedule.RecurrenceRule.resolveAnchorInstant(reel, fallback = now, zone = zone)
                val next = if (reel.nextTriggerAt > nowMs) {
                    reel.nextTriggerAt
                } else {
                    com.reelreminder.app.schedule.RecurrenceCalculator.nextOccurrence(
                        startAnchor = anchor,
                        scheduleType = reel.scheduleType,
                        rule = rule,
                        after = now,
                        inclusive = false,
                        firedCount = reel.firedCount
                    )?.toEpochMilli() ?: 0L
                }
                if (next > 0L) {
                    if (next != reel.nextTriggerAt) {
                        repository.updateNextTrigger(reel.id, next)
                    }
                    scheduler.schedule(reel.copy(nextTriggerAt = next), next)
                } else {
                    repository.markFiredOnce(reel.id)
                    scheduler.cancel(reel.id)
                }
            }
        }
    }
}
