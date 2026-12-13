package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ScheduleEntity
import java.util.Calendar

object NotificationHelper {
    private const val TAG = "NotificationHelper"
    const val CHANNEL_ID = "nostuda_class_reminders"
    const val EXTRA_SUBJECT = "extra_subject"
    const val EXTRA_ROOM = "extra_room"
    const val EXTRA_TOPICS = "extra_topics"
    const val EXTRA_MINUTES = "extra_minutes"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    fun ensureChannelSafely(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "Lembretes de Aulas",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Avisos pré-aula com resumo rápido dos últimos tópicos"
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Safe fallback: unable to create notification channel", e)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleClassReminder(context: Context, schedule: ScheduleEntity) {
        if (!schedule.notificationsEnabled) return
        ensureChannelSafely(context)
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val calendar = Calendar.getInstance().apply {
                val targetDayOfWeek = when (schedule.dayOfWeek) {
                    1 -> Calendar.MONDAY
                    2 -> Calendar.TUESDAY
                    3 -> Calendar.WEDNESDAY
                    4 -> Calendar.THURSDAY
                    5 -> Calendar.FRIDAY
                    6 -> Calendar.SATURDAY
                    else -> Calendar.SUNDAY
                }
                set(Calendar.HOUR_OF_DAY, schedule.startHour)
                set(Calendar.MINUTE, schedule.startMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MINUTE, -schedule.notifyBeforeMinutes)

                while (get(Calendar.DAY_OF_WEEK) != targetDayOfWeek || timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val intent = Intent(context, ClassReminderReceiver::class.java).apply {
                putExtra(EXTRA_SUBJECT, schedule.subject)
                putExtra(EXTRA_ROOM, schedule.room)
                putExtra(EXTRA_TOPICS, schedule.lastClassTopics)
                putExtra(EXTRA_MINUTES, schedule.notifyBeforeMinutes)
                putExtra(EXTRA_NOTIF_ID, schedule.id.toInt())
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                schedule.id.toInt().coerceAtLeast(1),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule class reminder safely", e)
        }
    }

    fun showImmediateReminder(
        context: Context,
        subject: String,
        room: String,
        lastTopics: String,
        minutesBefore: Int,
        notifId: Int
    ) {
        ensureChannelSafely(context)
        if (!hasNotificationPermission(context)) return
        try {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                notifId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val summaryLine = if (lastTopics.isNotBlank()) {
                "Última aula: $lastTopics"
            } else {
                "Revê o teu mapa mental antes de entrar!"
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Aula de $subject em $minutesBefore min • Sala $room")
                .setContentText(summaryLine)
                .setStyle(NotificationCompat.BigTextStyle().bigText(summaryLine))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentIntent)

            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing", e)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to show notification", e)
        }
    }
}

class ClassReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra(NotificationHelper.EXTRA_SUBJECT) ?: "Aula"
        val room = intent.getStringExtra(NotificationHelper.EXTRA_ROOM) ?: "—"
        val topics = intent.getStringExtra(NotificationHelper.EXTRA_TOPICS).orEmpty()
        val minutes = intent.getIntExtra(NotificationHelper.EXTRA_MINUTES, 15)
        val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIF_ID, 1001)
        NotificationHelper.showImmediateReminder(context, subject, room, topics, minutes, notifId)
    }
}
