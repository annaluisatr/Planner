package com.example.plannerdigital

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.TimeZone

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
        "Organize suas prioridades pessoais e agenda",
        Icons.Rounded.CheckCircleOutline,
        RosePrimary
    ),
    HABITOS(
        "Hábitos",
        "Habit Tracker",
        "Acompanhe sua constância ao longo da semana",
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
        "Mercado, farmácia e itens para reposição",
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
        "Anote ideias soltas, listas rápidas e inspirações",
        Icons.Rounded.EditNote,
        Color(0xFF9C8E86)
    )
}

data class CalendarAccountOption(
    val id: Long,
    val displayName: String,
    val accountName: String,
    val isGoogle: Boolean
)

data class CheckItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val isDone: Boolean = false,
    val tag: String = "",
    val calendarEventId: Long? = null
)

data class HabitItem(
    val id: Long = System.nanoTime(),
    val name: String,
    val daysDone: MutableList<Boolean> = mutableStateListOf(false, false, false, false, false, false, false)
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
    val date: String
)

// ==================== SINCRONIZAÇÃO NATIVA COM GOOGLE AGENDA ====================
object GoogleCalendarSyncHelper {

    fun hasPermissions(context: Context): Boolean {
        val readGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        val writeGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        return readGranted && writeGranted
    }

