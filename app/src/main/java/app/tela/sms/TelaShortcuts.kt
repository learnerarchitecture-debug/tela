package app.tela.sms

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import app.tela.sms.telephony.TelaIntentRouter

/**
 * Launcher long-press shortcuts: "New message" opens the compose dialog and
 * "Search messages" opens the inbox search. Registered dynamically so the
 * target package always matches the installed build (release and debug).
 */
object TelaShortcuts {

    fun register(context: Context) {
        runCatching {
            val manager: ShortcutManager? = context.getSystemService(ShortcutManager::class.java)
            manager?.setDynamicShortcuts(
                listOf(
                    shortcut(
                        context = context,
                        id = "new_message",
                        shortLabel = "New message",
                        longLabel = "Start a new SMS or MMS",
                        action = TelaIntentRouter.ACTION_NEW_MESSAGE,
                    ),
                    shortcut(
                        context = context,
                        id = "search_messages",
                        shortLabel = "Search messages",
                        longLabel = "Find a message, person or OTP",
                        action = TelaIntentRouter.ACTION_OPEN_SEARCH,
                    ),
                ),
            )
        }
    }

    private fun shortcut(
        context: Context,
        id: String,
        shortLabel: String,
        longLabel: String,
        action: String,
    ): ShortcutInfo {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return ShortcutInfo.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
    }
}