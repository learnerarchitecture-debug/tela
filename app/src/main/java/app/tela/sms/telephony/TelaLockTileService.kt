package app.tela.sms.telephony

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import app.tela.sms.MainActivity
import app.tela.sms.R
import app.tela.sms.security.AppLockStore

/**
 * Quick Settings tile: one tap locks Tela immediately when a PIN lock is set.
 * The tile writes a persistent pending flag, then opens Tela with the emergency
 * lock action; the ViewModel consumes the flag on launch or resume so the lock
 * still applies even if the activity launch is delayed or blocked.
 */
class TelaLockTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext
        val hasPin = runCatching { AppLockStore.isEnabled(app) }.getOrDefault(false)
        if (!hasPin) {
            runCatching {
                Toast.makeText(
                    app,
                    "Set a PIN lock in Tela first, then this tile locks Tela instantly.",
                    Toast.LENGTH_LONG,
                ).show()
            }
            openApp(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
            )
            updateTile()
            return
        }
        runCatching {
            app.getSharedPreferences(TelaPrefs.NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(TelaPrefs.KEY_EMERGENCY_LOCK_PENDING, true)
                .apply()
        }
        openApp(
            Intent(this, MainActivity::class.java).apply {
                action = TelaIntentRouter.ACTION_EMERGENCY_LOCK
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
        )
        updateTile()
    }

    // Android 14+ requires the PendingIntent overload; older releases only have
    // the Intent overload, so both branches are needed while minSdk is 26.
    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp(intent: Intent) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pending)
            } else {
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun updateTile() {
        runCatching {
            val tile = qsTile ?: return
            val hasPin = runCatching { AppLockStore.isEnabled(applicationContext) }.getOrDefault(false)
            tile.label = "Lock Tela"
            tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_tela)
            tile.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (hasPin) "Instant app lock" else "Set a PIN in Tela first"
            }
            tile.updateTile()
        }
    }
}
