package com.xiaomanjun.sleepdownschedule

import com.xiaomanjun.sleepdownschedule.feature.todo.TodoReminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TodoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodoReminder.ACTION_TODO_REMINDER) return
        val todoId = intent.getLongExtra(TodoReminder.EXTRA_TODO_ID, -1L)
        if (todoId <= 0L) return
        val pending = goAsync()
        val app = context.applicationContext as CourseScheduleApp
        app.applicationScope.launch(Dispatchers.IO) {
            try {
                // 闹钟只是触发信号：真正发不发以数据库当前状态为准，
                // 这样删除/勾选之后残留的闹钟不会弹出过期通知。
                val todo = app.repository.todoById(todoId)
                if (todo != null && !todo.done) {
                    TodoReminder.notifyTodo(context, todo)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
