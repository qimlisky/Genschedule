package com.xiaomanjun.sleepdownschedule.feature.todo

import com.xiaomanjun.sleepdownschedule.core.ui.designsystem.QuickSheetLiquidAction
import com.xiaomanjun.sleepdownschedule.core.ui.designsystem.SleepDownDesignTokens
import com.xiaomanjun.sleepdownschedule.core.ui.designsystem.SleepDownPickerDialog
import com.kyant.backdrop.Backdrop
import com.xiaomanjun.sleepdownschedule.glass.ui.appUsesDarkTheme
import com.xiaomanjun.sleepdownschedule.glass.ui.homeNoWallpaperBackgroundColor
import com.xiaomanjun.sleepdownschedule.model.ScheduleConfigEntity
import com.xiaomanjun.sleepdownschedule.model.TodoEntity

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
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
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.NumberPickerDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val MonthDay: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")
private val WeekdayShortNames = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

/** 「11月29日 周六」：挑到具体日期时把当天的星期一起写出来，免得还要自己数。 */
internal fun LocalDate.monthDayWithWeekday(): String =
    "${format(MonthDay)} ${WeekdayShortNames[dayOfWeek.value - 1]}"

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
 * 只做最基本的记录/完成/编辑/删除与截止日期，不做分类、重复、子任务与课程绑定。
 */
@Composable
fun TodoScreen(
    todos: List<TodoEntity>,
    config: ScheduleConfigEntity,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    onAdd: (String, LocalDate) -> Unit,
    onToggleDone: (TodoEntity, Boolean) -> Unit,
    onEdit: (TodoEntity, String, LocalDate) -> Unit,
    onDelete: (TodoEntity) -> Unit
) {
    val dark = appUsesDarkTheme(config)
    // 背景直接复用课程表在无壁纸时的底色，待办页和课表不再是两种底色。
    val pageColor = homeNoWallpaperBackgroundColor(dark)
    val cardColor = if (dark) Color(0xFF242428) else Color.White
    val titleColor = if (dark) Color.White else Color(0xFF111111)
    val secondaryColor = if (dark) Color(0xFF9A9AA0) else Color(0xFF7A7A80)
    val accent = MaterialTheme.colorScheme.primary

    val today = LocalDate.now()
    var draft by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(today) }
    // 这个日期是从滚轮里挑出来的（而不是点了今天/明天/后天），
    // 这样「选择日期」那颗要一直显示挑到的具体日期，而不是挑完又变回提示语。
    var dueDateFromPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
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
            dueDateFromPicker = false
        }
    }

    // 长按某一条进入编辑：改文字和截止日期，id / 创建时间 / 完成状态都不动。
    var editingTodo by remember { mutableStateOf<TodoEntity?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editDue by remember { mutableStateOf(today) }
    var editDueCustom by remember { mutableStateOf(false) }
    var showEditPicker by remember { mutableStateOf(false) }
    val startEdit = { todo: TodoEntity ->
        editingTodo = todo
        editTitle = todo.title
        val parsed = runCatching { LocalDate.parse(todo.dueDate) }.getOrNull()
        editDue = parsed ?: today
        editDueCustom = parsed != null && parsed != today &&
            parsed != today.plusDays(1) && parsed != today.plusDays(2)
    }
    val closeEdit = {
        editingTodo = null
        showEditPicker = false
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
            customDueDate = if (dueDateFromPicker) dueDate else null,
            today = today,
            onDueDateChange = {
                dueDate = it
                dueDateFromPicker = false
            },
            onPickDate = { showDatePicker = true },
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
                        onEditRequest = { startEdit(todo) },
                        onDelete = { onDelete(todo) }
                    )
                }
            }
            if (completed.isNotEmpty()) {
                item(key = "completed-header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 14.dp, start = 4.dp, bottom = 2.dp)
                            .clickable { showCompleted = !showCompleted }
                    ) {
                        Text(
                            text = "已完成 ${completed.size} 项",
                            color = secondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(4.dp))
                        // 收起时箭头朝下、展开时朝上，一眼能看出这栏是折着的还是摊开的。
                        CollapseChevron(expanded = showCompleted, color = secondaryColor)
                    }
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
                            onEditRequest = { startEdit(todo) },
                            onDelete = { onDelete(todo) }
                        )
                    }
                }
            }
        }
        TodoDatePickerDialog(
            show = showDatePicker,
            initialDate = dueDate,
            backdrop = backdrop,
            config = config,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dueDate = picked
                dueDateFromPicker = true
                showDatePicker = false
            }
        )
        TodoEditDialog(
            show = editingTodo != null && !showEditPicker,
            title = editTitle,
            onTitleChange = { editTitle = it },
            dueDate = editDue,
            today = today,
            customDueDate = if (editDueCustom) editDue else null,
            titleColor = titleColor,
            secondaryColor = secondaryColor,
            accent = accent,
            dark = dark,
            backdrop = backdrop,
            config = config,
            onDueDateChange = { picked ->
                editDue = picked
                editDueCustom = false
            },
            onPickDate = { showEditPicker = true },
            onDismiss = closeEdit,
            onConfirm = {
                val target = editingTodo
                val text = editTitle.trim()
                if (target != null && text.isNotEmpty()) {
                    onEdit(target, text, editDue)
                    closeEdit()
                }
            }
        )
        // 编辑里改日期用的是同一个滚轮弹窗；挑日期时先把编辑弹窗让开，免得两层叠在一起。
        TodoDatePickerDialog(
            show = showEditPicker,
            initialDate = editDue,
            backdrop = backdrop,
            config = config,
            onDismiss = { showEditPicker = false },
            onConfirm = { picked ->
                editDue = picked
                editDueCustom = true
                showEditPicker = false
            }
        )
    }
}

