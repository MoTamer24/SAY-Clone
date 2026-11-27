package com.example.capture

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class CapturePermissionsState(
    val smsReceiveGranted: Boolean = false,
    val smsReadGranted: Boolean = false,
    val notificationListenerEnabled: Boolean = false
) {
    val allSmsGranted: Boolean get() = smsReceiveGranted && smsReadGranted
    val allCaptureReady: Boolean get() = allSmsGranted && notificationListenerEnabled
}

object PermissionUtils {
    fun readPermissionState(context: Context): CapturePermissionsState {
        val receiveGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS
        ) == PackageManager.PERMISSION_GRANTED

        val readGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

        val enabledListeners = NotificationManagerCompat.getEnabledListenerPackages(context)
        val listenerEnabled = enabledListeners.contains(context.packageName)

        return CapturePermissionsState(
            smsReceiveGranted = receiveGranted,
            smsReadGranted = readGranted,
            notificationListenerEnabled = listenerEnabled
        )
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
