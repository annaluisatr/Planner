package com.example.plannerdigital

import android.os.Build
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val DAY_LABELS_SHORT = listOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

@Composable
fun DailyView(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    selectedSection: PlannerSection,
    onSelectSection: (PlannerSection) -> Unit,
    storage: PlannerStorage,
    syncVersion: Int,
    onDailyDataChanged: () -> Unit,
    recurringRules: SnapshotStateList<RecurringTaskRule>,
    undatedTasks: SnapshotStateList<CheckItem>,
    workTasks: SnapshotStateList<CheckItem>,
    homeRoutines: SnapshotStateList<CheckItem>,
    shoppingList: SnapshotStateList<CheckItem>,
    notesList: SnapshotStateList<NoteItem>,
    moodEntries: SnapshotStateList<MoodEntry>,
    medications: SnapshotStateList<MedicationReminderItem>,
    habits: SnapshotStateList<HabitItem>,
    periodDays: SnapshotStateList<String>,
    cycleDayLogs: MutableMap<String, CycleDayLog>,
    cycleLength: Int,
    isCycleLearned: Boolean
) {
    val localePt = remember { Locale("pt", "BR") }
    val today = remember(selectedDate) { LocalDate.now() }

    val dateKey = "daily_tasks_$selectedDate"
    val defaultTasksForToday = remember(selectedDate, today) {
        if (selectedDate == today) {
            listOf(
                CheckItem(text = "Tomar café da manhã com calma", isDone = true),
                CheckItem(text = "Revisar prioridades do dia", priority = 2),
                CheckItem(text = "Separar 30 minutos para autocuidado", priority = 1)
            )
        } else {
            emptyList()
        }
    }

    val dailyTasks = remember(selectedDate, syncVersion) {
        mutableStateListOf<CheckItem>().apply {
            addAll(storage.getTasksForDateWithRecurrence(selectedDate, defaultTasksForToday))
        }
    }

    val pastPendingTasks = remember(selectedDate, syncVersion) {
        storage.getPastPendingTasks(beforeDate = selectedDate, lookbackDays = 30)
    }

    val selectedIso = selectedDate.toString()
    val cycleDayToday = remember(selectedDate, periodDays.toList(), cycleLength) {
        calculateCycleDayForDate(selectedDate, periodDays.toList(), cycleLength)
    }
    val isPeriodToday = periodDays.contains(selectedIso)
    val cycleLogToday = cycleDayLogs[selectedIso]

    val scheduledMedsToday = remember(selectedDate, medications.toList()) {
        medications.filter { it.isActive && isMedicationScheduledForDate(it, selectedDate) }
    }

    // Card de Resumo Panorâmico do Dia
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val totalToday = dailyTasks.size
        val doneToday = dailyTasks.count { it.isDone }
        val habitsDoneToday = habits.count { it.completedDates.contains(selectedIso) }
        val medsTakenToday = scheduledMedsToday.count { isMedicationFullyTakenOnDate(it, selectedIso) }

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDate == today) "Resumo de Hoje" else "Resumo do Dia",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                if (cycleDayToday != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPeriodToday) PeriodSoftBg else SandBeige
                    ) {
                        Text(
                            text = if (isPeriodToday) "🩸 Dia $cycleDayToday do ciclo" else "Ciclo: Dia $cycleDayToday",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isPeriodToday) PeriodCoral else TextDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverviewMiniPill(
                    label = "Tarefas",
                    value = "$doneToday/$totalToday",
                    accentColor = RosePrimary,
                    bgColor = RoseLight,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectSection(PlannerSection.TAREFAS) }
                )
                OverviewMiniPill(
                    label = "Hábitos",
                    value = "$habitsDoneToday/${habits.size}",
                    accentColor = SageAccent,
                    bgColor = SageLight,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectSection(PlannerSection.HABITOS) }
                )
                OverviewMiniPill(
                    label = "Remédios",
                    value = "$medsTakenToday/${scheduledMedsToday.size}",
                    accentColor = MedTeal,
                    bgColor = MedSoftBg,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectSection(PlannerSection.LEMBRETES) }
                )
            }

            if (cycleLogToday != null && cycleLogToday.hasAnyDetail()) {
                val quickDetails = buildList {
                    if (cycleLogToday.flowIntensity.isNotEmpty()) add("Fluxo ${cycleLogToday.flowIntensity}")
                    if (cycleLogToday.cervicalMucus.isNotEmpty()) add("Muco ${cycleLogToday.cervicalMucus}")
                    if (cycleLogToday.pmsSymptoms.isNotEmpty()) add(cycleLogToday.pmsSymptoms.take(2).joinToString(", "))
                }.joinToString(" • ")
                if (quickDetails.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "🌸 Ciclo: $quickDetails",
                        fontSize = 11.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Seletor de dias com setas de semana
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { onSelectDate(selectedDate.minusWeeks(1)) },
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(CardWhite)
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "Semana anterior",
                tint = TextDark,
                modifier = Modifier.size(20.dp)
            )
        }

        val weekDays = remember(selectedDate) {
            (-3..3).map { selectedDate.plusDays(it.toLong()) }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            weekDays.forEach { date ->
                val isSelected = date == selectedDate
                val isToday = date == today
                val isPeriod = periodDays.contains(date.toString())
                val dayName = date.dayOfWeek.getDisplayName(TextStyle.SHORT, localePt)
                    .replace(".", "")
                    .uppercase()

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isSelected -> RosePrimary
                            isToday -> TodaySoftBg
                            isPeriod -> PeriodSoftBg
                            else -> CardWhite
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 3.dp else 1.dp),
                    modifier = Modifier
                        .width(52.dp)
                        .clickable { onSelectDate(date) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = dayName,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else TextMuted
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else TextDark
                        )
                        if (isPeriod) {
                            Spacer(modifier = Modifier.height(2.dp))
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

        IconButton(
            onClick = { onSelectDate(selectedDate.plusWeeks(1)) },
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(CardWhite)
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Próxima semana",
                tint = TextDark,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Menu horizontal das seções
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PlannerSection.entries.forEach { section ->
            val isSelected = section == selectedSection
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) section.color else CardWhite,
                shadowElevation = if (isSelected) 3.dp else 1.dp,
                modifier = Modifier.clickable { onSelectSection(section) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else section.color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = section.title,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else TextDark
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Banner da seção
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(selectedSection.color, selectedSection.color.copy(alpha = 0.78f))
                    )
                )
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = selectedSection.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = selectedSection.bannerTitle,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedSection.bannerSubtitle,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    when (selectedSection) {
        PlannerSection.TAREFAS -> TasksSectionCard(
            selectedDate = selectedDate,
            dailyTasks = dailyTasks,
            onSaveDaily = {
                storage.saveCheckList(dateKey, dailyTasks)
                onDailyDataChanged()
            },
            pastPendingTasks = pastPendingTasks,
            onMigratePastTasks = { selectedToMove ->
                val moved = storage.migratePendingTasksToDate(selectedToMove, selectedDate)
                if (moved > 0) {
                    dailyTasks.clear()
                    dailyTasks.addAll(storage.getTasksForDateWithRecurrence(selectedDate, defaultTasksForToday))
                    onDailyDataChanged()
                }
                moved
            },
            recurringRules = recurringRules,
            onSaveRecurringRules = {
                storage.saveRecurringRules(recurringRules)
                dailyTasks.clear()
                dailyTasks.addAll(storage.getTasksForDateWithRecurrence(selectedDate, defaultTasksForToday))
                onDailyDataChanged()
            },
            undatedTasks = undatedTasks,
            onSaveUndated = { storage.saveCheckList("undated_tasks", undatedTasks) }
        )

        PlannerSection.CASA -> CategorizedChecklistCard(
            accentColor = PlannerSection.CASA.color,
            placeholder = "Ex: Limpar geladeira...",
            categories = listOf("Cozinha", "Quarto", "Sala", "Banheiro", "Lavanderia", "Geral"),
            items = homeRoutines,
            onSave = { storage.saveCheckList("home_routines", homeRoutines) }
        )

                PlannerSection.HABITOS -> HabitTrackerCard(
            habits = habits,
            selectedDate = selectedDate,
            periodDays = periodDays,
            cycleDayLogs = cycleDayLogs,
            cycleLength = cycleLength,
            isCycleLearned = isCycleLearned,
            onSaveHabits = {
                storage.saveHabits(habits)
                onDailyDataChanged()
            },
            onSavePeriod = {
                storage.savePeriodDays(periodDays.toSet())
                onDailyDataChanged()
            },
            onSaveCycleLogs = {
                storage.saveCycleDayLogs(cycleDayLogs)
                onDailyDataChanged()
            }
        )


        PlannerSection.SENTIMENTOS -> MoodJournalCard(
            selectedDate = selectedDate,
            entries = moodEntries,
            onSave = { storage.saveMoods(moodEntries) }
        )

        PlannerSection.COMPRAS -> CategorizedChecklistCard(
            accentColor = PlannerSection.COMPRAS.color,
            placeholder = "Ex: Azeite de oliva...",
            categories = listOf("Hortifrúti", "Mercearia", "Padaria", "Limpeza", "Higiene", "Outros"),
            items = shoppingList,
            onSave = { storage.saveCheckList("shopping_list", shoppingList) }
        )

        PlannerSection.NOTAS -> NotesSectionCard(
            notes = notesList,
            onSave = { storage.saveNotes(notesList) }
        )

        PlannerSection.TRABALHO -> CategorizedChecklistCard(
            accentColor = PlannerSection.TRABALHO.color,
            placeholder = "Ex: Enviar relatório mensal...",
            categories = listOf("Reuniões", "Entregas", "Planejamento", "Comunicação", "Estudos"),
            items = workTasks,
            onSave = { storage.saveCheckList("work_tasks", workTasks) }
        )

        PlannerSection.LEMBRETES -> MedicationsSectionCard(
            selectedDate = selectedDate,
            medications = medications,
            onSave = { storage.saveMedications(medications) }
        )
    }
}

@Composable
private fun OverviewMiniPill(
    label: String,
    value: String,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = TextDark
            )
        }
    }
}

