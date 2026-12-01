package com.example.drinkinventory.android.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.drinkinventory.android.MainActivity
import com.example.drinkinventory.android.R

/** Shows a system (status-bar) notification when a drink is added. */
object DrinkNotifier {

    private const val CHANNEL_ID = "inventory_updates"

    /** Android 8+ requires a channel. Safe to call many times; it is created only once. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Inventory updates",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "Confirms when a drink is added to the inventory" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Android 13+ needs the user's permission; older versions always allow notifications. */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun showDrinkAdded(context: Context, drinkName: String, itemCode: String) {
        // If permission was denied we silently skip; the in-app snackbar still confirms the save.
        if (!hasPermission(context)) return

        // Tapping the notification opens the app.
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Drink added successfully")
            .setContentText("$drinkName was added to the inventory (item code $itemCode)")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        try {
            // Different id per drink so several adds show as separate notifications.
            NotificationManagerCompat.from(context).notify(itemCode.hashCode(), notification)
        } catch (e: SecurityException) {
            // Permission revoked between the check and the call: nothing to show.
        }
    }
}
