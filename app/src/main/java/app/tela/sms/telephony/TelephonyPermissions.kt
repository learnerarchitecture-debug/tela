package app.tela.sms.telephony

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

/** Default-SMS-role and runtime permission checks for real Telephony access. */
object TelephonyPermissions {

    /** Permissions required to read, receive and send SMS. */
    val corePermissions: List<String> = listOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.SEND_SMS,
    )

    /** Every runtime permission requested by the SMS setup flow (including optional extras). */
    fun requestedPermissions(): Array<String> = buildList {
        addAll(corePermissions)
        add(Manifest.permission.RECEIVE_MMS)
        add(Manifest.permission.RECEIVE_WAP_PUSH)
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    fun isDefaultSmsApp(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = app.getSystemService(RoleManager::class.java) ?: return@runCatching false
            roleManager.isRoleAvailable(RoleManager.ROLE_SMS) && roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        } else {
            @Suppress("DEPRECATION")
            android.provider.Telephony.Sms.getDefaultSmsPackage(app) == app.packageName
        }
    }.getOrDefault(false)

    fun hasCoreSmsPermissions(context: Context): Boolean =
        corePermissions.all { granted(context, it) }

    fun missingCorePermissions(context: Context): List<String> =
        corePermissions.filterNot { granted(context, it) }

    fun canReadContacts(context: Context): Boolean = granted(context, Manifest.permission.READ_CONTACTS)

    fun canReadPhoneState(context: Context): Boolean = granted(context, Manifest.permission.READ_PHONE_STATE)

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !granted(context, Manifest.permission.POST_NOTIFICATIONS)
        ) {
            return false
        }
        return true
    }

    fun granted(context: Context, permission: String): Boolean = runCatching {
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun defaultSmsSubscriptionId(context: Context): Int = runCatching {
        val id = SubscriptionManager.getDefaultSmsSubscriptionId()
        if (id == SubscriptionManager.INVALID_SUBSCRIPTION_ID) -1 else id
    }.getOrDefault(-1)
}