// ==================== 1. TAREFAS DO DIA (SUBTAREFAS + ORDENAÇÃO MANUAL) ====================
@Composable
fun TasksSectionCard(
    selectedDate: LocalDate,
    dailyTasks: SnapshotStateList<CheckItem>,
    onSaveDaily: () -> Unit,
    pastPendingTasks: List<PastPendingTask>,
    onMigratePastTasks: (List<PastPendingTask>) -> Int,
    recurringRules: SnapshotStateList<RecurringTaskRule>,
    onSaveRecurringRules: () -> Unit,
    undatedTasks: SnapshotStateList<CheckItem>,
    onSaveUndated: () -> Unit
) {
    val context = LocalContext.current
    var newTaskText by remember { mutableStateOf("") }
    var isUndatedMode by remember { mutableStateOf(false) }
    var selectedRecurrence by remember { mutableStateOf(TaskRecurrence.NONE) }
    var selectedPriority by remember { mutableIntStateOf(0) }
    var reminderEnabled by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableIntStateOf(9) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var showMigrateDialog by remember { mutableStateOf(false) }

    var hideCompleted by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(ListSortOption.DEFAULT) }
    var editingContext by remember { mutableStateOf<Pair<Boolean, CheckItem>?>(null) }

    val formattedSelectedDate = selectedDate.format(DateTimeFormatter.ofPattern("dd/MM"))

    val displayedDailyTasks = remember(dailyTasks.toList(), hideCompleted, sortOption) {
        val base = if (hideCompleted) dailyTasks.filter { !it.isDone } else dailyTasks.toList()
        when (sortOption) {
            ListSortOption.DEFAULT -> base
            ListSortOption.TIME -> base.sortedWith(
                compareBy<CheckItem> { it.isDone }
                    .thenBy { it.reminderTime.isEmpty() }
                    .thenBy { it.reminderTime }
            )
            ListSortOption.PRIORITY -> base.sortedWith(
                compareBy<CheckItem> { it.isDone }
                    .thenByDescending { it.priority }
            )
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (pastPendingTasks.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TodaySoftBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clickable { showMigrateDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TodayAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pastPendingTasks.size} tarefa(s) atrasada(s) de dias anteriores",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = "Toque para revisar e trazer para $formattedSelectedDate",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = TodayAmber
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = !isUndatedMode,
                    onClick = { isUndatedMode = false },
                    label = { Text("Para $formattedSelectedDate", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoseLight,
                        selectedLabelColor = RosePrimary
                    )
                )
                FilterChip(
                    selected = isUndatedMode,
                    onClick = {
                        isUndatedMode = true
                        reminderEnabled = false
                        selectedRecurrence = TaskRecurrence.NONE
                    },
                    label = { Text("Sem data", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RoseLight,
                        selectedLabelColor = RosePrimary
                    )
                )
                Spacer(modifier = Modifier.weight(1f))
                if (recurringRules.isNotEmpty()) {
                    TextButton(
                        onClick = { showRulesDialog = true },
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Repeat, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Fixas (${recurringRules.size})", fontSize = 11.sp, color = RosePrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newTaskText,
                    onValueChange = { newTaskText = it },
                    placeholder = {
                        Text(
                            if (isUndatedMode) "Nova tarefa sem prazo..." else "Nova tarefa para $formattedSelectedDate...",
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (newTaskText.isNotBlank()) {
                            val cleanText = newTaskText.trim()
                            if (isUndatedMode) {
                                undatedTasks.add(
                                    0,
                                    CheckItem(text = cleanText, priority = selectedPriority)
                                )
                                onSaveUndated()
                            } else {
                                val timeStr = if (reminderEnabled) {
                                    String.format("%02d:%02d", selectedHour, selectedMinute)
                                } else {
                                    ""
                                }

                                var ruleId: Long? = null
                                if (selectedRecurrence != TaskRecurrence.NONE) {
                                    val existingRule = recurringRules.find {
                                        it.text.equals(cleanText, ignoreCase = true)
                                    }
                                    if (existingRule != null) {
                                        ruleId = existingRule.id
                                    } else {
                                        val newRule = RecurringTaskRule(
                                            text = cleanText,
                                            recurrence = selectedRecurrence,
                                            startDateIso = selectedDate.toString()
                                        )
                                        ruleId = newRule.id
                                        recurringRules.add(newRule)
                                    }
                                }

                                val item = CheckItem(
                                    text = cleanText,
                                    reminderTime = timeStr,
                                    recurrenceCode = selectedRecurrence.code,
                                    recurringRuleId = ruleId,
                                    priority = selectedPriority
                                )
                                dailyTasks.add(0, item)
                                onSaveDaily()
                                if (ruleId != null) {
                                    onSaveRecurringRules()
                                }

                                if (reminderEnabled) {
                                    ReminderScheduler.scheduleOneTimeTask(
                                        context = context,
                                        id = item.id,
                                        title = item.text,
                                        date = selectedDate,
                                        hour = selectedHour,
                                        minute = selectedMinute
                                    )
                                }
                            }
                            newTaskText = ""
                            reminderEnabled = false
                            selectedRecurrence = TaskRecurrence.NONE
                            selectedPriority = 0
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                }
            }

            Row(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "Normal", 1 to "Média", 2 to "Alta").forEach { (prioVal, prioLabel) ->
                    FilterChip(
                        selected = selectedPriority == prioVal,
                        onClick = { selectedPriority = prioVal },
                        label = {
                            Text(
                                when (prioVal) {
                                    2 -> "🔥 Alta"
                                    1 -> "⚡ Média"
                                    else -> prioLabel
                                },
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (prioVal == 2) PeriodSoftBg else RoseLight,
                            selectedLabelColor = if (prioVal == 2) PeriodCoral else RosePrimary
                        )
                    )
                }

                if (!isUndatedMode) {
                    FilterChip(
                        selected = reminderEnabled,
                        onClick = {
                            reminderEnabled = !reminderEnabled
                            if (reminderEnabled) showTimePicker = true
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                if (reminderEnabled) String.format("%02d:%02d", selectedHour, selectedMinute) else "Alarme",
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoseLight,
                            selectedLabelColor = RosePrimary
                        )
                    )
                }
            }

            if (!isUndatedMode) {
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Repetir:", fontSize = 11.sp, color = TextMuted)
                    TaskRecurrence.entries.forEach { rec ->
                        FilterChip(
                            selected = selectedRecurrence == rec,
                            onClick = { selectedRecurrence = rec },
                            label = { Text(rec.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoseLight,
                                selectedLabelColor = RosePrimary
                            )
                        )
                    }
                }
            }

            if (dailyTasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = hideCompleted,
                        onClick = { hideCompleted = !hideCompleted },
                        leadingIcon = {
                            Icon(
                                imageVector = if (hideCompleted) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(if (hideCompleted) "Ocultando feitas" else "Mostrar feitas", fontSize = 11.sp)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SageLight,
                            selectedLabelColor = SageAccent
                        )
                    )

                    ListSortOption.entries.forEach { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { sortOption = opt },
                            label = { Text("Ord: ${opt.label}", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SandBeige,
                                selectedLabelColor = TextDark
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val doneCount = dailyTasks.count { it.isDone }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Tarefas de $formattedSelectedDate", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                Text("$doneCount/${dailyTasks.size} concluídas", fontSize = 12.sp, color = TextMuted)
            }
            Spacer(modifier = Modifier.height(6.dp))

            if (displayedDailyTasks.isEmpty()) {
                Text(
                    text = if (dailyTasks.isEmpty()) "Nenhuma tarefa com data para este dia." else "Todas as tarefas estão concluídas!",
                    fontSize = 13.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val canReorder = sortOption == ListSortOption.DEFAULT
                displayedDailyTasks.forEach { item ->
                    val realIndex = dailyTasks.indexOfFirst { it.id == item.id }
                    CheckItemRow(
                        item = item,
                        accentColor = RosePrimary,
                        canMoveUp = canReorder && realIndex > 0,
                        canMoveDown = canReorder && realIndex in 0 until dailyTasks.lastIndex,
                        onMoveUp = {
                            if (realIndex > 0) {
                                val moved = dailyTasks.removeAt(realIndex)
                                dailyTasks.add(realIndex - 1, moved)
                                onSaveDaily()
                            }
                        },
                        onMoveDown = {
                            if (realIndex in 0 until dailyTasks.lastIndex) {
                                val moved = dailyTasks.removeAt(realIndex)
                                dailyTasks.add(realIndex + 1, moved)
                                onSaveDaily()
                            }
                        },
                        onToggle = {
                            if (realIndex >= 0) {
                                val updated = item.copy(isDone = !item.isDone)
                                dailyTasks[realIndex] = updated
                                if (updated.isDone) ReminderScheduler.cancelReminder(context, updated.id)
                                onSaveDaily()
                            }
                        },
                        onUpdateSubtasks = { newSubs ->
                            if (realIndex >= 0) {
                                val allSubsDone = newSubs.isNotEmpty() && newSubs.all { it.isDone }
                                dailyTasks[realIndex] = item.copy(
                                    subtasks = newSubs,
                                    isDone = if (allSubsDone) true else item.isDone
                                )
                                onSaveDaily()
                            }
                        },
                        onEdit = { editingContext = false to item },
                        onDelete = {
                            ReminderScheduler.cancelReminder(context, item.id)
                            dailyTasks.removeAll { it.id == item.id }
                            onSaveDaily()
                            val ruleId = item.recurringRuleId
                            if (ruleId != null) {
                                val rIdx = recurringRules.indexOfFirst { it.id == ruleId }
                                val iso = selectedDate.toString()
                                if (rIdx >= 0 && !recurringRules[rIdx].excludedDatesIso.contains(iso)) {
                                    recurringRules[rIdx] = recurringRules[rIdx].copy(
                                        excludedDatesIso = recurringRules[rIdx].excludedDatesIso + iso
                                    )
                                    onSaveRecurringRules()
                                }
                            }
                        }
                    )
                }
            }

            if (undatedTasks.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = SandBeige)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pendências Sem Data", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                    Text("${undatedTasks.size} itens", fontSize = 12.sp, color = TextMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                undatedTasks.forEachIndexed { idx, item ->
                    CheckItemRow(
                        item = item,
                        accentColor = RosePrimary,
                        canMoveUp = idx > 0,
                        canMoveDown = idx < undatedTasks.lastIndex,
                        onMoveUp = {
                            val moved = undatedTasks.removeAt(idx)
                            undatedTasks.add(idx - 1, moved)
                            onSaveUndated()
                        },
                        onMoveDown = {
                            val moved = undatedTasks.removeAt(idx)
                            undatedTasks.add(idx + 1, moved)
                            onSaveUndated()
                        },
                        onToggle = {
                            undatedTasks[idx] = item.copy(isDone = !item.isDone)
                            onSaveUndated()
                        },
                        onUpdateSubtasks = { newSubs ->
                            undatedTasks[idx] = item.copy(subtasks = newSubs)
                            onSaveUndated()
                        },
                        onEdit = { editingContext = true to item },
                        onDelete = {
                            undatedTasks.removeAt(idx)
                            onSaveUndated()
                        }
                    )
                }
            }
        }
    }

    editingContext?.let { (isUndatedItem, targetItem) ->
        EditTaskDialog(
            item = targetItem,
            allowDateFeatures = !isUndatedItem,
            onDismiss = { editingContext = null },
            onSave = { updatedItem ->
                if (isUndatedItem) {
                    val idx = undatedTasks.indexOfFirst { it.id == targetItem.id }
                    if (idx >= 0) {
                        undatedTasks[idx] = updatedItem
                        onSaveUndated()
                    }
                } else {
                    val idx = dailyTasks.indexOfFirst { it.id == targetItem.id }
                    if (idx >= 0) {
                        dailyTasks[idx] = updatedItem
                        onSaveDaily()
                        val ruleId = updatedItem.recurringRuleId
                        if (ruleId != null && updatedItem.text != targetItem.text) {
                            val rIdx = recurringRules.indexOfFirst { it.id == ruleId }
                            if (rIdx >= 0) {
                                recurringRules[rIdx] = recurringRules[rIdx].copy(text = updatedItem.text)
                                onSaveRecurringRules()
                            }
                        }
                        ReminderScheduler.cancelReminder(context, targetItem.id)
                        if (!updatedItem.isDone && updatedItem.reminderTime.contains(":")) {
                            val parts = updatedItem.reminderTime.split(":")
                            val h = parts.getOrNull(0)?.toIntOrNull()
                            val m = parts.getOrNull(1)?.toIntOrNull()
                            if (h != null && m != null) {
                                ReminderScheduler.scheduleOneTimeTask(
                                    context = context,
                                    id = updatedItem.id,
                                    title = updatedItem.text,
                                    date = selectedDate,
                                    hour = h,
                                    minute = m
                                )
                            }
                        }
                    }
                }
                editingContext = null
            }
        )
    }

    if (showMigrateDialog) {
        val selectedIds = remember(pastPendingTasks) {
            mutableStateMapOf<Long, Boolean>().apply {
                pastPendingTasks.forEach { put(it.item.id, true) }
            }
        }
        AlertDialog(
            onDismissRequest = { showMigrateDialog = false },
            containerColor = CardWhite,
            title = {
                Text("Tarefas Atrasadas", fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Selecione o que deseja trazer para $formattedSelectedDate:",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                    pastPendingTasks.forEach { entry ->
                        val checked = selectedIds[entry.item.id] == true
                        val srcFmt = entry.sourceDate.format(DateTimeFormatter.ofPattern("dd/MM"))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(BgCream)
                                .clickable { selectedIds[entry.item.id] = !checked }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { selectedIds[entry.item.id] = it },
                                colors = CheckboxDefaults.colors(checkedColor = RosePrimary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.item.text, fontSize = 13.sp, color = TextDark)
                                Text("Pendente desde $srcFmt", fontSize = 11.sp, color = TextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = pastPendingTasks.filter { selectedIds[it.item.id] == true }
                        onMigratePastTasks(chosen)
                        showMigrateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
                ) {
                    Text("Mover para $formattedSelectedDate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMigrateDialog = false }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }

    if (showTimePicker) {
        WheelTimePickerDialog(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { h, m ->
                selectedHour = h
                selectedMinute = m
                reminderEnabled = true
                showTimePicker = false
            }
        )
    }

    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = CardWhite,
            title = { Text("Tarefas Recorrentes", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recurringRules.isEmpty()) {
                        Text("Nenhuma regra cadastrada.", fontSize = 13.sp, color = TextMuted)
                    } else {
                        recurringRules.forEachIndexed { idx, rule ->
                            Surface(shape = RoundedCornerShape(12.dp), color = BgCream) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextDark)
                                        Text(
                                            text = if (rule.isPaused) "${rule.recurrence.label} • Pausada" else rule.recurrence.label,
                                            fontSize = 11.sp,
                                            color = if (rule.isPaused) TodayAmber else RosePrimary
                                        )
                                    }
                                    IconButton(onClick = {
                                        recurringRules[idx] = rule.copy(isPaused = !rule.isPaused)
                                        onSaveRecurringRules()
                                    }) {
                                        Icon(
                                            imageVector = if (rule.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = "Pausar ou retomar",
                                            tint = RosePrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        recurringRules.removeAt(idx)
                                        onSaveRecurringRules()
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover regra", tint = TextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("Fechar", color = RosePrimary)
                }
            }
        )
    }
}

@Composable
private fun EditTaskDialog(
    item: CheckItem,
    allowDateFeatures: Boolean,
    onDismiss: () -> Unit,
    onSave: (CheckItem) -> Unit
) {
    var text by remember { mutableStateOf(item.text) }
    var priority by remember { mutableIntStateOf(item.priority) }
    var hasReminder by remember { mutableStateOf(item.reminderTime.contains(":")) }
    val initialParts = item.reminderTime.split(":")
    var hour by remember { mutableIntStateOf(initialParts.getOrNull(0)?.toIntOrNull() ?: 9) }
    var minute by remember { mutableIntStateOf(initialParts.getOrNull(1)?.toIntOrNull() ?: 0) }
    var showTimeWheel by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = { Text("Editar Tarefa", fontWeight = FontWeight.Bold, color = TextDark) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Descrição") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Prioridade:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Normal", 1 to "⚡ Média", 2 to "🔥 Alta").forEach { (pVal, pLabel) ->
                        FilterChip(
                            selected = priority == pVal,
                            onClick = { priority = pVal },
                            label = { Text(pLabel, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (pVal == 2) PeriodSoftBg else RoseLight,
                                selectedLabelColor = if (pVal == 2) PeriodCoral else RosePrimary
                            )
                        )
                    }
                }

                if (allowDateFeatures) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Alarme no horário", fontSize = 13.sp, color = TextDark)
                        Switch(
                            checked = hasReminder,
                            onCheckedChange = {
                                hasReminder = it
                                if (it) showTimeWheel = true
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = RosePrimary)
                        )
                    }
                    if (hasReminder) {
                        OutlinedButton(
                            onClick = { showTimeWheel = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = RosePrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Horário: ${String.format("%02d:%02d", hour, minute)}", color = TextDark)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val timeStr = if (allowDateFeatures && hasReminder) {
                            String.format("%02d:%02d", hour, minute)
                        } else {
                            ""
                        }
                        onSave(
                            item.copy(
                                text = text.trim(),
                                priority = priority,
                                reminderTime = timeStr
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )

    if (showTimeWheel) {
        WheelTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimeWheel = false },
            onConfirm = { h, m ->
                hour = h
                minute = m
                showTimeWheel = false
            }
        )
    }
}

// ==================== 2. LISTAS POR CATEGORIA (COM EDIÇÃO DE ITEM E CATEGORIA) ====================
@Composable
fun CategorizedChecklistCard(
    accentColor: Color,
    placeholder: String,
    categories: List<String>,
    items: SnapshotStateList<CheckItem>,
    onSave: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var filterCategory by remember { mutableStateOf("Todos") }
    var editingItem by remember { mutableStateOf<CheckItem?>(null) }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(placeholder, fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (input.isNotBlank()) {
                            items.add(0, CheckItem(text = input.trim(), tag = selectedCategory))
                            input = ""
                            onSave()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Categoria:", fontSize = 11.sp, color = TextMuted)
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor.copy(alpha = 0.18f),
                            selectedLabelColor = accentColor
                        )
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = SandBeige)

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (listOf("Todos") + categories).forEach { tab ->
                    val count = if (tab == "Todos") items.size else items.count { it.tag == tab }
                    FilterChip(
                        selected = filterCategory == tab,
                        onClick = { filterCategory = tab },
                        label = { Text("$tab ($count)", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val filtered = if (filterCategory == "Todos") items else items.filter { it.tag == filterCategory }
            if (filtered.isEmpty()) {
                Text("Nenhum item nesta categoria.", fontSize = 13.sp, color = TextMuted)
            } else {
                filtered.forEach { item ->
                    val realIdx = items.indexOfFirst { it.id == item.id }
                    CheckItemRow(
                        item = item,
                        accentColor = accentColor,
                        onToggle = {
                            if (realIdx >= 0) {
                                items[realIdx] = item.copy(isDone = !item.isDone)
                                onSave()
                            }
                        },
                        onUpdateSubtasks = { newSubs ->
                            if (realIdx >= 0) {
                                items[realIdx] = item.copy(subtasks = newSubs)
                                onSave()
                            }
                        },
                        onEdit = { editingItem = item },
                        onDelete = {
                            items.removeAll { it.id == item.id }
                            onSave()
                        }
                    )
                }
            }
        }
    }

    editingItem?.let { target ->
        var editText by remember { mutableStateOf(target.text) }
        var editTag by remember { mutableStateOf(target.tag.ifEmpty { categories.first() }) }

        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = CardWhite,
            title = { Text("Editar Item", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        label = { Text("Descrição") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Categoria:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = editTag == cat,
                                onClick = { editTag = cat },
                                label = { Text(cat, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor.copy(alpha = 0.2f),
                                    selectedLabelColor = accentColor
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editText.isNotBlank()) {
                            val idx = items.indexOfFirst { it.id == target.id }
                            if (idx >= 0) {
                                items[idx] = target.copy(text = editText.trim(), tag = editTag)
                                onSave()
                            }
                            editingItem = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }
}

// ==================== 3. HÁBITOS + CICLO MENSTRUAL INTELIGENTE ====================
@Composable
fun HabitTrackerCard(
    habits: SnapshotStateList<HabitItem>,
    selectedDate: LocalDate,
    periodDays: SnapshotStateList<String>,
    cycleDayLogs: MutableMap<String, CycleDayLog>,
    cycleLength: Int,
    isCycleLearned: Boolean,
    onSaveHabits: () -> Unit,
    onSavePeriod: () -> Unit,
    onSaveCycleLogs: () -> Unit
) {
    val localePt = remember { Locale("pt", "BR") }
    val today = remember(selectedDate) { LocalDate.now() }
    val selectedIso = selectedDate.toString()

    var newHabit by remember { mutableStateOf("") }
    var consistencyMode by remember { mutableStateOf(HabitConsistencyMode.SEMANAL) }
    var showCycleDialog by remember { mutableStateOf(false) }

    val startOfWeek = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekDates = (0..6).map { startOfWeek.plusDays(it.toLong()) }
    val selectedMonth = YearMonth.from(selectedDate)
    val daysInMonth = selectedMonth.lengthOfMonth()

    val isPeriodToday = periodDays.contains(selectedIso)
    val currentLog = cycleDayLogs[selectedIso] ?: CycleDayLog(isoDate = selectedIso)
    val cycleDayNumber = remember(selectedDate, periodDays.toList(), cycleLength) {
        calculateCycleDayForDate(selectedDate, periodDays.toList(), cycleLength)
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newHabit,
                    onValueChange = { newHabit = it },
                    placeholder = { Text("Novo hábito (ex: Meditar 10m)...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (newHabit.isNotBlank()) {
                            habits.add(HabitItem(name = newHabit.trim()))
                            newHabit = ""
                            onSaveHabits()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = SageAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Adicionar hábito", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Visão de Constância", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HabitConsistencyMode.entries.forEach { mode ->
                        FilterChip(
                            selected = consistencyMode == mode,
                            onClick = { consistencyMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SageLight,
                                selectedLabelColor = SageAccent
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hábito", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted, modifier = Modifier.weight(1.4f))
                    weekDates.forEach { date ->
                        val letter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, localePt).uppercase()
                        Text(
                            text = letter,
                            fontSize = 11.sp,
                            fontWeight = if (date == today) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (date == today) RosePrimary else TextMuted,
                            modifier = Modifier.width(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                habits.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1.4f), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    habits.remove(habit)
                                    onSaveHabits()
                                },
                                modifier = Modifier.size(22.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Excluir", tint = TextMuted, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = habit.name,
                                fontSize = 12.sp,
                                color = TextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        weekDates.forEach { date ->
                            val iso = date.toString()
                            val checked = habit.completedDates.contains(iso)
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(28.dp)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (checked) SageAccent else BgCream)
                                    .clickable {
                                        if (checked) habit.completedDates.remove(iso) else habit.completedDates.add(iso)
                                        onSaveHabits()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (checked) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                val monthLabel = selectedMonth.month.getDisplayName(TextStyle.FULL, localePt)
                    .replaceFirstChar { it.uppercase() }
                Text(
                    text = "Progresso em $monthLabel ($daysInMonth dias)",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                habits.forEach { habit ->
                    val monthPrefix = selectedMonth.toString()
                    val countInMonth = habit.completedDates.count { it.startsWith(monthPrefix) }
                    val progress = (countInMonth.toFloat() / daysInMonth.toFloat()).coerceIn(0f, 1f)
                    val checkedSelectedDay = habit.completedDates.contains(selectedIso)

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BgCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(habit.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextDark)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("$countInMonth/$daysInMonth dias", fontSize = 11.sp, color = SageAccent, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (checkedSelectedDay) SageAccent else CardWhite)
                                            .clickable {
                                                if (checkedSelectedDay) habit.completedDates.remove(selectedIso)
                                                else habit.completedDates.add(selectedIso)
                                                onSaveHabits()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "Marcar hoje",
                                            tint = if (checkedSelectedDay) Color.White else TextMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                color = SageAccent,
                                trackColor = SageLight,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = SandBeige)

            // Painel do Ciclo Menstrual
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PeriodSoftBg.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Ciclo Menstrual", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                                if (cycleDayNumber != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(8.dp), color = PeriodCoral) {
                                        Text(
                                            "Dia $cycleDayNumber",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isCycleLearned) {
                                    "Média automática do seu histórico: $cycleLength dias"
                                } else {
                                    "Ciclo padrão: $cycleLength dias (ajusta sozinho com seus registros)"
                                },
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isPeriodToday) {
                                    periodDays.remove(selectedIso)
                                    val updated = currentLog.copy(flowIntensity = "")
                                    if (updated.hasAnyDetail()) cycleDayLogs[selectedIso] = updated
                                    else cycleDayLogs.remove(selectedIso)
                                    onSaveCycleLogs()
                                } else {
                                    periodDays.add(selectedIso)
                                    if (currentLog.flowIntensity.isEmpty()) {
                                        cycleDayLogs[selectedIso] = currentLog.copy(flowIntensity = "Moderado")
                                        onSaveCycleLogs()
                                    }
                                }
                                onSavePeriod()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPeriodToday) PeriodCoral else CardWhite,
                                contentColor = if (isPeriodToday) Color.White else PeriodCoral
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isPeriodToday) "Menstruada ✓" else "Marcar Menstruação",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { showCycleDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PeriodCoral),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sintomas & Muco", fontSize = 12.sp, color = PeriodCoral, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (currentLog.hasAnyDetail()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val chipsSummary = buildList {
                            if (currentLog.flowIntensity.isNotEmpty()) add("🩸 Fluxo: ${currentLog.flowIntensity}")
                            if (currentLog.cervicalMucus.isNotEmpty()) add("💧 Muco: ${currentLog.cervicalMucus}")
                            if (currentLog.hadSex) {
                                add(if (currentLog.usedCondom == true) "❤️ Relação (com preservativo)" else "❤️ Relação")
                            }
                            if (currentLog.pmsSymptoms.isNotEmpty()) {
                                add("✨ TPM: ${currentLog.pmsSymptoms.joinToString(", ")}")
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            chipsSummary.forEach { line ->
                                Text(text = line, fontSize = 12.sp, color = TextDark)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCycleDialog) {
        var flow by remember { mutableStateOf(currentLog.flowIntensity) }
        var mucus by remember { mutableStateOf(currentLog.cervicalMucus) }
        val selectedSymptoms = remember {
            mutableStateListOf<String>().apply { addAll(currentLog.pmsSymptoms) }
        }
        var hadSex by remember { mutableStateOf(currentLog.hadSex) }
        var usedCondom by remember { mutableStateOf(currentLog.usedCondom ?: true) }
        var cycleNotes by remember { mutableStateOf(currentLog.notes) }

        val formattedDay = selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

        AlertDialog(
            onDismissRequest = { showCycleDialog = false },
            containerColor = CardWhite,
            title = {
                Text("Registro do Ciclo • $formattedDay", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Fluxo Menstrual", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TextDark)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Nenhum", "Leve", "Moderado", "Intenso", "Escape").forEach { opt ->
                            val active = (opt == "Nenhum" && flow.isEmpty()) || flow == opt
                            FilterChip(
                                selected = active,
                                onClick = { flow = if (opt == "Nenhum") "" else opt },
                                label = { Text(opt, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PeriodSoftBg,
                                    selectedLabelColor = PeriodCoral
                                )
                            )
                        }
                    }

                    Text("Muco Cervical", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TextDark)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Seco", "Pegajoso", "Cremoso", "Clara de ovo", "Aquoso").forEach { opt ->
                            FilterChip(
                                selected = mucus == opt,
                                onClick = { mucus = if (mucus == opt) "" else opt },
                                label = { Text(opt, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FertileSoftBg,
                                    selectedLabelColor = FertileSage
                                )
                            )
                        }
                    }

                    Text("Sintomas de TPM & Corpo", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TextDark)
                    val pmsOptions = listOf("Cólica", "Inchaço", "Sensibilidade", "Dor de cabeça", "Acne", "Fadiga", "Irritabilidade")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pmsOptions.forEach { sym ->
                            val isSel = selectedSymptoms.contains(sym)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (isSel) selectedSymptoms.remove(sym) else selectedSymptoms.add(sym)
                                },
                                label = { Text(sym, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = RoseLight,
                                    selectedLabelColor = RosePrimary
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Relação sexual neste dia", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = TextDark)
                        Switch(
                            checked = hadSex,
                            onCheckedChange = { hadSex = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = RosePrimary)
                        )
                    }

                    if (hadSex) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = usedCondom,
                                onClick = { usedCondom = true },
                                label = { Text("Com preservativo", fontSize = 11.sp) }
                            )
                            FilterChip(
                                selected = !usedCondom,
                                onClick = { usedCondom = false },
                                label = { Text("Sem preservativo", fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = cycleNotes,
                        onValueChange = { cycleNotes = it },
                        placeholder = { Text("Observação do ciclo (opcional)...", fontSize = 12.sp) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updatedLog = CycleDayLog(
                            isoDate = selectedIso,
                            flowIntensity = flow,
                            cervicalMucus = mucus,
                            pmsSymptoms = selectedSymptoms.toList(),
                            hadSex = hadSex,
                            usedCondom = if (hadSex) usedCondom else null,
                            notes = cycleNotes.trim()
                        )
                        if (updatedLog.hasAnyDetail()) {
                            cycleDayLogs[selectedIso] = updatedLog
                        } else {
                            cycleDayLogs.remove(selectedIso)
                        }
                        if (flow.isNotEmpty()) {
                            if (!periodDays.contains(selectedIso)) periodDays.add(selectedIso)
                        } else {
                            periodDays.remove(selectedIso)
                        }
                        onSavePeriod()
                        onSaveCycleLogs()
                        showCycleDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PeriodCoral)
                ) {
                    Text("Salvar Registro")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCycleDialog = false }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }
}

// ==================== 4. DIÁRIO & SENTIMENTOS (COM FOTOS, FORMATAÇÃO E EDIÇÃO RICA) ====================
@Composable
fun MoodJournalCard(
    selectedDate: LocalDate,
    entries: SnapshotStateList<MoodEntry>,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val moods = listOf(
        "🌸" to "Grata",
        "😊" to "Feliz",
        "😌" to "Calma",
        "🥰" to "Amada",
        "😴" to "Cansada",
        "😔" to "Triste",
        "😤" to "Estressada"
    )
    val cardColors = listOf(
        0xFFFFFFFF.toInt(),
        0xFFFFF5F7.toInt(),
        0xFFF3F8F4.toInt(),
        0xFFF5F3FF.toInt(),
        0xFFFFFBEB.toInt()
    )

    var selectedMood by remember { mutableStateOf(moods.first()) }
    var title by remember { mutableStateOf("") }
    var noteField by remember { mutableStateOf(TextFieldValue("")) }
    var spans by remember { mutableStateOf<List<RichSpanData>>(emptyList()) }
    var selectedCardBg by remember { mutableIntStateOf(cardColors.first()) }
    val attachedPhotos = remember { mutableStateListOf<String>() }
    var editingEntry by remember { mutableStateOf<MoodEntry?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedName = DiaryPhotoStorage.copyAndCompressUriToInternal(context, uri)
            if (savedName != null) {
                attachedPhotos.add(savedName)
            }
        }
    }

    fun applyStyleToSelection(
        toggleBold: Boolean = false,
        toggleItalic: Boolean = false,
        toggleUnderline: Boolean = false,
        highlightArgb: Int? = null
    ) {
        val sel = noteField.selection
        val start = minOf(sel.start, sel.end)
        val end = maxOf(sel.start, sel.end)
        if (start < end) {
            spans = spans + RichSpanData(
                start = start,
                end = end,
                bold = toggleBold,
                italic = toggleItalic,
                underline = toggleUnderline,
                highlightColorArgb = highlightArgb
            )
        }
    }

    fun clearStyleInSelection() {
        val sel = noteField.selection
        val start = minOf(sel.start, sel.end)
        val end = maxOf(sel.start, sel.end)
        spans = if (start < end) {
            spans.filterNot { sp -> sp.start >= start && sp.end <= end }
        } else {
            emptyList()
        }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text("Como você está se sentindo?", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { mood ->
                    val isSel = selectedMood == mood
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) MoodLilac.copy(alpha = 0.16f) else BgCream,
                        border = if (isSel) BorderStroke(1.2.dp, MoodLilac) else null,
                        modifier = Modifier.clickable { selectedMood = mood }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(mood.first, fontSize = 20.sp)
                            Text(
                                mood.second,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) MoodLilac else TextDark
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Título da página (opcional)...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Barra de formatação + limpar estilo + foto + cor do papel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = { applyStyleToSelection(toggleBold = true) },
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                ) {
                    Icon(Icons.Rounded.FormatBold, contentDescription = "Negrito", tint = TextDark, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { applyStyleToSelection(toggleItalic = true) },
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                ) {
                    Icon(Icons.Rounded.FormatItalic, contentDescription = "Itálico", tint = TextDark, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { applyStyleToSelection(toggleUnderline = true) },
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                ) {
                    Icon(Icons.Rounded.FormatUnderlined, contentDescription = "Sublinhado", tint = TextDark, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { applyStyleToSelection(highlightArgb = 0xFFFEF08A.toInt()) },
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFEF08A))
                ) {
                    Icon(Icons.Rounded.BorderColor, contentDescription = "Marca-texto", tint = TextDark, modifier = Modifier.size(16.dp))
                }
                if (spans.isNotEmpty()) {
                    IconButton(
                        onClick = { clearStyleInSelection() },
                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                    ) {
                        Icon(Icons.Rounded.FormatClear, contentDescription = "Limpar formatação", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(
                    onClick = { photoPickerLauncher.launch("image/*") },
                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(RoseLight)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Adicionar foto", tint = RosePrimary, modifier = Modifier.size(18.dp))
                }

                Spacer(modifier = Modifier.width(4.dp))
                cardColors.forEach { argb ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selectedCardBg == argb) 2.dp else 1.dp,
                                color = if (selectedCardBg == argb) MoodLilac else SandBeige,
                                shape = CircleShape
                            )
                            .clickable { selectedCardBg = argb }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = noteField,
                onValueChange = { updated ->
                    spans = adjustSpansForTextEdit(noteField.text, updated.text, spans)
                    noteField = updated
                },
                placeholder = { Text("Escreva sobre o seu dia (selecione palavras para formatar)...", fontSize = 13.sp) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            )

            if (attachedPhotos.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    attachedPhotos.forEach { fileName ->
                        val bmp = remember(fileName) { DiaryPhotoStorage.loadBitmap(context, fileName, 300) }
                        if (bmp != null) {
                            Box(modifier = Modifier.size(72.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                IconButton(
                                    onClick = {
                                        DiaryPhotoStorage.deletePhotoFile(context, fileName)
                                        attachedPhotos.remove(fileName)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val (cleanNote, cleanSpans) = trimTextAndSpans(noteField.text, spans)
                    if (cleanNote.isNotBlank() || title.isNotBlank() || attachedPhotos.isNotEmpty()) {
                        val displayStr = if (selectedDate == LocalDate.now()) {
                            "Hoje"
                        } else {
                            selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        }
                        entries.add(
                            0,
                            MoodEntry(
                                isoDate = selectedDate.toString(),
                                displayDate = displayStr,
                                moodEmoji = selectedMood.first,
                                moodLabel = selectedMood.second,
                                title = title.trim(),
                                note = cleanNote,
                                spans = cleanSpans,
                                photoPaths = attachedPhotos.toList(),
                                cardBgArgb = selectedCardBg
                            )
                        )
                        onSave()
                        title = ""
                        noteField = TextFieldValue("")
                        spans = emptyList()
                        attachedPhotos.clear()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MoodLilac),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salvar no Diário", fontWeight = FontWeight.SemiBold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp), color = SandBeige)
            Text("Páginas Salvas (${entries.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            entries.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(entry.cardBgArgb),
                    border = BorderStroke(1.dp, SandBeige),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(entry.moodEmoji, fontSize = 20.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = entry.title.ifBlank { entry.moodLabel },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextDark
                                    )
                                    Text(
                                        text = "${entry.displayDate} • ${entry.moodLabel}",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { editingEntry = entry },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        entry.photoPaths.forEach { DiaryPhotoStorage.deletePhotoFile(context, it) }
                                        entries.remove(entry)
                                        onSave()
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        if (entry.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val styledText = remember(entry.note, entry.spans) {
                                buildRichAnnotatedString(entry.note, entry.spans)
                            }
                            Text(text = styledText, fontSize = 13.sp, color = TextDark)
                        }

                        if (entry.photoPaths.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                entry.photoPaths.forEach { fileName ->
                                    val bmp = remember(fileName) { DiaryPhotoStorage.loadBitmap(context, fileName, 360) }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(96.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingEntry?.let { targetEntry ->
        var editMood by remember {
            mutableStateOf(
                moods.find { it.second == targetEntry.moodLabel }
                    ?: (targetEntry.moodEmoji to targetEntry.moodLabel)
            )
        }
        var editTitle by remember { mutableStateOf(targetEntry.title) }
        var editNoteField by remember { mutableStateOf(TextFieldValue(targetEntry.note)) }
        var editSpans by remember { mutableStateOf(targetEntry.spans) }
        var editBg by remember { mutableIntStateOf(targetEntry.cardBgArgb) }

        fun applyEditStyle(
            toggleBold: Boolean = false,
            toggleItalic: Boolean = false,
            toggleUnderline: Boolean = false,
            highlightArgb: Int? = null
        ) {
            val sel = editNoteField.selection
            val start = minOf(sel.start, sel.end)
            val end = maxOf(sel.start, sel.end)
            if (start < end) {
                editSpans = editSpans + RichSpanData(
                    start = start,
                    end = end,
                    bold = toggleBold,
                    italic = toggleItalic,
                    underline = toggleUnderline,
                    highlightColorArgb = highlightArgb
                )
            }
        }

        fun clearEditStyle() {
            val sel = editNoteField.selection
            val start = minOf(sel.start, sel.end)
            val end = maxOf(sel.start, sel.end)
            editSpans = if (start < end) {
                editSpans.filterNot { sp -> sp.start >= start && sp.end <= end }
            } else {
                emptyList()
            }
        }

        AlertDialog(
            onDismissRequest = { editingEntry = null },
            containerColor = CardWhite,
            title = { Text("Editar Página do Diário", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moods.forEach { m ->
                            val isSel = editMood.second == m.second
                            FilterChip(
                                selected = isSel,
                                onClick = { editMood = m },
                                label = { Text("${m.first} ${m.second}", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MoodLilac.copy(alpha = 0.16f),
                                    selectedLabelColor = MoodLilac
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Título") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { applyEditStyle(toggleBold = true) },
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                        ) {
                            Icon(Icons.Rounded.FormatBold, contentDescription = "Negrito", tint = TextDark, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { applyEditStyle(toggleItalic = true) },
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                        ) {
                            Icon(Icons.Rounded.FormatItalic, contentDescription = "Itálico", tint = TextDark, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { applyEditStyle(toggleUnderline = true) },
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                        ) {
                            Icon(Icons.Rounded.FormatUnderlined, contentDescription = "Sublinhado", tint = TextDark, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { applyEditStyle(highlightArgb = 0xFFFEF08A.toInt()) },
                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFEF08A))
                        ) {
                            Icon(Icons.Rounded.BorderColor, contentDescription = "Marca-texto", tint = TextDark, modifier = Modifier.size(15.dp))
                        }
                        if (editSpans.isNotEmpty()) {
                            IconButton(
                                onClick = { clearEditStyle() },
                                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(BgCream)
                            ) {
                                Icon(Icons.Rounded.FormatClear, contentDescription = "Limpar formatação", tint = TextMuted, modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editNoteField,
                        onValueChange = { updated ->
                            editSpans = adjustSpansForTextEdit(editNoteField.text, updated.text, editSpans)
                            editNoteField = updated
                        },
                        label = { Text("Texto") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Cor do papel:", fontSize = 12.sp, color = TextMuted)
                        cardColors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (editBg == argb) 2.dp else 1.dp,
                                        color = if (editBg == argb) MoodLilac else SandBeige,
                                        shape = CircleShape
                                    )
                                    .clickable { editBg = argb }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idx = entries.indexOfFirst { it.id == targetEntry.id }
                        if (idx >= 0) {
                            val (cleanNote, cleanSpans) = trimTextAndSpans(editNoteField.text, editSpans)
                            entries[idx] = targetEntry.copy(
                                moodEmoji = editMood.first,
                                moodLabel = editMood.second,
                                title = editTitle.trim(),
                                note = cleanNote,
                                spans = cleanSpans,
                                cardBgArgb = editBg
                            )
                            onSave()
                        }
                        editingEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MoodLilac)
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingEntry = null }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }
}

// ==================== 5. NOTAS POR CATEGORIA (COM EDIÇÃO) ====================
@Composable
fun NotesSectionCard(notes: SnapshotStateList<NoteItem>, onSave: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Pessoal") }
    var filterCategory by remember { mutableStateOf("Todas") }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    val categories = listOf("Pessoal", "Ideias", "Listas", "Livros & Filmes", "Geral")

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text("Título da anotação...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                placeholder = { Text("Escreva seus pensamentos ou lembretes...", fontSize = 13.sp) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(85.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 11.sp) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (title.isNotBlank() || content.isNotBlank()) {
                        notes.add(
                            0,
                            NoteItem(
                                title = title.ifBlank { "Nota Rápida" },
                                content = content.trim(),
                                date = "Hoje",
                                category = selectedCategory
                            )
                        )
                        title = ""
                        content = ""
                        onSave()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PlannerSection.NOTAS.color),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Adicionar Nota", fontWeight = FontWeight.SemiBold)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = SandBeige)

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (listOf("Todas") + categories).forEach { tab ->
                    FilterChip(
                        selected = filterCategory == tab,
                        onClick = { filterCategory = tab },
                        label = { Text(tab, fontSize = 11.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val filtered = if (filterCategory == "Todas") notes else notes.filter { it.category == filterCategory }
            filtered.forEach { note ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BgCream,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = SandBeige) {
                                    Text(
                                        note.category,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(note.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
                            }
                            Row {
                                IconButton(
                                    onClick = { editingNote = note },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        notes.remove(note)
                                        onSave()
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (note.content.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(note.content, fontSize = 13.sp, color = TextDark)
                        }
                    }
                }
            }
        }
    }

    editingNote?.let { targetNote ->
        var editTitle by remember { mutableStateOf(targetNote.title) }
        var editContent by remember { mutableStateOf(targetNote.content) }
        var editCat by remember { mutableStateOf(targetNote.category) }

        AlertDialog(
            onDismissRequest = { editingNote = null },
            containerColor = CardWhite,
            title = { Text("Editar Nota", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Título") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editContent,
                        onValueChange = { editContent = it },
                        label = { Text("Conteúdo") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = editCat == cat,
                                onClick = { editCat = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idx = notes.indexOfFirst { it.id == targetNote.id }
                        if (idx >= 0 && (editTitle.isNotBlank() || editContent.isNotBlank())) {
                            notes[idx] = targetNote.copy(
                                title = editTitle.trim().ifBlank { "Nota Rápida" },
                                content = editContent.trim(),
                                category = editCat
                            )
                            onSave()
                        }
                        editingNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PlannerSection.NOTAS.color)
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNote = null }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }
}

// ==================== 6. MEDICAÇÕES & LEMBRETES COM CONTROLE POR DOSE ====================
@Composable
fun MedicationsSectionCard(
    selectedDate: LocalDate,
    medications: SnapshotStateList<MedicationReminderItem>,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val exactAlarmAllowed = remember { ReminderScheduler.canScheduleExactAlarms(context) }
    var medName by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var hour by remember { mutableIntStateOf(8) }
    var minute by remember { mutableIntStateOf(0) }
    var showTimeWheel by remember { mutableStateOf(false) }

    var scheduleType by remember { mutableStateOf(MedicationScheduleType.DAILY) }
    val selectedWeekDays = remember { mutableStateListOf(1, 2, 3, 4, 5, 6, 7) }
    var intervalHours by remember { mutableIntStateOf(8) }
    var cycleActiveDays by remember { mutableStateOf("21") }
    var cyclePauseDays by remember { mutableStateOf("7") }

    var editingMed by remember { mutableStateOf<MedicationReminderItem?>(null) }

    val selectedIso = selectedDate.toString()
    val formattedDay = selectedDate.format(DateTimeFormatter.ofPattern("dd/MM"))

    val dueForSelectedDate = remember(selectedDate, medications.toList()) {
        medications.filter { it.isActive && isMedicationScheduledForDate(it, selectedDate) }
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TodaySoftBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clickable { ReminderScheduler.openExactAlarmSettings(context) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = TodayAmber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ativar permissão de alarmes exatos",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = "Toque para garantir que os alertas toquem no minuto certo",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TodayAmber)
                    }
                }
            }

            OutlinedTextField(
                value = medName,
                onValueChange = { medName = it },
                placeholder = { Text("Nome da medicação ou vitamina...", fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    placeholder = { Text("Dose (ex: 1 comp)", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { showTimeWheel = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MedTeal, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = String.format("%02d:%02d", hour, minute),
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Frequência / Ciclo:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
            Row(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MedicationScheduleType.entries.forEach { type ->
                    FilterChip(
                        selected = scheduleType == type,
                        onClick = { scheduleType = type },
                        label = { Text(type.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MedSoftBg,
                            selectedLabelColor = MedTeal
                        )
                    )
                }
            }

            when (scheduleType) {
                MedicationScheduleType.WEEKDAYS -> {
                    Row(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        DAY_LABELS_SHORT.forEach { (dayNum, dayLabel) ->
                            val isSel = selectedWeekDays.contains(dayNum)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (isSel && selectedWeekDays.size > 1) selectedWeekDays.remove(dayNum)
                                    else if (!isSel) selectedWeekDays.add(dayNum)
                                },
                                label = { Text(dayLabel, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MedTeal,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                MedicationScheduleType.INTERVAL_HOURS -> {
                    Row(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Intervalo:", fontSize = 11.sp, color = TextMuted)
                        listOf(4, 6, 8, 12, 24).forEach { hStep ->
                            FilterChip(
                                selected = intervalHours == hStep,
                                onClick = { intervalHours = hStep },
                                label = { Text("A cada ${hStep}h", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MedSoftBg,
                                    selectedLabelColor = MedTeal
                                )
                            )
                        }
                    }
                }

                MedicationScheduleType.CYCLE_21_7 -> {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = cycleActiveDays,
                            onValueChange = { cycleActiveDays = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Dias ativos", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cyclePauseDays,
                            onValueChange = { cyclePauseDays = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Dias pausa", fontSize = 11.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                MedicationScheduleType.DAILY -> Unit
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (medName.isNotBlank()) {
                        val activeDaysInt = cycleActiveDays.toIntOrNull()?.coerceIn(1, 180) ?: 21
                        val pauseDaysInt = cyclePauseDays.toIntOrNull()?.coerceIn(0, 60) ?: 7
                        val item = MedicationReminderItem(
                            name = medName.trim(),
                            dosageOrNote = dosage.trim(),
                            hour = hour,
                            minute = minute,
                            isActive = true,
                            scheduleTypeCode = scheduleType.code,
                            selectedDaysOfWeek = selectedWeekDays.toList().sorted(),
                            intervalHours = intervalHours,
                            cycleActiveDays = activeDaysInt,
                            cyclePauseDays = pauseDaysInt,
                            startDateIso = selectedDate.toString()
                        )
                        medications.add(0, item)
                        onSave()
                        ReminderScheduler.scheduleMedication(context = context, med = item)
                        medName = ""
                        dosage = ""
                        scheduleType = MedicationScheduleType.DAILY
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = MedTeal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salvar & Ativar Alarme", fontWeight = FontWeight.SemiBold)
            }

            if (dueForSelectedDate.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = SandBeige)
                Text(
                    text = "Previstas para $formattedDay (${dueForSelectedDate.count { isMedicationFullyTakenOnDate(it, selectedIso) }}/${dueForSelectedDate.size} completas)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MedTeal
                )
                Spacer(modifier = Modifier.height(6.dp))
                dueForSelectedDate.forEach { med ->
                    val doseTimes = getMedicationDailyDoseTimes(med)
                    val isComplete = isMedicationFullyTakenOnDate(med, selectedIso)

                    if (doseTimes.size <= 1) {
                        val singleTime = doseTimes.firstOrNull() ?: String.format("%02d:%02d", med.hour, med.minute)
                        val doseKey = getMedicationDoseKey(selectedIso, singleTime)
                        val isTaken = med.takenDates.contains(selectedIso) || med.takenDates.contains(doseKey)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isTaken) SageLight else MedSoftBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable {
                                    if (isTaken) {
                                        med.takenDates.remove(selectedIso)
                                        med.takenDates.remove(doseKey)
                                    } else {
                                        med.takenDates.add(doseKey)
                                    }
                                    onSave()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isTaken) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isTaken) SageAccent else MedTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = med.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (isTaken) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (isTaken) TextMuted else TextDark
                                    )
                                    Text(
                                        text = singleTime,
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                                Text(
                                    text = if (isTaken) "Tomado" else "Marcar",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTaken) SageAccent else MedTeal
                                )
                            }
                        }
                    } else {
                        // Controle individual para cada dose/horário no dia
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isComplete) SageLight else MedSoftBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                val takenCount = doseTimes.count { t ->
                                    med.takenDates.contains(getMedicationDoseKey(selectedIso, t))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = med.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextDark
                                    )
                                    Text(
                                        text = "$takenCount/${doseTimes.size} doses",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isComplete) SageAccent else MedTeal
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    doseTimes.forEach { timeSlot ->
                                        val slotKey = getMedicationDoseKey(selectedIso, timeSlot)
                                        val slotTaken = med.takenDates.contains(slotKey)
                                        FilterChip(
                                            selected = slotTaken,
                                            onClick = {
                                                if (slotTaken) med.takenDates.remove(slotKey)
                                                else med.takenDates.add(slotKey)
                                                onSave()
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (slotTaken) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            label = { Text(timeSlot, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = SageAccent,
                                                selectedLabelColor = Color.White,
                                                selectedLeadingIconColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = SandBeige)
            Text("Todas as Medicações & Alarmes", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextDark)
            Spacer(modifier = Modifier.height(8.dp))

            if (medications.isEmpty()) {
                Text("Nenhuma medicação configurada.", fontSize = 13.sp, color = TextMuted)
            } else {
                medications.forEachIndexed { idx, med ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BgCream,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatMedicationDailyTimes(med),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (med.isActive) MedTeal else TextMuted
                                )
                                Text(med.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = TextDark)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MedSoftBg,
                                    modifier = Modifier.padding(top = 3.dp)
                                ) {
                                    Text(
                                        text = formatMedicationScheduleSummary(med),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MedTeal,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (med.dosageOrNote.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(med.dosageOrNote, fontSize = 12.sp, color = TextMuted)
                                }
                            }
                            Switch(
                                checked = med.isActive,
                                onCheckedChange = { active ->
                                    val updated = med.copy(isActive = active)
                                    medications[idx] = updated
                                    onSave()
                                    if (active) {
                                        ReminderScheduler.scheduleMedication(context = context, med = updated)
                                    } else {
                                        ReminderScheduler.cancelReminder(context, updated.id)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = MedTeal)
                            )
                            IconButton(onClick = { editingMed = med }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                ReminderScheduler.cancelReminder(context, med.id)
                                medications.removeAt(idx)
                                onSave()
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Excluir", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    editingMed?.let { targetMed ->
        var editName by remember { mutableStateOf(targetMed.name) }
        var editDose by remember { mutableStateOf(targetMed.dosageOrNote) }
        var editHour by remember { mutableIntStateOf(targetMed.hour) }
        var editMinute by remember { mutableIntStateOf(targetMed.minute) }
        var editType by remember { mutableStateOf(MedicationScheduleType.fromCode(targetMed.scheduleTypeCode)) }
        val editDays = remember {
            mutableStateListOf<Int>().apply {
                addAll(targetMed.selectedDaysOfWeek.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) })
            }
        }
        var editInterval by remember { mutableIntStateOf(targetMed.intervalHours) }
        var editCycleActive by remember { mutableStateOf(targetMed.cycleActiveDays.toString()) }
        var editCyclePause by remember { mutableStateOf(targetMed.cyclePauseDays.toString()) }
        var showEditTime by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingMed = null },
            containerColor = CardWhite,
            title = { Text("Editar Medicação", fontWeight = FontWeight.Bold, color = TextDark) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nome") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editDose,
                        onValueChange = { editDose = it },
                        label = { Text("Dose ou observação") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showEditTime = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MedTeal)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Horário inicial: ${String.format("%02d:%02d", editHour, editMinute)}", color = TextDark)
                    }

                    Text("Frequência:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MedicationScheduleType.entries.forEach { t ->
                            FilterChip(
                                selected = editType == t,
                                onClick = { editType = t },
                                label = { Text(t.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MedSoftBg,
                                    selectedLabelColor = MedTeal
                                )
                            )
                        }
                    }

                    when (editType) {
                        MedicationScheduleType.WEEKDAYS -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                DAY_LABELS_SHORT.forEach { (dNum, dLabel) ->
                                    val isSel = editDays.contains(dNum)
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            if (isSel && editDays.size > 1) editDays.remove(dNum)
                                            else if (!isSel) editDays.add(dNum)
                                        },
                                        label = { Text(dLabel, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MedTeal,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                        MedicationScheduleType.INTERVAL_HOURS -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(4, 6, 8, 12, 24).forEach { hStep ->
                                    FilterChip(
                                        selected = editInterval == hStep,
                                        onClick = { editInterval = hStep },
                                        label = { Text("${hStep}h", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MedSoftBg,
                                            selectedLabelColor = MedTeal
                                        )
                                    )
                                }
                            }
                        }
                        MedicationScheduleType.CYCLE_21_7 -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editCycleActive,
                                    onValueChange = { editCycleActive = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text("Dias ativos", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editCyclePause,
                                    onValueChange = { editCyclePause = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text("Dias pausa", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        MedicationScheduleType.DAILY -> Unit
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            val idx = medications.indexOfFirst { it.id == targetMed.id }
                            if (idx >= 0) {
                                val updated = targetMed.copy(
                                    name = editName.trim(),
                                    dosageOrNote = editDose.trim(),
                                    hour = editHour,
                                    minute = editMinute,
                                    scheduleTypeCode = editType.code,
                                    selectedDaysOfWeek = editDays.toList().sorted(),
                                    intervalHours = editInterval,
                                    cycleActiveDays = editCycleActive.toIntOrNull()?.coerceIn(1, 180) ?: 21,
                                    cyclePauseDays = editCyclePause.toIntOrNull()?.coerceIn(0, 60) ?: 7
                                )
                                medications[idx] = updated
                                onSave()
                                if (updated.isActive) {
                                    ReminderScheduler.scheduleMedication(context = context, med = updated)
                                }
                            }
                            editingMed = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MedTeal)
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMed = null }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )

        if (showEditTime) {
            WheelTimePickerDialog(
                initialHour = editHour,
                initialMinute = editMinute,
                onDismiss = { showEditTime = false },
                onConfirm = { h, m ->
                    editHour = h
                    editMinute = m
                    showEditTime = false
                }
            )
        }
    }

    if (showTimeWheel) {
        WheelTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimeWheel = false },
            onConfirm = { h, m ->
                hour = h
                minute = m
                showTimeWheel = false
            }
        )
    }
}

// ==================== CHECK ITEM ROW COM SUBTAREFAS E SETAS DE ORDEM ====================
@Composable
fun CheckItemRow(
    item: CheckItem,
    accentColor: Color,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onToggle: () -> Unit,
    onUpdateSubtasks: ((List<SubTaskItem>) -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    var expanded by remember(item.id) { mutableStateOf(item.subtasks.isNotEmpty()) }
    var newSubtaskText by remember(item.id) { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BgCream)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (item.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (item.isDone) SageAccent else accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = onEdit != null) { onEdit?.invoke() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.priority > 0) {
                        Text(
                            text = if (item.priority == 2) "🔥 " else "⚡ ",
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = item.text,
                        fontSize = 14.sp,
                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (item.isDone) TextMuted else TextDark,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.tag.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = accentColor.copy(alpha = 0.14f)) {
                            Text(
                                text = item.tag,
                                fontSize = 10.sp,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (item.reminderTime.isNotEmpty()) {
                        Text("⏰ ${item.reminderTime}", fontSize = 11.sp, color = accentColor, fontWeight = FontWeight.Medium)
                    }
                    if (item.recurrenceCode.isNotEmpty()) {
                        Text("🔁 ${TaskRecurrence.fromCode(item.recurrenceCode).label}", fontSize = 10.sp, color = TextMuted)
                    }
                    if (item.subtasks.isNotEmpty()) {
                        val doneSubs = item.subtasks.count { it.isDone }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SageLight,
                            modifier = Modifier.clickable { expanded = !expanded }
                        ) {
                            Text(
                                text = "✓ $doneSubs/${item.subtasks.size}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SageAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            if (canMoveUp && onMoveUp != null) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Subir", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
            if (canMoveDown && onMoveDown != null) {
                IconButton(onClick = onMoveDown, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Descer", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }

            if (onUpdateSubtasks != null) {
                IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.Checklist,
                        contentDescription = "Subtarefas",
                        tint = if (item.subtasks.isNotEmpty()) SageAccent else TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            if (onEdit != null) {
                IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar", tint = TextMuted, modifier = Modifier.size(15.dp))
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(16.dp))
            }
        }

        if (expanded && onUpdateSubtasks != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 28.dp, end = 6.dp, bottom = 6.dp, top = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item.subtasks.forEachIndexed { sIdx, sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardWhite)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val updatedList = item.subtasks.toMutableList()
                                updatedList[sIdx] = sub.copy(isDone = !sub.isDone)
                                onUpdateSubtasks(updatedList)
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = if (sub.isDone) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (sub.isDone) SageAccent else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = sub.text,
                            fontSize = 12.sp,
                            textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (sub.isDone) TextMuted else TextDark,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val updatedList = item.subtasks.toMutableList()
                                updatedList.removeAt(sIdx)
                                onUpdateSubtasks(updatedList)
                            },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remover etapa", tint = TextMuted, modifier = Modifier.size(13.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubtaskText,
                        onValueChange = { newSubtaskText = it },
                        placeholder = { Text("Adicionar etapa / subtarefa...", fontSize = 11.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (newSubtaskText.isNotBlank()) {
                                val updatedList = item.subtasks + SubTaskItem(text = newSubtaskText.trim())
                                onUpdateSubtasks(updatedList)
                                newSubtaskText = ""
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Adicionar etapa", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ==================== SELETOR DE HORÁRIO ROLÁVEL (WHEEL PICKER) ====================
@Composable
fun WheelTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var selectedHour by remember { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var selectedMinute by remember { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var manualMode by remember { mutableStateOf(false) }
    var manualHourText by remember { mutableStateOf(String.format("%02d", selectedHour)) }
    var manualMinuteText by remember { mutableStateOf(String.format("%02d", selectedMinute)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Selecionar Horário", fontWeight = FontWeight.Bold, color = TextDark)
                IconButton(onClick = {
                    manualHourText = String.format("%02d", selectedHour)
                    manualMinuteText = String.format("%02d", selectedMinute)
                    manualMode = !manualMode
                }) {
                    Icon(
                        imageVector = if (manualMode) Icons.Rounded.Dialpad else Icons.Rounded.Keyboard,
                        contentDescription = "Alternar modo de entrada",
                        tint = RosePrimary
                    )
                }
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (manualMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        OutlinedTextField(
                            value = manualHourText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(2)
                                manualHourText = digits
                                digits.toIntOrNull()?.let { selectedHour = it.coerceIn(0, 23) }
                            },
                            label = { Text("Hora") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(86.dp),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Text(
                            text = " : ",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        OutlinedTextField(
                            value = manualMinuteText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(2)
                                manualMinuteText = digits
                                digits.toIntOrNull()?.let { selectedMinute = it.coerceIn(0, 59) }
                            },
                            label = { Text("Min") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(86.dp),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                } else {
                    Text(
                        text = String.format("%02d:%02d", selectedHour, selectedMinute),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = RosePrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Hora", fontSize = 11.sp, color = TextMuted)
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(
                                modifier = Modifier
                                    .height(150.dp)
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCream)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                (0..23).forEach { h ->
                                    val isSel = h == selectedHour
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSel) RoseLight else Color.Transparent)
                                            .clickable { selectedHour = h }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = String.format("%02d", h),
                                            fontSize = if (isSel) 18.sp else 14.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) RosePrimary else TextDark
                                        )
                                    }
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Minuto", fontSize = 11.sp, color = TextMuted)
                            Spacer(modifier = Modifier.height(4.dp))
                            Column(
                                modifier = Modifier
                                    .height(150.dp)
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCream)
                                    .verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                (0..59).forEach { m ->
                                    val isSel = m == selectedMinute
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isSel) RoseLight else Color.Transparent)
                                            .clickable { selectedMinute = m }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = String.format("%02d", m),
                                            fontSize = if (isSel) 18.sp else 14.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSel) RosePrimary else TextDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedHour.coerceIn(0, 23), selectedMinute.coerceIn(0, 59)) },
                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
            ) {
                Text("Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}
