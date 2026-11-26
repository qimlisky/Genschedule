package com.xiaomanjun.sleepdownschedule.model

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 一条随手记的待办。截止日期用 ISO 的 yyyy-MM-dd 保存，避免时区/夏令时换算损失；
 * 待办属于本机数据，不参与 BackupFormatV1 备份。
 */
@Entity(tableName = "todos")
@Immutable
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dueDate: String,
    @ColumnInfo(defaultValue = "0") val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)
