package com.example.plannerdigital

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private enum class QuickEditTarget {
    DAILY_TASK,
    SHOPPING_ITEM,
    HOME_ROUTINE,
    WORK_TASK,
    MEDICATION
}

// ==================== VISÃO DIÁRIA COM DESLIZE HORIZONTAL ====================
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DailyViewWithPager(
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    onGoToToday: () -> Unit,
    activeSection: PlannerSection,
    onSectionChange: (PlannerSection) -> Unit,
    storage: PlannerStorage,
    dailySyncVersion: Int = 0,
    exactAlarmAllowed: Boolean = true,
    overdueCount: Int = 0,
    onOpenOverdueModal: () -> Unit = {},
    onQuickMoveOverdueToToday: () -> Unit = {},
    onDailyTasksModified: () -> Unit = {},
    undatedTasks: MutableList<CheckItem>,
    onSaveUndatedTasks: () -> Unit,
    medicationReminders: MutableList<MedicationReminderItem>,
    onSaveMedications: () -> Unit,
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
    val anchorDate = remember { LocalDate.now() }
    val initialPage = 5000
    val pagerState = rememberPagerState(
        initialPage = initialPage + ChronoUnit.DAYS.between(anchorDate, selectedDate).toInt(),
        pageCount = { 10000 }
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedDate) {
        val targetPage = initialPage + ChronoUnit.DAYS.between(anchorDate, selectedDate).toInt()
        if (targetPage in 0 until 10000 && pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        val pageDate = anchorDate.plusDays((pagerState.currentPage - initialPage).toLong())
        if (pageDate != selectedDate) {
            onDateChange(pageDate)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 1
    ) { page ->
        val pageDate = anchorDate.plusDays((page - initialPage).toLong())
        val dailyTasksKey = "daily_tasks_$pageDate"

        val pageDailyTasks = remember(pageDate, dailySyncVersion) {
            mutableStateListOf<CheckItem>().apply {
                val defaultToday = if (pageDate == LocalDate.now()) {
                    listOf(
                        CheckItem(text = "Revisar compromissos da semana", isDone = true),
                        CheckItem(text = "Beber 2L de água ao longo do dia", isDone = false)
                    )
                } else {
                    emptyList()
                }
                addAll(storage.getTasksForDateWithRecurrence(pageDate, defaultToday))
            }
        }

        SingleDayUnifiedScrollPage(
            pageDate = pageDate,
            storage = storage,
            exactAlarmAllowed = exactAlarmAllowed,
            overdueCount = overdueCount,
            onOpenOverdueModal = onOpenOverdueModal,
            onQuickMoveOverdueToToday = onQuickMoveOverdueToToday,
            onPrevDay = {
                coroutineScope.launch {
                    pagerState.animateScrollToPage((page - 1).coerceAtLeast(0))
                }
            },
            onNextDay = {
                coroutineScope.launch {
                    pagerState.animateScrollToPage((page + 1).coerceAtMost(9999))
                }
            },
            onGoToToday = onGoToToday,
            activeSection = activeSection,
            onSectionChange = onSectionChange,
            dailyTasks = pageDailyTasks,
            onSaveDailyTasks = {
                storage.saveCheckList(dailyTasksKey, pageDailyTasks)
                onDailyTasksModified()
            },
            undatedTasks = undatedTasks,
            onSaveUndatedTasks = onSaveUndatedTasks,
            medicationReminders = medicationReminders,
            onSaveMedications = onSaveMedications,
            workTasks = workTasks,
            onSaveWorkTasks = onSaveWorkTasks,
            homeRoutines = homeRoutines,
            onSaveHomeRoutines = onSaveHomeRoutines,
            shoppingList = shoppingList,
            onSaveShoppingList = onSaveShoppingList,
            shoppingCategories = shoppingCategories,
            onSaveShoppingCategories = onSaveShoppingCategories,
            habits = habits,
            onSaveHabits = onSaveHabits,
            moodEntries = moodEntries,
            onSaveMoods = onSaveMoods,
            notesList = notesList,
            onSaveNotes = onSaveNotes,
            noteCategories = noteCategories,
            onSaveNoteCategories = onSaveNoteCategories
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SingleDayUnifiedScrollPage(
    pageDate: LocalDate,
    storage: PlannerStorage,
    exactAlarmAllowed: Boolean,
    overdueCount: Int,
    onOpenOverdueModal: () -> Unit,
    onQuickMoveOverdueToToday: () -> Unit,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onGoToToday: () -> Unit,
    activeSection: PlannerSection,
    onSectionChange: (PlannerSection) -> Unit,
    dailyTasks: MutableList<CheckItem>,
    onSaveDailyTasks: () -> Unit,
    undatedTasks: MutableList<CheckItem>,
    onSaveUndatedTasks: () -> Unit,
    medicationReminders: MutableList<MedicationReminderItem>,
    onSaveMedications: () -> Unit,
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
    val context = LocalContext.current
    val localePt = Locale("pt", "BR")
    val dayOfWeekName = pageDate.dayOfWeek.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }
    val formattedDate = pageDate.format(DateTimeFormatter.ofPattern("dd 'de' MMMM", localePt))
    val isToday = pageDate == LocalDate.now()

    var simpleInputText by remember(activeSection, pageDate) { mutableStateOf("") }
    var selectedTaskRecurrence by remember { mutableStateOf(TaskRecurrence.NONE) }
    var undatedInputText by remember { mutableStateOf("") }
    var isUndatedExpanded by remember { mutableStateOf(true) }

    var hideCompletedTasks by remember { mutableStateOf(false) }
    var sortOptionTasks by remember { mutableStateOf(ListSortOption.DEFAULT) }

    var hideCompletedShopping by remember { mutableStateOf(false) }
    var sortOptionShopping by remember { mutableStateOf(ListSortOption.DEFAULT) }

    var hideCompletedWork by remember { mutableStateOf(false) }
    var sortOptionWork by remember { mutableStateOf(ListSortOption.DEFAULT) }

    var quickEditTarget by remember { mutableStateOf<QuickEditTarget?>(null) }
    var editingCheckItem by remember { mutableStateOf<CheckItem?>(null) }
    var editingMedication by remember { mutableStateOf<MedicationReminderItem?>(null) }

    var medNameInput by remember { mutableStateOf("") }
    var medDoseInput by remember { mutableStateOf("") }
    var medHour by remember { mutableIntStateOf(8) }
    var medMinute by remember { mutableIntStateOf(0) }

    var shoppingInputText by remember { mutableStateOf("") }
    var selectedShoppingCat by remember { mutableStateOf(shoppingCategories.firstOrNull() ?: "Geral") }
    var filterShoppingCat by remember { mutableStateOf("Todas") }
    var showNewShoppingCatDialog by remember { mutableStateOf(false) }

    var newHabitName by remember { mutableStateOf("") }
    var habitConsistencyMode by remember { mutableStateOf(HabitConsistencyMode.SEMANAL) }

    val moods = listOf(
        "🌸" to "Tranquila",
        "✨" to "Inspirada",
        "🥰" to "Grata",
        "😊" to "Feliz",
        "😴" to "Cansada",
        "🌧️" to "Sensível",
        "🌿" to "Equilibrada",
        "💪" to "Motivada"
    )
    var selectedMood by remember { mutableStateOf(moods[0]) }
    var diaryTitle by remember { mutableStateOf("") }
    var diaryFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    var diarySpans by remember { mutableStateOf<List<RichSpanData>>(emptyList()) }
    var diaryPhotos by remember { mutableStateOf<List<String>>(emptyList()) }
    var diaryCardColor by remember { mutableStateOf(Color.White) }
    var editingEntryId by remember { mutableStateOf<Long?>(null) }
    var showAllMoodEntries by remember { mutableStateOf(false) }
    var previewPhotoFile by remember { mutableStateOf<String?>(null) }

    var activeBold by remember { mutableStateOf(false) }
    var activeItalic by remember { mutableStateOf(false) }
    var activeUnderline by remember { mutableStateOf(false) }
    var activeStrike by remember { mutableStateOf(false) }
    var activeTextColor by remember { mutableStateOf<Color?>(null) }
    var activeHighlightColor by remember { mutableStateOf<Color?>(null) }

    val diaryPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val addedFiles = uris.mapNotNull { DiaryPhotoStorage.copyAndCompressUriToInternal(context, it) }
            if (addedFiles.isNotEmpty()) {
                diaryPhotos = diaryPhotos + addedFiles
            } else {
                Toast.makeText(context, "Não foi possível carregar a foto.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ==================== MODAL DE EDIÇÃO RÁPIDA ====================
    if (quickEditTarget != null) {
        QuickEditItemModal(
            target = quickEditTarget!!,
            checkItem = editingCheckItem,
            medicationItem = editingMedication,
            shoppingCategories = shoppingCategories,
            onDismiss = {
                quickEditTarget = null
                editingCheckItem = null
                editingMedication = null
            },
            onSaveCheckItem = { updated ->
                when (quickEditTarget) {
                    QuickEditTarget.DAILY_TASK -> {
                        val idx = dailyTasks.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) {
                            dailyTasks[idx] = updated
                            if (updated.reminderTime.isNotEmpty() && !updated.isDone) {
                                val parts = updated.reminderTime.split(":")
                                if (parts.size == 2) {
                                    ReminderScheduler.scheduleOneTimeTask(
                                        context = context,
                                        id = updated.id,
                                        title = updated.text,
                                        date = pageDate,
                                        hour = parts[0].toIntOrNull() ?: 9,
                                        minute = parts[1].toIntOrNull() ?: 0
                                    )
                                }
                            } else {
                                ReminderScheduler.cancelReminder(context, updated.id)
                            }
                            onSaveDailyTasks()
                        }
                    }
                    QuickEditTarget.SHOPPING_ITEM -> {
                        val idx = shoppingList.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) {
                            shoppingList[idx] = updated
                            onSaveShoppingList()
                        }
                    }
                    QuickEditTarget.HOME_ROUTINE -> {
                        val idx = homeRoutines.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) {
                            homeRoutines[idx] = updated
                            onSaveHomeRoutines()
                        }
                    }
                    QuickEditTarget.WORK_TASK -> {
                        val idx = workTasks.indexOfFirst { it.id == updated.id }
                        if (idx >= 0) {
                            workTasks[idx] = updated
                            onSaveWorkTasks()
                        }
                    }
                    else -> {}
                }
                quickEditTarget = null
                editingCheckItem = null
            },
            onSaveMedication = { updatedMed ->
                val idx = medicationReminders.indexOfFirst { it.id == updatedMed.id }
                if (idx >= 0) {
                    medicationReminders[idx] = updatedMed
                    medicationReminders.sortWith(compareBy({ it.hour }, { it.minute }))
                    onSaveMedications()
                    if (updatedMed.isActive) {
                        ReminderScheduler.scheduleDailyMedication(
                            context = context,
                            id = updatedMed.id,
                            title = updatedMed.name,
                            notes = updatedMed.dosageOrNote,
                            hour = updatedMed.hour,
                            minute = updatedMed.minute
                        )
                    } else {
                        ReminderScheduler.cancelReminder(context, updatedMed.id)
                    }
                }
                quickEditTarget = null
                editingMedication = null
            }
        )
    }

    if (previewPhotoFile != null) {
        val bmp = remember(previewPhotoFile) { DiaryPhotoStorage.loadBitmap(context, previewPhotoFile!!) }
        Dialog(onDismissRequest = { previewPhotoFile = null }) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Black)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Foto ampliada",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 460.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    IconButton(
                        onClick = { previewPhotoFile = null },
                        modifier = Modifier
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                }
            }
        }
    }

    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var selectedNoteCat by remember { mutableStateOf(noteCategories.firstOrNull() ?: "Geral") }
    var filterNoteCat by remember { mutableStateOf("Todas") }
    var showNewNoteCatDialog by remember { mutableStateOf(false) }

    if (showNewShoppingCatDialog) {
        NewCategoryDialog(
            title = "Nova Categoria de Compras",
            placeholder = "Ex: Açougue, Bebidas, Padaria...",
            accentColor = Color(0xFFD1889E),
            onDismiss = { showNewShoppingCatDialog = false },
            onConfirm = { newCat ->
                val formatted = newCat.trim().replaceFirstChar { it.uppercase() }
                if (formatted.isNotEmpty() && shoppingCategories.none { it.equals(formatted, ignoreCase = true) }) {
                    shoppingCategories.add(formatted)
                    onSaveShoppingCategories()
                }
                selectedShoppingCat = formatted
                showNewShoppingCatDialog = false
            }
        )
    }

    if (showNewNoteCatDialog) {
        NewCategoryDialog(
            title = "Nova Categoria de Notas",
            placeholder = "Ex: Estudos, Viagem, Livros...",
            accentColor = Color(0xFF9C8E86),
            onDismiss = { showNewNoteCatDialog = false },
            onConfirm = { newCat ->
                val formatted = newCat.trim().replaceFirstChar { it.uppercase() }
                if (formatted.isNotEmpty() && noteCategories.none { it.equals(formatted, ignoreCase = true) }) {
                    noteCategories.add(formatted)
                    onSaveNoteCategories()
                }
                selectedNoteCat = formatted
                showNewNoteCatDialog = false
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "day_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevDay,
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
                                    .background(TodaySoftBg)
                                    .border(1.dp, TodayAmber, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "HOJE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TodayAmber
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
                            color = TodayAmber,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable { onGoToToday() }
                        )
                    }
                }

                IconButton(
                    onClick = onNextDay,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CardWhite)
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Próximo dia", tint = RosePrimary)
                }
            }
        }

        // ==================== CARD RESUMO PANORÂMICO DO DIA ====================
        item(key = "daily_panoramic_summary") {
            val pageIso = pageDate.toString()
            val tasksDone = dailyTasks.count { it.isDone }
            val tasksTotal = dailyTasks.size
            val habitsDone = habits.count { it.completedDates.contains(pageIso) }
            val habitsTotal = habits.size
            val medsTaken = medicationReminders.count { it.takenDates.contains(pageIso) }
            val medsTotal = medicationReminders.size
            val dayMood = moodEntries.firstOrNull { it.isoDate == pageIso }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PanoramicMetricPill(
                        label = "Tarefas",
                        value = "$tasksDone/$tasksTotal",
                        accent = RosePrimary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSectionChange(PlannerSection.TAREFAS) }
                    )
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(SandBeige))
                    PanoramicMetricPill(
                        label = "Hábitos",
                        value = "$habitsDone/$habitsTotal",
                        accent = SageAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSectionChange(PlannerSection.HABITOS) }
                    )
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(SandBeige))
                    PanoramicMetricPill(
                        label = "Remédios",
                        value = "$medsTaken/$medsTotal",
                        accent = MedTeal,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSectionChange(PlannerSection.LEMBRETES) }
                    )
                    Box(modifier = Modifier.width(1.dp).height(26.dp).background(SandBeige))
                    PanoramicMetricPill(
                        label = "Humor",
                        value = dayMood?.moodEmoji ?: "—",
                        accent = MoodLilac,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSectionChange(PlannerSection.SENTIMENTOS) }
                    )
                }
            }
        }

        // ==================== BANNER DE TAREFAS ATRASADAS ====================
        if (overdueCount > 0) {
            item(key = "overdue_tasks_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(TodaySoftBg)
                        .border(1.dp, TodayAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .clickable { onOpenOverdueModal() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HistoryToggleOff,
                            contentDescription = null,
                            tint = TodayAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "$overdueCount tarefa(s) pendente(s) de dias anteriores",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                            Text(
                                text = "Toque para escolher ou mover para Hoje / Amanhã",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(TodayAmber)
                                .clickable { onQuickMoveOverdueToToday() }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Mover p/ Hoje",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        stickyHeader(key = "sections_sticky_bar") {
            Surface(
                color = BgCream,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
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
            }
        }

        item(key = "section_banner") {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionBanner(
                    title = activeSection.bannerTitle,
                    subtitle = activeSection.bannerSubtitle,
                    accentColor = activeSection.color
                )
            }
        }

        when (activeSection) {
            PlannerSection.TAREFAS -> {
                dailyTasksWithRemindersItems(
                    context = context,
                    storage = storage,
                    pageDate = pageDate,
                    placeholder = "Nova tarefa para ${pageDate.format(DateTimeFormatter.ofPattern("dd/MM"))}...",
                    accentColor = RosePrimary,
                    inputText = simpleInputText,
                    onInputChange = { simpleInputText = it },
                    selectedRecurrence = selectedTaskRecurrence,
                    onSelectRecurrence = { selectedTaskRecurrence = it },
                    hideCompleted = hideCompletedTasks,
                    onToggleHideCompleted = { hideCompletedTasks = it },
                    sortOption = sortOptionTasks,
                    onSortOptionChange = { sortOptionTasks = it },
                    onEditItem = { item ->
                        editingCheckItem = item
                        quickEditTarget = QuickEditTarget.DAILY_TASK
                    },
                    items = dailyTasks,
                    onListChanged = onSaveDailyTasks,
                    onClearInput = {
                        simpleInputText = ""
                        selectedTaskRecurrence = TaskRecurrence.NONE
                    }
                )

                undatedTasksBlockItem(
                    isExpanded = isUndatedExpanded,
                    onToggleExpanded = { isUndatedExpanded = !isUndatedExpanded },
                    inputText = undatedInputText,
                    onInputChange = { undatedInputText = it },
                    onClearInput = { undatedInputText = "" },
                    undatedTasks = undatedTasks,
                    onSaveUndatedTasks = onSaveUndatedTasks,
                    targetDayLabel = if (isToday) "Hoje" else pageDate.format(DateTimeFormatter.ofPattern("dd/MM")),
                    onMoveToCurrentDay = { task ->
                        undatedTasks.remove(task)
                        onSaveUndatedTasks()
                        dailyTasks.add(0, task.copy(id = System.nanoTime()))
                        onSaveDailyTasks()
                    }
                )
            }

            PlannerSection.CASA -> simpleChecklistItems(
                placeholder = "Adicionar cuidado com a casa...",
                accentColor = GoldWarm,
                inputText = simpleInputText,
                onInputChange = { simpleInputText = it },
                showFilterSortBar = false,
                onEditItem = { item ->
                    editingCheckItem = item
                    quickEditTarget = QuickEditTarget.HOME_ROUTINE
                },
                items = homeRoutines,
                onListChanged = onSaveHomeRoutines,
                onClearInput = { simpleInputText = "" }
            )

            PlannerSection.HABITOS -> habitTrackerItems(
                selectedDate = pageDate,
                newHabitName = newHabitName,
                onNewHabitNameChange = { newHabitName = it },
                onClearHabitInput = { newHabitName = "" },
                consistencyMode = habitConsistencyMode,
                onConsistencyModeChange = { habitConsistencyMode = it },
                habits = habits,
                onHabitsChanged = onSaveHabits
            )

            PlannerSection.SENTIMENTOS -> richDiaryItems(
                context = context,
                selectedDate = pageDate,
                moods = moods,
                selectedMood = selectedMood,
                onSelectMood = { selectedMood = it },
                diaryTitle = diaryTitle,
                onDiaryTitleChange = { diaryTitle = it },
                fieldValue = diaryFieldValue,
                activeBold = activeBold,
                activeItalic = activeItalic,
                activeUnderline = activeUnderline,
                activeStrike = activeStrike,
                activeTextColor = activeTextColor,
                activeHighlightColor = activeHighlightColor,
                onToggleBold = {
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val nextState = !activeBold
                        activeBold = nextState
                        val newSpans = diarySpans + RichSpanData(start = sel.min, end = sel.max, bold = nextState)
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    } else {
                        activeBold = !activeBold
                    }
                },
                onToggleItalic = {
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val nextState = !activeItalic
                        activeItalic = nextState
                        val newSpans = diarySpans + RichSpanData(start = sel.min, end = sel.max, italic = nextState)
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    } else {
                        activeItalic = !activeItalic
                    }
                },
                onToggleUnderline = {
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val nextState = !activeUnderline
                        activeUnderline = nextState
                        val newSpans = diarySpans + RichSpanData(start = sel.min, end = sel.max, underline = nextState)
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    } else {
                        activeUnderline = !activeUnderline
                    }
                },
                onToggleStrike = {
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val nextState = !activeStrike
                        activeStrike = nextState
                        val newSpans = diarySpans + RichSpanData(start = sel.min, end = sel.max, strikethrough = nextState)
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    } else {
                        activeStrike = !activeStrike
                    }
                },
                onPickTextColor = { color ->
                    activeTextColor = color
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val newSpans = diarySpans + RichSpanData(
                            start = sel.min,
                            end = sel.max,
                            textColorArgb = color?.toArgb()
                        )
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    }
                },
                onPickHighlightColor = { color ->
                    activeHighlightColor = color
                    val sel = diaryFieldValue.selection
                    if (sel.min < sel.max) {
                        val newSpans = diarySpans + RichSpanData(
                            start = sel.min,
                            end = sel.max,
                            highlightColorArgb = color?.toArgb()
                        )
                        diarySpans = newSpans
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, newSpans)
                        )
                    }
                },
                onClearFormatting = {
                    val sel = diaryFieldValue.selection
                    activeBold = false
                    activeItalic = false
                    activeUnderline = false
                    activeStrike = false
                    activeTextColor = null
                    activeHighlightColor = null
                    if (sel.min < sel.max) {
                        val filtered = diarySpans.filterNot { it.start >= sel.min && it.end <= sel.max }
                        diarySpans = filtered
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, filtered)
                        )
                    } else {
                        diarySpans = emptyList()
                        diaryFieldValue = diaryFieldValue.copy(
                            annotatedString = buildRichAnnotatedString(diaryFieldValue.text, emptyList())
                        )
                    }
                },
                onFieldValueChange = { incoming ->
                    val oldText = diaryFieldValue.text
                    val newText = incoming.text
                    var updatedSpans = adjustSpansForTextEdit(oldText, newText, diarySpans)

                    if (newText.length > oldText.length) {
                        var prefix = 0
                        while (prefix < oldText.length && oldText[prefix] == newText[prefix]) prefix++
                        val insertedLen = newText.length - oldText.length
                        val hasActiveFormat = activeBold || activeItalic || activeUnderline || activeStrike ||
                            activeTextColor != null || activeHighlightColor != null
                        if (hasActiveFormat && insertedLen > 0) {
                            updatedSpans = updatedSpans + RichSpanData(
                                start = prefix,
                                end = prefix + insertedLen,
                                bold = activeBold,
                                italic = activeItalic,
                                underline = activeUnderline,
                                strikethrough = activeStrike,
                                textColorArgb = activeTextColor?.toArgb(),
                                highlightColorArgb = activeHighlightColor?.toArgb()
                            )
                        }
                    }

                    diarySpans = updatedSpans
                    diaryFieldValue = incoming.copy(
                        annotatedString = buildRichAnnotatedString(newText, updatedSpans)
                    )
                },
                photoPaths = diaryPhotos,
                onAddPhotosClick = {
                    diaryPhotoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemovePhoto = { fileName -> diaryPhotos = diaryPhotos - fileName },
                onPreviewPhoto = { fileName -> previewPhotoFile = fileName },
                cardBgColor = diaryCardColor,
                onSelectCardBgColor = { diaryCardColor = it },
                isEditingExisting = editingEntryId != null,
                onCancelEdit = {
                    editingEntryId = null
                    diaryTitle = ""
                    diaryFieldValue = TextFieldValue("")
                    diarySpans = emptyList()
                    diaryPhotos = emptyList()
                    diaryCardColor = Color.White
                },
                onSaveDiaryEntry = {
                    if (diaryFieldValue.text.isNotBlank() || diaryTitle.isNotBlank() || diaryPhotos.isNotEmpty()) {
                        val existingId = editingEntryId
                        if (existingId != null) {
                            val idx = moodEntries.indexOfFirst { it.id == existingId }
                            if (idx >= 0) {
                                val old = moodEntries[idx]
                                moodEntries[idx] = old.copy(
                                    moodEmoji = selectedMood.first,
                                    moodLabel = selectedMood.second,
                                    title = diaryTitle.trim(),
                                    note = diaryFieldValue.text,
                                    spans = diarySpans,
                                    photoPaths = diaryPhotos,
                                    cardBgArgb = diaryCardColor.toArgb()
                                )
                            }
                            editingEntryId = null
                        } else {
                            moodEntries.add(
                                0,
                                MoodEntry(
                                    isoDate = pageDate.toString(),
                                    displayDate = pageDate.format(DateTimeFormatter.ofPattern("dd/MM")),
                                    moodEmoji = selectedMood.first,
                                    moodLabel = selectedMood.second,
                                    title = diaryTitle.trim(),
                                    note = diaryFieldValue.text,
                                    spans = diarySpans,
                                    photoPaths = diaryPhotos,
                                    cardBgArgb = diaryCardColor.toArgb()
                                )
                            )
                        }
                        diaryTitle = ""
                        diaryFieldValue = TextFieldValue("")
                        diarySpans = emptyList()
                        diaryPhotos = emptyList()
                        diaryCardColor = Color.White
                        activeBold = false
                        activeItalic = false
                        activeUnderline = false
                        activeStrike = false
                        activeTextColor = null
                        activeHighlightColor = null
                        onSaveMoods()
                    }
                },
                onStartEditingEntry = { entry ->
                    editingEntryId = entry.id
                    selectedMood = moods.find { it.first == entry.moodEmoji } ?: (entry.moodEmoji to entry.moodLabel)
                    diaryTitle = entry.title
                    diarySpans = entry.spans
                    diaryFieldValue = TextFieldValue(
                        annotatedString = buildRichAnnotatedString(entry.note, entry.spans),
                        selection = TextRange(entry.note.length)
                    )
                    diaryPhotos = entry.photoPaths
                    diaryCardColor = Color(entry.cardBgArgb)
                },
                showAllEntries = showAllMoodEntries,
                onToggleShowAll = { showAllMoodEntries = it },
                entries = moodEntries,
                onMoodsChanged = onSaveMoods
            )

            PlannerSection.COMPRAS -> shoppingItems(
                accentColor = Color(0xFFD1889E),
                inputText = shoppingInputText,
                onInputChange = { shoppingInputText = it },
                onClearInput = { shoppingInputText = "" },
                selectedCategory = selectedShoppingCat,
                onSelectCategory = { selectedShoppingCat = it },
                filterCategory = filterShoppingCat,
                onSelectFilter = { filterShoppingCat = it },
                hideCompleted = hideCompletedShopping,
                onToggleHideCompleted = { hideCompletedShopping = it },
                sortOption = sortOptionShopping,
                onSortOptionChange = { sortOptionShopping = it },
                onEditItem = { item ->
                    editingCheckItem = item
                    quickEditTarget = QuickEditTarget.SHOPPING_ITEM
                },
                categories = shoppingCategories,
                onOpenNewCategoryDialog = { showNewShoppingCatDialog = true },
                onDeleteCategory = { catToRemove ->
                    if (shoppingCategories.size > 1) {
                        shoppingCategories.remove(catToRemove)
                        onSaveShoppingCategories()
                        if (selectedShoppingCat == catToRemove) selectedShoppingCat = shoppingCategories.first()
                        if (filterShoppingCat == catToRemove) filterShoppingCat = "Todas"
                    }
                },
                items = shoppingList,
                onListChanged = onSaveShoppingList
            )

            PlannerSection.NOTAS -> notesItems(
                noteTitle = noteTitle,
                onNoteTitleChange = { noteTitle = it },
                noteContent = noteContent,
                onNoteContentChange = { noteContent = it },
                onClearNoteInputs = {
                    noteTitle = ""
                    noteContent = ""
                },
                selectedCategory = selectedNoteCat,
                onSelectCategory = { selectedNoteCat = it },
                filterCategory = filterNoteCat,
                onSelectFilter = { filterNoteCat = it },
                categories = noteCategories,
                onOpenNewCategoryDialog = { showNewNoteCatDialog = true },
                onDeleteCategory = { catToRemove ->
                    if (noteCategories.size > 1) {
                        noteCategories.remove(catToRemove)
                        onSaveNoteCategories()
                        if (selectedNoteCat == catToRemove) selectedNoteCat = noteCategories.first()
                        if (filterNoteCat == catToRemove) filterNoteCat = "Todas"
                    }
                },
                notes = notesList,
                onNotesChanged = onSaveNotes
            )

            PlannerSection.TRABALHO -> simpleChecklistItems(
                placeholder = "Nova demanda de trabalho...",
                accentColor = SlateBlue,
                inputText = simpleInputText,
                onInputChange = { simpleInputText = it },
                showFilterSortBar = true,
                hideCompleted = hideCompletedWork,
                onToggleHideCompleted = { hideCompletedWork = it },
                sortOption = sortOptionWork,
                onSortOptionChange = { sortOptionWork = it },
                onEditItem = { item ->
                    editingCheckItem = item
                    quickEditTarget = QuickEditTarget.WORK_TASK
                },
                items = workTasks,
                onListChanged = onSaveWorkTasks,
                onClearInput = { simpleInputText = "" }
            )

            PlannerSection.LEMBRETES -> medicationRemindersItems(
                context = context,
                pageDate = pageDate,
                exactAlarmAllowed = exactAlarmAllowed,
                medNameInput = medNameInput,
                onMedNameChange = { medNameInput = it },
                medDoseInput = medDoseInput,
                onMedDoseChange = { medDoseInput = it },
                medHour = medHour,
                medMinute = medMinute,
                onTimePicked = { h, m ->
                    medHour = h
                    medMinute = m
                },
                onClearInputs = {
                    medNameInput = ""
                    medDoseInput = ""
                },
                onEditMedication = { med ->
                    editingMedication = med
                    quickEditTarget = QuickEditTarget.MEDICATION
                },
                medications = medicationReminders,
                onMedicationsChanged = onSaveMedications,
                scheduledDailyTasks = dailyTasks.filter { it.reminderTime.isNotEmpty() },
                onClearTaskReminder = { task ->
                    ReminderScheduler.cancelReminder(context, task.id)
                    val idx = dailyTasks.indexOf(task)
                    if (idx >= 0) {
                        dailyTasks[idx] = task.copy(reminderTime = "")
                        onSaveDailyTasks()
                    }
                }
            )
        }
    }
}

