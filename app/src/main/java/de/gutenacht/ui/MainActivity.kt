package de.gutenacht.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.gutenacht.R
import de.gutenacht.ui.main.MainActions
import de.gutenacht.ui.main.MainScreen
import de.gutenacht.ui.main.MainViewModel
import de.gutenacht.ui.main.Problem
import de.gutenacht.ui.settings.SettingsScreen
import de.gutenacht.ui.theme.GuteNachtTheme
import de.gutenacht.ui.theme.paletteFor

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Ohne Freigabe läuft der Timer weiter, nur die Anzeige fehlt.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val problem by viewModel.problem.collectAsStateWithLifecycle()
            val done by viewModel.done.collectAsStateWithLifecycle()
            var showSettings by rememberSaveable { mutableStateOf(false) }

            val palette = paletteFor(state.settings.theme)
            LaunchedEffect(palette.dark) {
                // Helle Themes brauchen dunkle Symbole in Status- und Navigationsleiste.
                WindowCompat.getInsetsController(window, window.decorView).run {
                    isAppearanceLightStatusBars = !palette.dark
                    isAppearanceLightNavigationBars = !palette.dark
                }
            }
            GuteNachtTheme(state.settings.textLarge, state.settings.theme) {
                CompositionLocalProvider(LocalContentColor provides palette.scheme.onBackground) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(palette.top, palette.scheme.background)))
                            .safeDrawingPadding(),
                    ) {
                        if (showSettings) {
                            SettingsScreen(
                                settings = state.settings,
                                onChange = viewModel::updateSettings,
                                onOpenAppSettings = ::openAppDetails,
                                onBack = { showSettings = false },
                            )
                        } else {
                            MainScreen(
                                state,
                                MainActions(
                                    startFor = { askForNotifications(); viewModel.startFor(it) },
                                    startUntil = { askForNotifications(); viewModel.startUntil(it) },
                                    startOpenEnded = { askForNotifications(); viewModel.startOpenEnded() },
                                    makeNormal = viewModel::makeNormal,
                                    extend = viewModel::extend,
                                    updateSettings = viewModel::updateSettings,
                                    openSettings = { showSettings = true },
                                    requestNotifications = ::askForNotifications,
                                ),
                            )
                        }
                    }
                }

                if (done) {
                    LaunchedEffect(Unit) {
                        Toast.makeText(this@MainActivity, R.string.normal_done, Toast.LENGTH_SHORT).show()
                        viewModel.done.value = false
                    }
                }
                if (problem == Problem.DND_STILL_ON) {
                    AlertDialog(
                        onDismissRequest = { viewModel.problem.value = Problem.NONE },
                        title = { Text(stringResource(R.string.dnd_external_title)) },
                        text = { Text(stringResource(R.string.dnd_external_text)) },
                        confirmButton = {
                            TextButton(onClick = { viewModel.problem.value = Problem.NONE }) {
                                Text(stringResource(R.string.ok))
                            }
                        },
                    )
                }
                if (problem == Problem.NEEDS_POLICY_ACCESS || problem == Problem.RESTORE_FAILED) {
                    val restore = problem == Problem.RESTORE_FAILED
                    AlertDialog(
                        onDismissRequest = { viewModel.problem.value = Problem.NONE },
                        title = {
                            Text(stringResource(if (restore) R.string.error_restore_title else R.string.access_title))
                        },
                        text = {
                            Text(stringResource(if (restore) R.string.error_restore_text else R.string.access_text))
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                viewModel.problem.value = Problem.NONE
                                openPolicyAccess()
                            }) { Text(stringResource(R.string.open_settings)) }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.problem.value = Problem.NONE }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reconcile()
    }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openPolicyAccess() {
        try {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            openAppDetails()
        }
    }

    private fun openAppDetails() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
        )
    }
}