@Composable
private fun TodoComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
    dueDate: LocalDate,
    customDueDate: LocalDate?,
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
            val dayAfterTomorrow = today.plusDays(2)
            // 滚轮挑过日期时，具体日期那颗是唯一选中项，快捷项不再同时高亮。
            val quickSelected = customDueDate == null
            DateChip("今天", quickSelected && dueDate == today, accent, secondaryColor, dark) { onDueDateChange(today) }
            DateChip("明天", quickSelected && dueDate == tomorrow, accent, secondaryColor, dark) { onDueDateChange(tomorrow) }
            DateChip("后天", quickSelected && dueDate == dayAfterTomorrow, accent, secondaryColor, dark) {
                onDueDateChange(dayAfterTomorrow)
            }
            val othersSelected = dueDate != today && dueDate != tomorrow && dueDate != dayAfterTomorrow
            // 滚轮里挑过日期就一直显示那个具体日期，
            // 只有从没挑过、或者又点回今天/明天/后天时才回到「选择日期」。
            val customLabel = customDueDate?.monthDayWithWeekday()
            DateChip(
                label = customLabel ?: "选择日期",
                selected = customLabel != null || othersSelected,
                accent = accent,
                secondaryColor = secondaryColor,
                dark = dark,
                onClick = onPickDate
            )
        }
    }
}

/**
 * 截止日期选择：沿用设置页的居中滚轮弹窗（年/月/日三列），不再调系统日历对话框。
 */
@Composable
private fun TodoDatePickerDialog(
    show: Boolean,
    initialDate: LocalDate,
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var year by remember(show) { mutableIntStateOf(initialDate.year) }
    var month by remember(show) { mutableIntStateOf(initialDate.monthValue) }
    var day by remember(show) { mutableIntStateOf(initialDate.dayOfMonth) }
    SleepDownPickerDialog(
        show = show,
        title = "选择截止日期",
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        config = config,
        contentPadding = PaddingValues(SleepDownDesignTokens.QuickSheet.PickerContentPadding)
    ) {
        val maxDay = YearMonth.of(year, month).lengthOfMonth()
        LaunchedEffect(maxDay) {
            if (day > maxDay) day = maxDay
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val compactPicker = maxWidth < 300.dp || fontScale > 1.12f
            val pickerContentColor = LocalContentColor.current
            val pickerTextStyle = MiuixTheme.textStyles.title1.copy(
                color = pickerContentColor,
                fontSize = when {
                    maxWidth < 270.dp || fontScale > 1.32f -> 21.sp
                    compactPicker -> 24.sp
                    else -> 28.sp
                }
            )
            val pickerColors = NumberPickerDefaults.colors(
                selectedTextColor = pickerContentColor,
                unselectedTextColor = pickerContentColor.copy(alpha = 0.34f),
                disabledSelectedTextColor = pickerContentColor.copy(alpha = 0.55f),
                disabledUnselectedTextColor = pickerContentColor.copy(alpha = 0.22f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compactPicker) 4.dp else 8.dp)
            ) {
                NumberPicker(
                    value = year,
                    onValueChange = { year = it },
                    range = 2000..2100,
                    visibleItemCount = 3,
                    label = { "${it}年" },
                    colors = pickerColors,
                    textStyle = pickerTextStyle,
                    modifier = Modifier.weight(if (compactPicker) 1.65f else 1.5f)
                )
                NumberPicker(
                    value = month,
                    onValueChange = { month = it },
                    range = 1..12,
                    visibleItemCount = 3,
                    label = { "${it}月" },
                    colors = pickerColors,
                    textStyle = pickerTextStyle,
                    modifier = Modifier.weight(1f)
                )
                NumberPicker(
                    value = day.coerceAtMost(maxDay),
                    onValueChange = { day = it },
                    range = 1..maxDay,
                    visibleItemCount = 3,
                    label = { "${it}日" },
                    colors = pickerColors,
                    textStyle = pickerTextStyle,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SleepDownDesignTokens.Dialog.ActionSpacing)
        ) {
            QuickSheetLiquidAction(
                label = "取消",
                enabled = true,
                backdrop = backdrop,
                config = config,
                modifier = Modifier.weight(1f),
                height = SleepDownDesignTokens.CenteredDialog.ActionHeight,
                onClick = onDismiss
            )
            QuickSheetLiquidAction(
                label = "确定",
                enabled = true,
                backdrop = backdrop,
                config = config,
                modifier = Modifier.weight(1f),
                primary = true,
                height = SleepDownDesignTokens.CenteredDialog.ActionHeight,
                onClick = {
                    onConfirm(LocalDate.of(year, month, day.coerceAtMost(maxDay)))
                }
            )
        }
    }
}

