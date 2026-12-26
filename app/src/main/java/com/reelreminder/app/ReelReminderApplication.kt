package com.reelreminder.app

import android.app.Application
import androidx.room.withTransaction
import com.reelreminder.app.data.AppDatabase
import com.reelreminder.app.data.ReelRepository
import com.reelreminder.app.data.TransactionRunner
import com.reelreminder.app.notifications.NotificationHelper
import com.reelreminder.app.util.CrashLogStore

class ReelReminderApplication : Application() {

    val database by lazy { AppDatabase.getInstance(this) }
    val repository by lazy {
        ReelRepository(
            reelDao = database.reelDao(),
            categoryDao = database.categoryDao(),
            watchLogDao = database.watchLogDao(),
            deletedItemDao = database.deletedItemDao(),
            transactionRunner = object : TransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T =
                    database.withTransaction { block() }
            }
        )
    }

    override fun onCreate() {
        super.onCreate()
        CrashLogStore.installGlobalHandler(this)
        NotificationHelper.createChannel(this)
    }
}
