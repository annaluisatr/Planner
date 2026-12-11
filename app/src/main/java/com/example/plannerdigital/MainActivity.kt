package com.example.plannerdigital

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class ShortcutNavigationTarget(
    val viewMode: PlannerViewMode? = null,
    val section: PlannerSection? = null
)

class MainActivity : FragmentActivity() {

    private var initialShortcutTarget by mutableStateOf<ShortcutNavigationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialShortcutTarget = parseShortcutIntent(intent)
        PlannerStorage(this).rescheduleAllActiveReminders()
        setContent {
            PlannerAppTheme {
                PlannerRootApp(
                    activity = this,
                    shortcutTarget = initialShortcutTarget,
                    onShortcutConsumed = { initialShortcutTarget = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseShortcutIntent(intent)?.let { target ->
            initialShortcutTarget = target
        }
    }

    private fun parseShortcutIntent(intent: Intent?): ShortcutNavigationTarget? {
        if (intent == null) return null
        val sectionExtra = intent.getStringExtra("open_section")
            ?: intent.getStringExtra("shortcut_section")
        val viewExtra = intent.getStringExtra("open_view")

        val targetSection = sectionExtra?.let { name ->
            PlannerSection.entries.find { it.name.equals(name, ignoreCase = true) }
        }
        val targetView = viewExtra?.let { name ->
            PlannerViewMode.entries.find { it.name.equals(name, ignoreCase = true) }
        }

        return if (targetSection != null || targetView != null) {
            ShortcutNavigationTarget(viewMode = targetView, section = targetSection)
        } else {
            null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerRootApp(
    activity: FragmentActivity,
    shortcutTarget: ShortcutNavigationTarget?,
    onShortcutConsumed: () -> Unit
) {
    val context = LocalContext.current
    val storage = remember { PlannerStorage(context) }
    val localePt = remember { Locale("pt", "BR") }

    var biometricEnabled by remember { mutableStateOf(storage.isBiometricLockEnabled()) }
    var isUnlocked by remember { mutableStateOf(!biometricEnabled || !BiometricLockHelper.canAuthenticate(context)) }
    var authErrorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(biometricEnabled, isUnlocked) {
        if (biometricEnabled && !isUnlocked && BiometricLockHelper.canAuthenticate(context)) {
            BiometricLockHelper.authenticate(
                activity = activity,
                onSuccess = {
                    authErrorText = null
                    isUnlocked = true
                },
                onError = { err ->
                    authErrorText = err
                }
            )
        }
    }

    if (!isUnlocked) {
        Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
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
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Meu Planner Protegido",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Use sua biometria ou senha do celular para acessar seu diário, ciclo e anotações.",
                    fontSize = 13.sp,
                    color = TextMuted
                )
                if (authErrorText != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = authErrorText!!, fontSize = 12.sp, color = PeriodCoral)
                }
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = {
                        BiometricLockHelper.authenticate(
                            activity = activity,
                            onSuccess = {
                                authErrorText = null
                                isUnlocked = true
                            },
                            onError = { err ->
                                authErrorText = err
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Desbloquear Agora", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var viewMode by remember { mutableStateOf(PlannerViewMode.DIARIO) }
    var selectedSection by remember { mutableStateOf(PlannerSection.TAREFAS) }
    var syncVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(shortcutTarget) {
        if (shortcutTarget != null) {
            selectedDate = LocalDate.now()
            viewMode = shortcutTarget.viewMode ?: PlannerViewMode.DIARIO
            shortcutTarget.section?.let { selectedSection = it }
            onShortcutConsumed()
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

    val recurringRules = remember {
        mutableStateListOf<RecurringTaskRule>().apply {
            addAll(storage.loadRecurringRules())
        }
    }

    val undatedTasks = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "undated_tasks",
                    listOf(
                        CheckItem(text = "Organizar arquivos digitais"),
                        CheckItem(text = "Ler 15 páginas de um livro")
                    )
                )
            )
        }
    }

    val workTasks = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "work_tasks",
                    listOf(
                        CheckItem(text = "Alinhar pauta da semana com a equipe", tag = "Reuniões"),
                        CheckItem(text = "Revisar cronograma de entregas", tag = "Entregas")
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
                        CheckItem(text = "Trocar roupa de cama", tag = "Quarto"),
                        CheckItem(text = "Organizar bancada da cozinha", tag = "Cozinha"),
                        CheckItem(text = "Colocar roupas para lavar", tag = "Lavanderia")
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
                        CheckItem(text = "Frutas da estação", tag = "Hortifrúti"),
                        CheckItem(text = "Café em pó", tag = "Mercearia"),
                        CheckItem(text = "Sabão líquido", tag = "Limpeza")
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
                            content = "Caminhar ao ar livre pela manhã e preparar um almoço especial.",
                            date = "Hoje",
                            category = "Pessoal"
                        )
                    )
                )
            )
        }
    }

    val medications = remember {
        mutableStateListOf<MedicationReminderItem>().apply {
            addAll(
                storage.loadMedications(
                    listOf(
                        MedicationReminderItem(
                            name = "Vitamina D / Suplemento",
                            dosageOrNote = "1 cápsula após o café",
                            hour = 8,
                            minute = 30,
                            isActive = false
                        )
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
                        HabitItem(name = "Beber 2L de água"),
                        HabitItem(name = "Exercício físico"),
                        HabitItem(name = "Skincare noturno"),
                        HabitItem(name = "Dormir antes das 23h")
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
                            displayDate = "Hoje",
                            moodEmoji = "🌸",
                            moodLabel = "Grata",
                            title = "Um novo começo",
                            note = "Organizando meus planos com leveza e clareza."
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

    val cycleDayLogs = remember {
        mutableStateMapOf<String, CycleDayLog>().apply {
            putAll(storage.loadCycleDayLogs())
        }
    }

    val (autoCycleLength, isCycleLearned) = remember(periodDays.toList()) {
        calculateAutomaticCycleLength(periodDays.toList(), fallbackLength = 28)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = storage.exportAllToJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Backup completo salvo com sucesso!", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível salvar o arquivo.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (raw != null && storage.importAllFromJson(raw)) {
                    recurringRules.clear(); recurringRules.addAll(storage.loadRecurringRules())
                    undatedTasks.clear(); undatedTasks.addAll(storage.loadCheckList("undated_tasks", emptyList()))
                    workTasks.clear(); workTasks.addAll(storage.loadCheckList("work_tasks", emptyList()))
                    homeRoutines.clear(); homeRoutines.addAll(storage.loadCheckList("home_routines", emptyList()))
                    shoppingList.clear(); shoppingList.addAll(storage.loadCheckList("shopping_list", emptyList()))
                    notesList.clear(); notesList.addAll(storage.loadNotes(emptyList()))
                    medications.clear(); medications.addAll(storage.loadMedications(emptyList()))
                    habits.clear(); habits.addAll(storage.loadHabits(emptyList()))
                    moodEntries.clear(); moodEntries.addAll(storage.loadMoods(emptyList()))
                    periodDays.clear(); periodDays.addAll(storage.loadPeriodDays())
                    cycleDayLogs.clear(); cycleDayLogs.putAll(storage.loadCycleDayLogs())
                    syncVersion++
                    Toast.makeText(context, "Backup e fotos restaurados com sucesso!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Arquivo de backup inválido.", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Erro ao ler o backup.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = BgCream,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BgCream)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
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
                        val monthName = selectedDate.month.getDisplayName(TextStyle.FULL, localePt)
                            .replaceFirstChar { it.uppercase() }
                        val formattedSubtitle = when (viewMode) {
                            PlannerViewMode.ANUAL -> "Planejamento Anual • ${selectedDate.year}"
                            PlannerViewMode.MENSAL -> "$monthName de ${selectedDate.year}"
                            PlannerViewMode.SEMANAL -> "Visão Semanal • $monthName ${selectedDate.year}"
                            PlannerViewMode.DIARIO -> "${selectedDate.dayOfMonth} de $monthName, ${selectedDate.year}"
                        }
                        Text(
                            text = formattedSubtitle,
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { showSearchDialog = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CardWhite)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Buscar no planner",
                                tint = RosePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { showBackupDialog = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CardWhite)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Privacidade e Backup",
                                tint = RosePrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (selectedDate != LocalDate.now()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = RoseLight,
                                modifier = Modifier.clickable { selectedDate = LocalDate.now() }
                            ) {
                                Text(
                                    text = "Hoje",
                                    color = RosePrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SandBeige,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlannerViewMode.entries.forEach { mode ->
                            val isSelected = viewMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) CardWhite else Color.Transparent)
                                    .clickable { viewMode = mode }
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
                                        maxLines = 1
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
                .padding(horizontal = 20.dp)
        ) {
            when (viewMode) {
                PlannerViewMode.ANUAL -> AnnualView(
                    selectedYear = selectedDate.year,
                    onYearChange = { targetYear ->
                        selectedDate = selectedDate.withYear(targetYear.coerceIn(1970, 2100))
                    },
                    onMonthSelected = { month ->
                        selectedDate = selectedDate.withMonth(month.value).withDayOfMonth(1)
                        viewMode = PlannerViewMode.MENSAL
                    },
                    storage = storage,
                    syncVersion = syncVersion,
                    periodDays = periodDays,
                    autoCycleLength = autoCycleLength,
                    isCycleCalculatedFromHistory = isCycleLearned
                )

                PlannerViewMode.MENSAL -> MonthlyView(
                    selectedDate = selectedDate,
                    onSelectDate = { selectedDate = it },
                    onOpenDayInDailyView = { chosenDate ->
                        selectedDate = chosenDate
                        viewMode = PlannerViewMode.DIARIO
                    },
                    storage = storage,
                    syncVersion = syncVersion,
                    onDailyDataChanged = { syncVersion++ },
                    habits = habits,
                    moodEntries = moodEntries,
                    periodDays = periodDays,
                    cycleDayLogs = cycleDayLogs,
                    autoCycleLength = autoCycleLength,
                    isCycleCalculatedFromHistory = isCycleLearned,
                    onSetPeriodDay = { targetDate, isMenstruating ->
                        val iso = targetDate.toString()
                        if (isMenstruating) {
                            if (!periodDays.contains(iso)) periodDays.add(iso)
                        } else {
                            periodDays.remove(iso)
                        }
                        storage.savePeriodDays(periodDays.toSet())
                        syncVersion++
                    },
                    onSaveCycleLogs = {
                        storage.saveCycleDayLogs(cycleDayLogs)
                        syncVersion++
                    }
                )

                PlannerViewMode.SEMANAL -> WeeklyView(
                    selectedDate = selectedDate,
                    onSelectDate = { selectedDate = it },
                    onOpenDayInDailyView = { chosenDate ->
                        selectedDate = chosenDate
                        viewMode = PlannerViewMode.DIARIO
                    },
                    storage = storage,
                    syncVersion = syncVersion,
                    onDataChanged = { syncVersion++ },
                    habits = habits,
                    medications = medications,
                    periodDays = periodDays,
                    cycleLength = autoCycleLength
                )

                PlannerViewMode.DIARIO -> DailyView(
                    selectedDate = selectedDate,
                    onSelectDate = { selectedDate = it },
                    selectedSection = selectedSection,
                    onSelectSection = { selectedSection = it },
                    storage = storage,
                    syncVersion = syncVersion,
                    onDailyDataChanged = { syncVersion++ },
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
            Spacer(modifier = Modifier.height(36.dp))
        }
    }

    if (showSearchDialog) {
        val results = remember(
            searchQuery,
            selectedDate,
            syncVersion,
            undatedTasks.size,
            workTasks.size,
            homeRoutines.size,
            shoppingList.size,
            notesList.size,
            moodEntries.size,
            medications.size,
            habits.size
        ) {
            storage.searchAll(
                query = searchQuery,
                selectedDate = selectedDate,
                undatedTasks = undatedTasks,
                workTasks = workTasks,
                homeRoutines = homeRoutines,
                shoppingList = shoppingList,
                notesList = notesList,
                moodEntries = moodEntries,
                medications = medications,
                habits = habits
            )
        }

        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            containerColor = CardWhite,
            title = {
                Text("Busca Global", fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar tarefas, diário, notas, hábitos...", fontSize = 13.sp) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = RosePrimary) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (searchQuery.trim().length < 2) {
                        Text(
                            text = "Digite pelo menos 2 letras para pesquisar em todo o planner.",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                    } else if (results.isEmpty()) {
                        Text(
                            text = "Nenhum resultado encontrado.",
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            results.forEach { hit ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BgCream,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            hit.targetDate?.let { selectedDate = it }
                                            hit.targetSection?.let { selectedSection = it }
                                            viewMode = PlannerViewMode.DIARIO
                                            showSearchDialog = false
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = hit.categoryLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = hit.badgeColor
                                        )
                                        Text(
                                            text = hit.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hit.subtitle.isNotBlank()) {
                                            Text(
                                                text = hit.subtitle,
                                                fontSize = 11.sp,
                                                color = TextMuted,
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
            },
            confirmButton = {
                TextButton(onClick = { showSearchDialog = false }) {
                    Text("Fechar", color = RosePrimary)
                }
            }
        )
    }

    if (showBackupDialog) {
        val currentMonthYm = YearMonth.from(selectedDate)
        val canUseBio = remember { BiometricLockHelper.canAuthenticate(context) }

        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = CardWhite,
            title = {
                Text("Privacidade, PDF & Backup", fontWeight = FontWeight.Bold, color = TextDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BgCream,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = RosePrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bloqueio por Biometria", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                Text(
                                    text = if (canUseBio) "Exige digital/senha ao abrir" else "Indisponível neste aparelho",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                            Switch(
                                checked = biometricEnabled,
                                enabled = canUseBio,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        BiometricLockHelper.authenticate(
                                            activity = activity,
                                            title = "Ativar Bloqueio Biométrico",
                                            subtitle = "Confirme sua identidade para proteger o planner",
                                            onSuccess = {
                                                biometricEnabled = true
                                                storage.setBiometricLockEnabled(true)
                                                Toast.makeText(context, "Bloqueio ativado!", Toast.LENGTH_SHORT).show()
                                            },
                                            onError = { err ->
                                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    } else {
                                        biometricEnabled = false
                                        storage.setBiometricLockEnabled(false)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = RosePrimary)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showBackupDialog = false
                            PlannerPdfExporter.exportAndShareMonthlyReport(
                                context = context,
                                yearMonth = currentMonthYm,
                                storage = storage,
                                habits = habits,
                                moodEntries = moodEntries,
                                periodDays = periodDays.toList(),
                                cycleDayLogs = cycleDayLogs,
                                autoCycleLength = autoCycleLength
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RosePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = RosePrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Resumo do Mês em PDF", color = RosePrimary, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            val fileName = "MeuPlanner_Backup_${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.json"
                            exportBackupLauncher.launch(fileName)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Backup (.json + Fotos)")
                    }

                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = TextDark)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurar de um Arquivo", color = TextDark)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupDialog = false }) {
                    Text("Fechar", color = RosePrimary)
                }
            }
        )
    }
}
