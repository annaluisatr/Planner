package com.example.plannerdigital

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Paleta de Cores Clean & Feminina
val BgCream = Color(0xFFFAF7F5)
val CardWhite = Color(0xFFFFFFFF)
val RosePrimary = Color(0xFFC87D87)
val RoseLight = Color(0xFFF6E6E8)
val PeriodCoral = Color(0xFFD96B78)
val PeriodSoftBg = Color(0xFFFCE8EB)
val FertileSage = Color(0xFF7CA382)
val FertileSoftBg = Color(0xFFE5F2E7)
val SageAccent = Color(0xFF8FA893)
val SageLight = Color(0xFFE9F0EA)
val SandBeige = Color(0xFFEFE9E4)
val TextDark = Color(0xFF3E3636)
val TextMuted = Color(0xFF8C7F7F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PlannerAppTheme {
                PlannerMainScreen()
            }
        }
    }
}

@Composable
fun PlannerAppTheme(content: @Composable () -> Unit) {
    val colorScheme = lightColorScheme(
        primary = RosePrimary,
        onPrimary = Color.White,
        primaryContainer = RoseLight,
        onPrimaryContainer = TextDark,
        secondary = SageAccent,
        secondaryContainer = SageLight,
        background = BgCream,
        surface = CardWhite,
        onBackground = TextDark,
        onSurface = TextDark
    )
    MaterialTheme(colorScheme = colorScheme, content = content)
}

enum class PlannerViewMode(val label: String, val icon: ImageVector) {
    DIARIO("Diário", Icons.Rounded.Today),
    MENSAL("Mensal", Icons.Rounded.CalendarMonth),
    ANUAL("Anual", Icons.Rounded.DateRange)
}

enum class PlannerSection(
    val title: String,
    val bannerTitle: String,
    val bannerSubtitle: String,
    val icon: ImageVector,
    val color: Color
) {
    TAREFAS(
        "Tarefas",
        "Lista de Tarefas do Dia",
        "Organize suas prioridades pessoais do dia",
        Icons.Rounded.CheckCircleOutline,
        RosePrimary
    ),
    HABITOS(
        "Hábitos",
        "Habit Tracker",
        "Acompanhe sua constância semanal e mensal",
        Icons.Rounded.AutoAwesome,
        SageAccent
    ),
    CASA(
        "Rotina da Casa",
        "Rotina da Casa",
        "Cuidados, limpeza e organização do lar",
        Icons.Rounded.Home,
        Color(0xFFC99E76)
    ),
    TRABALHO(
        "Trabalho",
        "Tarefas do Trabalho",
        "Foco, reuniões e entregas profissionais",
        Icons.Rounded.WorkOutline,
        Color(0xFF8A9AB8)
    ),
    COMPRAS(
        "Compras",
        "Lista de Compras",
        "Organize seus itens por categoria do mercado ou loja",
        Icons.Rounded.ShoppingBag,
        Color(0xFFD1889E)
    ),
    SENTIMENTOS(
        "Sentimentos",
        "Diário de Sentimentos",
        "Um espaço seguro para acolher suas emoções",
        Icons.Rounded.FavoriteBorder,
        Color(0xFFB8869B)
    ),
    NOTAS(
        "Notas",
        "Notas & Lembretes",
        "Anote e organize suas ideias por categoria",
        Icons.Rounded.EditNote,
        Color(0xFF9C8E86)
    )
}

data class CheckItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val isDone: Boolean = false,
    val tag: String = ""
)

data class HabitItem(
    val id: Long = System.nanoTime(),
    val name: String,
    val completedDates: MutableList<String> = mutableStateListOf()
)

data class MoodEntry(
    val id: Long = System.nanoTime(),
    val isoDate: String,
    val displayDate: String,
    val moodEmoji: String,
    val moodLabel: String,
    val note: String
)

data class NoteItem(
    val id: Long = System.nanoTime(),
    val title: String,
    val content: String,
    val date: String,
    val category: String = "Geral"
)

// ==================== PERSISTÊNCIA LOCAL ====================
class PlannerStorage(context: Context) {
    private val prefs = context.getSharedPreferences("planner_digital_prefs", Context.MODE_PRIVATE)

    fun saveStringList(key: String, list: List<String>) {
        val array = JSONArray()
        list.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    fun loadStringList(key: String, defaultItems: List<String>): List<String> {
        val raw = prefs.getString(key, null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i -> array.getString(i) }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveCheckList(key: String, list: List<CheckItem>) {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("isDone", item.isDone)
                put("tag", item.tag)
            }
            array.put(obj)
        }
        prefs.edit().putString(key, array.toString()).apply()
    }

