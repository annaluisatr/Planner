package com.example.plannerdigital

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class MainActivity : FragmentActivity() {
    private var shortcutSectionState = mutableStateOf<PlannerSection?>(null)
    private var shortcutViewState = mutableStateOf<PlannerViewMode?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val storage = PlannerStorage(this)
        storage.rescheduleAllActiveReminders()
        handleShortcutIntent(intent)

        setContent {
            PlannerAppTheme {
                PlannerRootWithBiometricGate(
                    activity = this,
                    shortcutSection = shortcutSectionState.value,
                    shortcutView = shortcutViewState.value,
                    onConsumeShortcut = {
                        shortcutSectionState.value = null
                        shortcutViewState.value = null
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        val secExtra = intent?.getStringExtra("open_section")
        if (!secExtra.isNullOrBlank()) {
            runCatching { PlannerSection.valueOf(secExtra) }.getOrNull()?.let { sec ->
                shortcutSectionState.value = sec
                shortcutViewState.value = PlannerViewMode.DIARIO
            }
        }
        val viewExtra = intent?.getStringExtra("open_view")
        if (!viewExtra.isNullOrBlank()) {
            runCatching { PlannerViewMode.valueOf(viewExtra) }.getOrNull()?.let { mode ->
                shortcutViewState.value = mode
            }
        }
    }
}

@Composable
fun PlannerRootWithBiometricGate(
    activity: FragmentActivity,
    shortcutSection: PlannerSection? = null,
    shortcutView: PlannerViewMode? = null,
    onConsumeShortcut: () -> Unit = {}
) {
    val storage = remember { PlannerStorage(activity) }
    var lockEnabled by remember { mutableStateOf(storage.isBiometricLockEnabled()) }
    var isUnlocked by remember { mutableStateOf(!lockEnabled) }
    var authErrorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lockEnabled) {
        if (lockEnabled && !isUnlocked) {
            if (BiometricLockHelper.canAuthenticate(activity)) {
                BiometricLockHelper.authenticate(
                    activity = activity,
                    onSuccess = {
                        authErrorMsg = null
                        isUnlocked = true
                    },
                    onError = { err ->
                        authErrorMsg = err
                    }
                )
            } else {
                isUnlocked = true
            }
        }
    }

    if (lockEnabled && !isUnlocked) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BgCream
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(RoseLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = RosePrimary,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Meu Planner Protegido",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Use sua impressão digital, rosto ou senha do aparelho para acessar seu diário e ciclo.",
                    fontSize = 13.sp,
                    color = TextMuted
                )
                if (authErrorMsg != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = authErrorMsg ?: "",
                        fontSize = 12.sp,
                        color = PeriodCoral
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = {
                        BiometricLockHelper.authenticate(
                            activity = activity,
                            onSuccess = {
                                authErrorMsg = null
                                isUnlocked = true
                            },
                            onError = { err -> authErrorMsg = err }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Desbloquear Agora", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    } else {
        PlannerMainScreen(
            shortcutSection = shortcutSection,
            shortcutView = shortcutView,
            onConsumeShortcut = onConsumeShortcut,
            biometricLockEnabled = lockEnabled,
            onToggleBiometricLock = { enabled ->
                if (enabled) {
                    if (BiometricLockHelper.canAuthenticate(activity)) {
                        BiometricLockHelper.authenticate(
                            activity = activity,
                            title = "Ativar Bloqueio por Biometria",
                            subtitle = "Confirme sua identidade para ativar a proteção",
                            onSuccess = {
                                storage.setBiometricLockEnabled(true)
                                lockEnabled = true
                                Toast.makeText(activity, "Bloqueio por biometria ativado!", Toast.LENGTH_SHORT).show()
                            },
                            onError = { err ->
                                Toast.makeText(activity, err, Toast.LENGTH_SHORT).show()
                            }
                        )
                    } else {
                        Toast.makeText(
                            activity,
                            "Configure uma senha ou biometria nas configurações do Android primeiro.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    storage.setBiometricLockEnabled(false)
                    lockEnabled = false
                    Toast.makeText(activity, "Bloqueio desativado.", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerMainScreen(
    shortcutSection: PlannerSection? = null,
    shortcutView: PlannerViewMode? = null,
    onConsumeShortcut: () -> Unit = {},
    biometricLockEnabled: Boolean = false,
    onToggleBiometricLock: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val storage = remember { PlannerStorage(context) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var reloadTrigger by remember { mutableIntStateOf(0) }
    var dailySyncVersion by remember { mutableIntStateOf(0) }

    var viewMode by remember { mutableStateOf(PlannerViewMode.DIARIO) }
    var selectedSection by remember { mutableStateOf(PlannerSection.TAREFAS) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedYear by remember { mutableIntStateOf(LocalDate.now().year) }

    LaunchedEffect(shortcutSection, shortcutView) {
        if (shortcutSection != null || shortcutView != null) {
            selectedDate = LocalDate.now()
            currentMonth = YearMonth.now()
            selectedYear = LocalDate.now().year
            if (shortcutSection != null) selectedSection = shortcutSection
            if (shortcutView != null) viewMode = shortcutView
            onConsumeShortcut()
        }
    }

    var showSearchDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val localePt = Locale("pt", "BR")
    val today = LocalDate.now()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val jsonContent = storage.exportAllToJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
                        writer.write(jsonContent)
                    }
                }
                Toast.makeText(context, "Backup (com fotos) salvo com sucesso!", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Erro ao salvar arquivo de backup.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val sb = StringBuilder()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                        var line = reader.readLine()
                        while (line != null) {
                            sb.append(line).append('\n')
                            line = reader.readLine()
                        }
                    }
                }
                val ok = storage.importAllFromJson(sb.toString())
                if (ok) {
                    reloadTrigger++
                    dailySyncVersion++
                    Toast.makeText(context, "Dados e fotos restaurados com sucesso!", Toast.LENGTH_LONG).show()
                    showBackupDialog = false
                } else {
                    Toast.makeText(context, "Arquivo inválido ou incompatível.", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível ler o arquivo selecionado.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val recurringRules = remember(reloadTrigger, dailySyncVersion) {
        mutableStateListOf<RecurringTaskRule>().apply { addAll(storage.loadRecurringRules()) }
    }

    val undatedTasks = remember(reloadTrigger) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "undated_tasks",
                    listOf(
                        CheckItem(text = "Organizar pasta de documentos"),
                        CheckItem(text = "Pesquisar ideias de presente")
                    )
                )
            )
        }
    }

    val workTasks = remember(reloadTrigger) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "work_tasks",
                    listOf(
                        CheckItem(text = "Revisar cronograma da semana", isDone = true, tag = "Planejamento"),
                        CheckItem(text = "Responder e-mails pendentes", tag = "Comunicação")
                    )
                )
            )
        }
    }

    val homeRoutines = remember(reloadTrigger) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "home_routines",
                    listOf(
                        CheckItem(text = "Trocar roupa de cama", tag = "Quarto"),
                        CheckItem(text = "Organizar bancada da cozinha", isDone = true, tag = "Cozinha"),
                        CheckItem(text = "Regar as plantas", tag = "Sala")
                    )
                )
            )
        }
    }

    val shoppingList = remember(reloadTrigger) {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "shopping_list",
                    listOf(
                        CheckItem(text = "Frutas frescas e folhas", tag = "Hortifrúti"),
                        CheckItem(text = "Café em grãos", isDone = true, tag = "Mercearia"),
                        CheckItem(text = "Sabonete líquido", tag = "Higiene")
                    )
                )
            )
        }
    }

    val notesList = remember(reloadTrigger) {
        mutableStateListOf<NoteItem>().apply {
            addAll(
                storage.loadNotes(
                    listOf(
                        NoteItem(
                            title = "Ideias de Autocuidado",
                            content = "Separar 20 minutos à noite para leitura sem celular e chá de camomila.",
                            date = "Hoje",
                            category = "Pessoal"
                        )
                    )
                )
            )
        }
    }

    val moodEntries = remember(reloadTrigger) {
        mutableStateListOf<MoodEntry>().apply {
            addAll(
                storage.loadMoods(
                    listOf(
                        MoodEntry(
                            isoDate = today.toString(),
                            displayDate = "Hoje",
                            moodEmoji = "🌸",
                            moodLabel = "Grata",
                            title = "Um começo leve",
                            note = "Manhã tranquila e produtiva organizando as metas da semana."
                        )
                    )
                )
            )
        }
    }

    val medications = remember(reloadTrigger) {
        mutableStateListOf<MedicationReminderItem>().apply {
            addAll(
                storage.loadMedications(
                    listOf(
                        MedicationReminderItem(
                            name = "Vitamina D",
                            dosageOrNote = "1 cápsula após o café da manhã",
                            hour = 8,
                            minute = 30,
                            isActive = false
                        )
                    )
                )
            )
        }
    }

    val habits = remember(reloadTrigger) {
        mutableStateListOf<HabitItem>().apply {
            addAll(
                storage.loadHabits(
                    listOf(
                        HabitItem(
                            name = "Beber 2L de água",
                            completedDates = mutableStateListOf(today.toString(), today.minusDays(1).toString())
                        ),
                        HabitItem(
                            name = "15 min de leitura",
                            completedDates = mutableStateListOf(today.toString())
                        ),
                        HabitItem(name = "Skincare noturno"),
                        HabitItem(name = "Alongamento / Treino")
                    )
                )
            )
        }
    }

    val periodDays = remember(reloadTrigger) {
        mutableStateListOf<String>().apply { addAll(storage.loadPeriodDays()) }
    }

    val cycleDayLogs = remember(reloadTrigger) {
        mutableStateMapOf<String, CycleDayLog>().apply { putAll(storage.loadCycleDayLogs()) }
    }

    val (autoCycleLength, isCycleLearned) = remember(periodDays.toList()) {
        calculateAutomaticCycleLength(periodDays.toList(), fallbackLength = 28)
    }

    Scaffold(
        containerColor = BgCream,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgCream)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Meu Planner",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        val subtitleText = when (viewMode) {
                            PlannerViewMode.DIARIO -> selectedDate.format(
                                DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", localePt)
                            ).replaceFirstChar { it.uppercase() }
                            PlannerViewMode.SEMANAL -> {
                                val fmt = DateTimeFormatter.ofPattern("dd/MM")
                                val start = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                                val end = start.plusDays(6)
                                "Semana ${start.format(fmt)} a ${end.format(fmt)}"
                            }
                            PlannerViewMode.MENSAL -> currentMonth.month.getDisplayName(TextStyle.FULL, localePt)
                                .replaceFirstChar { it.uppercase() } + " de ${currentMonth.year}"
                            PlannerViewMode.ANUAL -> "Planejamento Anual • $selectedYear"
                        }
                        Text(text = subtitleText, fontSize = 13.sp, color = TextMuted)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = CardWhite,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { showSearchDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Buscar no planner",
                                    tint = RosePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = CardWhite,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { showBackupDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (biometricLockEnabled) Icons.Rounded.VerifiedUser else Icons.Rounded.CloudSync,
                                    contentDescription = "Backup e Segurança",
                                    tint = RosePrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = RoseLight,
                            modifier = Modifier.clickable {
                                selectedDate = LocalDate.now()
                                currentMonth = YearMonth.now()
                                selectedYear = LocalDate.now().year
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Today,
                                    contentDescription = null,
                                    tint = RosePrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Hoje",
                                    color = RosePrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SandBeige,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlannerViewMode.entries.forEach { mode ->
                            val isSelected = viewMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) CardWhite else Color.Transparent)
                                    .clickable {
                                        if (mode == PlannerViewMode.MENSAL) {
                                            currentMonth = YearMonth.from(selectedDate)
                                        } else if (mode == PlannerViewMode.ANUAL) {
                                            selectedYear = selectedDate.year
                                        }
                                        viewMode = mode
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = mode.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) RosePrimary else TextMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) TextDark else TextMuted,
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            when (viewMode) {
                PlannerViewMode.DIARIO -> {
                    DailyView(
                        selectedDate = selectedDate,
                        onSelectDate = {
                            selectedDate = it
                            currentMonth = YearMonth.from(it)
                            selectedYear = it.year
                        },
                        selectedSection = selectedSection,
                        onSelectSection = { selectedSection = it },
                        storage = storage,
                        syncVersion = dailySyncVersion,
                        onDailyDataChanged = { dailySyncVersion++ },
                        recurringRules = recurringRules,
                        undatedTasks = undatedTasks,
                        workTasks = workTasks,
                        homeRoutines = homeRoutines,
                        shoppingList = shoppingList,
                        notesList = notesList,
                        moodEntries = moodEntries,
                        medications = medications,
                        habits = habits,
                        periodDays = periodDays,
                        cycleDayLogs = cycleDayLogs,
                        cycleLength = autoCycleLength,
                        isCycleLearned = isCycleLearned
                    )
                }

                PlannerViewMode.SEMANAL -> {
                    WeeklyView(
                        selectedDate = selectedDate,
                        onSelectDate = {
                            selectedDate = it
                            currentMonth = YearMonth.from(it)
                            selectedYear = it.year
                        },
                        onOpenDayInDailyView = { targetDay ->
                            selectedDate = targetDay
                            currentMonth = YearMonth.from(targetDay)
                            selectedYear = targetDay.year
                            selectedSection = PlannerSection.TAREFAS
                            viewMode = PlannerViewMode.DIARIO
                        },
                        storage = storage,
                        syncVersion = dailySyncVersion,
                        onDataChanged = { dailySyncVersion++ },
                        habits = habits,
                        medications = medications,
                        periodDays = periodDays,
                        cycleLength = autoCycleLength
                    )
                }

                PlannerViewMode.MENSAL -> {
                    MonthlyView(
                        yearMonth = currentMonth,
                        selectedDate = selectedDate,
                        onDateSelected = { dayDate: LocalDate ->
                            selectedDate = dayDate
                            currentMonth = YearMonth.from(dayDate)
                            selectedYear = dayDate.year
                            viewMode = PlannerViewMode.DIARIO
                        },
                        onMonthChange = { newYearMonth: YearMonth ->
                            currentMonth = newYearMonth
                            selectedYear = newYearMonth.year
                        },
                        storage = storage,
                        syncVersion = dailySyncVersion,
                        habits = habits,
                        moodEntries = moodEntries,
                        periodDays = periodDays,
                        onSetPeriodDay = { dayDate: LocalDate, isPeriod: Boolean ->
                            val iso = dayDate.toString()
                            if (isPeriod) {
                                if (!periodDays.contains(iso)) periodDays.add(iso)
                            } else {
                                periodDays.remove(iso)
                            }
                            storage.savePeriodDays(periodDays.toSet())
                        },
                        cycleDayLogs = cycleDayLogs,
                        onSaveCycleDayLog = { dayDate: LocalDate, log: CycleDayLog ->
                            val iso = dayDate.toString()
                            if (log.hasAnyDetail()) cycleDayLogs[iso] = log
                            else cycleDayLogs.remove(iso)
                            storage.saveCycleDayLogs(cycleDayLogs)
                        },
                        autoCycleLength = autoCycleLength,
                        isCycleCalculatedFromHistory = isCycleLearned
                    )
                }

                PlannerViewMode.ANUAL -> {
                    AnnualView(
                        selectedYear = selectedYear,
                        onYearChange = { newYear: Int ->
                            selectedYear = newYear
                        },
                        onMonthSelected = { monthEnum: Month ->
                            currentMonth = YearMonth.of(selectedYear, monthEnum)
                            viewMode = PlannerViewMode.MENSAL
                        },
                        storage = storage,
                        syncVersion = dailySyncVersion,
                        periodDays = periodDays,
                        autoCycleLength = autoCycleLength,
                        isCycleCalculatedFromHistory = isCycleLearned
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    // ==================== DIÁLOGO DE BUSCA GLOBAL (ASSÍNCRONA) ====================
    if (showSearchDialog) {
        var searchResults by remember { mutableStateOf<List<GlobalSearchResult>>(emptyList()) }

        LaunchedEffect(
            searchQuery,
            selectedDate,
            reloadTrigger,
            dailySyncVersion,
            undatedTasks.size,
            workTasks.size,
            homeRoutines.size,
            shoppingList.size,
            notesList.size,
            moodEntries.size,
            medications.size,
            habits.size
        ) {
            val undatedSnap = undatedTasks.toList()
            val workSnap = workTasks.toList()
            val homeSnap = homeRoutines.toList()
            val shopSnap = shoppingList.toList()
            val notesSnap = notesList.toList()
            val moodSnap = moodEntries.toList()
            val medSnap = medications.toList()
            val habitSnap = habits.toList()

            searchResults = withContext(Dispatchers.Default) {
                storage.searchAll(
                    query = searchQuery,
                    selectedDate = selectedDate,
                    undatedTasks = undatedSnap,
                    workTasks = workSnap,
                    homeRoutines = homeSnap,
                    shoppingList = shopSnap,
                    notesList = notesSnap,
                    moodEntries = moodSnap,
                    medications = medSnap,
                    habits = habitSnap
                )
            }
        }

        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            containerColor = CardWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = RosePrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Buscar no Planner", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Tarefas, subtarefas, hábitos, diário, notas...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (searchQuery.trim().length < 2) {
                        Text(
                            "Digite pelo menos 2 letras para pesquisar em todas as seções.",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    } else if (searchResults.isEmpty()) {
                        Text(
                            "Nenhum resultado encontrado para \"$searchQuery\".",
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(searchResults) { res ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BgCream,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (res.targetDate != null) {
                                                selectedDate = res.targetDate
                                                currentMonth = YearMonth.from(res.targetDate)
                                                selectedYear = res.targetDate.year
                                            }
                                            if (res.targetSection != null) selectedSection = res.targetSection
                                            viewMode = PlannerViewMode.DIARIO
                                            showSearchDialog = false
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = res.badgeColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                res.categoryLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = res.badgeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            res.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextDark
                                        )
                                        if (res.subtitle.isNotBlank()) {
                                            Text(
                                                res.subtitle,
                                                fontSize = 12.sp,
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
                }
            },
            confirmButton = {
                TextButton(onClick = { showSearchDialog = false }) {
                    Text("Fechar", color = RosePrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // ==================== DIÁLOGO DE BACKUP, PRIVACIDADE & NOTIFICAÇÕES ====================
    if (showBackupDialog) {
        val exactAlarmAllowed = remember { ReminderScheduler.canScheduleExactAlarms(context) }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = CardWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = RosePrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Backup & Privacidade", fontWeight = FontWeight.Bold, color = TextDark)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BgCream,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = RosePrimary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Bloqueio por Biometria / Senha",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    "Protege diário, fotos e ciclo menstrual ao abrir o app",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = biometricLockEnabled,
                                onCheckedChange = { onToggleBiometricLock(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = RosePrimary)
                            )
                        }
                    }

                    if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = TodaySoftBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ReminderScheduler.openExactAlarmSettings(context) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = TodayAmber)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Ativar Alarmes Exatos",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark
                                    )
                                    Text(
                                        "Toque para permitir que medicações toquem no minuto exato.",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        "Exporte um arquivo completo (com tarefas, hábitos, ciclo, textos e fotos do diário) ou restaure um backup anterior.",
                        fontSize = 12.sp,
                        color = TextMuted
                    )

                    Button(
                        onClick = {
                            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm"))
                            exportBackupLauncher.launch("MeuPlanner_Backup_$stamp.json")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Backup Completo (.json)", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = RosePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Importar / Restaurar Backup", color = RosePrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Fechar", color = TextMuted)
                }
            }
        )
    }
}
