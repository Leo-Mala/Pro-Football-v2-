package com.example

import android.os.Looper
import android.view.View
import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@LooperMode(LooperMode.Mode.PAUSED)
class StartupSmokeTest {

    @Test
    fun `activity starts successfully without finishing`() {
        // Vsyncs must stay in the future while setup drains the main queue.
        // The menu's continuous pulse schedules another frame after every frame.
        val frame = Duration.ofMillis(16)
        val previousDelay = ShadowChoreographer.getFrameDelay()
        val previouslyPaused = ShadowChoreographer.isPaused()
        ShadowChoreographer.setFrameDelay(frame)
        ShadowChoreographer.setPaused(true)
        try {
            Robolectric.buildActivity(MainActivity::class.java).use { controller ->
                val activity = controller.setup().get()
                shadowOf(Looper.getMainLooper()).idleFor(frame.multipliedBy(3))
                assertNotNull(activity)
                assertFalse(activity.isFinishing)
                assertEquals(Lifecycle.State.RESUMED, activity.lifecycle.currentState)
                assertTrue(activity.findViewById<View>(android.R.id.content).isShown)
            }
        } finally {
            ShadowChoreographer.setPaused(previouslyPaused)
            ShadowChoreographer.setFrameDelay(previousDelay)
        }
    }
}
