package com.example.plannerdigital

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// ==================== VISÃO ANUAL ====================
@Composable
fun AnnualView(
    selectedYear: Int,
    onYearChange: (Int) -> Unit,
    onMonthSelected: (Month) -> Unit,
    storage: PlannerStorage,
    syncVersion: Int = 0,
    periodDays: List<String>,
    autoCycleLength: Int,
    isCycleCalculatedFromHistory: Boolean
) {
    val year = selectedYear.coerceIn(1970, 2100)
    val localePt = remember { Locale("pt", "BR") }
    val now = remember(year) { LocalDate.now() }

    val annualGoalsKey = "annual_goals_$year"
    val annualGoals = remember(year, syncVersion) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    annualGoalsKey,
                    listOf(
                        CheckItem(text = "Manter rotina consistente de exercícios", tag = "Saúde & Bem-Estar"),
                        CheckItem(text = "Organizar projetos da casa", tag = "Casa")
                    )
                )
            )
        }
    }
    val lifeAreas = listOf("Pessoal", "Saúde & Bem-Estar", "Casa", "Trabalho", "Finanças")
    var newGoalText by remember { mutableStateOf("") }
    var selectedLifeArea by remember { mutableStateOf(lifeAreas.first()) }
    var filterLifeArea by remember { mutableStateOf("Todas") }

    val memories = remember(year, syncVersion) {
        mutableStateListOf<MonthlyMemoryItem>().apply {
            addAll(storage.loadMemories(year))
        }
    }
    var editingMemoryMonth by remember { mutableStateOf<Month?>(null) }
    var editingMemoryText by remember { mutableStateOf("") }

    editingMemoryMonth?.let { m ->
        val mName = m.getDisplayName(TextStyle.FULL, localePt).replaceFirstChar { it.uppercase() }
        AlertDialog(
            onDismissRequest = { editingMemoryMonth = null },
            containerColor = CardWhite,
            title = {
                Text(
                    text = "Destaque de $mName $year",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextDark
                )
            },
            text = {
                OutlinedTextField(
                    value = editingMemoryText,
                    onValueChange = { editingMemoryText = it },
                    placeholder = { Text("Melhor momento, conquista ou lembrança...", fontSize = 13.sp) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RosePrimary,
                        unfocusedBorderColor = SandBeige
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        memories.removeAll { it.monthValue == m.value }
                        if (editingMemoryText.isNotBlank()) {
                            memories.add(MonthlyMemoryItem(m.value, editingMemoryText.trim()))
                        }
                        storage.saveMemories(year, memories)
                        editingMemoryMonth = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMemoryMonth = null }) {
                    Text("Cancelar", color = TextMuted)
                }
            }
        )
    }

    val periodSnapshot = periodDays.toList()
    val parsedYearPeriodDates = remember(periodSnapshot, year) {
        periodSnapshot
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .filter { it.year == year }
            .distinct()
            .sorted()
    }
    val cycleStartsInYear = remember(parsedYearPeriodDates) {
        parsedYearPeriodDates.filter { d -> !parsedYearPeriodDates.contains(d.minusDays(1)) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onYearChange(year - 1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Ano anterior", tint = RosePrimary)
                    }
                    Text(
                        text = "Calendário Anual • $year",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    IconButton(onClick = { onYearChange(year + 1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo ano", tint = RosePrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val monthRows = Month.entries.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    monthRows.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEach { month ->
                                val ym = YearMonth.of(year, month)
                                val isCurrentMonth = month == now.month && year == now.year
                                val monthLabel = month.getDisplayName(TextStyle.FULL, localePt)
                                    .replaceFirstChar { it.uppercase() }
                                val taskCount = remember(year, month, syncVersion) {
                                    storage.countTasksInMonth(ym)
                                }
                                val hasMemory = memories.any { it.monthValue == month.value }

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(94.dp)
                                        .clickable { onMonthSelected(month) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isCurrentMonth) TodaySoftBg else BgCream
                                    ),
                                    border = BorderStroke(1.dp, if (isCurrentMonth) TodayAmber else SandBeige)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%02d", month.value),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCurrentMonth) TodayAmber else RosePrimary
                                            )
                                            if (hasMemory) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = null,
                                                    tint = GoldWarm,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = monthLabel,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (taskCount > 0) "$taskCount tarefas" else "${ym.lengthOfMonth()} dias",
                                            fontSize = 10.sp,
                                            color = if (taskCount > 0) TaskDotBlue else TextMuted,
                                            fontWeight = if (taskCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PeriodSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Saúde & Ciclos em $year",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = if (isCycleCalculatedFromHistory) {
                                "Duração média calculada automaticamente pelos seus registros"
                            } else {
                                "Marque 2 ou mais ciclos para cálculo automático da média"
                            },
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMiniBox(
                        modifier = Modifier.weight(1f),
                        value = "${cycleStartsInYear.size}",
                        label = "Ciclos no ano",
                        bgColor = PeriodSoftBg,
                        accentColor = PeriodCoral
                    )
                    StatMiniBox(
                        modifier = Modifier.weight(1f),
                        value = "$autoCycleLength d",
                        label = if (isCycleCalculatedFromHistory) "Média auto" else "Padrão",
                        bgColor = TodaySoftBg,
                        accentColor = TodayAmber
                    )
                    StatMiniBox(
                        modifier = Modifier.weight(1f),
                        value = "${parsedYearPeriodDates.size} d",
                        label = "Dias marcados",
                        bgColor = FertileSoftBg,
                        accentColor = FertileSage
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Metas Anuais por Área da Vida",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newGoalText,
                        onValueChange = { newGoalText = it },
                        placeholder = { Text("Nova meta para $year...", fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgCream,
                            unfocusedContainerColor = BgCream,
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            if (newGoalText.isNotBlank()) {
                                annualGoals.add(0, CheckItem(text = newGoalText.trim(), tag = selectedLifeArea))
                                newGoalText = ""
                                storage.saveCheckList(annualGoalsKey, annualGoals)
                            }
                        },
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Adicionar meta", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lifeAreas.forEach { area ->
                        val isSelected = selectedLifeArea == area
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) RosePrimary else BgCream)
                                .clickable { selectedLifeArea = area }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = area,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else TextDark
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (listOf("Todas") + lifeAreas).forEach { area ->
                        FilterChip(
                            selected = filterLifeArea == area,
                            onClick = { filterLifeArea = area },
                            label = { Text(area, fontSize = 11.sp) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val visibleGoals = if (filterLifeArea == "Todas") annualGoals.toList()
                else annualGoals.filter { it.tag == filterLifeArea }

                visibleGoals.forEach { goal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = goal.isDone,
                            onCheckedChange = { checked ->
                                val idx = annualGoals.indexOfFirst { it.id == goal.id }
                                if (idx >= 0) {
                                    annualGoals[idx] = goal.copy(isDone = checked)
                                    storage.saveCheckList(annualGoalsKey, annualGoals)
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = RosePrimary)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = goal.text,
                                fontSize = 13.sp,
                                color = if (goal.isDone) TextMuted else TextDark,
                                textDecoration = if (goal.isDone) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                text = goal.tag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                        }
                        IconButton(
                            onClick = {
                                annualGoals.removeAll { it.id == goal.id }
                                storage.saveCheckList(annualGoalsKey, annualGoals)
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GoldWarm, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Memórias & Destaques de $year",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Toque em um mês para registrar seu melhor momento",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Month.entries.forEach { month ->
                    val mLabel = month.getDisplayName(TextStyle.FULL, localePt)
                        .replaceFirstChar { it.uppercase() }
                    val savedHighlight = memories.find { it.monthValue == month.value }?.highlight.orEmpty()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (savedHighlight.isNotEmpty()) RoseLight.copy(alpha = 0.55f) else BgCream)
                            .clickable {
                                editingMemoryMonth = month
                                editingMemoryText = savedHighlight
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = mLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RosePrimary,
                            modifier = Modifier.width(86.dp)
                        )
                        Text(
                            text = savedHighlight.ifEmpty { "Adicionar destaque do mês..." },
                            fontSize = 12.sp,
                            color = if (savedHighlight.isNotEmpty()) TextDark else TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Editar",
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatMiniBox(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    bgColor: Color,
    accentColor: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = TextDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ==================== VISÃO MENSAL ====================
@Composable
fun MonthlyView(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDayInDailyView: (LocalDate) -> Unit,
    storage: PlannerStorage,
    syncVersion: Int = 0,
    onDailyDataChanged: () -> Unit = {},
    habits: List<HabitItem>,
    moodEntries: List<MoodEntry>,
    periodDays: List<String>,
    cycleDayLogs: MutableMap<String, CycleDayLog>,
    autoCycleLength: Int,
    isCycleCalculatedFromHistory: Boolean,
    onSetPeriodDay: (LocalDate, Boolean) -> Unit,
    onSaveCycleLogs: () -> Unit
) {
    val context = LocalContext.current
    val localePt = remember { Locale("pt", "BR") }
    val today = remember(selectedDate) { LocalDate.now() }
    val currentMonth = YearMonth.from(selectedDate)
    val monthPrefix = currentMonth.toString()

    var dayModalDate by remember { mutableStateOf<LocalDate?>(null) }

    val goalsKey = "monthly_goals_$monthPrefix"
    val monthlyGoals = remember(monthPrefix, syncVersion) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    goalsKey,
                    listOf(
                        CheckItem(text = "Manter constância nos hábitos diários"),
                        CheckItem(text = "Organizar finanças e contas fixas do mês")
                    )
                )
            )
        }
    }
    var newMonthlyGoal by remember { mutableStateOf("") }

    val billsKey = "monthly_bills_$monthPrefix"
    val monthlyBills = remember(monthPrefix, syncVersion) {
        mutableStateListOf<FixedBillItem>().apply {
            addAll(storage.loadBills(billsKey, emptyList()))
        }
    }
    var newBillTitle by remember { mutableStateOf("") }
    var newBillAmount by remember { mutableStateOf("") }
    var newBillDueDay by remember { mutableStateOf("") }

    val periodSnapshot = periodDays.toList()
    val parsedPeriodDates = remember(periodSnapshot) {
        periodSnapshot
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .distinct()
            .sorted()
    }
    val cycleStarts = remember(parsedPeriodDates) {
        parsedPeriodDates.filter { d -> !parsedPeriodDates.contains(d.minusDays(1)) }
    }
    val lastCycleStart = cycleStarts.lastOrNull()
    val nextPeriodStart = lastCycleStart?.plusDays(autoCycleLength.toLong())

    val (predictedPeriodDates, predictedFertileDates) = remember(lastCycleStart, autoCycleLength) {
        if (lastCycleStart == null) {
            emptySet<LocalDate>() to emptySet<LocalDate>()
        } else {
            val pDates = mutableSetOf<LocalDate>()
            val fDates = mutableSetOf<LocalDate>()
            for (cycleIdx in 1..6) {
                val projStart = lastCycleStart.plusDays(autoCycleLength.toLong() * cycleIdx)
                for (i in 0..4) {
                    pDates.add(projStart.plusDays(i.toLong()))
                }
                val ovulation = projStart.minusDays(14)
                for (i in -4..1) {
                    fDates.add(ovulation.plusDays(i.toLong()))
                }
            }
            pDates to fDates
        }
    }

    val monthName = currentMonth.month.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }

    dayModalDate?.let { modalDate ->
        DaySummaryPopupDialog(
            date = modalDate,
            storage = storage,
            onDailyDataChanged = onDailyDataChanged,
            habits = habits,
            moodEntries = moodEntries,
            isPeriod = periodDays.contains(modalDate.toString()),
            existingCycleLog = cycleDayLogs[modalDate.toString()],
            cycleDayNumber = calculateCycleDayForDate(modalDate, periodSnapshot, autoCycleLength),
            onSaveCycleDetail = { updatedLog, isMenstruating ->
                val iso = modalDate.toString()
                if (updatedLog.hasAnyDetail()) {
                    cycleDayLogs[iso] = updatedLog
                } else {
                    cycleDayLogs.remove(iso)
                }
                onSaveCycleLogs()
                onSetPeriodDay(modalDate, isMenstruating)
            },
            onDismiss = { dayModalDate = null },
            onOpenInDaily = {
                dayModalDate = null
                onOpenDayInDailyView(modalDate)
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSelectDate(selectedDate.minusMonths(1)) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mês anterior", tint = RosePrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$monthName ${currentMonth.year}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Toque em qualquer dia para ver ou editar detalhes",
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                PlannerPdfExporter.exportAndShareMonthlyReport(
                                    context = context,
                                    yearMonth = currentMonth,
                                    storage = storage,
                                    habits = habits,
                                    moodEntries = moodEntries,
                                    periodDays = periodSnapshot,
                                    cycleDayLogs = cycleDayLogs,
                                    autoCycleLength = autoCycleLength
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Exportar PDF do mês",
                                tint = RosePrimary
                            )
                        }
                        IconButton(onClick = { onSelectDate(selectedDate.plusMonths(1)) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo mês", tint = RosePrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom").forEach { d ->
                        Text(
                            text = d,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val firstDayOfMonth = currentMonth.atDay(1)
                val leadingBlanks = firstDayOfMonth.dayOfWeek.value - 1
                val totalDays = currentMonth.lengthOfMonth()
                val cells = buildList<LocalDate?> {
                    repeat(leadingBlanks) { add(null) }
                    for (day in 1..totalDays) {
                        add(currentMonth.atDay(day))
                    }
                    while (size % 7 != 0) add(null)
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    cells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Box(modifier = Modifier.weight(1f).height(46.dp))
                                } else {
                                    val iso = date.toString()
                                    val isToday = date == today
                                    val isSelected = date == selectedDate
                                    val isPeriod = periodSnapshot.contains(iso)
                                    val isPredPeriod = !isPeriod && predictedPeriodDates.contains(date)
                                    val isPredFertile = !isPeriod && !isPredPeriod && predictedFertileDates.contains(date)
                                    val hasCycleDetails = cycleDayLogs[iso]?.hasAnyDetail() == true
                                    val hasTasks = remember(date, syncVersion) { storage.hasDailyTasksForDate(date) }
                                    val hasHabits = habits.any { it.completedDates.contains(iso) }
                                    val hasMood = moodEntries.any { it.isoDate == iso }

                                    val cellBg = when {
                                        isPeriod -> PeriodSoftBg
                                        isToday -> TodaySoftBg
                                        isPredFertile -> FertileSoftBg
                                        isPredPeriod -> PeriodSoftBg.copy(alpha = 0.45f)
                                        isSelected -> RoseLight
                                        else -> BgCream
                                    }

                                    val cellBorderColor = when {
                                        isSelected -> RosePrimary
                                        isToday -> TodayAmber
                                        isPeriod -> PeriodCoral
                                        isPredPeriod -> PeriodCoral.copy(alpha = 0.55f)
                                        isPredFertile -> FertileSage.copy(alpha = 0.45f)
                                        else -> Color.Transparent
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(cellBg)
                                            .then(
                                                if (cellBorderColor != Color.Transparent) {
                                                    Modifier.border(1.3.dp, cellBorderColor, RoundedCornerShape(12.dp))
                                                } else Modifier
                                            )
                                            .clickable {
                                                onSelectDate(date)
                                                dayModalDate = date
                                            }
                                            .padding(vertical = 4.dp, horizontal = 2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxHeight()
                                        ) {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                fontSize = 13.sp,
                                                fontWeight = if (isToday || isSelected || isPeriod) FontWeight.Bold else FontWeight.Medium,
                                                color = when {
                                                    isPeriod -> PeriodCoral
                                                    isToday -> TodayAmber
                                                    isPredFertile -> FertileSage
                                                    else -> TextDark
                                                }
                                            )

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (hasTasks) {
                                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(TaskDotBlue))
                                                }
                                                if (hasHabits) {
                                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(HabitDotGreen))
                                                }
                                                if (hasMood) {
                                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(MoodDotViolet))
                                                }
                                                if (hasCycleDetails && !isPeriod) {
                                                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(CycleLogPink))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LegendChip(bgColor = TodaySoftBg, borderColor = TodayAmber, label = "Hoje")
                        LegendChip(bgColor = PeriodSoftBg, borderColor = PeriodCoral, label = "Menstruação")
                        LegendChip(bgColor = PeriodSoftBg.copy(alpha = 0.45f), borderColor = PeriodCoral.copy(alpha = 0.6f), label = "Prev. Ciclo")
                        LegendChip(bgColor = FertileSoftBg, borderColor = FertileSage, label = "Período Fértil")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LegendDot(dotColor = TaskDotBlue, label = "Tarefas")
                        LegendDot(dotColor = HabitDotGreen, label = "Hábitos")
                        LegendDot(dotColor = MoodDotViolet, label = "Diário")
                        LegendDot(dotColor = CycleLogPink, label = "Sintomas/Muco")
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(PeriodSoftBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Previsão do Ciclo Menstrual",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = if (isCycleCalculatedFromHistory) {
                                "Média automática: $autoCycleLength dias (calculada pelo histórico)"
                            } else {
                                "Ciclo base: $autoCycleLength dias (calcula automaticamente após 2 ciclos)"
                            },
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (lastCycleStart == null || nextPeriodStart == null) {
                    Text(
                        text = "Toque em qualquer dia do calendário acima para registrar menstruação, fluxo, muco cervical e sintomas de TPM.",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                } else {
                    val fmt = DateTimeFormatter.ofPattern("dd/MM")
                    val ovulationEst = nextPeriodStart.minusDays(14)
                    val fertileStart = ovulationEst.minusDays(4)
                    val fertileEnd = ovulationEst.plusDays(1)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniBox(
                            modifier = Modifier.weight(1f),
                            value = nextPeriodStart.format(fmt),
                            label = "Próx. Ciclo",
                            bgColor = PeriodSoftBg,
                            accentColor = PeriodCoral
                        )
                        StatMiniBox(
                            modifier = Modifier.weight(1f),
                            value = "${fertileStart.format(fmt)}-${fertileEnd.format(fmt)}",
                            label = "Janela Fértil",
                            bgColor = FertileSoftBg,
                            accentColor = FertileSage
                        )
                        StatMiniBox(
                            modifier = Modifier.weight(1f),
                            value = ovulationEst.format(fmt),
                            label = "Ovulação Est.",
                            bgColor = TodaySoftBg,
                            accentColor = TodayAmber
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Metas & Focos de $monthName",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMonthlyGoal,
                        onValueChange = { newMonthlyGoal = it },
                        placeholder = { Text("Adicionar meta mensal...", fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgCream,
                            unfocusedContainerColor = BgCream,
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            if (newMonthlyGoal.isNotBlank()) {
                                monthlyGoals.add(0, CheckItem(text = newMonthlyGoal.trim()))
                                newMonthlyGoal = ""
                                storage.saveCheckList(goalsKey, monthlyGoals)
                            }
                        },
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                monthlyGoals.forEach { goal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = goal.isDone,
                            onCheckedChange = { checked ->
                                val idx = monthlyGoals.indexOfFirst { it.id == goal.id }
                                if (idx >= 0) {
                                    monthlyGoals[idx] = goal.copy(isDone = checked)
                                    storage.saveCheckList(goalsKey, monthlyGoals)
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = RosePrimary)
                        )
                        Text(
                            text = goal.text,
                            fontSize = 13.sp,
                            color = if (goal.isDone) TextMuted else TextDark,
                            textDecoration = if (goal.isDone) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                monthlyGoals.removeAll { it.id == goal.id }
                                storage.saveCheckList(goalsKey, monthlyGoals)
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val totalAmount = monthlyBills.sumOf { it.amount }
                val paidAmount = monthlyBills.filter { it.isPaid }.sumOf { it.amount }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = GoldWarm, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Contas Fixas do Mês",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                    Text(
                        text = "R$ ${String.format(localePt, "%.2f", paidAmount)} / ${String.format(localePt, "%.2f", totalAmount)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GoldWarm
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newBillTitle,
                        onValueChange = { newBillTitle = it },
                        placeholder = { Text("Conta...", fontSize = 12.sp) },
                        modifier = Modifier.weight(1.4f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = newBillAmount,
                        onValueChange = { newBillAmount = it },
                        placeholder = { Text("Valor", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.9f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = newBillDueDay,
                        onValueChange = { raw ->
                            val digits = raw.filter { c -> c.isDigit() }.take(2)
                            val num = digits.toIntOrNull()
                            newBillDueDay = when {
                                digits.isEmpty() -> ""
                                num == null -> ""
                                num > 31 -> "31"
                                else -> digits
                            }
                        },
                        placeholder = { Text("Dia", fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(62.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    FilledIconButton(
                        onClick = {
                            if (newBillTitle.isNotBlank()) {
                                val parsedVal = newBillAmount.replace(",", ".").toDoubleOrNull() ?: 0.0
                                val validDay = newBillDueDay.toIntOrNull()?.coerceIn(1, 31)?.toString().orEmpty()
                                monthlyBills.add(
                                    FixedBillItem(
                                        title = newBillTitle.trim(),
                                        amount = parsedVal,
                                        dueDay = validDay
                                    )
                                )
                                newBillTitle = ""
                                newBillAmount = ""
                                newBillDueDay = ""
                                storage.saveBills(billsKey, monthlyBills)
                            }
                        },
                        modifier = Modifier.size(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = GoldWarm)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Adicionar conta", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                monthlyBills.forEach { bill ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (bill.isPaid) SageLight.copy(alpha = 0.6f) else BgCream)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = bill.isPaid,
                            onCheckedChange = { paid ->
                                val idx = monthlyBills.indexOfFirst { it.id == bill.id }
                                if (idx >= 0) {
                                    monthlyBills[idx] = bill.copy(isPaid = paid)
                                    storage.saveBills(billsKey, monthlyBills)
                                }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = SageAccent)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bill.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (bill.isPaid) TextMuted else TextDark,
                                textDecoration = if (bill.isPaid) TextDecoration.LineThrough else TextDecoration.None
                            )
                            if (bill.dueDay.isNotEmpty()) {
                                Text("Vence dia ${bill.dueDay}", fontSize = 10.sp, color = TextMuted)
                            }
                        }
                        if (bill.amount > 0.0) {
                            Text(
                                text = "R$ ${String.format(localePt, "%.2f", bill.amount)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (bill.isPaid) SageAccent else TextDark
                            )
                        }
                        IconButton(
                            onClick = {
                                monthlyBills.removeAll { it.id == bill.id }
                                storage.saveBills(billsKey, monthlyBills)
                            },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(bgColor: Color, borderColor: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(3.dp))
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LegendDot(dotColor: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Medium)
    }
}

// ==================== POPUP DETALHADO DO DIA (MENSAL) ====================
@Composable
fun DaySummaryPopupDialog(
    date: LocalDate,
    storage: PlannerStorage,
    onDailyDataChanged: () -> Unit,
    habits: List<HabitItem>,
    moodEntries: List<MoodEntry>,
    isPeriod: Boolean,
    existingCycleLog: CycleDayLog?,
    cycleDayNumber: Int?,
    onSaveCycleDetail: (CycleDayLog, Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpenInDaily: () -> Unit
) {
    val context = LocalContext.current
    val localePt = remember { Locale("pt", "BR") }
    val iso = date.toString()
    val dayOfWeekLabel = date.dayOfWeek.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }
    val formattedDate = date.format(DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy", localePt))

    val tasksKey = "daily_tasks_$date"
    val dayTasks = remember(date) {
        mutableStateListOf<CheckItem>().apply {
            addAll(storage.getTasksForDateWithRecurrence(date, emptyList()))
        }
    }
    var quickTaskText by remember { mutableStateOf("") }

    val habitsDoneOnDate = habits.filter { it.completedDates.contains(iso) }
    val moodsOnDate = moodEntries.filter { it.isoDate == iso }

    var menstruating by remember(date, isPeriod) { mutableStateOf(isPeriod) }
    var flow by remember(date, existingCycleLog) { mutableStateOf(existingCycleLog?.flowIntensity.orEmpty()) }
    var mucus by remember(date, existingCycleLog) { mutableStateOf(existingCycleLog?.cervicalMucus.orEmpty()) }
    val selectedPms = remember(date, existingCycleLog) {
        mutableStateListOf<String>().apply {
            addAll(existingCycleLog?.pmsSymptoms.orEmpty())
        }
    }
    var hadSex by remember(date, existingCycleLog) { mutableStateOf(existingCycleLog?.hadSex ?: false) }
    var usedCondom by remember(date, existingCycleLog) { mutableStateOf(existingCycleLog?.usedCondom ?: true) }
    var cycleNotes by remember(date, existingCycleLog) { mutableStateOf(existingCycleLog?.notes.orEmpty()) }

    fun persistCycleState() {
        val log = CycleDayLog(
            isoDate = iso,
            flowIntensity = if (menstruating) flow else "",
            cervicalMucus = mucus,
            pmsSymptoms = selectedPms.toList(),
            hadSex = hadSex,
            usedCondom = if (hadSex) usedCondom else null,
            notes = cycleNotes.trim()
        )
        onSaveCycleDetail(log, menstruating)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = dayOfWeekLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                            if (cycleDayNumber != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(shape = RoundedCornerShape(8.dp), color = PeriodSoftBg) {
                                    Text(
                                        text = "Dia $cycleDayNumber do ciclo",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PeriodCoral,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = formattedDate,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                                                    IconButton(
                                    onClick = {
                                        storage.deleteDailyTaskWithRecurrence(task, date)
                                        dayTasks.removeAt(idx)
                                        onDailyDataChanged()
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(15.dp))
                                }

                    }
                }

                HorizontalDivider(color = SandBeige)

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PeriodSoftBg.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, PeriodCoral.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ciclo & Sintomas do Dia", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PeriodCoral)
                            }
                            Switch(
                                checked = menstruating,
                                onCheckedChange = { checked ->
                                    menstruating = checked
                                    if (checked && flow.isEmpty()) flow = "Moderado"
                                    persistCycleState()
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = PeriodCoral)
                            )
                        }

                        if (menstruating) {
                            Text("Intensidade do fluxo:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Leve", "Moderado", "Intenso", "Escape").forEach { option ->
                                    val selected = flow == option
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) PeriodCoral else CardWhite)
                                            .clickable {
                                                flow = option
                                                persistCycleState()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = option,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else PeriodCoral
                                        )
                                    }
                                }
                            }
                        }

                        Text("Muco cervical:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Seco", "Pegajoso", "Cremoso", "Clara de ovo", "Aquoso").forEach { option ->
                                val selected = mucus == option
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) FertileSage else CardWhite)
                                        .clickable {
                                            mucus = if (selected) "" else option
                                            persistCycleState()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = option,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else FertileSage
                                    )
                                }
                            }
                        }

                        Text("Sintomas de TPM:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                        val pmsOptions = listOf("Cólica", "Inchaço", "Sensibilidade", "Dor de cabeça", "Acne", "Fadiga", "Irritabilidade")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pmsOptions.forEach { symptom ->
                                val isSel = selectedPms.contains(symptom)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSel) CycleLogPink else CardWhite)
                                        .clickable {
                                            if (isSel) selectedPms.remove(symptom) else selectedPms.add(symptom)
                                            persistCycleState()
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = symptom,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSel) Color.White else TextDark
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Relação sexual", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextDark)
                            Checkbox(
                                checked = hadSex,
                                onCheckedChange = { checked ->
                                    hadSex = checked
                                    persistCycleState()
                                },
                                colors = CheckboxDefaults.colors(checkedColor = PeriodCoral)
                            )
                        }

                        if (hadSex) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = usedCondom,
                                    onClick = {
                                        usedCondom = true
                                        persistCycleState()
                                    },
                                    label = { Text("Com preservativo", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = !usedCondom,
                                    onClick = {
                                        usedCondom = false
                                        persistCycleState()
                                    },
                                    label = { Text("Sem preservativo", fontSize = 11.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = cycleNotes,
                            onValueChange = {
                                cycleNotes = it
                                persistCycleState()
                            },
                            placeholder = { Text("Observação do ciclo...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                // Seção de Tarefas do Dia com edição rápida
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tarefas do Dia (${dayTasks.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TaskDotBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = quickTaskText,
                            onValueChange = { quickTaskText = it },
                            placeholder = { Text("Adicionar tarefa neste dia...", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        FilledIconButton(
                            onClick = {
                                if (quickTaskText.isNotBlank()) {
                                    dayTasks.add(0, CheckItem(text = quickTaskText.trim()))
                                    quickTaskText = ""
                                    storage.saveCheckList(tasksKey, dayTasks)
                                    onDailyDataChanged()
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                        }
                    }

                    if (dayTasks.isEmpty()) {
                        Text("Nenhuma tarefa registrada para esta data.", fontSize = 12.sp, color = TextMuted)
                    } else {
                        
                                dayTasks.forEachIndexed { idx, task ->
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(BgCream)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                val updated = task.copy(isDone = !task.isDone)
                dayTasks[idx] = updated
                storage.saveCheckList(tasksKey, dayTasks)
                if (updated.isDone) {
                    ReminderScheduler.cancelReminder(context, updated.id)
                }
                onDailyDataChanged()
            },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = if (task.isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (task.isDone) SageAccent else TaskDotBlue,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = task.text,
            fontSize = 12.sp,
            color = if (task.isDone) TextMuted else TextDark,
            textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = {
                storage.deleteDailyTaskWithRecurrence(task, date)
                dayTasks.removeAt(idx)
                onDailyDataChanged()
            },
            modifier = Modifier.size(26.dp)
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(15.dp))
        }
    }
}

                                Text(
                                    text = task.text,
                                    fontSize = 12.sp,
                                    color = if (task.isDone) TextMuted else TextDark,
                                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        ReminderScheduler.cancelReminder(context, task.id)
                                        dayTasks.removeAt(idx)
                                        storage.saveCheckList(tasksKey, dayTasks)
                                        onDailyDataChanged()
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Hábitos Concluídos (${habitsDoneOnDate.size}/${habits.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = HabitDotGreen
                    )
                    if (habitsDoneOnDate.isEmpty()) {
                        Text("Nenhum hábito marcado neste dia.", fontSize = 12.sp, color = TextMuted)
                    } else {
                        habitsDoneOnDate.forEach { h ->
                            Text("• ${h.name}", fontSize = 12.sp, color = TextDark)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Registros do Diário (${moodsOnDate.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MoodDotViolet
                    )
                    if (moodsOnDate.isEmpty()) {
                        Text("Nenhuma anotação no diário neste dia.", fontSize = 12.sp, color = TextMuted)
                    } else {
                        moodsOnDate.forEach { m ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(m.cardBgArgb),
                                border = BorderStroke(1.dp, SandBeige)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "${m.moodEmoji} ${m.title.ifEmpty { m.moodLabel }}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    if (m.note.isNotEmpty()) {
                                        Text(
                                            text = m.note,
                                            fontSize = 11.sp,
                                            color = TextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenInDaily,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
                ) {
                    Icon(Icons.Rounded.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir Dia Completo no Planner", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
