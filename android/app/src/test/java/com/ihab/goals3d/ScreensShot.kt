package com.ihab.goals3d

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class ScreensShot {
    private val st = AppState(
        Settings(),
        listOf(
            Entry("a", "2026-09-27", 3000.0, "مرتب سبتمبر"),
            Entry("b", "2026-10-27", 3500.0, ""),
            Entry("c", "2026-11-27", 2500.0, "مصاريف سفر"),
            Entry("d", "2026-12-01", 3000.0, "")
        )
    )

    private fun shot(name: String, content: @Composable () -> Unit) =
        captureRoboImage("build/screens/$name.png") { GoalsTheme { Box(Modifier.fillMaxSize().background(C.bg)) { content() } } }

    @Test fun stages() {
        val ps = listOf(0.0, .3, .7, 1.0)
        for (g in 0..2) for (p in ps) shot("s-$g-${(p * 100).toInt()}") { Stage3D(g, p) }
    }
    @Test fun home() = shot("1-home") { HomeScreen(st, 0, {}) {} }
    @Test fun add() = shot("2-add") { AddScreen(st, null, {}, {}) { _, _, _ -> } }
    @Test fun plan() = shot("3-plan") { PlanScreen(st) {} }
    @Test fun log() = shot("4-log") { LogScreen(st, {}, {}) {} }
    @Test fun goals() = shot("5-goals") { GoalsScreen(st, {}, {}) {} }
    @Test fun settings() {
        val vm = AppViewModel(ApplicationProvider.getApplicationContext())
        shot("6-settings") { SettingsScreen(st, vm, {}, {}) {} }
    }
    @Test fun sheet() = shot("7-sheet") {
        NumberSheet(NumberAsk("الادخار الشهري (ريال)", 3000.0, 100.0, 0.0, 1e6, suffix = "ريال", presets = listOf(2000.0, 3000.0, 4000.0, 5000.0)) {}) {}
    }
    @Test fun full() {
        val vm = AppViewModel(ApplicationProvider.getApplicationContext())
        shot("0-app") { App(vm) {} }
    }
}