    fun getAvailableCalendars(context: Context): List<CalendarAccountOption> {
        if (!hasPermissions(context)) return emptyList()

        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )

        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString())

        val list = mutableListOf<CalendarAccountOption>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val accountName = cursor.getString(1) ?: "Local"
                    val accountType = cursor.getString(2) ?: ""
                    val displayName = cursor.getString(3) ?: accountName
                    val isGoogle = accountType == "com.google"

                    list.add(
                        CalendarAccountOption(
                            id = id,
                            displayName = displayName,
                            accountName = accountName,
                            isGoogle = isGoogle
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        return list.sortedByDescending {
            when {
                it.isGoogle && it.accountName.contains("@") &&
                        (it.displayName.equals(it.accountName, true) || it.displayName.equals("Eventos", true)) -> 3
                it.isGoogle -> 2
                else -> 1
            }
        }
    }

    fun resolveTargetCalendar(context: Context, savedCalendarId: Long?): CalendarAccountOption? {
        val available = getAvailableCalendars(context)
        if (available.isEmpty()) return null
        if (savedCalendarId != null && savedCalendarId > 0L) {
            available.find { it.id == savedCalendarId }?.let { return it }
        }
        return available.first()
    }

    fun importEventsForDate(
        context: Context,
        date: LocalDate,
        targetCalendarId: Long? = null
    ): List<CheckItem> {
        if (!hasPermissions(context)) return emptyList()

        val zone = ZoneId.systemDefault()
        val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.CALENDAR_ID
        )

        val selection = if (targetCalendarId != null && targetCalendarId > 0L) {
            "(${CalendarContract.Events.DTSTART} >= ?) AND (${CalendarContract.Events.DTSTART} <= ?) AND (${CalendarContract.Events.DELETED} != 1) AND (${CalendarContract.Events.CALENDAR_ID} = ?)"
        } else {
            "(${CalendarContract.Events.DTSTART} >= ?) AND (${CalendarContract.Events.DTSTART} <= ?) AND (${CalendarContract.Events.DELETED} != 1)"
        }

        val selectionArgs = if (targetCalendarId != null && targetCalendarId > 0L) {
            arrayOf(startMillis.toString(), endMillis.toString(), targetCalendarId.toString())
        } else {
            arrayOf(startMillis.toString(), endMillis.toString())
        }

        val imported = mutableListOf<CheckItem>()
        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val eventId = cursor.getLong(0)
                    val title = cursor.getString(1) ?: continue
                    if (title.isNotBlank()) {
                        imported.add(
                            CheckItem(
                                text = title,
                                isDone = false,
                                tag = "Google Agenda",
                                calendarEventId = eventId
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return imported
    }

    fun exportTaskToCalendar(
        context: Context,
        title: String,
        date: LocalDate,
        savedCalendarId: Long?,
        showToast: Boolean = true
    ): Long? {
        if (!hasPermissions(context)) {
            if (showToast) Toast.makeText(context, "Sem permissão de Agenda.", Toast.LENGTH_SHORT).show()
            return null
        }
        val targetCalendar = resolveTargetCalendar(context, savedCalendarId)
        if (targetCalendar == null) {
            if (showToast) {
                Toast.makeText(context, "Nenhuma conta Google Agenda encontrada.", Toast.LENGTH_LONG).show()
            }
            return null
        }

        val startMillis = date.atTime(9, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val endMillis = startMillis + 60 * 60 * 1000

        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DESCRIPTION, "Sincronizado pelo Meu Planner")
            put(CalendarContract.Events.CALENDAR_ID, targetCalendar.id)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }

        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            val eventId = uri?.lastPathSegment?.toLongOrNull()
            if (eventId != null && showToast) {
                Toast.makeText(
                    context,
                    "Salvo na agenda: ${targetCalendar.accountName}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            eventId
        } catch (e: Exception) {
            if (showToast) Toast.makeText(context, "Erro ao salvar: ${e.message}", Toast.LENGTH_LONG).show()
            null
        }
    }
}

// ==================== PERSISTÊNCIA LOCAL ====================
class PlannerStorage(context: Context) {
    private val prefs = context.getSharedPreferences("planner_digital_prefs", Context.MODE_PRIVATE)

    fun saveSelectedCalendarId(id: Long) {
        prefs.edit().putLong("selected_google_calendar_id", id).apply()
    }

    fun loadSelectedCalendarId(): Long? {
        val id = prefs.getLong("selected_google_calendar_id", -1L)
        return if (id > 0L) id else null
    }

    fun saveCheckList(key: String, list: List<CheckItem>) {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("isDone", item.isDone)
                put("tag", item.tag)
                if (item.calendarEventId != null) put("calendarEventId", item.calendarEventId)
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
                    tag = obj.optString("tag", ""),
                    calendarEventId = if (obj.has("calendarEventId")) obj.getLong("calendarEventId") else null
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveHabits(list: List<HabitItem>) {
        val array = JSONArray()
        list.forEach { habit ->
            val daysArray = JSONArray()
            habit.daysDone.forEach { daysArray.put(it) }
            val obj = JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("daysDone", daysArray)
            }
            array.put(obj)
        }
        prefs.edit().putString("habits_list", array.toString()).apply()
    }

    fun loadHabits(defaultItems: List<HabitItem>): List<HabitItem> {
        val raw = prefs.getString("habits_list", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val daysJson = obj.getJSONArray("daysDone")
                val stateDays = mutableStateListOf<Boolean>()
                for (d in 0 until 7) {
                    stateDays.add(daysJson.optBoolean(d, false))
                }
                HabitItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    name = obj.getString("name"),
                    daysDone = stateDays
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
            }
            array.put(obj)
        }
        prefs.edit().putString("notes_list", array.toString()).apply()
    }

    fun loadNotes(defaultItems: List<NoteItem>): List<NoteItem> {
        val raw = prefs.getString("notes_list", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                NoteItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    date = obj.getString("date")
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

    // Conta / agenda selecionada pelo usuário
    var selectedCalendarId by remember { mutableStateOf(storage.loadSelectedCalendarId()) }
    var showCalendarPickerDialog by remember { mutableStateOf(false) }
    var availableCalendars by remember { mutableStateOf<List<CalendarAccountOption>>(emptyList()) }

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

    val notesList = remember {
        mutableStateListOf<NoteItem>().apply {
            addAll(
                storage.loadNotes(
                    listOf(
                        NoteItem(
                            title = "Ideias para o fim de semana",
                            content = "Passeio ao ar livre pela manhã e jantar especial em casa.",
                            date = "Hoje"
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

    fun syncWithGoogleCalendar(targetDate: LocalDate, showFeedback: Boolean = false) {
        if (!GoogleCalendarSyncHelper.hasPermissions(context)) return

        val resolved = GoogleCalendarSyncHelper.resolveTargetCalendar(context, selectedCalendarId)
        val keyForDate = "daily_tasks_$targetDate"

        val importedEvents = GoogleCalendarSyncHelper.importEventsForDate(
            context = context,
            date = targetDate,
            targetCalendarId = resolved?.id
        )
        var addedCount = 0
        importedEvents.forEach { eventItem ->
            val alreadyExists = dailyTasks.any {
                (it.calendarEventId != null && it.calendarEventId == eventItem.calendarEventId) ||
                        it.text.equals(eventItem.text, ignoreCase = true)
            }
            if (!alreadyExists) {
                dailyTasks.add(0, eventItem)
                addedCount++
            }
        }

        var exportedCount = 0
        for (i in dailyTasks.indices) {
            val task = dailyTasks[i]
            if (task.calendarEventId == null && !task.isDone) {
                val createdId = GoogleCalendarSyncHelper.exportTaskToCalendar(
                    context = context,
                    title = task.text,
                    date = targetDate,
                    savedCalendarId = resolved?.id,
                    showToast = false
                )
                if (createdId != null) {
                    dailyTasks[i] = task.copy(calendarEventId = createdId, tag = "Google Agenda")
                    exportedCount++
                }
            }
        }

        storage.saveCheckList(keyForDate, dailyTasks)

        if (showFeedback) {
            val accountMsg = resolved?.accountName ?: "Agenda"
            Toast.makeText(
                context,
                "$accountMsg: $addedCount importado(s), $exportedCount enviado(s).",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions.values.all { it }
        if (granted) {
            availableCalendars = GoogleCalendarSyncHelper.getAvailableCalendars(context)
            syncWithGoogleCalendar(selectedDate, showFeedback = true)
        } else {
            Toast.makeText(
                context,
                "Permita o acesso à Agenda para importar e exportar eventos.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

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

        if (GoogleCalendarSyncHelper.hasPermissions(context)) {
            availableCalendars = GoogleCalendarSyncHelper.getAvailableCalendars(context)
            syncWithGoogleCalendar(selectedDate, showFeedback = false)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
                )
            )
        }
    }

    // Diálogo para escolher qual conta / agenda sincronizar
    if (showCalendarPickerDialog) {
        AlertDialog(
            onDismissRequest = { showCalendarPickerDialog = false },
            containerColor = CardWhite,
            title = {
                Text(
                    text = "Escolher Conta da Agenda",
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
            },
            text = {
                if (availableCalendars.isEmpty()) {
                    Text(
                        text = "Nenhuma conta Google Agenda encontrada nas configurações deste celular.",
                        fontSize = 13.sp,
                        color = TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Selecione em qual e-mail suas tarefas devem ser salvas:",
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                        val currentResolvedId = GoogleCalendarSyncHelper.resolveTargetCalendar(
                            context, selectedCalendarId
                        )?.id

                        availableCalendars.forEach { cal ->
                            val isSelected = cal.id == currentResolvedId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) RoseLight else BgCream)
                                    .clickable {
                                        selectedCalendarId = cal.id
                                        storage.saveSelectedCalendarId(cal.id)
                                        showCalendarPickerDialog = false
                                        syncWithGoogleCalendar(selectedDate, showFeedback = true)
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = RosePrimary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = cal.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextDark
                                    )
                                    Text(
                                        text = cal.accountName,
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCalendarPickerDialog = false }) {
                    Text("Fechar", color = RosePrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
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
                },
                onOpenCalendarAccountPicker = {
                    if (GoogleCalendarSyncHelper.hasPermissions(context)) {
                        availableCalendars = GoogleCalendarSyncHelper.getAvailableCalendars(context)
                        showCalendarPickerDialog = true
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR
                            )
                        )
                    }
                },
                onSyncGoogleCalendar = {
                    if (GoogleCalendarSyncHelper.hasPermissions(context)) {
                        syncWithGoogleCalendar(selectedDate, showFeedback = true)
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CALENDAR,
                                Manifest.permission.WRITE_CALENDAR
                            )
                        )
                    }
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
                        habits = habits,
                        onSaveHabits = { storage.saveHabits(habits) },
                        moodEntries = moodEntries,
                        onSaveMoods = { storage.saveMoods(moodEntries) },
                        notesList = notesList,
                        onSaveNotes = { storage.saveNotes(notesList) },
                        onExportTaskToGoogleCalendar = { taskTitle ->
                            if (GoogleCalendarSyncHelper.hasPermissions(context)) {
                                GoogleCalendarSyncHelper.exportTaskToCalendar(
                                    context = context,
                                    title = taskTitle,
                                    date = selectedDate,
                                    savedCalendarId = selectedCalendarId,
                                    showToast = true
                                )
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR
                                    )
                                )
                                null
                            }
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
    onGoToToday: () -> Unit,
    onOpenCalendarAccountPicker: () -> Unit,
    onSyncGoogleCalendar: () -> Unit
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
                .padding(horizontal = 18.dp, vertical = 14.dp)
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
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isToday || viewMode != PlannerViewMode.DIARIO) {
                        OutlinedButton(
                            onClick = onGoToToday,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, RosePrimary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Hoje",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                        }
                    }

                    // Botão para escolher o e-mail da Agenda
                    IconButton(
                        onClick = onOpenCalendarAccountPicker,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgCream)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Escolher e-mail da Agenda",
                            tint = RosePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    FilledTonalButton(
                        onClick = onSyncGoogleCalendar,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = RoseLight,
                            contentColor = RosePrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Sincronizar Agenda",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Agenda",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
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

// ==================== VISÃO DIÁRIA (TOPO FIXO ATÉ O BANNER DA ABA) ====================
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
    habits: MutableList<HabitItem>,
    onSaveHabits: () -> Unit,
    moodEntries: MutableList<MoodEntry>,
    onSaveMoods: () -> Unit,
    notesList: MutableList<NoteItem>,
    onSaveNotes: () -> Unit,
    onExportTaskToGoogleCalendar: (String) -> Long?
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
                    placeholder = "Nova tarefa (sincroniza com Google Agenda)...",
                    accentColor = RosePrimary,
                    items = dailyTasks,
                    onListChanged = onSaveDailyTasks,
                    autoExportOnAdd = true,
                    showCalendarExport = true,
                    onExportToCalendar = onExportTaskToGoogleCalendar
                )

                PlannerSection.TRABALHO -> ChecklistSection(
                    placeholder = "Nova demanda de trabalho...",
                    accentColor = Color(0xFF8A9AB8),
                    items = workTasks,
                    onListChanged = onSaveWorkTasks,
                    autoExportOnAdd = true,
                    showCalendarExport = true,
                    onExportToCalendar = onExportTaskToGoogleCalendar
                )

                PlannerSection.CASA -> ChecklistSection(
                    placeholder = "Adicionar cuidado com a casa...",
                    accentColor = Color(0xFFC99E76),
                    items = homeRoutines,
                    onListChanged = onSaveHomeRoutines
                )

                PlannerSection.COMPRAS -> ChecklistSection(
                    placeholder = "Adicionar item à lista...",
                    accentColor = Color(0xFFD1889E),
                    items = shoppingList,
                    onListChanged = onSaveShoppingList
                )

                PlannerSection.HABITOS -> HabitTrackerSection(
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
                    onNotesChanged = onSaveNotes
                )
            }
        }
    }
}

// ==================== CHECKLIST COM ROLAGEM UNIFICADA ====================
@Composable
fun ChecklistSection(
    placeholder: String,
    accentColor: Color,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    autoExportOnAdd: Boolean = false,
    showCalendarExport: Boolean = false,
    onExportToCalendar: (String) -> Long? = { null }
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
                            val cleanText = newText.trim()
                            val eventId = if (autoExportOnAdd) onExportToCalendar(cleanText) else null
                            items.add(
                                0,
                                CheckItem(
                                    text = cleanText,
                                    tag = if (eventId != null) "Google Agenda" else "",
                                    calendarEventId = eventId
                                )
                            )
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

                    if (showCalendarExport) {
                        IconButton(onClick = {
                            val newId = onExportToCalendar(item.text)
                            if (newId != null) {
                                val idx = items.indexOf(item)
                                if (idx >= 0) {
                                    items[idx] = item.copy(calendarEventId = newId, tag = "Google Agenda")
                                    onListChanged()
                                }
                            }
                        }) {
                            Icon(
                                imageVector = if (item.calendarEventId != null) Icons.Rounded.EventAvailable else Icons.Rounded.Event,
                                contentDescription = "Enviar para Google Agenda",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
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

// ==================== HABIT TRACKER COM ROLAGEM UNIFICADA ====================
@Composable
fun HabitTrackerSection(
    habits: MutableList<HabitItem>,
    onHabitsChanged: () -> Unit
) {
    var newHabitName by remember { mutableStateOf("") }
    val daysOfWeek = listOf("S", "T", "Q", "Q", "S", "S", "D")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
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

        items(habits, key = { it.id }) { habit ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = habit.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextDark,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${habit.daysDone.count { it }}/7 dias",
                            fontSize = 12.sp,
                            color = SageAccent,
                            fontWeight = FontWeight.Bold
                        )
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
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        daysOfWeek.forEachIndexed { index, dayLabel ->
                            val completed = habit.daysDone[index]
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (completed) SageAccent else SageLight)
                                    .clickable {
                                        habit.daysDone[index] = !completed
                                        onHabitsChanged()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (completed) Color.White else TextDark
                                )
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

// ==================== NOTAS RÁPIDAS COM ROLAGEM UNIFICADA ====================
@Composable
fun NotesSection(
    notes: MutableList<NoteItem>,
    onNotesChanged: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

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
                            focusedBorderColor = RosePrimary,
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
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank() || content.isNotBlank()) {
                                notes.add(
                                    0,
                                    NoteItem(
                                        title = title.ifBlank { "Nota rápida" },
                                        content = content.trim(),
                                        date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM"))
                                    )
                                )
                                title = ""
                                content = ""
                                onNotesChanged()
                            }
                        },
                        modifier = Modifier.align(Alignment.End),
                        colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Guardar nota")
                    }
                }
            }
        }

        items(notes, key = { it.id }) { note ->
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
                        Text(
                            text = note.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = note.content, fontSize = 13.sp, color = TextDark)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = note.date, fontSize = 11.sp, color = TextMuted)
                }
            }
        }
    }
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
