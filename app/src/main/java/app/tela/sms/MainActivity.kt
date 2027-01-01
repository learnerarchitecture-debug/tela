package app.tela.sms

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import app.tela.sms.telephony.NotificationHelper
import app.tela.sms.telephony.TelaIntentRouter
import app.tela.sms.ui.TelaRoot

// FragmentActivity (a ComponentActivity subclass) is required by androidx.biometric's
// BiometricPrompt for the optional fingerprint/face app-lock unlock.
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Mitigate tapjacking overlay attacks; app lock additionally enables FLAG_SECURE.
        window.decorView.filterTouchesWhenObscured = true
        NotificationHelper.ensureChannels(this)
        // Launcher long-press shortcuts; dynamic so release and debug both resolve.
        TelaShortcuts.register(this)
        // Handle a notification/share/deep-link intent once on fresh launch, not on rotation.
        if (savedInstanceState == null) {
            TelaIntentRouter.dispatch(this, intent)
        }
        setContent {
            TelaRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        TelaIntentRouter.dispatch(this, intent)
    }
}
