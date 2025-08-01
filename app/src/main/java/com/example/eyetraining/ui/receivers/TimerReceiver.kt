package com.example.eyetraining.ui.receivers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.eyetraining.MainActivity
import com.example.eyetraining.R
import java.util.Calendar

private fun setExactAlarm(context: Context, timeInMillis: Long, pendingIntent: PendingIntent) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager

    if (alarmManager.canScheduleExactAlarms()) {
        alarmManager.setExactAndAllowWhileIdle(
            android.app.AlarmManager.RTC_WAKEUP,
            timeInMillis,
            pendingIntent
        )
    } else {
        // Handle the case where exact alarms are not allowed
        // You might want to request permission or use a less precise alarm
        alarmManager.setAndAllowWhileIdle(
            android.app.AlarmManager.RTC_WAKEUP,
            timeInMillis,
            pendingIntent
        )
    }
}

private fun clearNotifications(context: Context) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.cancelAll()
}

// --- "Закрыть" ---
class CloseNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        clearNotifications(context)
    }
}

// --- "Остановить до завтра" ---
class StopUntilTomorrowReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        // Узнаём startHour/startMinute из настроек (или задай дефолты)
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val startHour = prefs.getInt("start_hour", 9)
        val startMinute = prefs.getInt("start_minute", 0)

        // Ставим alarm на завтра на начало активного времени
        postponeUntilTomorrow(context, startHour, startMinute)

        // Убираем уведомления
        clearNotifications(context)
    }

    private fun postponeUntilTomorrow(context: Context, startHour: Int, startMinute: Int) {
        val tomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val intent = Intent(context, TimerReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        setExactAlarm(context, tomorrow.timeInMillis, pendingIntent)
    }
}

// --- Основной таймер ---
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val frequency = prefs.getInt("frequency", 20)
        val startHour = prefs.getInt("start_hour", 9)
        val startMinute = prefs.getInt("start_minute", 0)
        val endHour = prefs.getInt("end_hour", 22)
        val endMinute = prefs.getInt("end_minute", 0)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Создаём канал уведомлений (Android 8.0+)
        val channel = NotificationChannel("eye_training_channel", "Eye Training Reminders", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "Channel for eye training reminders"
        notificationManager.createNotificationChannel(channel)

        // PendingIntent для "Остановить до завтра"
        val stopUntilTomorrowIntent = Intent(context, StopUntilTomorrowReceiver::class.java)
        val stopPendingIntent = PendingIntent.getBroadcast(
            context, 1, stopUntilTomorrowIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // PendingIntent для "Закрыть"
        val closeIntent = Intent(context, CloseNotificationReceiver::class.java)
        val closePendingIntent = PendingIntent.getBroadcast(
            context, 2, closeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // PendingIntent для открытия MainActivity (по клику)
        val notificationIntent = Intent(context, MainActivity::class.java)
        notificationIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val mainPendingIntent = PendingIntent.getActivity(
            context, 0, notificationIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, "eye_training_channel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Время разминки для глаз!")
            .setContentText("Пора сделать упражнения для глаз.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(mainPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Отключить до завтра", stopPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Закрыть", closePendingIntent)
            .setAutoCancel(true)

        notificationManager.notify(1, builder.build())

        // --- После показа уведомления сразу ставим следующий таймер ---
        scheduleNextReminder(context, frequency, startHour, startMinute, endHour, endMinute)
    }
}

// --- scheduleNextReminder функция ---
fun scheduleNextReminder(context: Context, frequency: Int, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
    val now = Calendar.getInstance()
    val start = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, startHour)
        set(Calendar.MINUTE, startMinute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, endHour)
        set(Calendar.MINUTE, endMinute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val nextReminder = Calendar.getInstance()
    val freqMillis = frequency * 60 * 1000

    if (now.after(start) && now.before(end)) {
        nextReminder.timeInMillis = now.timeInMillis + freqMillis
        if (nextReminder.after(end)) {
            nextReminder.timeInMillis = start.apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        }
    } else {
        nextReminder.timeInMillis = start.apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    }

    val intent = Intent(context, TimerReceiver::class.java)
    val pendingIntent = PendingIntent.getBroadcast(
        context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    setExactAlarm(context, nextReminder.timeInMillis, pendingIntent)
}
