package com.example.plannerdigital

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
    selectedDate: LocalDate,
    onYearChange: (Int) -> Unit,
    onMonthSelected: (Month) -> Unit,
    storage: PlannerStorage,
    periodDays: List<String>,
    autoCycleLength: Int,
    isCycleCalculatedFromHistory: Boolean
) {
    val year = selectedDate.year
    val localePt = Locale("pt", "BR")

    val annualGoalsKey = "annual_goals_$year"
    val annualGoals = remember(year) {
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

    val memories = remember(year) {
        mutableStateListOf<MonthlyMemoryItem>().apply {
            addAll(storage.loadMemories(year))
        }
    }
    var editingMemoryMonth by remember { mutableStateOf<Month?>(null) }
    var editingMemoryText by remember { mutableStateOf("") }

    if (editingMemoryMonth != null) {
        val m = editingMemoryMonth!!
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

    val parsedYearPeriodDates = remember(periodDays.toList(), year) {
        periodDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .filter { it.year == year }
            .sorted()
    }
    val cycleStartsInYear = remember(parsedYearPeriodDates) {
        parsedYearPeriodDates.filter { d -> !parsedYearPeriodDates.contains(d.minusDays(1)) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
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
                                    val isCurrentMonth = month == selectedDate.month && year == LocalDate.now().year
                                    val monthLabel = month.getDisplayName(TextStyle.FULL, localePt)
                                        .replaceFirstChar { it.uppercase() }
                                    val taskCount = remember(year, month) { storage.countTasksInMonth(ym) }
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
                                                    text = String.format("%02d", month.value),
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
                                                fontWeight = if (taskCount > 0) FontWeight.SemiBold else FontWeight.Normal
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

        item {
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
        }

        item {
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
                                    val idx = annualGoals.indexOf(goal)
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
                                    annualGoals.remove(goal)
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
        }

        item {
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
            color = accentColor
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextDark
        )
    }
}

// ==================== DIALOG DE REGISTRO DETALHADO DO CICLO MENSTRUAL ====================
@Composable
fun CycleDayDetailDialog(
    date: LocalDate,
    isPeriodDay: Boolean,
    existingLog: CycleDayLog?,
    onDismiss: () -> Unit,
    onSave: (Boolean, CycleDayLog) -> Unit
) {
    val localePt = Locale("pt", "BR")
    val formattedDay = date.format(DateTimeFormatter.ofPattern("dd 'de' MMMM 'de' yyyy", localePt))

    var periodChecked by remember { mutableStateOf(isPeriodDay) }
    var flowIntensity by remember {
        mutableStateOf(existingLog?.flowIntensity ?: if (isPeriodDay) "Moderado" else "")
    }
    var cervicalMucus by remember { mutableStateOf(existingLog?.cervicalMucus ?: "") }
    val selectedPms = remember {
        mutableStateListOf<String>().apply {
            addAll(existingLog?.pmsSymptoms ?: emptyList())
        }
    }
    var hadSex by remember { mutableStateOf(existingLog?.hadSex ?: false) }
    var usedCondom by remember { mutableStateOf(existingLog?.usedCondom ?: true) }
    var cycleNotes by remember { mutableStateOf(existingLog?.notes ?: "") }

    val flowOptions = listOf("Leve", "Moderado", "Intenso", "Escape")
    val mucusOptions = listOf(
        "Seco" to "🏜️",
        "Pegajoso" to "💧",
        "Cremoso" to "🥛",
        "Clara de ovo" to "🥚",
        "Aquoso" to "🌊"
    )
    val pmsOptions = listOf(
        "Cólica",
        "Dor de cabeça",
        "Inchaço",
        "Irritabilidade",
        "Sensibilidade nos seios",
        "Fadiga",
        "Acne",
        "Desejo por doces"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                                text = "Registro do Ciclo",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = formattedDay,
                                fontSize = 12.sp,
                                color = PeriodCoral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = SandBeige)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (periodChecked) PeriodSoftBg.copy(alpha = 0.6f) else BgCream)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = PeriodCoral, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Menstruação neste dia",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                            }
                            Switch(
                                checked = periodChecked,
                                onCheckedChange = { checked ->
                                    periodChecked = checked
                                    if (checked && flowIntensity.isEmpty()) flowIntensity = "Moderado"
                                    else if (!checked) flowIntensity = ""
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = PeriodCoral
                                )
                            )
                        }

                        if (periodChecked) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Intensidade do fluxo:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                flowOptions.forEach { option ->
                                    val selected = flowIntensity == option
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) PeriodCoral else CardWhite)
                                            .border(1.dp, if (selected) PeriodCoral else SandBeige, RoundedCornerShape(10.dp))
                                            .clickable { flowIntensity = option }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = option,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else TextDark
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (hadSex) RoseLight.copy(alpha = 0.65f) else BgCream)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "❤️", fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Relação sexual",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                            }
                            Switch(
                                checked = hadSex,
                                onCheckedChange = { hadSex = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = CycleLogPink
                                )
                            )
                        }

                        if (hadSex) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Proteção / Uso de camisinha:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (usedCondom) FertileSage else CardWhite)
                                        .border(1.dp, if (usedCondom) FertileSage else SandBeige, RoundedCornerShape(12.dp))
                                        .clickable { usedCondom = true }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🛡️ Com camisinha",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (usedCondom) Color.White else TextDark
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (!usedCondom) PeriodCoral else CardWhite)
                                        .border(1.dp, if (!usedCondom) PeriodCoral else SandBeige, RoundedCornerShape(12.dp))
                                        .clickable { usedCondom = false }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "⚠️ Sem camisinha",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!usedCondom) Color.White else TextDark
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BgCream)
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "💧", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Muco Cervical",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            mucusOptions.forEach { (label, emoji) ->
                                val selected = cervicalMucus == label
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) FertileSage else CardWhite)
                                        .border(1.dp, if (selected) FertileSage else SandBeige, RoundedCornerShape(12.dp))
                                        .clickable { cervicalMucus = if (selected) "" else label }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = emoji, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else TextDark
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(BgCream)
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "🌡️", fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sintomas de TPM / Físicos",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        pmsOptions.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { symptom ->
                                    val isSelected = selectedPms.contains(symptom)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelected) MoodDotViolet else CardWhite)
                                            .border(1.dp, if (isSelected) MoodDotViolet else SandBeige, RoundedCornerShape(10.dp))
                                            .clickable {
                                                if (isSelected) selectedPms.remove(symptom)
                                                else selectedPms.add(symptom)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = symptom,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = cycleNotes,
                        onValueChange = { cycleNotes = it },
                        placeholder = { Text("Observação extra sobre seu corpo hoje...", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgCream,
                            unfocusedContainerColor = BgCream,
                            focusedBorderColor = PeriodCoral,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSave(false, CycleDayLog(isoDate = date.toString()))
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SandBeige)
                    ) {
                        Text("Limpar dia", fontSize = 12.sp, color = TextMuted)
                    }

                    Button(
                        onClick = {
                            val updatedLog = CycleDayLog(
                                isoDate = date.toString(),
                                flowIntensity = if (periodChecked) flowIntensity else "",
                                cervicalMucus = cervicalMucus,
                                pmsSymptoms = selectedPms.toList(),
                                hadSex = hadSex,
                                usedCondom = if (hadSex) usedCondom else null,
                                notes = cycleNotes.trim()
                            )
                            onSave(periodChecked, updatedLog)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PeriodCoral)
                    ) {
                        Text("Salvar Registro", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== VISÃO MENSAL COMPLETA ====================
@Composable
fun MonthlyView(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onMonthChange: (LocalDate) -> Unit,
    storage: PlannerStorage,
    habits: List<HabitItem>,
    moodEntries: List<MoodEntry>,
    periodDays: List<String>,
    onSetPeriodDay: (LocalDate, Boolean) -> Unit,
    cycleDayLogs: Map<String, CycleDayLog>,
    onSaveCycleDayLog: (LocalDate, CycleDayLog) -> Unit,
    autoCycleLength: Int,
    isCycleCalculatedFromHistory: Boolean
) {
    val yearMonth = YearMonth.from(selectedDate)
    val daysInMonth = yearMonth.lengthOfMonth()
    val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value % 7
    val weekDays = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
    val monthPrefix = yearMonth.toString()

    val localePt = Locale("pt", "BR")
    val monthName = selectedDate.month.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }

    var menstrualEditMode by remember { mutableStateOf(false) }
    var cycleDetailDialogDate by remember { mutableStateOf<LocalDate?>(null) }

    if (cycleDetailDialogDate != null) {
        val targetDate = cycleDetailDialogDate!!
        val targetIso = targetDate.toString()
        CycleDayDetailDialog(
            date = targetDate,
            isPeriodDay = periodDays.contains(targetIso),
            existingLog = cycleDayLogs[targetIso],
            onDismiss = { cycleDetailDialogDate = null },
            onSave = { isPeriod, updatedLog ->
                onSetPeriodDay(targetDate, isPeriod)
                onSaveCycleDayLog(targetDate, updatedLog)
            }
        )
    }

    val monthlyGoalsKey = "monthly_goals_$monthPrefix"
    val monthlyGoals = remember(monthPrefix) {
        mutableStateListOf<CheckItem>().apply {
            addAll(storage.loadCheckList(monthlyGoalsKey, listOf(CheckItem(text = "Revisar organização geral do mês"))))
        }
    }
    var newMonthlyGoal by remember { mutableStateOf("") }

    val monthlyBillsKey = "monthly_bills_$monthPrefix"
    val monthlyBills = remember(monthPrefix) {
        mutableStateListOf<FixedBillItem>().apply {
            addAll(
                storage.loadBills(
                    monthlyBillsKey,
                    listOf(
                        FixedBillItem(title = "Internet / Celular", amount = 120.0, dueDay = "10"),
                        FixedBillItem(title = "Energia elétrica", amount = 180.0, dueDay = "15")
                    )
                )
            )
        }
    }
    var newBillTitle by remember { mutableStateOf("") }
    var newBillAmount by remember { mutableStateOf("") }
    var newBillDue by remember { mutableStateOf("") }

    val parsedPeriodDates = remember(periodDays.toList()) {
        periodDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
    }
    val lastCycleStart = remember(parsedPeriodDates) {
        parsedPeriodDates.lastOrNull { d -> !parsedPeriodDates.contains(d.minusDays(1)) }
    }
    val predictedPeriodDates = remember(lastCycleStart, autoCycleLength) {
        if (lastCycleStart == null) emptySet()
        else {
            val nextStart = lastCycleStart.plusDays(autoCycleLength.toLong())
            (0L..4L).map { nextStart.plusDays(it) }.toSet()
        }
    }
    val predictedFertileDates = remember(lastCycleStart, autoCycleLength) {
        if (lastCycleStart == null) emptySet()
        else {
            val ovulationDay = lastCycleStart.plusDays((autoCycleLength - 14).toLong())
            (-3L..1L).map { ovulationDay.plusDays(it) }.toSet()
        }
    }

    val monthMoods = remember(moodEntries.toList(), monthPrefix) {
        moodEntries.filter { it.isoDate.startsWith(monthPrefix) }
    }
    val moodSummary = remember(monthMoods) {
        monthMoods.groupBy { it.moodEmoji to it.moodLabel }
            .map { (k, v) -> Triple(k.first, k.second, v.size) }
            .sortedByDescending { it.third }
    }

    val monthCycleLogs = remember(cycleDayLogs.toMap(), monthPrefix) {
        cycleDayLogs.values
            .filter { it.isoDate.startsWith(monthPrefix) && it.hasAnyDetail() }
            .sortedByDescending { it.isoDate }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onMonthChange(selectedDate.minusMonths(1)) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mês anterior", tint = RosePrimary)
                }
                Text(
                    text = if (menstrualEditMode) {
                        "Toque no dia para registrar ciclo, TPM, muco ou relação"
                    } else {
                        "Toque em um dia para abrir o planner"
                    },
                    fontSize = 12.sp,
                    fontWeight = if (menstrualEditMode) FontWeight.Bold else FontWeight.Normal,
                    color = if (menstrualEditMode) PeriodCoral else TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onMonthChange(selectedDate.plusMonths(1)) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo mês", tint = RosePrimary)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, if (menstrualEditMode) PeriodCoral else SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekDays.forEach { day ->
                            Text(
                                text = day,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    val totalCells = firstDayOfWeek + daysInMonth
                    val rows = (totalCells + 6) / 7

                    for (row in 0 until rows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - firstDayOfWeek + 1
                                if (dayNumber in 1..daysInMonth) {
                                    val cellDate = yearMonth.atDay(dayNumber)
                                    val cellIso = cellDate.toString()
                                    val isPeriod = parsedPeriodDates.contains(cellDate)
                                    val isPredictedPeriod = !isPeriod && predictedPeriodDates.contains(cellDate)
                                    val isFertile = !isPeriod && !isPredictedPeriod && predictedFertileDates.contains(cellDate)
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == LocalDate.now()

                                    val dayCycleLog = cycleDayLogs[cellIso]
                                    val hasCycleLog = dayCycleLog?.hasAnyDetail() == true
                                    val hasTasks = remember(cellDate) { storage.hasDailyTasksForDate(cellDate) }
                                    val hasMood = monthMoods.any { it.isoDate == cellIso }
                                    val hasHabit = habits.any { it.completedDates.contains(cellIso) }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isPeriod -> PeriodCoral
                                                    isPredictedPeriod -> PeriodSoftBg
                                                    isFertile -> FertileSoftBg
                                                    isToday -> TodaySoftBg
                                                    isSelected && !menstrualEditMode -> RoseLight
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = when {
                                                    isToday -> 2.dp
                                                    isSelected && !menstrualEditMode -> 1.5.dp
                                                    else -> 0.dp
                                                },
                                                color = when {
                                                    isToday -> TodayAmber
                                                    isSelected && !menstrualEditMode -> RosePrimary
                                                    else -> Color.Transparent
                                                },
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                if (menstrualEditMode) cycleDetailDialogDate = cellDate
                                                else onDateSelected(cellDate)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNumber.toString(),
                                                fontSize = 13.sp,
                                                fontWeight = if (isPeriod || isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                color = when {
                                                    isPeriod -> Color.White
                                                    isPredictedPeriod -> PeriodCoral
                                                    isFertile -> FertileSage
                                                    isToday -> TodayAmber
                                                    isSelected && !menstrualEditMode -> RosePrimary
                                                    else -> TextDark
                                                }
                                            )
                                            if (hasTasks || hasMood || hasHabit || hasCycleLog) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier
                                                        .padding(top = 1.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isPeriod) Color.White.copy(alpha = 0.95f) else Color.Transparent)
                                                        .padding(
                                                            horizontal = if (isPeriod) 3.dp else 0.dp,
                                                            vertical = if (isPeriod) 1.dp else 0.dp
                                                        )
                                                ) {
                                                    if (hasCycleLog) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(CycleLogPink))
                                                    if (hasTasks) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(TaskDotBlue))
                                                    if (hasHabit) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(HabitDotGreen))
                                                    if (hasMood) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(MoodDotViolet))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = SandBeige)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = PeriodCoral, label = "Menstruação")
                        LegendDot(color = PeriodSoftBg, borderColor = PeriodCoral, label = "Previsto")
                        LegendDot(color = FertileSoftBg, borderColor = FertileSage, label = "Fértil")
                        LegendDot(color = TodaySoftBg, borderColor = TodayAmber, label = "Hoje")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = CycleLogPink, label = "Ciclo/TPM")
                        LegendDot(color = TaskDotBlue, label = "Tarefas")
                        LegendDot(color = HabitDotGreen, label = "Hábitos")
                        LegendDot(color = MoodDotViolet, label = "Diário")
                    }
                }
            }
        }

        // 2. Calendário Menstrual & Sintomas
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(PeriodSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WaterDrop, contentDescription = "Ciclo Menstrual", tint = PeriodCoral, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Calendário Menstrual & Sintomas",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = if (lastCycleStart != null) {
                                    val nextDate = lastCycleStart.plusDays(autoCycleLength.toLong())
                                    "Próximo ciclo previsto: ${nextDate.format(DateTimeFormatter.ofPattern("dd/MM"))}"
                                } else {
                                    "Registre menstruação, TPM, muco e relação"
                                },
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { menstrualEditMode = !menstrualEditMode },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (menstrualEditMode) PeriodCoral else PeriodSoftBg,
                                contentColor = if (menstrualEditMode) Color.White else PeriodCoral
                            )
                        ) {
                            Icon(
                                imageVector = if (menstrualEditMode) Icons.Rounded.Check else Icons.Rounded.EditCalendar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (menstrualEditMode) "Concluir edição" else "Registrar no calendário",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val target = if (YearMonth.from(selectedDate) == yearMonth) selectedDate else LocalDate.now()
                                cycleDetailDialogDate = target
                            },
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CycleLogPink)
                        ) {
                            Text(
                                text = "+ Hoje",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = CycleLogPink
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgCream)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Duração média do ciclo:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextDark
                            )
                            Text(
                                text = if (isCycleCalculatedFromHistory) {
                                    "Calculada automaticamente pelo seu histórico"
                                } else {
                                    "Padrão inicial (atualiza sozinha após o 2º ciclo)"
                                },
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(PeriodSoftBg)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "$autoCycleLength dias",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = PeriodCoral
                            )
                        }
                    }

                    if (monthCycleLogs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = SandBeige)
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Anotações do Ciclo em $monthName (${monthCycleLogs.size})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            monthCycleLogs.forEach { log ->
                                val parsedDate = runCatching { LocalDate.parse(log.isoDate) }.getOrNull()
                                val shortDay = parsedDate?.format(DateTimeFormatter.ofPattern("dd/MM")) ?: log.isoDate

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BgCream)
                                        .clickable { if (parsedDate != null) cycleDetailDialogDate = parsedDate }
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Dia $shortDay",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PeriodCoral
                                        )
                                        Icon(Icons.Rounded.Edit, contentDescription = "Editar dia", tint = TextMuted, modifier = Modifier.size(14.dp))
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (log.flowIntensity.isNotEmpty()) {
                                            CycleBadgeChip(text = "🩸 Fluxo: ${log.flowIntensity}", bg = PeriodSoftBg, fg = PeriodCoral)
                                        }
                                        if (log.hadSex) {
                                            val condomLabel = when (log.usedCondom) {
                                                true -> "❤️ Relação • 🛡️ Com camisinha"
                                                false -> "❤️ Relação • ⚠️ Sem camisinha"
                                                null -> "❤️ Relação"
                                            }
                                            CycleBadgeChip(text = condomLabel, bg = RoseLight, fg = CycleLogPink)
                                        }
                                        if (log.cervicalMucus.isNotEmpty()) {
                                            CycleBadgeChip(text = "💧 Muco: ${log.cervicalMucus}", bg = FertileSoftBg, fg = FertileSage)
                                        }
                                    }

                                    if (log.pmsSymptoms.isNotEmpty()) {
                                        Text(
                                            text = "🌡️ TPM: ${log.pmsSymptoms.joinToString(", ")}",
                                            fontSize = 11.sp,
                                            color = MoodDotViolet,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    if (log.notes.isNotEmpty()) {
                                        Text(text = log.notes, fontSize = 11.sp, color = TextDark)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Mapa de Humor do Mês
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mood, contentDescription = null, tint = MoodDotViolet, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mapa de Humor de $monthName",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (moodSummary.isEmpty()) {
                        Text(
                            text = "Escreva no seu Diário para visualizar seu resumo emocional aqui.",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            moodSummary.forEach { (emoji, label, count) ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MoodDotViolet.copy(alpha = 0.1f))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = emoji, fontSize = 20.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                        Text(
                                            text = if (count == 1) "1 registro" else "$count registros",
                                            fontSize = 10.sp,
                                            color = MoodDotViolet,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Resumo Mensal de Hábitos
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = HabitDotGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Constância de Hábitos em $monthName",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (habits.isEmpty()) {
                        Text("Nenhum hábito cadastrado.", fontSize = 12.sp, color = TextMuted)
                    } else {
                        habits.forEach { habit ->
                            val doneCount = habit.completedDates.count { it.startsWith(monthPrefix) }
                            val ratio = doneCount.toFloat() / daysInMonth.toFloat()
                            val pct = (ratio * 100).toInt()

                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = habit.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextDark)
                                    Text(
                                        text = "$doneCount/$daysInMonth ($pct%)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HabitDotGreen
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = HabitDotGreen,
                                    trackColor = SageLight
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Metas & Focos do Mês
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Metas & Focos de $monthName",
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
                            value = newMonthlyGoal,
                            onValueChange = { newMonthlyGoal = it },
                            placeholder = { Text("Novo foco para $monthName...", fontSize = 13.sp) },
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
                                    storage.saveCheckList(monthlyGoalsKey, monthlyGoals)
                                }
                            },
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar foco", tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    monthlyGoals.forEach { goal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = goal.isDone,
                                onCheckedChange = { checked ->
                                    val idx = monthlyGoals.indexOf(goal)
                                    if (idx >= 0) {
                                        monthlyGoals[idx] = goal.copy(isDone = checked)
                                        storage.saveCheckList(monthlyGoalsKey, monthlyGoals)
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
                                    monthlyGoals.remove(goal)
                                    storage.saveCheckList(monthlyGoalsKey, monthlyGoals)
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

        // 6. Contas Fixas do Mês
        item {
            val totalAmount = monthlyBills.sumOf { it.amount }
            val paidAmount = monthlyBills.filter { it.isPaid }.sumOf { it.amount }
            val pendingAmount = (totalAmount - paidAmount).coerceAtLeast(0.0)

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = GoldWarm, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Contas Fixas • $monthName",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniBox(
                            modifier = Modifier.weight(1f),
                            value = String.format(localePt, "R$ %.0f", paidAmount),
                            label = "Pago",
                            bgColor = FertileSoftBg,
                            accentColor = FertileSage
                        )
                        StatMiniBox(
                            modifier = Modifier.weight(1f),
                            value = String.format(localePt, "R$ %.0f", pendingAmount),
                            label = "Em aberto",
                            bgColor = PeriodSoftBg,
                            accentColor = PeriodCoral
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
                            placeholder = { Text("R$", fontSize = 12.sp) },
                            modifier = Modifier.weight(0.9f),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = newBillDue,
                            onValueChange = { if (it.length <= 2) newBillDue = it.filter { c -> c.isDigit() } },
                            placeholder = { Text("Dia", fontSize = 12.sp) },
                            modifier = Modifier.width(56.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        FilledIconButton(
                            onClick = {
                                if (newBillTitle.isNotBlank()) {
                                    val parsedVal = newBillAmount.replace(",", ".").toDoubleOrNull() ?: 0.0
                                    monthlyBills.add(
                                        FixedBillItem(
                                            title = newBillTitle.trim(),
                                            amount = parsedVal,
                                            dueDay = newBillDue
                                        )
                                    )
                                    storage.saveBills(monthlyBillsKey, monthlyBills)
                                    newBillTitle = ""
                                    newBillAmount = ""
                                    newBillDue = ""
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
                                .background(BgCream)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = bill.isPaid,
                                onCheckedChange = { paid ->
                                    val idx = monthlyBills.indexOf(bill)
                                    if (idx >= 0) {
                                        monthlyBills[idx] = bill.copy(isPaid = paid)
                                        storage.saveBills(monthlyBillsKey, monthlyBills)
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = FertileSage)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bill.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (bill.isPaid) TextMuted else TextDark,
                                    textDecoration = if (bill.isPaid) TextDecoration.LineThrough else TextDecoration.None
                                )
                                val subtitleParts = buildList {
                                    if (bill.amount > 0) add(String.format(localePt, "R$ %.2f", bill.amount))
                                    if (bill.dueDay.isNotEmpty()) add("Venc. dia ${bill.dueDay}")
                                }
                                if (subtitleParts.isNotEmpty()) {
                                    Text(
                                        text = subtitleParts.joinToString(" • "),
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    monthlyBills.remove(bill)
                                    storage.saveBills(monthlyBillsKey, monthlyBills)
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Excluir conta", tint = TextMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CycleBadgeChip(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun LegendDot(color: Color, borderColor: Color = color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, borderColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, fontSize = 11.sp, color = TextMuted)
    }
}
