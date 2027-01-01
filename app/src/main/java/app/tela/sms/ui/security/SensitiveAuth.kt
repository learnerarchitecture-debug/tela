package app.tela.sms.ui.security

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.tela.sms.ui.TelaViewModel

/** A sensitive action that waits for a PIN, fingerprint/face or device screen lock. */
data class SensitiveAuthRequest(
    val title: String,
    val message: String,
    val onAuthenticated: () -> Unit,
)

/**
 * Re-authentication prompt for sensitive actions (backup export/import, changing
 * security settings, rotating keys). Uses the Tela app-lock PIN plus optional
 * fingerprint/face when app lock is on; otherwise falls back to the phone's own
 * screen lock. When neither exists it says so plainly and asks for a tap only.
 */
@Composable
fun SensitiveAuthHost(
    viewModel: TelaViewModel,
    request: SensitiveAuthRequest?,
    onDismiss: () -> Unit,
) {
    val active = request ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val keyguard = remember(context) { context.getSystemService(KeyguardManager::class.java) }
    val canUseDeviceCredential = remember(keyguard) { keyguard?.isDeviceSecure == true }
    val canUseBiometric = remember(context) {
        BiometricManager.from(context)
            .canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK,
            ) == BiometricManager.BIOMETRIC_SUCCESS
    }
    var pin by remember(active) { mutableStateOf("") }
    var error by remember(active) { mutableStateOf<String?>(null) }

    val credentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onDismiss()
            active.onAuthenticated()
        }
    }

    fun runBiometric() {
        val host = activity
        if (host == null || !canUseBiometric) {
            error = "Fingerprint or face unlock is not set up on this phone."
            return
        }
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    onDismiss()
                    active.onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    error = errString.toString()
                }

                override fun onAuthenticationFailed() {
                    viewModel.reportBiometricFailure()
                    error = "Fingerprint or face not recognised."
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(active.title)
            .setSubtitle(active.message)
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK,
            )
            .build()
        prompt.authenticate(promptInfo)
    }

    fun submitPin() {
        if (viewModel.verifySensitivePin(pin)) {
            onDismiss()
            active.onAuthenticated()
        } else {
            pin = ""
            error = "Incorrect PIN."
        }
    }

    val requirePin = viewModel.appLockEnabled

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(active.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = active.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (requirePin) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { value ->
                            pin = value.filter(Char::isDigit).take(6)
                            error = null
                        },
                        label = { Text("App-lock PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitPin() }),
                        isError = error != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    if (canUseBiometric && activity != null) {
                        OutlinedButton(
                            onClick = { runBiometric() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Use fingerprint / face")
                        }
                    }
                } else if (canUseDeviceCredential) {
                    if (canUseBiometric && activity != null) {
                        OutlinedButton(
                            onClick = { runBiometric() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Use fingerprint / face")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = keyguard?.createConfirmDeviceCredentialIntent(
                                active.title,
                                active.message,
                            )
                            if (intent != null) {
                                runCatching { credentialLauncher.launch(intent) }.onFailure {
                                    error = "Screen lock is unavailable on this phone."
                                }
                            } else {
                                error = "Screen lock is unavailable on this phone."
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Use device screen lock")
                    }
                } else {
                    Text(
                        text = "This phone has no screen lock or app lock set, so Tela can only ask you to confirm.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (requirePin) {
                TextButton(onClick = { submitPin() }, enabled = pin.length in 4..6) {
                    Text("Verify")
                }
            } else if (!canUseDeviceCredential) {
                TextButton(onClick = {
                    onDismiss()
                    active.onAuthenticated()
                }) {
                    Text("Continue")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
