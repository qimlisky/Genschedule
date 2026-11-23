package com.xiaomanjun.sleepdownschedule.feature.todo

import com.xiaomanjun.sleepdownschedule.glass.ui.appUsesDarkTheme
import com.xiaomanjun.sleepdownschedule.model.ScheduleConfigEntity
import com.xiaomanjun.sleepdownschedule.model.TodoEntity

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToInt

private val MonthDay: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")
private const val DeleteThresholdDp = 96f

private enum class TodoGroup(val label: String) {
    OVERDUE("已逾期"),
    TODAY("今天"),
    TOMORROW("明天"),
    THIS_WEEK("本周"),
    LATER("以后")
}

/**
 * 底部 Dock 的第三页：随手记一条待办，勾掉就收起。
 * 只做最基本的记录/完成/删除与截止日期，不做分类、重复、子任务与课程绑定。
 */
@Composable
fun TodoScreen(
    todos: List<TodoEntity>,
    config: ScheduleConfigEntity,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    onAdd: (String, LocalDate) -> Unit,
    onToggleDone: (TodoEntity, Boolean) -> Unit,
    onDelete: (TodoEntity) -> Unit
) {
    val dark = appUsesDarkTheme(config)
    val pageColor = if (dark) Color.Black else Color(0xFFEDEEF3)
    val cardColor = if (dark) Color(0xFF1C1C1E) else Color.White
    val titleColor = if (dark) Color.White else Color(0xFF111111)
    val secondaryColor = if (dark) Color(0xFF9A9AA0) else Color(0xFF7A7A80)
    val accent = MaterialTheme.colorScheme.primary

    val context = LocalContext.current
    val today = LocalDate.now()
    var draft by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(today) }
    var showCompleted by remember { mutableStateOf(false) }
    val pending = todos.filterNot { it.done }
    val completed = todos.filter { it.done }.sortedByDescending { it.completedAt ?: 0L }
    val groups = pending
        .groupBy { dueDateGroup(it.dueDate, today) }
        .toList()
        .sortedBy { (group, _) -> group.ordinal }

    val submit = {
        val text = draft.trim()
        if (text.isNotEmpty()) {
            onAdd(text, dueDate)
            draft = ""
            dueDate = today
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageColor)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(
                text = "待办",
                color = titleColor,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (pending.isEmpty()) "没有待办事项" else "还有 ${pending.size} 项没完成",
                color = secondaryColor,
                fontSize = 13.sp
            )
        }
        TodoComposer(
            draft = draft,
            onDraftChange = { draft = it },
            onSubmit = submit,
            dueDate = dueDate,
            today = today,
            onDueDateChange = { dueDate = it },
            onPickDate = {
                DatePickerDialog(
                    context,
                    { _, year, month, dayOfMonth ->
                        dueDate = LocalDate.of(year, month + 1, dayOfMonth)
                    },
                    dueDate.year,
                    dueDate.monthValue - 1,
                    dueDate.dayOfMonth
                ).show()
            },
            cardColor = cardColor,
            titleColor = titleColor,
            secondaryColor = secondaryColor,
            accent = accent,
            dark = dark
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (pending.isEmpty() && completed.isEmpty()) {
                item { EmptyTodoHint(secondaryColor = secondaryColor) }
            }
            groups.forEach { (group, groupItems) ->
                item(key = "group:${group.name}") {
                    Text(
                        text = group.label,
                        color = if (group == TodoGroup.OVERDUE) Color(0xFFE5484D) else secondaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp, bottom = 2.dp)
                    )
                }
                items(groupItems, key = { it.id }) { todo ->
                    TodoRow(
                        todo = todo,
                        today = today,
                        cardColor = cardColor,
                        titleColor = titleColor,
                        secondaryColor = secondaryColor,
                        accent = accent,
                        onToggleDone = { onToggleDone(todo, !todo.done) },
                        onDelete = { onDelete(todo) }
                    )
                }
            }
            if (completed.isNotEmpty()) {
                item(key = "completed-header") {
                    Text(
                        text = if (showCompleted) "已完成 ${completed.size} 项（点按收起）"
                        else "已完成 ${completed.size} 项",
                        color = secondaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(top = 14.dp, start = 4.dp, bottom = 2.dp)
                            .clickable { showCompleted = !showCompleted }
                    )
                }
                if (showCompleted) {
                    items(completed, key = { "done:${it.id}" }) { todo ->
                        TodoRow(
                            todo = todo,
                            today = today,
                            cardColor = cardColor,
                            titleColor = titleColor,
                            secondaryColor = secondaryColor,
                            accent = accent,
                            onToggleDone = { onToggleDone(todo, !todo.done) },
                            onDelete = { onDelete(todo) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
    dueDate: LocalDate,
    today: LocalDate,
    onDueDateChange: (LocalDate) -> Unit,
    onPickDate: () -> Unit,
    cardColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    accent: Color,
    dark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                if (draft.isEmpty()) {
                    Text(
                        text = "记一条，比如「周五要交实验报告」",
                        color = secondaryColor.copy(alpha = 0.8f),
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    textStyle = TextStyle(color = titleColor, fontSize = 15.sp),
                    cursorBrush = SolidColor(accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(10.dp))
            val enabled = draft.isNotBlank()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (enabled) accent else accent.copy(alpha = 0.25f))
                    .clickable(enabled = enabled, onClick = onSubmit)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(text = "添加", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tomorrow = today.plusDays(1)
            val friday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
            DateChip("今天", dueDate == today, accent, secondaryColor, dark) { onDueDateChange(today) }
            DateChip("明天", dueDate == tomorrow, accent, secondaryColor, dark) { onDueDateChange(tomorrow) }
            DateChip("周五", dueDate == friday, accent, secondaryColor, dark) { onDueDateChange(friday) }
            val othersSelected = dueDate != today && dueDate != tomorrow && dueDate != friday
            DateChip(
                label = if (othersSelected) dueDate.format(MonthDay) else "选择日期",
                selected = othersSelected,
                accent = accent,
                secondaryColor = secondaryColor,
                dark = dark,
                onClick = onPickDate
            )
        }
    }
}

@Composable
private fun DateChip(
    label: String,
    selected: Boolean,
    accent: Color,
    secondaryColor: Color,
    dark: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) accent.copy(alpha = 0.16f)
                else if (dark) Color(0xFF2A2A2E) else Color(0xFFF2F2F5)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accent else secondaryColor,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
        )
    }
}

@Composable
private fun EmptyTodoHint(secondaryColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "还没有待办", color = secondaryColor, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "在上面写一条，选个日期就会有提醒",
            color = secondaryColor.copy(alpha = 0.7f),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun TodoRow(
    todo: TodoEntity,
    today: LocalDate,
    cardColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    accent: Color,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    val maxDrag = with(density) { 140.dp.toPx() }
    val threshold = with(density) { DeleteThresholdDp.dp.toPx() }
    var dragOffset by remember(todo.id) { mutableFloatStateOf(0f) }
    val due = runCatching { LocalDate.parse(todo.dueDate) }.getOrNull()
    val dueText = when {
        todo.done -> due?.format(MonthDay).orEmpty()
        due == null -> todo.dueDate
        due.isBefore(today) -> "已逾期 · ${due.format(MonthDay)}"
        due.isEqual(today) -> "今天截止"
        due.isEqual(today.plusDays(1)) -> "明天截止"
        else -> "${due.format(MonthDay)} 截止"
    }
    val dueColor = if (!todo.done && due != null && due.isBefore(today)) Color(0xFFE5484D) else secondaryColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragOffset.roundToInt(), 0) }
            .draggable(
                state = rememberDraggableState { delta ->
                    dragOffset = (dragOffset + delta).coerceIn(-maxDrag, maxDrag)
                },
                orientation = Orientation.Horizontal,
                onDragStopped = {
                    if (abs(dragOffset) > threshold) {
                        onDelete()
                    }
                    dragOffset = 0f
                }
            )
            .clip(RoundedCornerShape(18.dp))
            .background(cardColor)
            .clickable(onClick = onToggleDone)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (todo.done) accent else Color.Transparent)
                .border(1.5.dp, if (todo.done) accent else secondaryColor.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (todo.done) {
                Text(text = "✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = todo.title,
                color = if (todo.done) secondaryColor else titleColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = if (todo.done) TextDecoration.LineThrough else TextDecoration.None
            )
            Spacer(Modifier.height(3.dp))
            Text(text = dueText, color = dueColor, fontSize = 12.sp)
        }
    }
}

private fun dueDateGroup(dueDate: String, today: LocalDate): TodoGroup {
    val date = runCatching { LocalDate.parse(dueDate) }.getOrNull() ?: return TodoGroup.LATER
    return when {
        date.isBefore(today) -> TodoGroup.OVERDUE
        date.isEqual(today) -> TodoGroup.TODAY
        date.isEqual(today.plusDays(1)) -> TodoGroup.TOMORROW
        !date.isAfter(today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))) -> TodoGroup.THIS_WEEK
        else -> TodoGroup.LATER
    }
}
