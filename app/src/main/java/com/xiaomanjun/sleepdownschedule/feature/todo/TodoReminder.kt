package com.xiaomanjun.sleepdownschedule.feature.todo

import com.xiaomanjun.sleepdownschedule.*
import com.xiaomanjun.sleepdownschedule.core.identity.currentIconResId
import com.xiaomanjun.sleepdownschedule.model.TodoEntity

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 待办的截止提醒。只有系统通知栏这一条链路：不做实时活动、不起前台服务。
 * 默认在截止日前一天 20:00 提醒；如果那时已经过点，就退到截止日当天 20:00。
 * 这是和课程提醒完全独立的一套闹钟/渠道，避免干扰成熟课程链路。
 */
object TodoReminder {
    const val CHANNEL_ID = "todo_reminders"
    const val ACTION_TODO_REMINDER = "${BuildConfig.APPLICATION_ID}.action.TODO_REMINDER"
    const val EXTRA_TODO_ID = "todo_id"
    const val EXTRA_OPEN_TODO = "open_todo"

    private const val TAG = "SleepDownTodo"
    private const val PREFS = "todo_alarm_prefs"
    private const val KEY_REQUEST_CODES = "request_codes"
    private const val REMINDER_HOUR = 20
    private val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "待办提醒", NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "待办事项截止前的提醒"
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** 截止提醒的真实触发时间；返回 null 表示这条待办不需要再提醒。 */
    internal fun reminderTriggerMillis(
        dueDate: LocalDate,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val dayBefore = dueDate.minusDays(1).atTime(REMINDER_HOUR, 0)
            .atZone(zone).toInstant().toEpochMilli()
        if (dayBefore > nowMillis) return dayBefore
        val sameDay = dueDate.atTime(REMINDER_HOUR, 0)
            .atZone(zone).toInstant().toEpochMilli()
        return sameDay.takeIf { it > nowMillis }
    }

    /** 全量重排：先撤掉本模块登记过的闹钟，再按当前未完成待办重建。 */
    fun reschedule(context: Context, todos: List<TodoEntity>) {
        createChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelPreviouslyScheduled(context, alarmManager)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val scheduled = mutableListOf<String>()
        todos.filterNot { it.done }.forEach { todo ->
            val dueDate = runCatching { LocalDate.parse(todo.dueDate) }.getOrNull() ?: return@forEach
            val trigger = reminderTriggerMillis(dueDate, now, zone) ?: return@forEach
            val requestCode = requestCode(todo.id)
            scheduleAlarm(
                alarmManager = alarmManager,
                trigger = trigger,
                pending = pendingIntent(context, requestCode, todo.id)
            )
            scheduled += "$requestCode|${todo.id}"
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_REQUEST_CODES, scheduled.joinToString(","))
        }
        Log.d(TAG, "scheduled ${scheduled.size} todo reminders")
    }

    @SuppressLint("MissingPermission")
    fun notifyTodo(context: Context, todo: TodoEntity) {
        createChannel(context)
        if (!canPostNotifications(context)) {
            Log.w(TAG, "skip todo reminder: notification delivery unavailable")
            return
        }
        val today = LocalDate.now()
        val dueDate = runCatching { LocalDate.parse(todo.dueDate) }.getOrNull()
        val dueText = when {
            dueDate == null -> "截止 ${todo.dueDate}"
            dueDate.isBefore(today) -> "已逾期（${dueDate.format(MONTH_DAY)}）"
            dueDate.isEqual(today) -> "今天截止"
            else -> "${dueDate.format(MONTH_DAY)} 截止"
        }
        val openIntent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_TODO, true)
        val contentIntent = PendingIntent.getActivity(
            context,
            20261123,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(currentIconResId(context))
            .setContentTitle(todo.title)
            .setContentText(dueText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(dueText))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId(todo.id), notification)
    }

    private fun requestCode(todoId: Long): Int = "todo:$todoId".hashCode() and Int.MAX_VALUE

    private fun notificationId(todoId: Long): Int = ("todo-notify:$todoId").hashCode() and Int.MAX_VALUE

    private fun pendingIntent(context: Context, requestCode: Int, todoId: Long): PendingIntent {
        val intent = Intent(context, TodoAlarmReceiver::class.java)
            .setAction(ACTION_TODO_REMINDER)
            .putExtra(EXTRA_TODO_ID, todoId)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun cancelPreviouslyScheduled(context: Context, alarmManager: AlarmManager) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_REQUEST_CODES, "").orEmpty()
            .split(",")
            .filter(String::isNotBlank)
            .forEach { entry ->
                val requestCode = entry.substringBefore('|').toIntOrNull() ?: return@forEach
                val todoId = entry.substringAfter('|', "").toLongOrNull() ?: return@forEach
                alarmManager.cancel(pendingIntent(context, requestCode, todoId))
            }
        prefs.edit { remove(KEY_REQUEST_CODES) }
    }

    private fun scheduleAlarm(alarmManager: AlarmManager, trigger: Long, pending: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                Log.w(TAG, "scheduled inexact todo alarm; exact-alarm access is unavailable")
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "exact todo alarm rejected; using allow-while-idle fallback", error)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!permitted || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(CHANNEL_ID)
        return channel?.importance != NotificationManager.IMPORTANCE_NONE
    }
}
