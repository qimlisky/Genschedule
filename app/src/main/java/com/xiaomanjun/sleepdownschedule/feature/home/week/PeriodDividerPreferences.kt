package com.xiaomanjun.sleepdownschedule.feature.home.week

import android.content.Context

/**
 * 课表里的"分割线"：在第 n 节与第 n+1 节之间画一条分隔线，0 表示不画。
 *
 * 只存在 SharedPreferences 而不进数据库：这是纯展示偏好，不参与备份/导入导出，
 * 也就不需要动 Room schema 和迁移。
 */
internal object PeriodDividerPreferences {
    private const val PreferencesName = "period_divider_preferences"

    fun boundary(context: Context, scheduleId: Long): Int =
        preferences(context).getInt(key(scheduleId), 0)

    fun setBoundary(context: Context, scheduleId: Long, boundary: Int) {
        preferences(context).edit().putInt(key(scheduleId), boundary.coerceAtLeast(0)).apply()
    }

    private fun key(scheduleId: Long) = "period_divider_boundary_$scheduleId"

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
}
