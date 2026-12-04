package us.mikeandwan.photos.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import us.mikeandwan.photos.ui.LocalMawAppActions
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.navigation.LocalEntryTopBar
import us.mikeandwan.photos.ui.shared.areNotificationsPermitted

@Serializable
object SettingsNavKey : NavKey

fun EntryProviderScope<NavKey>.settings() {
    entry<SettingsNavKey> {
        SettingsRoute()
    }
}

@Composable
private fun SettingsRoute(vm: SettingsViewModel = hiltViewModel()) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val appActions = LocalMawAppActions.current
    val topBar = LocalEntryTopBar.current
    val context = LocalContext.current
    val permissionPostNotificationAllowed = context.areNotificationsPermitted()

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { isGranted ->
            if (isGranted) {
                vm.setNotificationDoNotify(true)
            }
        }

    LaunchedEffect(Unit) {
        topBar.update(
            TopBarState(
                showAppIcon = false,
                title = "Settings",
            ),
        )
    }

    SettingsScreen(
        uiState = uiState,
        permissionPostNotificationAllowed = permissionPostNotificationAllowed,
        onAction = { action ->
            // the ones that need the activity are handled here, and everything else is the view
            // model's to apply
            when (action) {
                is SettingsAction.SetNotificationDoNotify -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && action.value &&
                        !context.areNotificationsPermitted()
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setNotificationDoNotify(action.value)
                    }
                }

                is SettingsAction.SetRandomShowWidgetInfo -> {
                    vm.setRandomShowWidgetInfo(action.value, context)
                }

                SettingsAction.Logout -> {
                    vm.logout(context)
                    appActions.navigateToLogin()
                }

                SettingsAction.Reauthorize -> {
                    vm.reauthorize(context)
                }

                else -> {
                    vm.onAction(action)
                }
            }
        },
    )
}
