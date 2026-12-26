package app.tela.sms.ui

import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tela.sms.telephony.TelephonyPermissions

data class SmsSetupActions(
    val requestDefaultSmsApp: () -> Unit,
    val requestSmsPermissions: () -> Unit,
    val openDefaultAppsSettings: () -> Unit,
    val openAppSettings: () -> Unit,
)

@Composable
fun rememberSmsSetupActions(viewModel: TelaViewModel): SmsSetupActions {
    val context = LocalContext.current

    // Some phones (and restricted/OEM builds) ignore the in-app role dialog or do
    // not expose RoleManager. Always keep a plain Settings route to the same screen.
    val openAppDetails: () -> Boolean = {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    val openDefaultApps: (String?) -> Unit = { notice ->
        val intents = listOf(
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
            Intent(Settings.ACTION_SETTINGS),
        )
        var opened = false
        for (intent in intents) {
            val ok = runCatching {
                context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) {
                opened = true
                break
            }
        }
        viewModel.showNotice(
            when {
                !opened ->
                    "Could not open Android settings. Open Settings > Apps > Default apps > SMS app and choose Tela."
                notice != null -> notice
                else -> "Opened Android Default apps. Choose Tela as your SMS app."
            },
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // The role dialog can close without granting the role (cancel, OEM no-op or
        // a system dialog that failed to appear). Never crash; refresh state and
        // point the user at Android's own Default apps screen.
        runCatching {
            viewModel.refreshTelephonyStatus()
            viewModel.refreshInbox()
            if (!TelephonyPermissions.isDefaultSmsApp(context)) {
                viewModel.showNotice(
                    "Tela is not the default SMS app yet. Tap 'Open Android Default apps' if the dialog did not appear.",
                )
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        // Permission callbacks arrive on whatever OEM permission-controller state
        // the device is in. Refresh defensively so a failure cannot close the app.
        runCatching {
            viewModel.refreshTelephonyStatus()
            viewModel.refreshInbox()
            val coreGranted = runCatching {
                TelephonyPermissions.hasCoreSmsPermissions(context)
            }.getOrDefault(false)
            if (!coreGranted && results.isNotEmpty()) {
                viewModel.showNotice(
                    "SMS permissions are still off. Allow them when asked or enable them in App settings.",
                )
            }
        }
    }

    return SmsSetupActions(
        requestDefaultSmsApp = {
            val launched = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    val roleAvailable = roleManager != null &&
                        runCatching { roleManager.isRoleAvailable(RoleManager.ROLE_SMS) }.getOrDefault(false)
                    if (!roleAvailable || roleManager == null) {
                        false
                    } else if (runCatching { roleManager.isRoleHeld(RoleManager.ROLE_SMS) }.getOrDefault(false)) {
                        viewModel.refreshTelephonyStatus()
                        viewModel.refreshInbox()
                        true
                    } else {
                        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                        true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                        .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                    roleLauncher.launch(intent)
                    true
                }
            }.getOrDefault(false)
            if (!launched) {
                openDefaultApps("Opening Android Default apps so you can choose Tela as the SMS app.")
            }
        },
        requestSmsPermissions = {
            val launched = runCatching {
                permissionLauncher.launch(TelephonyPermissions.requestedPermissions())
            }.isSuccess
            if (!launched) {
                if (openAppDetails()) {
                    viewModel.showNotice("Could not open the permission dialog. Allow SMS permissions in App settings.")
                } else {
                    viewModel.showNotice("Could not open the permission dialog. Allow SMS permissions in Android Settings > Apps > Tela > Permissions.")
                }
            }
        },
        openDefaultAppsSettings = {
            openDefaultApps(null)
        },
        openAppSettings = {
            if (!openAppDetails()) viewModel.showNotice("Could not open app settings.")
        },
    )
}

@Composable
fun SmsSetupCard(
    viewModel: TelaViewModel,
    actions: SmsSetupActions,
    modifier: Modifier = Modifier,
) {
    if (viewModel.smsReady) return
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = scheme.primaryContainer.copy(alpha = 0.55f),
        contentColor = scheme.onPrimaryContainer,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.28f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connect Tela to your SIM",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "Android only lets the default SMS app read and send real messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (!viewModel.isDefaultSmsApp) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = actions.requestDefaultSmsApp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Set Tela as default SMS app")
                }
                TextButton(
                    onClick = actions.openDefaultAppsSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Open Android Default apps",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (!viewModel.hasSmsPermissions) {
                if (!viewModel.isDefaultSmsApp) Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = actions.requestSmsPermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
                ) {
                    Text("Allow SMS permissions")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Contacts and notifications are optional. MMS picture messages can be sent once setup is complete.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = actions.openAppSettings) {
                    Text("App settings", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