    fun loadCheckList(key: String, defaultItems: List<CheckItem>): List<CheckItem> {
        val raw = prefs.getString(key, null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                CheckItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    text = obj.getString("text"),
                    isDone = obj.optBoolean("isDone", false),
                    tag = obj.optString("tag", "")
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveHabits(list: List<HabitItem>) {
        val array = JSONArray()
        list.forEach { habit ->
            val datesArray = JSONArray()
            habit.completedDates.forEach { datesArray.put(it) }
            val obj = JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("completedDates", datesArray)
            }
            array.put(obj)
        }
        prefs.edit().putString("habits_list_v2", array.toString()).apply()
    }

    fun loadHabits(defaultItems: List<HabitItem>): List<HabitItem> {
        val raw = prefs.getString("habits_list_v2", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val datesJson = obj.optJSONArray("completedDates") ?: JSONArray()
                val stateDates = mutableStateListOf<String>()
                for (d in 0 until datesJson.length()) {
                    stateDates.add(datesJson.getString(d))
                }
                HabitItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    name = obj.getString("name"),
                    completedDates = stateDates
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveMoods(list: List<MoodEntry>) {
        val array = JSONArray()
        list.forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("isoDate", entry.isoDate)
                put("displayDate", entry.displayDate)
                put("moodEmoji", entry.moodEmoji)
                put("moodLabel", entry.moodLabel)
                put("note", entry.note)
            }
            array.put(obj)
        }
        prefs.edit().putString("mood_entries_v2", array.toString()).apply()
    }

    fun loadMoods(defaultItems: List<MoodEntry>): List<MoodEntry> {
        val raw = prefs.getString("mood_entries_v2", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                MoodEntry(
                    id = obj.optLong("id", System.nanoTime() + i),
                    isoDate = obj.optString("isoDate", LocalDate.now().toString()),
                    displayDate = obj.optString("displayDate", obj.optString("date", "")),
                    moodEmoji = obj.getString("moodEmoji"),
                    moodLabel = obj.getString("moodLabel"),
                    note = obj.getString("note")
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveNotes(list: List<NoteItem>) {
        val array = JSONArray()
        list.forEach { note ->
            val obj = JSONObject().apply {
                put("id", note.id)
                put("title", note.title)
                put("content", note.content)
                put("date", note.date)
                put("category", note.category)
            }
            array.put(obj)
        }
        prefs.edit().putString("notes_list_v2", array.toString()).apply()
    }

    fun loadNotes(defaultItems: List<NoteItem>): List<NoteItem> {
        val raw = prefs.getString("notes_list_v2", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                NoteItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    date = obj.getString("date"),
                    category = obj.optString("category", "Geral")
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun savePeriodDays(days: Set<String>) {
        prefs.edit().putStringSet("menstrual_days", days).apply()
    }

    fun loadPeriodDays(): Set<String> {
        return prefs.getStringSet("menstrual_days", emptySet()) ?: emptySet()
    }

    fun saveCycleLength(days: Int) {
        prefs.edit().putInt("menstrual_cycle_length", days).apply()
    }

    fun loadCycleLength(): Int {
        return prefs.getInt("menstrual_cycle_length", 28)
    }
}

@Composable
fun PlannerMainScreen() {
    val context = LocalContext.current
    val storage = remember { PlannerStorage(context) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var viewMode by remember { mutableStateOf(PlannerViewMode.DIARIO) }
    var activeSection by remember { mutableStateOf(PlannerSection.TAREFAS) }

    val dailyTasksKey = "daily_tasks_$selectedDate"
    val dailyTasks = remember { mutableStateListOf<CheckItem>() }

    val workTasks = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "work_tasks",
                    listOf(
                        CheckItem(text = "Responder e-mails pendentes", tag = "Prioridade"),
                        CheckItem(text = "Alinhar cronograma da equipe", tag = "Reunião")
                    )
                )
            )
        }
    }

    val homeRoutines = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "home_routines",
                    listOf(
                        CheckItem(text = "Arejar quartos e arrumar camas", tag = "Manhã"),
                        CheckItem(text = "Higienizar bancada da cozinha", tag = "Diário")
                    )
                )
            )
        }
    }

    val shoppingCategories = remember {
        mutableStateListOf<String>().apply {
            addAll(
                storage.loadStringList(
                    "shopping_categories",
                    listOf("Hortifruti", "Limpeza", "Mercearia", "Padaria", "Farmácia")
                )
            )
        }
    }

    val shoppingList = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "shopping_list",
                    listOf(
                        CheckItem(text = "Frutas frescas e folhas", tag = "Hortifruti"),
                        CheckItem(text = "Sabão líquido neutro", tag = "Limpeza")
                    )
                )
            )
        }
    }

    val habits = remember {
        mutableStateListOf<HabitItem>().apply {
            addAll(
                storage.loadHabits(
                    listOf(
                        HabitItem(name = "Hidratação (2L)"),
                        HabitItem(name = "Leitura (15 min)"),
                        HabitItem(name = "Movimentar o corpo")
                    )
                )
            )
        }
    }

    val moodEntries = remember {
        mutableStateListOf<MoodEntry>().apply {
            addAll(
                storage.loadMoods(
                    listOf(
                        MoodEntry(
                            isoDate = LocalDate.now().toString(),
                            displayDate = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM")),
                            moodEmoji = "🌸",
                            moodLabel = "Grata e tranquila",
                            note = "Manhã produtiva e organizada."
                        )
                    )
                )
            )
        }
    }

    val noteCategories = remember {
        mutableStateListOf<String>().apply {
            addAll(
                storage.loadStringList(
                    "note_categories",
                    listOf("Geral", "Ideias", "Casa", "Receitas", "Lembretes")
                )
            )
        }
    }

    val notesList = remember {
        mutableStateListOf<NoteItem>().apply {
            addAll(
                storage.loadNotes(
                    listOf(
                        NoteItem(
                            title = "Ideias para o fim de semana",
                            content = "Passeio ao ar livre pela manhã e jantar especial em casa.",
                            date = "Hoje",
                            category = "Ideias"
                        )
                    )
                )
            )
        }
    }

    val periodDays = remember {
        mutableStateListOf<String>().apply {
            addAll(storage.loadPeriodDays())
        }
    }
    var cycleLength by remember { mutableIntStateOf(storage.loadCycleLength()) }

    LaunchedEffect(selectedDate) {
        val currentKey = "daily_tasks_$selectedDate"
        val defaultToday = if (selectedDate == LocalDate.now()) {
            listOf(
                CheckItem(text = "Revisar compromissos da semana", isDone = true),
                CheckItem(text = "Beber 2L de água ao longo do dia", isDone = false)
            )
        } else {
            emptyList()
        }

        dailyTasks.clear()
        dailyTasks.addAll(storage.loadCheckList(currentKey, defaultToday))
    }

    Scaffold(
        containerColor = BgCream,
        topBar = {
            PlannerHeader(
                selectedDate = selectedDate,
                viewMode = viewMode,
                onViewModeChange = { viewMode = it },
                onGoToToday = {
                    selectedDate = LocalDate.now()
                    viewMode = PlannerViewMode.DIARIO
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (viewMode) {
                PlannerViewMode.ANUAL -> {
                    AnnualView(
                        selectedDate = selectedDate,
                        onMonthSelected = { month ->
                            selectedDate = selectedDate.withMonth(month.value).withDayOfMonth(1)
                            viewMode = PlannerViewMode.MENSAL
                        }
                    )
                }

                PlannerViewMode.MENSAL -> {
                    MonthlyView(
                        selectedDate = selectedDate,
                        onDateSelected = { date ->
                            selectedDate = date
                            viewMode = PlannerViewMode.DIARIO
                        },
                        onMonthChange = { newDate -> selectedDate = newDate },
                        periodDays = periodDays,
                        onTogglePeriodDay = { date ->
                            val iso = date.toString()
                            if (periodDays.contains(iso)) {
                                periodDays.remove(iso)
                            } else {
                                periodDays.add(iso)
                            }
                            storage.savePeriodDays(periodDays.toSet())
                        },
                        cycleLength = cycleLength,
                        onCycleLengthChange = { newLen ->
                            cycleLength = newLen
                            storage.saveCycleLength(newLen)
                        }
                    )
                }

                PlannerViewMode.DIARIO -> {
                    DailyView(
                        selectedDate = selectedDate,
                        onDateChange = { selectedDate = it },
                        onGoToToday = { selectedDate = LocalDate.now() },
                        activeSection = activeSection,
                        onSectionChange = { activeSection = it },
                        dailyTasks = dailyTasks,
                        onSaveDailyTasks = { storage.saveCheckList(dailyTasksKey, dailyTasks) },
                        workTasks = workTasks,
                        onSaveWorkTasks = { storage.saveCheckList("work_tasks", workTasks) },
                        homeRoutines = homeRoutines,
                        onSaveHomeRoutines = { storage.saveCheckList("home_routines", homeRoutines) },
                        shoppingList = shoppingList,
                        onSaveShoppingList = { storage.saveCheckList("shopping_list", shoppingList) },
                        shoppingCategories = shoppingCategories,
                        onSaveShoppingCategories = {
                            storage.saveStringList("shopping_categories", shoppingCategories)
                        },
                        habits = habits,
                        onSaveHabits = { storage.saveHabits(habits) },
                        moodEntries = moodEntries,
                        onSaveMoods = { storage.saveMoods(moodEntries) },
                        notesList = notesList,
                        onSaveNotes = { storage.saveNotes(notesList) },
                        noteCategories = noteCategories,
                        onSaveNoteCategories = {
                            storage.saveStringList("note_categories", noteCategories)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun PlannerHeader(
    selectedDate: LocalDate,
    viewMode: PlannerViewMode,
    onViewModeChange: (PlannerViewMode) -> Unit,
    onGoToToday: () -> Unit
) {
    val localePt = Locale("pt", "BR")
    val monthName = selectedDate.month.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }
    val isToday = selectedDate == LocalDate.now()

    Surface(
        color = CardWhite,
        shadowElevation = 2.dp,
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Meu Planner",
                        fontSize = 13.sp,
                        color = RosePrimary,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "$monthName ${selectedDate.year}",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                if (!isToday || viewMode != PlannerViewMode.DIARIO) {
                    OutlinedButton(
                        onClick = onGoToToday,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RosePrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = "Voltar para Hoje",
                            tint = RosePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Hoje",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = RosePrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SandBeige)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                PlannerViewMode.entries.forEach { mode ->
                    val isSelected = viewMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) CardWhite else Color.Transparent)
                            .clickable { onViewModeChange(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = mode.icon,
                                contentDescription = mode.label,
                                tint = if (isSelected) RosePrimary else TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) TextDark else TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== VISÃO ANUAL ====================
@Composable
fun AnnualView(
    selectedDate: LocalDate,
    onMonthSelected: (Month) -> Unit
) {
    val localePt = Locale("pt", "BR")
    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = "Visão Geral de ${selectedDate.year}",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextDark,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(Month.entries.size) { index ->
                val month = Month.entries[index]
                val isCurrentMonth = month == selectedDate.month
                val monthLabel = month.getDisplayName(TextStyle.FULL, localePt)
                    .replaceFirstChar { it.uppercase() }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(105.dp)
                        .clickable { onMonthSelected(month) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrentMonth) RoseLight else CardWhite
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isCurrentMonth) RosePrimary else SandBeige
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format("%02d", month.value),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                            if (isCurrentMonth) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = RosePrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = monthLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "${YearMonth.of(selectedDate.year, month).lengthOfMonth()} dias",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

// ==================== VISÃO MENSAL + CALENDÁRIO MENSTRUAL ====================
@Composable
fun MonthlyView(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onMonthChange: (LocalDate) -> Unit,
    periodDays: List<String>,
    onTogglePeriodDay: (LocalDate) -> Unit,
    cycleLength: Int,
    onCycleLengthChange: (Int) -> Unit
) {
    val yearMonth = YearMonth.from(selectedDate)
    val daysInMonth = yearMonth.lengthOfMonth()
    val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value % 7
    val weekDays = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

    var menstrualEditMode by remember { mutableStateOf(false) }

    val parsedPeriodDates = remember(periodDays.toList()) {
        periodDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
    }

    val lastCycleStart = remember(parsedPeriodDates) {
        parsedPeriodDates.lastOrNull { d -> !parsedPeriodDates.contains(d.minusDays(1)) }
    }

    val predictedPeriodDates = remember(lastCycleStart, cycleLength) {
        if (lastCycleStart == null) emptySet()
        else {
            val nextStart = lastCycleStart.plusDays(cycleLength.toLong())
            (0L..4L).map { nextStart.plusDays(it) }.toSet()
        }
    }

    val predictedFertileDates = remember(lastCycleStart, cycleLength) {
        if (lastCycleStart == null) emptySet()
        else {
            val ovulationDay = lastCycleStart.plusDays((cycleLength - 14).toLong())
            (-3L..1L).map { ovulationDay.plusDays(it) }.toSet()
        }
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
                    text = if (menstrualEditMode) "Toque nos dias de menstruação" else "Toque em um dia para abrir o planner",
                    fontSize = 12.sp,
                    fontWeight = if (menstrualEditMode) FontWeight.Bold else FontWeight.Normal,
                    color = if (menstrualEditMode) PeriodCoral else TextMuted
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
                                .padding(vertical = 4.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNumber = cellIndex - firstDayOfWeek + 1
                                if (dayNumber in 1..daysInMonth) {
                                    val cellDate = yearMonth.atDay(dayNumber)
                                    val isPeriod = parsedPeriodDates.contains(cellDate)
                                    val isPredictedPeriod = !isPeriod && predictedPeriodDates.contains(cellDate)
                                    val isFertile = !isPeriod && !isPredictedPeriod && predictedFertileDates.contains(cellDate)
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == LocalDate.now()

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
                                                    isSelected && !menstrualEditMode -> RosePrimary
                                                    isToday -> RoseLight
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isToday && !isPeriod) 1.5.dp else 0.dp,
                                                color = if (isToday && !isPeriod) RosePrimary else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                if (menstrualEditMode) {
                                                    onTogglePeriodDay(cellDate)
                                                } else {
                                                    onDateSelected(cellDate)
                                                }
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
                                                    isSelected && !menstrualEditMode -> Color.White
                                                    else -> TextDark
                                                }
                                            )
                                            if (isPeriod) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White)
                                                )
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
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(color = PeriodCoral, label = "Menstruação")
                        LegendDot(color = PeriodSoftBg, borderColor = PeriodCoral, label = "Previsto")
                        LegendDot(color = FertileSoftBg, borderColor = FertileSage, label = "Período fértil")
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
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = "Ciclo Menstrual",
                                tint = PeriodCoral,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Calendário Menstrual",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = if (lastCycleStart != null) {
                                    val nextDate = lastCycleStart.plusDays(cycleLength.toLong())
                                    "Próximo ciclo previsto: ${nextDate.format(DateTimeFormatter.ofPattern("dd/MM"))}"
                                } else {
                                    "Ative para marcar seus dias no calendário"
                                },
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { menstrualEditMode = !menstrualEditMode },
                        modifier = Modifier.fillMaxWidth(),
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
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (menstrualEditMode) "Concluir marcação de dias" else "Marcar dias de menstruação",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgCream)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Duração média do ciclo:",
                            fontSize = 13.sp,
                            color = TextDark
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (cycleLength > 20) onCycleLengthChange(cycleLength - 1) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Diminuir", tint = RosePrimary, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "$cycleLength dias",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = { if (cycleLength < 45) onCycleLengthChange(cycleLength + 1) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Aumentar", tint = RosePrimary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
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
                .border(1.dp, borderColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, fontSize = 11.sp, color = TextMuted)
    }
}

// ==================== VISÃO DIÁRIA ====================
@Composable
fun DailyView(
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    onGoToToday: () -> Unit,
    activeSection: PlannerSection,
    onSectionChange: (PlannerSection) -> Unit,
    dailyTasks: MutableList<CheckItem>,
    onSaveDailyTasks: () -> Unit,
    workTasks: MutableList<CheckItem>,
    onSaveWorkTasks: () -> Unit,
    homeRoutines: MutableList<CheckItem>,
    onSaveHomeRoutines: () -> Unit,
    shoppingList: MutableList<CheckItem>,
    onSaveShoppingList: () -> Unit,
    shoppingCategories: MutableList<String>,
    onSaveShoppingCategories: () -> Unit,
    habits: MutableList<HabitItem>,
    onSaveHabits: () -> Unit,
    moodEntries: MutableList<MoodEntry>,
    onSaveMoods: () -> Unit,
    notesList: MutableList<NoteItem>,
    onSaveNotes: () -> Unit,
    noteCategories: MutableList<String>,
    onSaveNoteCategories: () -> Unit
) {
    val localePt = Locale("pt", "BR")
    val dayOfWeekName = selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }
    val formattedDate = selectedDate.format(DateTimeFormatter.ofPattern("dd 'de' MMMM", localePt))
    val isToday = selectedDate == LocalDate.now()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onDateChange(selectedDate.minusDays(1)) },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardWhite)
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Dia anterior", tint = RosePrimary)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = dayOfWeekName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    if (isToday) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoseLight)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "HOJE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                        }
                    }
                }
                Text(
                    text = formattedDate,
                    fontSize = 13.sp,
                    color = TextMuted
                )
                if (!isToday) {
                    Text(
                        text = "Voltar para hoje",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = RosePrimary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable { onGoToToday() }
                    )
                }
            }

            IconButton(
                onClick = { onDateChange(selectedDate.plusDays(1)) },
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CardWhite)
            ) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo dia", tint = RosePrimary)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlannerSection.entries.forEach { section ->
                val isSelected = activeSection == section
                FilterChip(
                    selected = isSelected,
                    onClick = { onSectionChange(section) },
                    label = {
                        Text(
                            text = section.title,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = section.icon,
                            contentDescription = section.title,
                            modifier = Modifier.size(18.dp),
                            tint = if (isSelected) Color.White else section.color
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        labelColor = TextDark,
                        selectedContainerColor = section.color,
                        selectedLabelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = SandBeige
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            SectionBanner(
                title = activeSection.bannerTitle,
                subtitle = activeSection.bannerSubtitle,
                accentColor = activeSection.color
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            when (activeSection) {
                PlannerSection.TAREFAS -> ChecklistSection(
                    placeholder = "Nova tarefa pessoal...",
                    accentColor = RosePrimary,
                    items = dailyTasks,
                    onListChanged = onSaveDailyTasks
                )

                PlannerSection.TRABALHO -> ChecklistSection(
                    placeholder = "Nova demanda de trabalho...",
                    accentColor = Color(0xFF8A9AB8),
                    items = workTasks,
                    onListChanged = onSaveWorkTasks
                )

                PlannerSection.CASA -> ChecklistSection(
                    placeholder = "Adicionar cuidado com a casa...",
                    accentColor = Color(0xFFC99E76),
                    items = homeRoutines,
                    onListChanged = onSaveHomeRoutines
                )

                PlannerSection.COMPRAS -> CategorizedShoppingSection(
                    accentColor = Color(0xFFD1889E),
                    items = shoppingList,
                    onListChanged = onSaveShoppingList,
                    categories = shoppingCategories,
                    onCategoriesChanged = onSaveShoppingCategories
                )

                PlannerSection.HABITOS -> HabitTrackerSection(
                    selectedDate = selectedDate,
                    habits = habits,
                    onHabitsChanged = onSaveHabits
                )

                PlannerSection.SENTIMENTOS -> MoodDiarySection(
                    selectedDate = selectedDate,
                    entries = moodEntries,
                    onMoodsChanged = onSaveMoods
                )

                PlannerSection.NOTAS -> NotesSection(
                    notes = notesList,
                    onNotesChanged = onSaveNotes,
                    categories = noteCategories,
                    onCategoriesChanged = onSaveNoteCategories
                )
            }
        }
    }
}

// ==================== CHECKLIST SIMPLES (TAREFAS, TRABALHO, CASA) ====================
@Composable
fun ChecklistSection(
    placeholder: String,
    accentColor: Color,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit
) {
    var newText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newText,
                    onValueChange = { newText = it },
                    placeholder = { Text(placeholder, fontSize = 13.sp, color = TextMuted) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardWhite,
                        unfocusedContainerColor = CardWhite,
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = SandBeige
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (newText.isNotBlank()) {
                            items.add(0, CheckItem(text = newText.trim()))
                            newText = ""
                            onListChanged()
                        }
                    },
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                }
            }
        }

        items(items, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isDone,
                        onCheckedChange = { checked ->
                            val idx = items.indexOf(item)
                            if (idx >= 0) {
                                items[idx] = item.copy(isDone = checked)
                                onListChanged()
                            }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = accentColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.text,
                            fontSize = 14.sp,
                            color = if (item.isDone) TextMuted else TextDark,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (item.tag.isNotEmpty()) {
                            Text(
                                text = item.tag,
                                fontSize = 11.sp,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(onClick = {
                        items.remove(item)
                        onListChanged()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remover",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==================== LISTA DE COMPRAS COM CATEGORIAS PERSONALIZÁVEIS ====================
@Composable
fun CategorizedShoppingSection(
    accentColor: Color,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    categories: MutableList<String>,
    onCategoriesChanged: () -> Unit
) {
    var newText by remember { mutableStateOf("") }
    var selectedCategoryForNew by remember {
        mutableStateOf(categories.firstOrNull() ?: "Geral")
    }
    var filterCategory by remember { mutableStateOf("Todas") }
    var showNewCategoryDialog by remember { mutableStateOf(false) }

    if (showNewCategoryDialog) {
        NewCategoryDialog(
            title = "Nova Categoria de Compras",
            placeholder = "Ex: Açougue, Bebidas, Padaria...",
            accentColor = accentColor,
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { newCat ->
                val formatted = newCat.trim().replaceFirstChar { it.uppercase() }
                if (formatted.isNotEmpty() && categories.none { it.equals(formatted, ignoreCase = true) }) {
                    categories.add(formatted)
                    onCategoriesChanged()
                }
                selectedCategoryForNew = formatted
                showNewCategoryDialog = false
            }
        )
    }

    val filteredItems = remember(items.toList(), filterCategory) {
        if (filterCategory == "Todas") items.toList()
        else items.filter { it.tag.equals(filterCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newText,
                            onValueChange = { newText = it },
                            placeholder = { Text("Adicionar item à lista...", fontSize = 13.sp, color = TextMuted) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = BgCream,
                                unfocusedContainerColor = BgCream,
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = SandBeige
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = {
                                if (newText.isNotBlank()) {
                                    items.add(
                                        0,
                                        CheckItem(
                                            text = newText.trim(),
                                            tag = selectedCategoryForNew
                                        )
                                    )
                                    newText = ""
                                    onListChanged()
                                }
                            },
                            modifier = Modifier.size(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Categoria do item:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMuted
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    CategorySelectorRow(
                        categories = categories,
                        selectedCategory = selectedCategoryForNew,
                        accentColor = accentColor,
                        onSelectCategory = { selectedCategoryForNew = it },
                        onOpenNewCategoryDialog = { showNewCategoryDialog = true },
                        onDeleteCategory = { catToRemove ->
                            if (categories.size > 1) {
                                categories.remove(catToRemove)
                                onCategoriesChanged()
                                if (selectedCategoryForNew == catToRemove) {
                                    selectedCategoryForNew = categories.first()
                                }
                                if (filterCategory == catToRemove) {
                                    filterCategory = "Todas"
                                }
                            }
                        }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filterCategory == "Todas",
                    onClick = { filterCategory = "Todas" },
                    label = {
                        Text(
                            text = "Todas (${items.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        selectedContainerColor = accentColor,
                        selectedLabelColor = Color.White
                    )
                )

                categories.forEach { cat ->
                    val count = items.count { it.tag.equals(cat, ignoreCase = true) }
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = {
                            Text(
                                text = "$cat ($count)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardWhite,
                            selectedContainerColor = accentColor,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item {
                Text(
                    text = "Nenhum item nesta categoria.",
                    fontSize = 13.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                )
            }
        }

        items(filteredItems, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isDone,
                        onCheckedChange = { checked ->
                            val idx = items.indexOf(item)
                            if (idx >= 0) {
                                items[idx] = item.copy(isDone = checked)
                                onListChanged()
                            }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = accentColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.text,
                            fontSize = 14.sp,
                            color = if (item.isDone) TextMuted else TextDark,
                            textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (item.tag.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = item.tag,
                                    fontSize = 11.sp,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    IconButton(onClick = {
                        items.remove(item)
                        onListChanged()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remover",
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// ==================== HABIT TRACKER (CONSTÂNCIA SEMANAL E MENSAL) ====================
enum class HabitConsistencyMode(val label: String) {
    SEMANAL("Semanal"),
    MENSAL("Mensal")
}

@Composable
fun HabitTrackerSection(
    selectedDate: LocalDate,
    habits: MutableList<HabitItem>,
    onHabitsChanged: () -> Unit
) {
    var newHabitName by remember { mutableStateOf("") }
    var consistencyMode by remember { mutableStateOf(HabitConsistencyMode.SEMANAL) }

    // Semana da data selecionada (Domingo a Sábado)
    val weekStart = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    }
    val weekDates = remember(weekStart) {
        (0L..6L).map { weekStart.plusDays(it) }
    }
    val weekDayShortLabels = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")

    // Mês da data selecionada
    val yearMonth = remember(selectedDate) { YearMonth.from(selectedDate) }
    val daysInMonth = yearMonth.lengthOfMonth()
    val firstDayOffset = yearMonth.atDay(1).dayOfWeek.value % 7

    val localePt = Locale("pt", "BR")
    val monthTitle = yearMonth.month.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        // 1. Campo para adicionar novo hábito
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newHabitName,
                    onValueChange = { newHabitName = it },
                    placeholder = { Text("Novo hábito (ex: Meditar 10 min)...", fontSize = 13.sp) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardWhite,
                        unfocusedContainerColor = CardWhite,
                        focusedBorderColor = SageAccent,
                        unfocusedBorderColor = SandBeige
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (newHabitName.isNotBlank()) {
                            habits.add(HabitItem(name = newHabitName.trim()))
                            newHabitName = ""
                            onHabitsChanged()
                        }
                    },
                    modifier = Modifier.size(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = SageAccent)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Adicionar hábito", tint = Color.White)
                }
            }
        }

        // 2. Seletor de visualização da constância: Semanal vs Mensal
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                                "Semana de ${weekDates.first().format(DateTimeFormatter.ofPattern("dd/MM"))} a ${weekDates.last().format(DateTimeFormatter.ofPattern("dd/MM"))}"
                            } else {
                                "Constância em $monthTitle ${yearMonth.year}"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark
                        )

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SageLight)
                                .padding(3.dp)
                        ) {
                            HabitConsistencyMode.entries.forEach { mode ->
                                val isSelected = consistencyMode == mode
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) SageAccent else Color.Transparent)
                                        .clickable { consistencyMode = mode }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else TextDark
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Cartões individuais de cada hábito
        items(habits, key = { it.id }) { habit ->
            val completedSet = remember(habit.completedDates.toList()) {
                habit.completedDates.toSet()
            }

            // Métricas semanais
            val weeklyDoneCount = weekDates.count { completedSet.contains(it.toString()) }
            val weeklyRatio = weeklyDoneCount / 7f
            val weeklyPercent = (weeklyRatio * 100).toInt()

            // Métricas mensais
            val monthPrefix = yearMonth.toString() // ex: "2026-12"
            val monthlyDoneCount = completedSet.count { it.startsWith(monthPrefix) }
            val monthlyRatio = monthlyDoneCount.toFloat() / daysInMonth.toFloat()
            val monthlyPercent = (monthlyRatio * 100).toInt()

            // Cálculo de sequência atual (dias seguidos até hoje ou ontem)
            val currentStreak = remember(completedSet) {
                var streak = 0
                var cursor = LocalDate.now()
                if (!completedSet.contains(cursor.toString())) {
                    cursor = cursor.minusDays(1)
                }
                while (completedSet.contains(cursor.toString())) {
                    streak++
                    cursor = cursor.minusDays(1)
                }
                streak
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Cabeçalho do hábito
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = habit.name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                                        "$weeklyDoneCount/7 dias ($weeklyPercent%)"
                                    } else {
                                        "$monthlyDoneCount/$daysInMonth dias ($monthlyPercent%)"
                                    },
                                    fontSize = 12.sp,
                                    color = SageAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                if (currentStreak > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(RoseLight)
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "🔥 ${currentStreak}d seguidos",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RosePrimary
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                habits.remove(habit)
                                onHabitsChanged()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remover hábito",
                                tint = TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Barra de progresso visual da constância
                    LinearProgressIndicator(
                        progress = {
                            if (consistencyMode == HabitConsistencyMode.SEMANAL) weeklyRatio else monthlyRatio
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = SageAccent,
                        trackColor = SageLight
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                        // GRADE SEMANAL (7 dias com dia da semana + número do dia)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weekDates.forEachIndexed { idx, date ->
                                val iso = date.toString()
                                val isDone = completedSet.contains(iso)
                                val isSelectedDay = date == selectedDate
                                val isToday = date == LocalDate.now()

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isDone) habit.completedDates.remove(iso)
                                            else habit.completedDates.add(iso)
                                            onHabitsChanged()
                                        }
                                        .padding(2.dp)
                                ) {
                                    Text(
                                        text = weekDayShortLabels[idx],
                                        fontSize = 10.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isToday) RosePrimary else TextMuted
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (isDone) SageAccent else SageLight)
                                            .border(
                                                width = if (isSelectedDay && !isDone) 1.5.dp else 0.dp,
                                                color = if (isSelectedDay && !isDone) RosePrimary else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Concluído",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TextDark
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // GRADE MENSAL (Mini-calendário interativo do mês inteiro)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(BgCream)
                                .padding(10.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { d ->
                                    Text(
                                        text = d,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))

                            val totalCells = firstDayOffset + daysInMonth
                            val rows = (totalCells + 6) / 7

                            for (row in 0 until rows) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                ) {
                                    for (col in 0 until 7) {
                                        val cellIndex = row * 7 + col
                                        val dayNum = cellIndex - firstDayOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val cellDate = yearMonth.atDay(dayNum)
                                            val iso = cellDate.toString()
                                            val isDone = completedSet.contains(iso)
                                            val isToday = cellDate == LocalDate.now()

                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .padding(2.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        when {
                                                            isDone -> SageAccent
                                                            isToday -> RoseLight
                                                            else -> CardWhite
                                                        }
                                                    )
                                                    .border(
                                                        width = if (isToday && !isDone) 1.dp else 0.dp,
                                                        color = if (isToday && !isDone) RosePrimary else Color.Transparent,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        if (isDone) habit.completedDates.remove(iso)
                                                        else habit.completedDates.add(iso)
                                                        onHabitsChanged()
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isDone || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isDone) Color.White else TextDark
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== DIÁRIO DE SENTIMENTOS POR DATA + OPÇÃO VER TODOS ====================
@Composable
fun MoodDiarySection(
    selectedDate: LocalDate,
    entries: MutableList<MoodEntry>,
    onMoodsChanged: () -> Unit
) {
    val moods = listOf(
        "🌸" to "Tranquila",
        "✨" to "Inspirada",
        "🥰" to "Grata",
        "😴" to "Cansada",
        "🌧️" to "Sensível",
        "🌿" to "Equilibrada"
    )
    var selectedMood by remember { mutableStateOf(moods[0]) }
    var reflectionText by remember { mutableStateOf("") }
    var showAllEntries by remember { mutableStateOf(false) }

    val selectedIso = selectedDate.toString()
    val filteredEntries = remember(entries.toList(), selectedIso, showAllEntries) {
        if (showAllEntries) entries.toList()
        else entries.filter { it.isoDate == selectedIso }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Como você está se sentindo em ${selectedDate.format(DateTimeFormatter.ofPattern("dd/MM"))}?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        moods.forEach { mood ->
                            val isSelected = selectedMood == mood
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) RoseLight else BgCream)
                                    .border(
                                        1.dp,
                                        if (isSelected) RosePrimary else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedMood = mood }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = mood.first, fontSize = 22.sp)
                                Text(text = mood.second, fontSize = 11.sp, color = TextDark)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reflectionText,
                        onValueChange = { reflectionText = it },
                        placeholder = {
                            Text("Escreva sobre o seu dia ou algo pelo qual é grata...", fontSize = 13.sp)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (reflectionText.isNotBlank()) {
                                entries.add(
                                    0,
                                    MoodEntry(
                                        isoDate = selectedDate.toString(),
                                        displayDate = selectedDate.format(DateTimeFormatter.ofPattern("dd/MM")),
                                        moodEmoji = selectedMood.first,
                                        moodLabel = selectedMood.second,
                                        note = reflectionText.trim()
                                    )
                                )
                                reflectionText = ""
                                onMoodsChanged()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB8869B)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Salvar registro")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showAllEntries,
                    onClick = { showAllEntries = false },
                    label = {
                        Text(
                            text = "Este dia (${entries.count { it.isoDate == selectedIso }})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        selectedContainerColor = Color(0xFFB8869B),
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = showAllEntries,
                    onClick = { showAllEntries = true },
                    label = {
                        Text(
                            text = "Ver todos (${entries.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        selectedContainerColor = Color(0xFFB8869B),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (filteredEntries.isEmpty()) {
            item {
                Text(
                    text = "Nenhum registro de sentimento para esta data.",
                    fontSize = 13.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                )
            }
        }

        items(filteredEntries, key = { it.id }) { entry ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(text = entry.moodEmoji, fontSize = 28.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.moodLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextDark
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = entry.displayDate,
                                    fontSize = 12.sp,
                                    color = TextMuted
                                )
                                IconButton(
                                    onClick = {
                                        entries.remove(entry)
                                        onMoodsChanged()
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Excluir registro",
                                        tint = TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = entry.note, fontSize = 13.sp, color = TextDark)
                    }
                }
            }
        }
    }
}

// ==================== NOTAS RÁPIDAS COM CATEGORIAS PERSONALIZÁVEIS ====================
@Composable
fun NotesSection(
    notes: MutableList<NoteItem>,
    onNotesChanged: () -> Unit,
    categories: MutableList<String>,
    onCategoriesChanged: () -> Unit
) {
    val noteAccent = Color(0xFF9C8E86)
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var selectedCategoryForNew by remember {
        mutableStateOf(categories.firstOrNull() ?: "Geral")
    }
    var filterCategory by remember { mutableStateOf("Todas") }
    var showNewCategoryDialog by remember { mutableStateOf(false) }

    if (showNewCategoryDialog) {
        NewCategoryDialog(
            title = "Nova Categoria de Notas",
            placeholder = "Ex: Estudos, Viagem, Livros...",
            accentColor = noteAccent,
            onDismiss = { showNewCategoryDialog = false },
            onConfirm = { newCat ->
                val formatted = newCat.trim().replaceFirstChar { it.uppercase() }
                if (formatted.isNotEmpty() && categories.none { it.equals(formatted, ignoreCase = true) }) {
                    categories.add(formatted)
                    onCategoriesChanged()
                }
                selectedCategoryForNew = formatted
                showNewCategoryDialog = false
            }
        )
    }

    val filteredNotes = remember(notes.toList(), filterCategory) {
        if (filterCategory == "Todas") notes.toList()
        else notes.filter { it.category.equals(filterCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("Título da nota...", fontSize = 13.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = noteAccent,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = { Text("Escreva sua anotação...", fontSize = 13.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = noteAccent,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Categoria da nota:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    CategorySelectorRow(
                        categories = categories,
                        selectedCategory = selectedCategoryForNew,
                        accentColor = noteAccent,
                        onSelectCategory = { selectedCategoryForNew = it },
                        onOpenNewCategoryDialog = { showNewCategoryDialog = true },
                        onDeleteCategory = { catToRemove ->
                            if (categories.size > 1) {
                                categories.remove(catToRemove)
                                onCategoriesChanged()
                                if (selectedCategoryForNew == catToRemove) {
                                    selectedCategoryForNew = categories.first()
                                }
                                if (filterCategory == catToRemove) {
                                    filterCategory = "Todas"
                                }
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            if (title.isNotBlank() || content.isNotBlank()) {
                                notes.add(
                                    0,
                                    NoteItem(
                                        title = title.ifBlank { "Nota rápida" },
                                        content = content.trim(),
                                        date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM")),
                                        category = selectedCategoryForNew
                                    )
                                )
                                title = ""
                                content = ""
                                onNotesChanged()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                        colors = ButtonDefaults.buttonColors(containerColor = noteAccent),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Guardar nota")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filterCategory == "Todas",
                    onClick = { filterCategory = "Todas" },
                    label = {
                        Text(
                            text = "Todas (${notes.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        selectedContainerColor = noteAccent,
                        selectedLabelColor = Color.White
                    )
                )

                categories.forEach { cat ->
                    val count = notes.count { it.category.equals(cat, ignoreCase = true) }
                    FilterChip(
                        selected = filterCategory == cat,
                        onClick = { filterCategory = cat },
                        label = {
                            Text(
                                text = "$cat ($count)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardWhite,
                            selectedContainerColor = noteAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (filteredNotes.isEmpty()) {
            item {
                Text(
                    text = "Nenhuma nota nesta categoria.",
                    fontSize = 13.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                )
            }
        }

        items(filteredNotes, key = { it.id }) { note ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(noteAccent.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = note.category,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = noteAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = note.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                notes.remove(note)
                                onNotesChanged()
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Excluir nota",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = note.content, fontSize = 13.sp, color = TextDark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = note.date, fontSize = 11.sp, color = TextMuted)
                }
            }
        }
    }
}

// ==================== COMPONENTES REUTILIZÁVEIS DE CATEGORIA ====================
@Composable
fun CategorySelectorRow(
    categories: List<String>,
    selectedCategory: String,
    accentColor: Color,
    onSelectCategory: (String) -> Unit,
    onOpenNewCategoryDialog: () -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        categories.forEach { category ->
            val isSelected = category.equals(selectedCategory, ignoreCase = true)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accentColor else BgCream)
                    .border(
                        1.dp,
                        if (isSelected) accentColor else SandBeige,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectCategory(category) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else TextDark
                )
                if (categories.size > 1) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remover categoria $category",
                        tint = if (isSelected) Color.White.copy(alpha = 0.85f) else TextMuted,
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { onDeleteCategory(category) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.12f))
                .border(1.dp, accentColor, RoundedCornerShape(10.dp))
                .clickable { onOpenNewCategoryDialog() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Nova categoria",
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = "Nova",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

@Composable
fun NewCategoryDialog(
    title: String,
    placeholder: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var categoryName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextDark
            )
        },
        text = {
            OutlinedTextField(
                value = categoryName,
                onValueChange = { categoryName = it },
                placeholder = { Text(placeholder, fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = SandBeige
                )
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (categoryName.isNotBlank()) {
                        onConfirm(categoryName)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextMuted)
            }
        }
    )
}

@Composable
fun SectionBanner(title: String, subtitle: String, accentColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = TextMuted
            )
        }
    }
}
