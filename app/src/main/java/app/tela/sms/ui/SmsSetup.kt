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
    val openAppSettings: () -> Unit,
)

@Composable
fun rememberSmsSetupActions(viewModel: TelaViewModel): SmsSetupActions {
    val context = LocalContext.current
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshTelephonyStatus()
        viewModel.refreshInbox()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshTelephonyStatus()
        viewModel.refreshInbox()
    }

    return SmsSetupActions(
        requestDefaultSmsApp = {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val roleManager = context.getSystemService(RoleManager::class.java)
                    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
                        if (roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
                            viewModel.refreshTelephonyStatus()
                        } else {
                            roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
                        }
                    } else {
                        viewModel.showNotice("This phone does not support changing the default SMS app.")
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
                        .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
                    roleLauncher.launch(intent)
                }
            } catch (error: Exception) {
                viewModel.showNotice(error.message ?: "Could not open the default SMS app screen.")
            }
        },
        requestSmsPermissions = {
            permissionLauncher.launch(TelephonyPermissions.requestedPermissions())
        },
        openAppSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
                .onFailure { viewModel.showNotice("Could not open app settings.") }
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
            }
            if (!viewModel.hasSmsPermissions) {
                if (!viewModel.isDefaultSmsApp) Spacer(modifier = Modifier.height(8.dp))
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
                    text = "Contacts and notifications are optional. MMS is not supported yet.",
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
