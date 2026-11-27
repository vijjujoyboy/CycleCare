package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.application.CycleCareViewModel
import com.example.features.settings.AppLockGateOverlay
import com.example.infrastructure.ai.configureAppCheck
import com.example.infrastructure.database.CycleCareDatabase
import com.example.infrastructure.notifications.AndroidPatternAlertNotifier
import com.example.infrastructure.notifications.CycleCareAlarmScheduler
import com.example.infrastructure.notifications.CycleCareNotificationHelper
import com.example.infrastructure.notifications.ReminderIntentExtras
import com.example.infrastructure.repositories.CycleCareRepository
import com.example.infrastructure.security.AppLockManager
import com.example.ui.navigation.CycleCareNavHost
import com.example.ui.theme.CycleCareTheme
import com.example.ui.theme.resolveDarkTheme

class MainActivity : FragmentActivity() {
    private var pendingIntentRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        CycleCareNotificationHelper.ensureChannels(applicationContext)
        pendingIntentRoute = intent?.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE)

        val appLockManager = AppLockManager.from(applicationContext)
        val database = CycleCareDatabase.getInstance(applicationContext)
        val repository = CycleCareRepository(database)
        val alarmScheduler = CycleCareAlarmScheduler(applicationContext)
        val patternAlertNotifier = AndroidPatternAlertNotifier(applicationContext)
        val factory = CycleCareViewModel.Factory(
            repository = repository,
            alarmScheduler = alarmScheduler,
            patternAlertNotifier = patternAlertNotifier,
            appContext = applicationContext,
        )

        setContent {
            val viewModel: CycleCareViewModel = viewModel(factory = factory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDark = resolveDarkTheme(uiState.themeAppearance)

            var isAppLocked by remember { mutableStateOf(appLockManager.isAppLockEnabled()) }
            var hideInRecents by remember { mutableStateOf(appLockManager.isHideInRecentsEnabled()) }
            var wasBackgrounded by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            if (!isAppLocked && appLockManager.isAppLockEnabled()) {
                                wasBackgrounded = true
                            }
                        }
                        Lifecycle.Event.ON_START -> {
                            if (wasBackgrounded && appLockManager.isAppLockEnabled()) {
                                isAppLocked = true
                            }
                            wasBackgrounded = false
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(hideInRecents) {
                if (hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            LaunchedEffect(pendingIntentRoute) {
                val route = pendingIntentRoute
                if (!route.isNullOrBlank()) {
                    viewModel.handleNotificationIntentRoute(route)
                    pendingIntentRoute = null
                }
            }

            CycleCareTheme(
                appearance = uiState.themeAppearance,
                palette = uiState.themePalette,
                languageCode = uiState.preferredLanguage.code,
                onSetAppearance = viewModel::setThemeAppearance,
                onSetPalette = viewModel::setThemePalette,
                onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isAppLocked && appLockManager.isAppLockEnabled()) {
                        AppLockGateOverlay(
                            appLockManager = appLockManager,
                            onUnlocked = { isAppLocked = false },
                        )
                    } else {
                        CycleCareNavHost(
                            uiState = uiState,
                            viewModel = viewModel,
                            onHideInRecentsChanged = { hideInRecents = it },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentRoute = intent.getStringExtra(ReminderIntentExtras.EXTRA_REMINDER_ROUTE)
    }
}

