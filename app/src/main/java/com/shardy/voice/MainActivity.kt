package com.shardy.voice

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shardy.voice.core.VoiceSettings
import com.shardy.voice.floating.FloatingVoiceService
import com.shardy.voice.ui.screens.AboutScreen
import com.shardy.voice.ui.screens.HistoryScreen
import com.shardy.voice.ui.screens.HomeScreen
import com.shardy.voice.ui.screens.OnboardingScreen
import com.shardy.voice.ui.screens.SettingsScreen
import com.shardy.voice.ui.theme.BrandTurquoise
import com.shardy.voice.ui.theme.NavyBg
import com.shardy.voice.ui.theme.NavyElevated
import com.shardy.voice.ui.theme.NavySurface
import com.shardy.voice.ui.theme.ShardyVoiceTheme
import com.shardy.voice.ui.theme.TextSecondary
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var container: VoiceContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        container = (application as ShardyVoiceApp).container
        handleIntent(intent)

        setContent {
            ShardyVoiceTheme {
                val settings by container.preferences.settingsFlow.collectAsState(initial = null)
                val pendingNav by container.pendingNavTarget.collectAsState()
                val snackbar = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                var currentTab by remember { mutableStateOf(FloatingVoiceService.TARGET_HOME) }
                var forceOnboarding by remember { mutableStateOf(false) }

                LaunchedEffect(pendingNav) {
                    if (!pendingNav.isNullOrBlank()) {
                        currentTab = pendingNav!!
                        forceOnboarding = false
                        container.pendingNavTarget.value = null
                    }
                }

                val showMessage: (String) -> Unit = { msg ->
                    scope.launch { snackbar.showSnackbar(msg) }
                }

                val loadedSettings = settings ?: VoiceSettings(onboardingDone = true)
                val showOnboarding = forceOnboarding || (settings != null && !settings!!.onboardingDone)

                if (showOnboarding) {
                    Scaffold(containerColor = NavyBg) { pad ->
                        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
                            OnboardingScreen(
                                modelManager = container.modelManager,
                                asrEngine = container.asrEngine,
                                audioRecorder = container.audioRecorder,
                                onFinish = {
                                    forceOnboarding = false
                                    scope.launch { container.preferences.setOnboardingDone(true) }
                                }
                            )
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = NavyBg,
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbar,
                                modifier = Modifier.padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
                            )
                        },
                        bottomBar = {
                            NavigationBar(containerColor = NavySurface) {
                                val tabs = listOf(
                                    Triple(FloatingVoiceService.TARGET_HOME, "خانه", Icons.Outlined.Home),
                                    Triple(FloatingVoiceService.TARGET_HISTORY, "تاریخچه", Icons.Outlined.History),
                                    Triple(FloatingVoiceService.TARGET_SETTINGS, "تنظیمات", Icons.Outlined.Settings),
                                    Triple("about", "درباره", Icons.Outlined.Info)
                                )
                                tabs.forEach { (route, label, icon) ->
                                    NavigationBarItem(
                                        selected = currentTab == route,
                                        onClick = { currentTab = route },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label, maxLines = 1, softWrap = false) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = BrandTurquoise,
                                            selectedTextColor = BrandTurquoise,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary,
                                            indicatorColor = NavyElevated
                                        )
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            when (currentTab) {
                                FloatingVoiceService.TARGET_HISTORY -> HistoryScreen(
                                    history = container.history,
                                    onShowMessage = showMessage
                                )
                                FloatingVoiceService.TARGET_SETTINGS -> SettingsScreen(
                                    preferences = container.preferences,
                                    settings = loadedSettings,
                                    modelManager = container.modelManager,
                                    onShowMessage = showMessage
                                )
                                "about" -> AboutScreen()
                                else -> HomeScreen(
                                    modelManager = container.modelManager,
                                    settings = loadedSettings,
                                    onOpenOnboarding = { forceOnboarding = true },
                                    onShowMessage = showMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val target = intent?.getStringExtra(FloatingVoiceService.EXTRA_NAV_TARGET)
        if (!target.isNullOrBlank()) {
            container.pendingNavTarget.value = target
            intent.removeExtra(FloatingVoiceService.EXTRA_NAV_TARGET)
        }
    }
}