// ==================== COMPONENTES DA ETAPA 3 (RESUMO, FILTRO/ORDENAÇÃO, EDIÇÃO RÁPIDA) ====================
@Composable
private fun PanoramicMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = TextMuted
        )
    }
}

@Composable
private fun PriorityBadge(priority: Int) {
    if (priority <= 0) return
    val (label, bg, fg) = if (priority >= 2) {
        Triple("Alta", PeriodSoftBg, PeriodCoral)
    } else {
        Triple("Média", TodaySoftBg, TodayAmber)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
private fun ListFilterAndSortBar(
    accentColor: Color,
    hideCompleted: Boolean,
    onToggleHideCompleted: (Boolean) -> Unit,
    sortOption: ListSortOption,
    onSortOptionChange: (ListSortOption) -> Unit,
    completedCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = hideCompleted,
            onClick = { onToggleHideCompleted(!hideCompleted) },
            leadingIcon = {
                Icon(
                    imageVector = if (hideCompleted) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            },
            label = {
                Text(
                    text = if (hideCompleted) "Ocultando ($completedCount)" else "Ocultar concluídos",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                containerColor = CardWhite,
                selectedContainerColor = accentColor,
                selectedLabelColor = Color.White,
                selectedLeadingIconColor = Color.White
            )
        )

        Box(modifier = Modifier.width(1.dp).height(20.dp).background(SandBeige))

        ListSortOption.entries.forEach { option ->
            val isSelected = sortOption == option
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accentColor.copy(alpha = 0.16f) else CardWhite)
                    .border(
                        1.dp,
                        if (isSelected) accentColor else SandBeige,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSortOptionChange(option) }
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    text = option.label,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) accentColor else TextMuted
                )
            }
        }
    }
}