/**
 * 长按某一条待办后弹出的编辑框：只改文字和截止日期，其余字段原样保留。
 */
@Composable
private fun TodoEditDialog(
    show: Boolean,
    title: String,
    onTitleChange: (String) -> Unit,
    dueDate: LocalDate,
    today: LocalDate,
    customDueDate: LocalDate?,
    titleColor: Color,
    secondaryColor: Color,
    accent: Color,
    dark: Boolean,
    backdrop: Backdrop?,
    config: ScheduleConfigEntity,
    onDueDateChange: (LocalDate) -> Unit,
    onPickDate: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    SleepDownPickerDialog(
        show = show,
        title = "编辑待办",
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        config = config,
        contentPadding = PaddingValues(SleepDownDesignTokens.QuickSheet.PickerContentPadding)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (dark) Color(0xFF2A2A2E) else Color(0xFFF2F2F5))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (title.isEmpty()) {
                Text(
                    text = "写点要做什么",
                    color = secondaryColor.copy(alpha = 0.8f),
                    fontSize = 15.sp
                )
            }
            BasicTextField(
                value = title,
                onValueChange = onTitleChange,
                textStyle = TextStyle(color = titleColor, fontSize = 15.sp),
                cursorBrush = SolidColor(accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tomorrow = today.plusDays(1)
            val dayAfterTomorrow = today.plusDays(2)
            val quickSelected = customDueDate == null
            DateChip("今天", quickSelected && dueDate == today, accent, secondaryColor, dark) { onDueDateChange(today) }
            DateChip("明天", quickSelected && dueDate == tomorrow, accent, secondaryColor, dark) { onDueDateChange(tomorrow) }
            DateChip("后天", quickSelected && dueDate == dayAfterTomorrow, accent, secondaryColor, dark) {
                onDueDateChange(dayAfterTomorrow)
            }
            val customLabel = customDueDate?.monthDayWithWeekday()
            DateChip(
                label = customLabel ?: "选择日期",
                selected = customLabel != null,
                accent = accent,
                secondaryColor = secondaryColor,
                dark = dark,
                onClick = onPickDate
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SleepDownDesignTokens.Dialog.ActionSpacing)
        ) {
            QuickSheetLiquidAction(
                label = "取消",
                enabled = true,
                backdrop = backdrop,
                config = config,
                modifier = Modifier.weight(1f),
                height = SleepDownDesignTokens.CenteredDialog.ActionHeight,
                onClick = onDismiss
            )
            QuickSheetLiquidAction(
                label = "保存",
                enabled = title.isNotBlank(),
                backdrop = backdrop,
                config = config,
                modifier = Modifier.weight(1f),
                primary = true,
                height = SleepDownDesignTokens.CenteredDialog.ActionHeight,
                onClick = onConfirm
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
private fun CollapseChevron(expanded: Boolean, color: Color) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        label = "todoCompletedChevron"
    )
    Canvas(modifier = Modifier.size(10.dp).rotate(rotation)) {
        val stroke = 1.5.dp.toPx()
        // 尖朝上：展开时是 ∧，收起时转成 ∨。
        drawLine(
            color = color,
            start = Offset(size.width * 0.15f, size.height * 0.66f),
            end = Offset(size.width * 0.5f, size.height * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.5f, size.height * 0.34f),
            end = Offset(size.width * 0.85f, size.height * 0.66f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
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
            text = "在上面写一条，选个日期就会有提醒；点右边的「修改」可以改文字和日期",
            color = secondaryColor.copy(alpha = 0.7f),
            fontSize = 12.sp
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodoRow(
    todo: TodoEntity,
    today: LocalDate,
    cardColor: Color,
    titleColor: Color,
    secondaryColor: Color,
    accent: Color,
    onToggleDone: () -> Unit,
    onEditRequest: () -> Unit,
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
            // 单击勾掉/恢复，长按进入编辑；左右拖动仍然是删除。
            .combinedClickable(onClick = onToggleDone, onLongClick = onEditRequest)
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
        // 未完成的给一个看得见的「修改」入口（长按也能改）；已完成那条给「删除」。
        // 点这两个只做自己那件事，不会顺带切换完成状态。
        Spacer(Modifier.width(8.dp))
        val actionLabel = if (todo.done) "删除" else "修改"
        val actionColor = if (todo.done) Color(0xFFE5484D) else accent
        Text(
            text = actionLabel,
            color = actionColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = if (todo.done) onDelete else onEditRequest)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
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
