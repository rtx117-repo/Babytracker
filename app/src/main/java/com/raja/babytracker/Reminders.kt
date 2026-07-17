package com.raja.babytracker

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * Feed reminder: fires a notification every N minutes.
 * Every freshly-logged feed resets the countdown, so it behaves as
 * "remind me X hours after the last feed".
 */
object ReminderManager {
    private const val PREFS = "reminder_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_INTERVAL = "interval_min"
    private const val KEY_NEXT = "next_at"
    const val CHANNEL_ID = "feed_reminders"

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context) = prefs(ctx).getBoolean(KEY_ENABLED, false)
    fun intervalMinutes(ctx: Context) = prefs(ctx).getInt(KEY_INTERVAL, 180)
    fun nextAt(ctx: Context) = prefs(ctx).getLong(KEY_NEXT, 0L)

    fun enable(ctx: Context, intervalMin: Int) {
        prefs(ctx).edit()
            .putBoolean(KEY_ENABLED, true)
            .putInt(KEY_INTERVAL, intervalMin)
            .apply()
        schedule(ctx, System.currentTimeMillis())
    }

    fun disable(ctx: Context) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, false).remove(KEY_NEXT).apply()
        alarmManager(ctx).cancel(pending(ctx))
    }

    /** Schedule the next reminder at [from] + interval. */
    fun schedule(ctx: Context, from: Long) {
        if (!isEnabled(ctx)) return
        val next = from + intervalMinutes(ctx) * 60_000L
        prefs(ctx).edit().putLong(KEY_NEXT, next).apply()

        val am = alarmManager(ctx)
        val pi = pending(ctx)
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (canExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
        }
    }

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Feed reminders", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminds you when it's time to feed the baby"
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun alarmManager(ctx: Context) =
        ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 1001,
        Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ReminderManager.ensureChannel(ctx)

        val openApp = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hours = ReminderManager.intervalMinutes(ctx) / 60.0
        val notification = NotificationCompat.Builder(ctx, ReminderManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Time to feed the baby 🍼")
            .setContentText("It's been about ${formatHours(hours)} since the last feed.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()

        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(2001, notification)
        } catch (_: SecurityException) {
            // Notification permission revoked — nothing else to do.
        }

        // Keep the cycle going.
        ReminderManager.schedule(ctx, System.currentTimeMillis())
    }

    private fun formatHours(h: Double): String {
        val totalMin = (h * 60).toInt()
        val hh = totalMin / 60
        val mm = totalMin % 60
        return when {
            hh > 0 && mm > 0 -> "${hh}h ${mm}m"
            hh > 0 -> "${hh}h"
            else -> "${mm}m"
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && ReminderManager.isEnabled(ctx)) {
            // Phone restarted: restart the countdown from now.
            ReminderManager.schedule(ctx, System.currentTimeMillis())
        }
    }
}
