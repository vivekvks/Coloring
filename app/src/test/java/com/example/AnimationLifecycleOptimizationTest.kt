package com.example

import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.AnimatedForestBackdrop
import com.example.ui.components.ColorJoyLogo
import com.example.ui.components.LeoMascotView
import com.example.ui.components.Tactile3DButton
import com.example.ui.screens.ColoringStudioScreen
import com.example.ui.theme.ColorJoyTheme
import com.example.viewmodel.ColoringStudioViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric verification suite for Batch 3 — Phase 1 (P5):
 * - Lifecycle gating of AnimatedForestBackdrop, Tactile3DButton shimmer, ColorJoyLogo, LeoMascotView
 * - AnimatedForestBackdrop frozen (static) inside Coloring Studio even while RESUMED
 * - Conditional shimmer creation on Tactile3DButton (showShimmer && enabled && isResumed)
 * - Zero extra recompositions while infinite animations tick across frames
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnimationLifecycleOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestLifecycleOwner(initialState: Lifecycle.State = Lifecycle.State.RESUMED) : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = initialState
        }
        override val lifecycle: Lifecycle
            get() = registry

        fun handleEvent(event: Lifecycle.Event) {
            registry.handleLifecycleEvent(event)
        }
    }

    @Test
    fun animatedForestBackdrop_gatesWithLifecycle_andStaysStaticWhenAnimateFalse() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    AnimatedForestBackdrop(animate = true)
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forest_backdrop_animated").assertExists()
        composeRule.onNodeWithTag("forest_backdrop_static").assertDoesNotExist()

        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_PAUSE)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forest_backdrop_static").assertExists()
        composeRule.onNodeWithTag("forest_backdrop_animated").assertDoesNotExist()

        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_STOP)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forest_backdrop_static").assertExists()

        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_RESUME)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forest_backdrop_animated").assertExists()
    }

    @Test
    fun animatedForestBackdrop_withAnimateFalse_remainsStaticWhileResumed() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    AnimatedForestBackdrop(animate = false)
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1200L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forest_backdrop_static").assertExists()
        composeRule.onNodeWithTag("forest_backdrop_animated").assertDoesNotExist()
    }

    @Test
    fun coloringStudioScreen_freezesAnimatedForestBackdropEvenWhileResumed() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        val studioVm = ColoringStudioViewModel(
            application = context,
            illustrationId = "animals_leo"
        )
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    ColoringStudioScreen(
                        studioViewModel = studioVm,
                        hapticsEnabled = false,
                        onBackClick = {},
                        onPlayTapSound = {},
                        onPlayBucketSound = {},
                        onPlaySaveSound = {},
                        onPlayCelebrationSound = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onNodeWithTag("coloring_studio_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("forest_backdrop_static", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("forest_backdrop_animated", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun tactile3DButton_withoutShimmer_neverCreatesShimmerAndHandlesClicks() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        var clicks = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    Tactile3DButton(
                        onClick = { clicks++ },
                        showShimmer = false,
                        enabled = true,
                        testTag = "no_shimmer_btn",
                        modifier = Modifier
                            .width(180.dp)
                            .height(60.dp)
                    ) {
                        Text("Tap")
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(1500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertDoesNotExist()

        composeRule.onNodeWithTag("no_shimmer_btn").performClick()
        composeRule.mainClock.advanceTimeBy(100L)
        assertEquals(1, clicks)
    }

    @Test
    fun tactile3DButton_withShimmer_onlyActiveWhenEnabledAndResumed() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        var enabled by mutableIntStateOf(0) // 0 = disabled, 1 = enabled
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    Tactile3DButton(
                        onClick = {},
                        showShimmer = true,
                        enabled = enabled == 1,
                        testTag = "shimmer_btn",
                        modifier = Modifier
                            .width(180.dp)
                            .height(60.dp)
                    ) {
                        Text("Play")
                    }
                }
            }
        }

        // Disabled -> no shimmer transition
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertDoesNotExist()

        // Enabled while RESUMED -> shimmer active
        composeRule.runOnUiThread {
            enabled = 1
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertExists()

        // PAUSE -> shimmer stops and leaves composition
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_PAUSE)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertDoesNotExist()

        // STOP -> stays absent
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_STOP)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertDoesNotExist()

        // RESUME -> shimmer resumes cleanly
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_RESUME)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tactile_button_shimmer", useUnmergedTree = true).assertExists()
    }

    @Test
    fun colorJoyLogo_gatesAnimationWithLifecycle_andDoesNotRecomposeOnTicks() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        var parentRecompositions = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    SideEffect { parentRecompositions++ }
                    ColorJoyLogo()
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("logo_ambient_active", useUnmergedTree = true).assertExists()
        val baselineRecompositions = parentRecompositions

        // Advancing animation frames must not trigger wordmark recompositions
        repeat(15) {
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.waitForIdle()
        assertEquals(baselineRecompositions, parentRecompositions)

        // Pause -> ambient transition disposed
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_PAUSE)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("logo_ambient_paused", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("logo_ambient_active", useUnmergedTree = true).assertDoesNotExist()

        // Resume -> ambient transition active again
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_RESUME)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("logo_ambient_active", useUnmergedTree = true).assertExists()
    }

    @Test
    fun leoMascotView_gatesAnimationWithLifecycle_handlesTap_andDoesNotRecomposeOnTicks() {
        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)
        var leoTaps = 0
        var parentRecompositions = 0
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ColorJoyTheme {
                    SideEffect { parentRecompositions++ }
                    val greeting = remember { "Let's color!" }
                    LeoMascotView(
                        greetingText = greeting,
                        bounceTrigger = leoTaps,
                        onLeoClick = { leoTaps++ },
                        modifier = Modifier.size(width = 300.dp, height = 280.dp)
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("leo_ambient_active", useUnmergedTree = true).assertExists()
        val baselineRecompositions = parentRecompositions

        // Advancing frames while RESUMED must not trigger recompositions
        repeat(15) {
            composeRule.mainClock.advanceTimeBy(100L)
        }
        composeRule.waitForIdle()
        assertEquals(baselineRecompositions, parentRecompositions)

        // Tap interaction still works
        composeRule.onNodeWithTag("leo_mascot").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        assertEquals(1, leoTaps)

        // Pause -> STOPPED -> RESUME lifecycle gating
        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_PAUSE)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("leo_ambient_paused", useUnmergedTree = true).assertExists()

        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_STOP)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("leo_ambient_paused", useUnmergedTree = true).assertExists()

        composeRule.runOnUiThread {
            lifecycleOwner.handleEvent(Lifecycle.Event.ON_RESUME)
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("leo_ambient_active", useUnmergedTree = true).assertExists()
    }
}
