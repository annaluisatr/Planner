package com.example.plannerdigital

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun WeeklyView(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDayInDailyView: (LocalDate) -> Unit,
    storage: PlannerStorage,
    syncVersion: Int,
    onDataChanged: () -> Unit,
    habits: List<HabitItem>,
    medications: List<MedicationReminderItem>,
    periodDays: List<String>,
    cycleLength: Int
) {
    val context = LocalContext.current
    val localePt = Locale("pt", "BR")
    val today = LocalDate.now()

    val weekStart = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDays = remember(weekStart) {
        (0..6).map { weekStart.plusDays(it.toLong()) }
    }
    val weekEnd = weekDays.last()

    var movingTask by remember { mutableStateOf<Pair<LocalDate, CheckItem>?>(null) }

    val totalWeekTasks = remember(weekStart, syncVersion) {
        weekDays.sumOf { d -> storage.getTasksForDateWithRecurrence(d, emptyList()).size }
    }
    val doneWeekTasks = remember(weekStart, syncVersion) {
        weekDays.sumOf { d -> storage.getTasksForDateWithRecurrence(d, emptyList()).count { it.isDone } }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Cabeçalho de navegação da semana
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { onSelectDate(selectedDate.minusWeeks(1)) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SandBeige)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Semana anterior", tint = TextDark)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val fmt = DateTimeFormatter.ofPattern("dd/MM")
                        Text(
                            text = "Semana ${weekStart.format(fmt)} a ${weekEnd.format(fmt)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextDark
                        )
                        val monthLabel = weekStart.month.getDisplayName(TextStyle.FULL, localePt)
                            .replaceFirstChar { it.uppercase() }
                        Text(
                            text = "$monthLabel • $doneWeekTasks/$totalWeekTasks tarefas concluídas",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    }

                    IconButton(
                        onClick = { onSelectDate(selectedDate.plusWeeks(1)) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SandBeige)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Próxima semana", tint = TextDark)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tira rápida dos 7 dias
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    weekDays.forEach { day ->
                        val isSelected = day == selectedDate
                        val isToday = day == today
                        val isPeriod = periodDays.contains(day.toString())
                        val dayTasks = remember(day, syncVersion) {
                            storage.getTasksForDateWithRecurrence(day, emptyList())
                        }
                        val dayShort = day.dayOfWeek.getDisplayName(TextStyle.SHORT, localePt)
                            .replace(".", "")
                            .uppercase()

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isSelected -> RosePrimary
                                        isToday -> TodaySoftBg
                                        isPeriod -> PeriodSoftBg
                                        else -> BgCream
                                    }
                                )
                                .clickable { onSelectDate(day) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayShort,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else TextMuted
                            )
                            Text(
                                text = day.dayOfMonth.toString(),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else TextDark
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (dayTasks.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.White else TaskDotBlue)
                                    )
                                }
                                if (isPeriod) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color.White else PeriodCoral)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cards detalhados de cada dia da semana
        weekDays.forEach { day ->
            val iso = day.toString()
            val isToday = day == today
            val isSelected = day == selectedDate
            val isPeriod = periodDays.contains(iso)
            val cycleDay = remember(day, periodDays, cycleLength) {
                calculateCycleDayForDate(day, periodDays, cycleLength)
            }

            val dayTasks = remember(day, syncVersion) {
                storage.getTasksForDateWithRecurrence(day, emptyList())
            }
            val scheduledMeds = remember(day, medications) {
                medications.filter { it.isActive && isMedicationScheduledForDate(it, day) }
            }
            val habitsDoneCount = habits.count { it.completedDates.contains(iso) }

            val dayTitle = day.dayOfWeek.getDisplayName(TextStyle.FULL, localePt)
                .replaceFirstChar { it.uppercase() }
            val dateFmt = day.format(DateTimeFormatter.ofPattern("dd/MM"))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = when {
                    isSelected -> BorderStroke(1.5.dp, RosePrimary)
                    isToday -> BorderStroke(1.2.dp, TodayAmber)
                    else -> null
                },
                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "$dayTitle • $dateFmt",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextDark
                            )
                            if (isToday) {
                                Surface(shape = RoundedCornerShape(8.dp), color = TodaySoftBg) {
                                    Text(
                                        "Hoje",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TodayAmber,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (cycleDay != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isPeriod) PeriodSoftBg else SandBeige
                                ) {
                                    Text(
                                        text = if (isPeriod) "🩸 Dia $cycleDay" else "Ciclo D$cycleDay",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isPeriod) PeriodCoral else TextMuted,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = { onOpenDayInDailyView(day) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Abrir dia", fontSize = 12.sp, color = RosePrimary, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.ArrowForward, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(14.dp))
                        }
                    }

                    // Resumo rápido de Hábitos e Medicações do dia
                    if (habits.isNotEmpty() || scheduledMeds.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .padding(top = 4.dp, bottom = 6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (habits.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(8.dp), color = SageLight) {
                                    Text(
                                        text = "✨ Hábitos: $habitsDoneCount/${habits.size}",
                                        fontSize = 11.sp,
                                        color = SageAccent,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (scheduledMeds.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(8.dp), color = MedSoftBg) {
                                    Text(
                                        text = "💊 ${scheduledMeds.size} medicação(ões)",
                                        fontSize = 11.sp,
                                        color = MedTeal,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (dayTasks.isEmpty()) {
                        Text(
                            text = "Nenhuma tarefa planejada para este dia.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(4.dp))
                        dayTasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgCream)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val updatedList = dayTasks.map {
                                            if (it.id == task.id) it.copy(isDone = !it.isDone) else it
                                        }
                                        storage.saveCheckList("daily_tasks_$day", updatedList)
                                        if (!task.isDone) {
                                            ReminderScheduler.cancelReminder(context, task.id)
                                        }
                                        onDataChanged()
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = if (task.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (task.isDone) SageAccent else RosePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = task.text,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (task.isDone) TextMuted else TextDark
                                    )
                                    val meta = buildList {
                                        if (task.reminderTime.isNotEmpty()) add("⏰ ${task.reminderTime}")
                                        if (task.subtasks.isNotEmpty()) {
                                            val doneSub = task.subtasks.count { it.isDone }
                                            add("Subtarefas $doneSub/${task.subtasks.size}")
                                        }
                                    }.joinToString(" • ")
                                    if (meta.isNotEmpty()) {
                                        Text(text = meta, fontSize = 10.sp, color = TextMuted)
                                    }
                                }

                                // Botão rápido para mover tarefa para outro dia da semana
                                IconButton(
                                    onClick = { movingTask = day to task },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DriveFileMove,
                                        contentDescription = "Mover tarefa de dia",
                                        tint = TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Diálogo para mover tarefa entre os dias da semana
    movingTask?.let { (sourceDay, taskToMove) ->
        AlertDialog(
            onDismissRequest = { movingTask = null },
            containerColor = CardWhite,
            title = {
                Text("Mover tarefa", fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Escolha o novo dia para \"${taskToMove.text}\":",
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                    weekDays.forEach { targetDay ->
                        val isCurrent = targetDay == sourceDay
                        val label = targetDay.dayOfWeek.getDisplayName(TextStyle.FULL, localePt)
                            .replaceFirstChar { it.uppercase() } +
                            " (${targetDay.format(DateTimeFormatter.ofPattern("dd/MM"))})"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) SandBeige else BgCream,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isCurrent) {
                                    storage.moveTaskBetweenDates(taskToMove, sourceDay, targetDay)
                                    movingTask = null
                                    onDataChanged()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isCurrent) TextMuted else TextDark
                                )
                                if (isCurrent) {
                                    Text("Atual", fontSize = 11.sp, color = TextMuted)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingTask = null }) {
                    Text("Fechar", color = RosePrimary)
                }
            }
        )
    }
}