private fun applyFilterAndSort(
    source: List<CheckItem>,
    hideCompleted: Boolean,
    sortOption: ListSortOption
): List<CheckItem> {
    val filtered = if (hideCompleted) source.filter { !it.isDone } else source
    return when (sortOption) {
        ListSortOption.DEFAULT -> filtered
        ListSortOption.TIME -> filtered.sortedWith(
            compareBy<CheckItem> { it.reminderTime.isEmpty() }
                .thenBy { it.reminderTime }
        )
        ListSortOption.PRIORITY -> filtered.sortedByDescending { it.priority }
    }
}

@Composable
private fun QuickEditItemModal(
    target: QuickEditTarget,
    checkItem: CheckItem?,
    medicationItem: MedicationReminderItem?,
    shoppingCategories: List<String>,
    onDismiss: () -> Unit,
    onSaveCheckItem: (CheckItem) -> Unit,
    onSaveMedication: (MedicationReminderItem) -> Unit
) {
    val context = LocalContext.current
    val accent = when (target) {
        QuickEditTarget.DAILY_TASK -> RosePrimary
        QuickEditTarget.SHOPPING_ITEM -> Color(0xFFD1889E)
        QuickEditTarget.HOME_ROUTINE -> GoldWarm
        QuickEditTarget.WORK_TASK -> SlateBlue
        QuickEditTarget.MEDICATION -> MedTeal
    }

    val titleLabel = when (target) {
        QuickEditTarget.DAILY_TASK -> "Editar Tarefa"
        QuickEditTarget.SHOPPING_ITEM -> "Editar Item de Compra"
        QuickEditTarget.HOME_ROUTINE -> "Editar Rotina da Casa"
        QuickEditTarget.WORK_TASK -> "Editar Demanda de Trabalho"
        QuickEditTarget.MEDICATION -> "Editar Medicação"
    }

    var textValue by remember {
        mutableStateOf(
            if (target == QuickEditTarget.MEDICATION) medicationItem?.name.orEmpty()
            else checkItem?.text.orEmpty()
        )
    }
    var tagOrDoseValue by remember {
        mutableStateOf(
            if (target == QuickEditTarget.MEDICATION) medicationItem?.dosageOrNote.orEmpty()
            else checkItem?.tag.orEmpty()
        )
    }
    var priorityValue by remember { mutableIntStateOf(checkItem?.priority ?: 0) }
    var reminderTimeValue by remember { mutableStateOf(checkItem?.reminderTime.orEmpty()) }
    var medHourValue by remember { mutableIntStateOf(medicationItem?.hour ?: 8) }
    var medMinuteValue by remember { mutableIntStateOf(medicationItem?.minute ?: 0) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = titleLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextMuted)
                    }
                }

                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    label = { Text(if (target == QuickEditTarget.MEDICATION) "Nome do medicamento" else "Descrição") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = SandBeige
                    )
                )

                if (target == QuickEditTarget.SHOPPING_ITEM) {
                    Text("Categoria:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        shoppingCategories.forEach { cat ->
                            val selected = tagOrDoseValue.equals(cat, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else BgCream)
                                    .clickable { tagOrDoseValue = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else TextDark
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = tagOrDoseValue,
                        onValueChange = { tagOrDoseValue = it },
                        label = {
                            Text(
                                when (target) {
                                    QuickEditTarget.MEDICATION -> "Dose / Observação"
                                    QuickEditTarget.WORK_TASK -> "Etiqueta (ex: Reunião, Urgente)"
                                    QuickEditTarget.HOME_ROUTINE -> "Turno / Frequência (ex: Manhã)"
                                    else -> "Etiqueta / Nota curta (opcional)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = SandBeige
                        )
                    )
                }

                if (target != QuickEditTarget.MEDICATION) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Prioridade:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Normal", 1 to "Média", 2 to "Alta").forEach { (prioCode, prioLabel) ->
                                val isSelected = priorityValue == prioCode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) accent else BgCream)
                                        .border(1.dp, if (isSelected) accent else SandBeige, RoundedCornerShape(10.dp))
                                        .clickable { priorityValue = prioCode }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = prioLabel,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else TextDark
                                    )
                                }
                            }
                        }
                    }
                }

                if (target == QuickEditTarget.DAILY_TASK || target == QuickEditTarget.MEDICATION) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(BgCream)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (target == QuickEditTarget.MEDICATION) {
                                    String.format("Horário: %02d:%02d", medHourValue, medMinuteValue)
                                } else if (reminderTimeValue.isNotEmpty()) {
                                    "Lembrete: $reminderTimeValue"
                                } else {
                                    "Sem horário definido"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextDark
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    val initH = if (target == QuickEditTarget.MEDICATION) medHourValue
                                    else reminderTimeValue.split(":").getOrNull(0)?.toIntOrNull() ?: LocalTime.now().hour
                                    val initM = if (target == QuickEditTarget.MEDICATION) medMinuteValue
                                    else reminderTimeValue.split(":").getOrNull(1)?.toIntOrNull() ?: LocalTime.now().minute

                                    TimePickerDialog(
                                        context,
                                        { _, h, m ->
                                            if (target == QuickEditTarget.MEDICATION) {
                                                medHourValue = h
                                                medMinuteValue = m
                                            } else {
                                                reminderTimeValue = String.format("%02d:%02d", h, m)
                                            }
                                        },
                                        initH,
                                        initM,
                                        true
                                    ).show()
                                }
                            ) {
                                Text("Alterar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                            }

                            if (target == QuickEditTarget.DAILY_TASK && reminderTimeValue.isNotEmpty()) {
                                TextButton(onClick = { reminderTimeValue = "" }) {
                                    Text("Limpar", fontSize = 12.sp, color = PeriodCoral)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = TextMuted)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (textValue.isNotBlank()) {
                                if (target == QuickEditTarget.MEDICATION && medicationItem != null) {
                                    onSaveMedication(
                                        medicationItem.copy(
                                            name = textValue.trim(),
                                            dosageOrNote = tagOrDoseValue.trim(),
                                            hour = medHourValue,
                                            minute = medMinuteValue
                                        )
                                    )
                                } else if (checkItem != null) {
                                    onSaveCheckItem(
                                        checkItem.copy(
                                            text = textValue.trim(),
                                            tag = tagOrDoseValue.trim(),
                                            priority = priorityValue,
                                            reminderTime = reminderTimeValue
                                        )
                                    )
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Salvar alterações", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ==================== DIÁRIO COMPLETO ====================
fun LazyListScope.richDiaryItems(
    context: Context,
    selectedDate: LocalDate,
    moods: List<Pair<String, String>>,
    selectedMood: Pair<String, String>,
    onSelectMood: (Pair<String, String>) -> Unit,
    diaryTitle: String,
    onDiaryTitleChange: (String) -> Unit,
    fieldValue: TextFieldValue,
    activeBold: Boolean,
    activeItalic: Boolean,
    activeUnderline: Boolean,
    activeStrike: Boolean,
    activeTextColor: Color?,
    activeHighlightColor: Color?,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrike: () -> Unit,
    onPickTextColor: (Color?) -> Unit,
    onPickHighlightColor: (Color?) -> Unit,
    onClearFormatting: () -> Unit,
    onFieldValueChange: (TextFieldValue) -> Unit,
    photoPaths: List<String>,
    onAddPhotosClick: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onPreviewPhoto: (String) -> Unit,
    cardBgColor: Color,
    onSelectCardBgColor: (Color) -> Unit,
    isEditingExisting: Boolean,
    onCancelEdit: () -> Unit,
    onSaveDiaryEntry: () -> Unit,
    onStartEditingEntry: (MoodEntry) -> Unit,
    showAllEntries: Boolean,
    onToggleShowAll: (Boolean) -> Unit,
    entries: MutableList<MoodEntry>,
    onMoodsChanged: () -> Unit
) {
    val selectedIso = selectedDate.toString()
    val filteredEntries = if (showAllEntries) entries.toList()
    else entries.filter { it.isoDate == selectedIso }

    val textColorPalette = listOf(
        null to TextDark,
        Color(0xFFC82333) to Color(0xFFC82333),
        Color(0xFF7C3AED) to Color(0xFF7C3AED),
        Color(0xFF2563EB) to Color(0xFF2563EB),
        Color(0xFF2E7D32) to Color(0xFF2E7D32),
        Color(0xFFD97706) to Color(0xFFD97706)
    )

    val highlightPalette = listOf(
        null to Color.Transparent,
        Color(0xFFFEF08A) to Color(0xFFFEF08A),
        Color(0xFFFBCFE8) to Color(0xFFFBCFE8),
        Color(0xFFBBF7D0) to Color(0xFFBBF7D0),
        Color(0xFFDDD6FE) to Color(0xFFDDD6FE)
    )

    val pagePaperColors = listOf(
        Color.White,
        Color(0xFFFFF5F7),
        Color(0xFFFEF9EC),
        Color(0xFFF3F8F4),
        Color(0xFFF5F3FF)
    )

    item(key = "diary_editor_card") {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBgColor),
            border = BorderStroke(1.dp, if (isEditingExisting) MoodDotViolet else SandBeige)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEditingExisting) {
                            "Editando página do diário"
                        } else {
                            "Como foi seu dia em ${selectedDate.format(DateTimeFormatter.ofPattern("dd/MM"))}?"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isEditingExisting) MoodDotViolet else TextDark
                    )
                    if (isEditingExisting) {
                        TextButton(onClick = onCancelEdit, contentPadding = PaddingValues(0.dp)) {
                            Text("Cancelar edição", fontSize = 12.sp, color = PeriodCoral)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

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
                                .background(if (isSelected) MoodDotViolet.copy(alpha = 0.14f) else BgCream)
                                .border(1.dp, if (isSelected) MoodDotViolet else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { onSelectMood(mood) }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(text = mood.first, fontSize = 21.sp)
                            Text(text = mood.second, fontSize = 11.sp, color = TextDark)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = diaryTitle,
                    onValueChange = onDiaryTitleChange,
                    placeholder = { Text("Título do dia (opcional)...", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.85f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
                        focusedBorderColor = MoodDotViolet,
                        unfocusedBorderColor = SandBeige
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgCream)
                        .border(1.dp, SandBeige, RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatToggleChip("N", activeBold, FontWeight.Bold, onClick = onToggleBold)
                        FormatToggleChip("I", activeItalic, fontStyle = FontStyle.Italic, onClick = onToggleItalic)
                        FormatToggleChip("S", activeUnderline, decoration = TextDecoration.Underline, onClick = onToggleUnderline)
                        FormatToggleChip("R", activeStrike, decoration = TextDecoration.LineThrough, onClick = onToggleStrike)

                        Box(modifier = Modifier.width(1.dp).height(22.dp).background(SandBeige))

                        textColorPalette.forEach { (colorVal, displayColor) ->
                            val isSelected = activeTextColor == colorVal
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(displayColor)
                                    .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) MoodDotViolet else Color.White, CircleShape)
                                    .clickable { onPickTextColor(colorVal) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("A", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Realce:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                        highlightPalette.forEach { (hlVal, displayColor) ->
                            val isSelected = activeHighlightColor == hlVal
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (hlVal == null) CardWhite else displayColor)
                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MoodDotViolet else SandBeige, RoundedCornerShape(6.dp))
                                    .clickable { onPickHighlightColor(hlVal) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (hlVal == null) {
                                    Icon(Icons.Rounded.FormatColorReset, contentDescription = "Sem realce", tint = TextMuted, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        TextButton(
                            onClick = onClearFormatting,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("Limpar estilo", fontSize = 11.sp, color = TextMuted)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = fieldValue,
                    onValueChange = onFieldValueChange,
                    placeholder = {
                        Text(
                            "Selecione um trecho ou ative N / I / S / cores acima para estilizar suas memórias do dia...",
                            fontSize = 13.sp
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White.copy(alpha = 0.9f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.9f),
                        focusedBorderColor = MoodDotViolet,
                        unfocusedBorderColor = SandBeige
                    )
                )

                if (photoPaths.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        photoPaths.forEach { fileName ->
                            val bmp = remember(fileName) { DiaryPhotoStorage.loadBitmap(context, fileName) }
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SandBeige)
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Foto do diário",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onPreviewPhoto(fileName) },
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { onRemovePhoto(fileName) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remover foto", tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onAddPhotosClick,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MoodDotViolet),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Adicionar fotos", tint = MoodDotViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Fotos", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MoodDotViolet)
                        }

                        pagePaperColors.forEach { paperColor ->
                            val isSelected = cardBgColor == paperColor
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(paperColor)
                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MoodDotViolet else SandBeige, CircleShape)
                                    .clickable { onSelectCardBgColor(paperColor) }
                            )
                        }
                    }

                    Button(
                        onClick = onSaveDiaryEntry,
                        colors = ButtonDefaults.buttonColors(containerColor = MoodDotViolet),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (isEditingExisting) "Atualizar" else "Salvar")
                    }
                }
            }
        }
    }

    item(key = "mood_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showAllEntries,
                onClick = { onToggleShowAll(false) },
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
                    selectedContainerColor = MoodDotViolet,
                    selectedLabelColor = Color.White
                )
            )
            FilterChip(
                selected = showAllEntries,
                onClick = { onToggleShowAll(true) },
                label = {
                    Text(
                        text = "Todas as páginas (${entries.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = CardWhite,
                    selectedContainerColor = MoodDotViolet,
                    selectedLabelColor = Color.White
                )
            )
        }
    }

    if (filteredEntries.isEmpty()) {
        item(key = "mood_empty") {
            Text(
                text = "Nenhuma página escrita no diário para esta data.",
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
        val styledBody = remember(entry.note, entry.spans) {
            buildRichAnnotatedString(entry.note, entry.spans)
        }
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(entry.cardBgArgb)),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = entry.moodEmoji, fontSize = 26.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        if (entry.title.isNotEmpty()) {
                            Text(
                                text = entry.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = TextDark
                            )
                        }
                        Text(
                            text = "${entry.moodLabel} • ${entry.displayDate}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MoodDotViolet
                        )
                    }

                    IconButton(
                        onClick = { onStartEditingEntry(entry) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar página", tint = MoodDotViolet, modifier = Modifier.size(16.dp))
                    }

                    IconButton(
                        onClick = {
                            entry.photoPaths.forEach { DiaryPhotoStorage.deletePhotoFile(context, it) }
                            entries.remove(entry)
                            onMoodsChanged()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Excluir página", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }

                if (entry.note.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = styledBody, fontSize = 14.sp, lineHeight = 20.sp, color = TextDark)
                }

                if (entry.photoPaths.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        entry.photoPaths.forEach { fileName ->
                            val bmp = remember(fileName) { DiaryPhotoStorage.loadBitmap(context, fileName) }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Recordação fotográfica",
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, SandBeige, RoundedCornerShape(14.dp))
                                        .clickable { onPreviewPhoto(fileName) },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormatToggleChip(
    label: String,
    isActive: Boolean,
    fontWeight: FontWeight = FontWeight.Medium,
    fontStyle: FontStyle = FontStyle.Normal,
    decoration: TextDecoration = TextDecoration.None,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) MoodDotViolet else CardWhite)
            .border(1.dp, if (isActive) MoodDotViolet else SandBeige, RoundedCornerShape(8.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = decoration,
            color = if (isActive) Color.White else TextDark
        )
    }
}

// ==================== TAREFAS DO DIA COM RECORRÊNCIA + SININHO + EDIÇÃO + FILTRO/ORDENAÇÃO ====================
fun LazyListScope.dailyTasksWithRemindersItems(
    context: Context,
    storage: PlannerStorage,
    pageDate: LocalDate,
    placeholder: String,
    accentColor: Color,
    inputText: String,
    onInputChange: (String) -> Unit,
    selectedRecurrence: TaskRecurrence,
    onSelectRecurrence: (TaskRecurrence) -> Unit,
    hideCompleted: Boolean,
    onToggleHideCompleted: (Boolean) -> Unit,
    sortOption: ListSortOption,
    onSortOptionChange: (ListSortOption) -> Unit,
    onEditItem: (CheckItem) -> Unit,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    onClearInput: () -> Unit
) {
    val visibleItems = applyFilterAndSort(items, hideCompleted, sortOption)

    item(key = "daily_task_input_card") {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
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
                        value = inputText,
                        onValueChange = onInputChange,
                        placeholder = { Text(placeholder, fontSize = 13.sp, color = TextMuted) },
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
                            if (inputText.isNotBlank()) {
                                val cleanText = inputText.trim()
                                items.add(
                                    0,
                                    CheckItem(
                                        text = cleanText,
                                        recurrenceCode = selectedRecurrence.code
                                    )
                                )
                                onListChanged()

                                if (selectedRecurrence != TaskRecurrence.NONE) {
                                    val rules = storage.loadRecurringRules().toMutableList()
                                    if (rules.none { it.text.equals(cleanText, ignoreCase = true) }) {
                                        rules.add(
                                            RecurringTaskRule(
                                                text = cleanText,
                                                recurrence = selectedRecurrence,
                                                startDateIso = pageDate.toString()
                                            )
                                        )
                                        storage.saveRecurringRules(rules)
                                    }
                                }
                                onClearInput()
                            }
                        },
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = accentColor)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = "Repetição",
                        tint = RosePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    TaskRecurrence.entries.forEach { rec ->
                        val isSelected = selectedRecurrence == rec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) RosePrimary else BgCream)
                                .border(1.dp, if (isSelected) RosePrimary else SandBeige, RoundedCornerShape(9.dp))
                                .clickable { onSelectRecurrence(rec) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = rec.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else TextDark
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "daily_tasks_filter_sort_bar") {
        ListFilterAndSortBar(
            accentColor = accentColor,
            hideCompleted = hideCompleted,
            onToggleHideCompleted = onToggleHideCompleted,
            sortOption = sortOption,
            onSortOptionChange = onSortOptionChange,
            completedCount = items.count { it.isDone }
        )
    }

    items(visibleItems, key = { it.id }) { item ->
        val recObj = TaskRecurrence.fromCode(item.recurrenceCode)
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = item.isDone,
                    onCheckedChange = { checked ->
                        val idx = items.indexOf(item)
                        if (idx >= 0) {
                            items[idx] = item.copy(isDone = checked)
                            if (checked && item.reminderTime.isNotEmpty()) {
                                ReminderScheduler.cancelReminder(context, item.id)
                            }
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
                            color = TextMuted
                        )
                    }
                    if (item.reminderTime.isNotEmpty() || recObj != TaskRecurrence.NONE || item.priority > 0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PriorityBadge(item.priority)
                            if (recObj != TaskRecurrence.NONE) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SageLight)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = FertileSage, modifier = Modifier.size(11.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = recObj.label,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = FertileSage
                                    )
                                }
                            }
                            if (item.reminderTime.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RoseLight)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = item.reminderTime,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RosePrimary
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { onEditItem(item) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar tarefa",
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = {
                        if (item.reminderTime.isNotEmpty()) {
                            ReminderScheduler.cancelReminder(context, item.id)
                            val idx = items.indexOf(item)
                            if (idx >= 0) {
                                items[idx] = item.copy(reminderTime = "")
                                onListChanged()
                            }
                        } else {
                            val now = LocalTime.now()
                            TimePickerDialog(
                                context,
                                { _, selectedHour, selectedMinute ->
                                    val timeStr = String.format("%02d:%02d", selectedHour, selectedMinute)
                                    val idx = items.indexOf(item)
                                    if (idx >= 0) {
                                        items[idx] = item.copy(reminderTime = timeStr)
                                        onListChanged()
                                        ReminderScheduler.scheduleOneTimeTask(
                                            context = context,
                                            id = item.id,
                                            title = item.text,
                                            date = pageDate,
                                            hour = selectedHour,
                                            minute = selectedMinute
                                        )
                                    }
                                },
                                now.hour,
                                now.minute,
                                true
                            ).show()
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (item.reminderTime.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = "Definir lembrete",
                        tint = if (item.reminderTime.isNotEmpty()) RosePrimary else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        if (item.reminderTime.isNotEmpty()) {
                            ReminderScheduler.cancelReminder(context, item.id)
                        }
                        if (recObj != TaskRecurrence.NONE) {
                            val rules = storage.loadRecurringRules().toMutableList()
                            rules.removeAll { it.text.equals(item.text, ignoreCase = true) }
                            storage.saveRecurringRules(rules)
                        }
                        items.remove(item)
                        onListChanged()
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ==================== ABA LEMBRETES ====================
fun LazyListScope.medicationRemindersItems(
    context: Context,
    pageDate: LocalDate,
    exactAlarmAllowed: Boolean,
    medNameInput: String,
    onMedNameChange: (String) -> Unit,
    medDoseInput: String,
    onMedDoseChange: (String) -> Unit,
    medHour: Int,
    medMinute: Int,
    onTimePicked: (Int, Int) -> Unit,
    onClearInputs: () -> Unit,
    onEditMedication: (MedicationReminderItem) -> Unit,
    medications: MutableList<MedicationReminderItem>,
    onMedicationsChanged: () -> Unit,
    scheduledDailyTasks: List<CheckItem>,
    onClearTaskReminder: (CheckItem) -> Unit
) {
    val pageIso = pageDate.toString()

    // Aviso discreto apenas quando a permissão de alarmes exatos estiver pendente no Android 12+
    if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        item(key = "exact_alarm_permission_notice") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TodaySoftBg)
                    .border(1.dp, TodayAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AlarmOff,
                        contentDescription = null,
                        tint = TodayAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Alarmes exatos desativados",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Ative para que os horários não atrasem",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(TodayAmber)
                        .clickable {
                            try {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Abra as configurações do app para autorizar alarmes.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Ativar",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    item(key = "med_input_card") {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Medication, contentDescription = null, tint = MedTeal, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Novo Lembrete de Medicação (Diário)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = medNameInput,
                    onValueChange = onMedNameChange,
                    placeholder = { Text("Nome do medicamento ou suplemento...", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgCream,
                        unfocusedContainerColor = BgCream,
                        focusedBorderColor = MedTeal,
                        unfocusedBorderColor = SandBeige
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = medDoseInput,
                        onValueChange = onMedDoseChange,
                        placeholder = { Text("Dose / obs (ex: 1 comp)", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgCream,
                            unfocusedContainerColor = BgCream,
                            focusedBorderColor = MedTeal,
                            unfocusedBorderColor = SandBeige
                        )
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(MedSoftBg)
                            .border(1.dp, MedTeal, RoundedCornerShape(12.dp))
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, h, m -> onTimePicked(h, m) },
                                    medHour,
                                    medMinute,
                                    true
                                ).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MedTeal, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = String.format("%02d:%02d", medHour, medMinute),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedTeal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        if (medNameInput.isNotBlank()) {
                            val newMed = MedicationReminderItem(
                                name = medNameInput.trim(),
                                dosageOrNote = medDoseInput.trim(),
                                hour = medHour,
                                minute = medMinute,
                                isActive = true
                            )
                            medications.add(0, newMed)
                            medications.sortWith(compareBy({ it.hour }, { it.minute }))
                            onMedicationsChanged()
                            ReminderScheduler.scheduleDailyMedication(
                                context = context,
                                id = newMed.id,
                                title = newMed.name,
                                notes = newMed.dosageOrNote,
                                hour = newMed.hour,
                                minute = newMed.minute
                            )
                            onClearInputs()
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = MedTeal),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.NotificationAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Agendar medicação")
                }
            }
        }
    }

    item(key = "med_list_header") {
        Text(
            text = "Medicações do Dia (${pageDate.format(DateTimeFormatter.ofPattern("dd/MM"))})",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
    }

    if (medications.isEmpty()) {
        item(key = "med_empty") {
            Text(
                text = "Nenhuma medicação cadastrada.",
                fontSize = 13.sp,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            )
        }
    }

    items(medications, key = { it.id }) { med ->
        val isTakenOnPageDate = med.takenDates.contains(pageIso)
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isTakenOnPageDate,
                    onCheckedChange = { checked ->
                        if (checked) {
                            if (!med.takenDates.contains(pageIso)) med.takenDates.add(pageIso)
                        } else {
                            med.takenDates.remove(pageIso)
                        }
                        onMedicationsChanged()
                    },
                    colors = CheckboxDefaults.colors(checkedColor = MedTeal)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MedSoftBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = String.format("%02d:%02d", med.hour, med.minute),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MedTeal
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = med.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isTakenOnPageDate) TextMuted else TextDark,
                            textDecoration = if (isTakenOnPageDate) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (med.dosageOrNote.isNotEmpty()) {
                        Text(
                            text = med.dosageOrNote,
                            fontSize = 12.sp,
                            color = TextMuted,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { onEditMedication(med) },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar medicação",
                        tint = MedTeal,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Switch(
                    checked = med.isActive,
                    onCheckedChange = { active ->
                        val idx = medications.indexOf(med)
                        if (idx >= 0) {
                            medications[idx] = med.copy(isActive = active)
                            onMedicationsChanged()
                            if (active) {
                                ReminderScheduler.scheduleDailyMedication(
                                    context = context,
                                    id = med.id,
                                    title = med.name,
                                    notes = med.dosageOrNote,
                                    hour = med.hour,
                                    minute = med.minute
                                )
                            } else {
                                ReminderScheduler.cancelReminder(context, med.id)
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MedTeal
                    )
                )

                IconButton(
                    onClick = {
                        ReminderScheduler.cancelReminder(context, med.id)
                        medications.remove(med)
                        onMedicationsChanged()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remover medicação", tint = TextMuted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    item(key = "task_reminders_header") {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tarefas com Lembrete em ${pageDate.format(DateTimeFormatter.ofPattern("dd/MM"))}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
    }

    if (scheduledDailyTasks.isEmpty()) {
        item(key = "task_reminders_empty") {
            Text(
                text = "Toque no sininho 🔔 ao lado de qualquer tarefa na aba Tarefas para agendar um alerta.",
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    } else {
        items(scheduledDailyTasks, key = { "rem_${it.id}" }) { task ->
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, SandBeige)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(RoseLight)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = task.reminderTime,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = RosePrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = task.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextDark
                        )
                    }
                    IconButton(
                        onClick = { onClearTaskReminder(task) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = "Cancelar lembrete", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

// ==================== BLOCO RECOLHÍVEL DE TAREFAS SEM DATA ====================
fun LazyListScope.undatedTasksBlockItem(
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    inputText: String,
    onInputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    undatedTasks: MutableList<CheckItem>,
    onSaveUndatedTasks: () -> Unit,
    targetDayLabel: String,
    onMoveToCurrentDay: (CheckItem) -> Unit
) {
    item(key = "undated_tasks_collapsible_card") {
        val pendingCount = undatedTasks.count { !it.isDone }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, RosePrimary.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleExpanded() }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(RoseLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Inbox, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Para fazer quando der (Sem data)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                if (pendingCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(RosePrimary)
                                            .padding(horizontal = 7.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = pendingCount.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Pendências gerais sem prazo definido",
                                fontSize = 11.sp,
                                color = TextMuted
                            )
                        }
                    }

                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Recolher" else "Expandir",
                        tint = RosePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (isExpanded) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = SandBeige)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            placeholder = { Text("Nova tarefa sem data...", fontSize = 13.sp, color = TextMuted) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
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
                                if (inputText.isNotBlank()) {
                                    undatedTasks.add(0, CheckItem(text = inputText.trim()))
                                    onClearInput()
                                    onSaveUndatedTasks()
                                }
                            },
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = RosePrimary)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Adicionar pendência", tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (undatedTasks.isEmpty()) {
                        Text(
                            text = "Nenhuma tarefa sem data no momento.",
                            fontSize = 12.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                        )
                    } else {
                        undatedTasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BgCream)
                                    .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = task.isDone,
                                    onCheckedChange = { checked ->
                                        val idx = undatedTasks.indexOf(task)
                                        if (idx >= 0) {
                                            undatedTasks[idx] = task.copy(isDone = checked)
                                            onSaveUndatedTasks()
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = RosePrimary)
                                )
                                Text(
                                    text = task.text,
                                    fontSize = 13.sp,
                                    color = if (task.isDone) TextMuted else TextDark,
                                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                    modifier = Modifier.weight(1f)
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RoseLight)
                                        .clickable { onMoveToCurrentDay(task) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.EventAvailable,
                                            contentDescription = "Mover para $targetDayLabel",
                                            tint = RosePrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = targetDayLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = RosePrimary
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        undatedTasks.remove(task)
                                        onSaveUndatedTasks()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Excluir", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== CHECKLISTS SIMPLES (CASA & TRABALHO), COMPRAS, HÁBITOS E NOTAS ====================
fun LazyListScope.simpleChecklistItems(
    placeholder: String,
    accentColor: Color,
    inputText: String,
    onInputChange: (String) -> Unit,
    showFilterSortBar: Boolean = false,
    hideCompleted: Boolean = false,
    onToggleHideCompleted: (Boolean) -> Unit = {},
    sortOption: ListSortOption = ListSortOption.DEFAULT,
    onSortOptionChange: (ListSortOption) -> Unit = {},
    onEditItem: (CheckItem) -> Unit = {},
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    onClearInput: () -> Unit
) {
    val visibleItems = if (showFilterSortBar) {
        applyFilterAndSort(items, hideCompleted, sortOption)
    } else {
        items.toList()
    }

    item(key = "simple_input") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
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
                    if (inputText.isNotBlank()) {
                        items.add(0, CheckItem(text = inputText.trim()))
                        onClearInput()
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

    if (showFilterSortBar) {
        item(key = "simple_filter_sort_bar") {
            ListFilterAndSortBar(
                accentColor = accentColor,
                hideCompleted = hideCompleted,
                onToggleHideCompleted = onToggleHideCompleted,
                sortOption = sortOption,
                onSortOptionChange = onSortOptionChange,
                completedCount = items.count { it.isDone }
            )
        }
    }

    items(visibleItems, key = { it.id }) { item ->
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                    if (item.tag.isNotEmpty() || item.priority > 0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PriorityBadge(item.priority)
                            if (item.tag.isNotEmpty()) {
                                Text(
                                    text = item.tag,
                                    fontSize = 11.sp,
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { onEditItem(item) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar",
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = {
                        items.remove(item)
                        onListChanged()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

fun LazyListScope.shoppingItems(
    accentColor: Color,
    inputText: String,
    onInputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    filterCategory: String,
    onSelectFilter: (String) -> Unit,
    hideCompleted: Boolean,
    onToggleHideCompleted: (Boolean) -> Unit,
    sortOption: ListSortOption,
    onSortOptionChange: (ListSortOption) -> Unit,
    onEditItem: (CheckItem) -> Unit,
    categories: List<String>,
    onOpenNewCategoryDialog: () -> Unit,
    onDeleteCategory: (String) -> Unit,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit
) {
    val categoryFiltered = if (filterCategory == "Todas") items.toList()
    else items.filter { it.tag.equals(filterCategory, ignoreCase = true) }

    val filteredItems = applyFilterAndSort(categoryFiltered, hideCompleted, sortOption)

    item(key = "shopping_input_card") {
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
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
                        value = inputText,
                        onValueChange = onInputChange,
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
                            if (inputText.isNotBlank()) {
                                items.add(0, CheckItem(text = inputText.trim(), tag = selectedCategory))
                                onClearInput()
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
                Text("Categoria do item:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                Spacer(modifier = Modifier.height(4.dp))

                CategorySelectorRow(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    accentColor = accentColor,
                    onSelectCategory = onSelectCategory,
                    onOpenNewCategoryDialog = onOpenNewCategoryDialog,
                    onDeleteCategory = onDeleteCategory
                )
            }
        }
    }

    item(key = "shopping_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filterCategory == "Todas",
                onClick = { onSelectFilter("Todas") },
                label = { Text("Todas (${items.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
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
                    onClick = { onSelectFilter(cat) },
                    label = { Text("$cat ($count)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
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

    item(key = "shopping_filter_sort_bar") {
        ListFilterAndSortBar(
            accentColor = accentColor,
            hideCompleted = hideCompleted,
            onToggleHideCompleted = onToggleHideCompleted,
            sortOption = sortOption,
            onSortOptionChange = onSortOptionChange,
            completedCount = categoryFiltered.count { it.isDone }
        )
    }

    if (filteredItems.isEmpty()) {
        item(key = "shopping_empty") {
            Text(
                text = "Nenhum item nesta visualização.",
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
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                    if (item.tag.isNotEmpty() || item.priority > 0) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PriorityBadge(item.priority)
                            if (item.tag.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(accentColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = item.tag,
                                        fontSize = 10.sp,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { onEditItem(item) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar item",
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = {
                        items.remove(item)
                        onListChanged()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

fun LazyListScope.habitTrackerItems(
    selectedDate: LocalDate,
    newHabitName: String,
    onNewHabitNameChange: (String) -> Unit,
    onClearHabitInput: () -> Unit,
    consistencyMode: HabitConsistencyMode,
    onConsistencyModeChange: (HabitConsistencyMode) -> Unit,
    habits: MutableList<HabitItem>,
    onHabitsChanged: () -> Unit
) {
    val startOfWeek = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val weekDates = (0L..6L).map { startOfWeek.plusDays(it) }
    val weekLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")
    val yearMonth = YearMonth.from(selectedDate)
    val daysInMonth = yearMonth.lengthOfMonth()
    val monthPrefix = yearMonth.toString()

    item(key = "habit_input") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newHabitName,
                onValueChange = onNewHabitNameChange,
                placeholder = { Text("Novo hábito (ex: Meditar 10m)...", fontSize = 13.sp) },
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
                        onClearHabitInput()
                        onHabitsChanged()
                    }
                },
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = SageAccent)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Adicionar", tint = Color.White)
            }
        }
    }

    item(key = "habit_mode_toggle") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SandBeige)
                .padding(4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HabitConsistencyMode.entries.forEach { mode ->
                val isSelected = consistencyMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) CardWhite else Color.Transparent)
                        .clickable { onConsistencyModeChange(mode) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Constância ${mode.label}",
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) SageAccent else TextMuted
                    )
                }
            }
        }
    }

    items(habits, key = { it.id }) { habit ->
        val doneInWeek = weekDates.count { habit.completedDates.contains(it.toString()) }
        val doneInMonth = habit.completedDates.count { it.startsWith(monthPrefix) }
        val progressPercent = if (consistencyMode == HabitConsistencyMode.SEMANAL) {
            (doneInWeek * 100) / 7
        } else {
            (doneInMonth * 100) / daysInMonth
        }

        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = habit.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextDark
                        )
                        Text(
                            text = if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                                "Semana: $doneInWeek de 7 dias ($progressPercent%)"
                            } else {
                                "Mês: $doneInMonth de $daysInMonth dias ($progressPercent%)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SageAccent
                        )
                    }

                    IconButton(
                        onClick = {
                            habits.remove(habit)
                            onHabitsChanged()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Excluir hábito", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { progressPercent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = SageAccent,
                    trackColor = SageLight
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (consistencyMode == HabitConsistencyMode.SEMANAL) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weekDates.forEachIndexed { idx, date ->
                            val iso = date.toString()
                            val isChecked = habit.completedDates.contains(iso)
                            val isSelectedDay = date == selectedDate
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    if (isChecked) habit.completedDates.remove(iso)
                                    else habit.completedDates.add(iso)
                                    onHabitsChanged()
                                }
                            ) {
                                Text(
                                    text = weekLabels[idx],
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelectedDay) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelectedDay) SageAccent else TextMuted
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isChecked) SageAccent else SageLight)
                                        .border(
                                            width = if (isSelectedDay) 1.5.dp else 0.dp,
                                            color = if (isSelectedDay) TextDark else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isChecked) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    } else {
                                        Text(
                                            text = date.dayOfMonth.toString(),
                                            fontSize = 11.sp,
                                            color = TextDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val monthWeeks = (1..daysInMonth).toList().chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        monthWeeks.forEach { weekDaysList ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (i in 0 until 7) {
                                    val dayNum = weekDaysList.getOrNull(i)
                                    if (dayNum != null) {
                                        val cellDate = yearMonth.atDay(dayNum)
                                        val iso = cellDate.toString()
                                        val isChecked = habit.completedDates.contains(iso)
                                        val isSelectedDay = cellDate == selectedDate

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isChecked) SageAccent else SageLight)
                                                .border(
                                                    width = if (isSelectedDay) 1.5.dp else 0.dp,
                                                    color = if (isSelectedDay) TextDark else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    if (isChecked) habit.completedDates.remove(iso)
                                                    else habit.completedDates.add(iso)
                                                    onHabitsChanged()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = dayNum.toString(),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isChecked) Color.White else TextDark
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

fun LazyListScope.notesItems(
    noteTitle: String,
    onNoteTitleChange: (String) -> Unit,
    noteContent: String,
    onNoteContentChange: (String) -> Unit,
    onClearNoteInputs: () -> Unit,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    filterCategory: String,
    onSelectFilter: (String) -> Unit,
    categories: List<String>,
    onOpenNewCategoryDialog: () -> Unit,
    onDeleteCategory: (String) -> Unit,
    notes: MutableList<NoteItem>,
    onNotesChanged: () -> Unit
) {
    val accent = Color(0xFF9C8E86)
    val filteredNotes = if (filterCategory == "Todas") notes.toList()
    else notes.filter { it.category.equals(filterCategory, ignoreCase = true) }

    item(key = "notes_editor_card") {
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            border = BorderStroke(1.dp, SandBeige)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = onNoteTitleChange,
                    placeholder = { Text("Título da anotação...", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgCream,
                        unfocusedContainerColor = BgCream,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = SandBeige
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteContent,
                    onValueChange = onNoteContentChange,
                    placeholder = { Text("Escreva seus lembretes ou ideias aqui...", fontSize = 13.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BgCream,
                        unfocusedContainerColor = BgCream,
                        focusedBorderColor = accent,
                        unfocusedBorderColor = SandBeige
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Categoria da nota:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                Spacer(modifier = Modifier.height(4.dp))

                CategorySelectorRow(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    accentColor = accent,
                    onSelectCategory = onSelectCategory,
                    onOpenNewCategoryDialog = onOpenNewCategoryDialog,
                    onDeleteCategory = onDeleteCategory
                )

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (noteTitle.isNotBlank() || noteContent.isNotBlank()) {
                            notes.add(
                                0,
                                NoteItem(
                                    title = noteTitle.ifBlank { "Nota rápida" },
                                    content = noteContent,
                                    date = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM")),
                                    category = selectedCategory
                                )
                            )
                            onClearNoteInputs()
                            onNotesChanged()
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Adicionar Nota")
                }
            }
        }
    }

    item(key = "notes_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filterCategory == "Todas",
                onClick = { onSelectFilter("Todas") },
                label = { Text("Todas (${notes.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = CardWhite,
                    selectedContainerColor = accent,
                    selectedLabelColor = Color.White
                )
            )
            categories.forEach { cat ->
                val count = notes.count { it.category.equals(cat, ignoreCase = true) }
                FilterChip(
                    selected = filterCategory == cat,
                    onClick = { onSelectFilter(cat) },
                    label = { Text("$cat ($count)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CardWhite,
                        selectedContainerColor = accent,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }

    if (filteredNotes.isEmpty()) {
        item(key = "notes_empty") {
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
            modifier = Modifier.padding(horizontal = 16.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = note.category,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = note.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextDark
                        )
                    }
                    IconButton(
                        onClick = {
                            notes.remove(note)
                            onNotesChanged()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
                if (note.content.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = note.content, fontSize = 13.sp, color = TextMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Criada em ${note.date}", fontSize = 10.sp, color = RosePrimary)
            }
        }
    }
}
