package com.xiaomanjun.sleepdownschedule.feature.settings

import android.content.Context

/**
 * 无壁纸时的页面底色。
 *
 * 只存 SharedPreferences：这是纯展示偏好，不进数据库、不参与备份导入导出，
 * 所以不需要动 Room schema 和迁移。0 表示没设置过，继续用内置默认色。
 */
internal object NoWallpaperBackgroundPreferences {
    private const val PreferencesName = "no_wallpaper_background_preferences"
    private const val Key = "color_argb"

    const val Unset = 0L

    fun color(context: Context): Long =
        preferences(context).getLong(Key, Unset)

    fun setColor(context: Context, argb: Long) {
        preferences(context).edit().putLong(Key, argb and 0xFFFFFFFFL).apply()
    }

    fun clear(context: Context) {
        preferences(context).edit().remove(Key).apply()
    }

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
}
