package com.reelreminder.app.notifications

import android.app.PendingIntent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reelreminder.app.OpenReelTrampolineActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrampolinePendingIntentTest {

    @Test
    fun threeTrampolineNotificationsHaveDistinctPendingIntents() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val specs = listOf(101L, 102L, 103L).map { id ->
            val intentSpec = NotificationHelper.buildPlayerIntentSpec(id)
            val intent = OpenReelTrampolineActivity.createIntent(context, id)
            val pi = PendingIntent.getActivity(
                context,
                intentSpec.requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            Triple(intentSpec, intent, pi)
        }

        assertEquals("reelreminder://open/101", specs[0].second.dataString)
        assertEquals("reelreminder://open/102", specs[1].second.dataString)
        assertEquals("reelreminder://open/103", specs[2].second.dataString)

        assertNotEquals(specs[0].third, specs[1].third)
        assertNotEquals(specs[1].third, specs[2].third)
        assertNotEquals(specs[0].third, specs[2].third)
    }
}
