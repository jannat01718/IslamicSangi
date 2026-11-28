package com.islamic.sangi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.islamic.sangi.logic.SettingsViewModel
import com.islamic.sangi.ui.AppNav
import com.islamic.sangi.ui.theme.IslamicSangiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The header is always green, so the status bar icons must always be light (not follow the device theme).
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val prefs by settingsVm.prefs.collectAsState()
            // HTML applyTheme(): light | dark | auto (follow the device)
            val dark = when (prefs.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // The bottom bar follows the APP theme, not the device theme, so the system buttons must too.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (dark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
                onDispose { }
            }
            IslamicSangiTheme(darkTheme = dark) { AppNav(settingsVm = settingsVm) }
        }
    }
}
