package com.example.securedialer.dialer.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securedialer.dialer.DialerEvent
import com.example.securedialer.dialer.DialerViewModel
import com.example.securedialer.ip.IpCallLauncher
import com.example.securedialer.permissions.DialerPermissionState
import com.example.securedialer.permissions.PermissionStatus
import com.example.securedialer.sim.SimCallLauncher
import kotlinx.coroutines.launch

/**
 * Invisible host for everything call-related that must work from any tab: collects ViewModel
 * events (snackbars, permission requests, launching calls) and shows the SIM / IP chooser sheets.
 */
@Composable
fun DialerHost(
    viewModel: DialerViewModel,
    permissions: DialerPermissionState,
    snackbar: SnackbarHostState,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestPermissions by rememberUpdatedState(permissions)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DialerEvent.ShowMessage -> scope.launch { snackbar.showSnackbar(event.text) }

                is DialerEvent.StartCall -> if (!SimCallLauncher.start(context, event.intent)) {
                    scope.launch { snackbar.showSnackbar("Couldn't place the call") }
                }

                is DialerEvent.LaunchIp -> if (!IpCallLauncher.launchFirst(context, event.intents, event.useNewTask, event.warmUpIntent)) {
                    scope.launch { snackbar.showSnackbar("Couldn't open ${event.appLabel}") }
                }

                DialerEvent.RequestPermissions -> {
                    if (latestPermissions.status == PermissionStatus.PERMANENTLY_DENIED) {
                        scope.launch {
                            val result = snackbar.showSnackbar(
                                message = "Phone permission is required to place calls",
                                actionLabel = "Settings",
                            )
                            if (result == SnackbarResult.ActionPerformed) latestPermissions.openSettings()
                        }
                    } else if (latestPermissions.missing.isNotEmpty()) {
                        latestPermissions.request()
                    }
                }
            }
        }
    }

    if (state.showSimSheet) {
        SimPickerSheet(
            sims = state.sims,
            onSelect = viewModel::onSimSelected,
            onDismiss = viewModel::dismissSimSheet,
        )
    }

    if (state.showIpSheet) {
        IpAppPickerSheet(
            apps = state.ipApps,
            onSelect = viewModel::onIpAppSelected,
            onDismiss = viewModel::dismissIpSheet,
        )
    }
}
