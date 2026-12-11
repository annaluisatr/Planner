package com.example.plannerdigital

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialSectionName = intent?.getStringExtra("open_section")
        val initialViewName = intent?.getStringExtra("open_view")

        setContent {
            PlannerAppTheme {
                PlannerSecurityGate {
                    PlannerMainScreen(
                        initialSectionName = initialSectionName,
                        initialViewName = initialViewName
                    )
                }
            }
        }
    }
}

@Composable
fun PlannerSecurityGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val storage = remember { PlannerStorage(context) }

    var isLockEnabled by remember { mutableStateOf(storage.isBiometricLockEnabled()) }
    var isUnlocked by remember { mutableStateOf(!storage.isBiometricLockEnabled()) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && isLockEnabled) {
                isUnlocked = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isLockEnabled, isUnlocked) {
        if (isLockEnabled && !isUnlocked && activity != null) {
            if (BiometricLockHelper.canAuthenticate(context)) {
                BiometricLockHelper.authenticate(
                    activity = activity,
                    onSuccess = {
                        authErrorMessage = null
                        isUnlocked = true
                    },
                    onError = { err ->
                        authErrorMessage = err
                    }
                )
            } else {
                storage.setBiometricLockEnabled(false)
                isLockEnabled = false
                isUnlocked = true
            }
        }
    }

    if (isLockEnabled && !isUnlocked) {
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
                        .background(RoseLight)
                        .border(2.dp, RosePrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "Bloqueio Biométrico",
                        tint = RosePrimary,
                        modifier = Modifier.size(46.dp)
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
                    text = "Suas anotações, diário e ciclo menstrual estão protegidos por biometria.",
                    fontSize = 14.sp,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )

                if (authErrorMessage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = authErrorMessage!!,
                        fontSize = 12.sp,
                        color = PeriodCoral,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = {
                        if (activity != null) {
                            BiometricLockHelper.authenticate(
                                activity = activity,
                                onSuccess = {
                                    authErrorMessage = null
                                    isUnlocked = true
                                },
                                onError = { err ->
                                    authErrorMessage = err
                                }
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Desbloquear agora",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    } else {
        content()
    }
}

private fun scanPastPendingTasks(storage: PlannerStorage, lookbackDays: Int = 30): List<PastPendingTask> {
    val today = LocalDate.now()
    val result = mutableListOf<PastPendingTask>()
    for (offset in 1..lookbackDays) {
        val date = today.minusDays(offset.toLong())
        val tasks = storage.loadCheckList("daily_tasks_$date", emptyList())
        tasks.filter { !it.isDone }.forEach { pending ->
            result.add(PastPendingTask(sourceDate = date, item = pending))
        }
    }
    return result
}

private fun canScheduleExactAlarmsCompat(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        am?.canScheduleExactAlarms() ?: true
    } else {
        true
    }
}

@Composable
fun PlannerMainScreen(
    initialSectionName: String? = null,
    initialViewName: String? = null
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val storage = remember { PlannerStorage(context) }

    var showBackupDialog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showRecurrenceAndAlarmDialog by remember { mutableStateOf(false) }
    var showOverdueModal by remember { mutableStateOf(false) }
    var isBiometricEnabled by remember { mutableStateOf(storage.isBiometricLockEnabled()) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var viewMode by remember {
        mutableStateOf(
            when (initialViewName) {
                "MENSAL" -> PlannerViewMode.MENSAL
                "ANUAL" -> PlannerViewMode.ANUAL
                else -> PlannerViewMode.DIARIO
            }
        )
    }
    var activeSection by remember {
        mutableStateOf(
            PlannerSection.entries.find { it.name == initialSectionName } ?: PlannerSection.TAREFAS
        )
    }

    var dailySyncVersion by remember { mutableIntStateOf(0) }
    var pastPendingTasks by remember { mutableStateOf(scanPastPendingTasks(storage)) }
    var exactAlarmAllowed by remember { mutableStateOf(canScheduleExactAlarmsCompat(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactAlarmAllowed = canScheduleExactAlarmsCompat(context)
                pastPendingTasks = scanPastPendingTasks(storage)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val jsonContent = storage.exportAllToJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonContent.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Backup salvo com sucesso (incluindo fotos e ciclo)!", Toast.LENGTH_LONG).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Erro ao salvar o arquivo de backup.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                }.orEmpty()

                if (storage.importAllFromJson(rawText)) {
                    Toast.makeText(context, "Dados restaurados com sucesso!", Toast.LENGTH_LONG).show()
                    (context as? Activity)?.recreate()
                } else {
                    Toast.makeText(context, "Arquivo de backup inválido.", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível ler o arquivo selecionado.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val undatedTasks = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "undated_tasks",
                    listOf(
                        CheckItem(text = "Organizar documentos e arquivos"),
                        CheckItem(text = "Agendar consulta de rotina")
                    )
                )
            )
        }
    }

    val medicationReminders = remember {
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

    val workTasks = remember {
        mutableStateListOf<CheckItem>().apply {
            addAll(
                storage.loadCheckList(
                    "work_tasks",
                    listOf(
                        CheckItem(text = "Responder e-mails pendentes", tag = "Prioridade", priority = 2),
                        CheckItem(text = "Alinhar cronograma da equipe", tag = "Reunião", priority = 1)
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
                            title = "Um dia leve",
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

    val cycleDayLogs = remember {
        mutableStateMapOf<String, CycleDayLog>().apply {
            putAll(storage.loadCycleDayLogs())
        }
    }

    val (autoCycleLength, isCycleCalculatedFromHistory) = remember(periodDays.toList()) {
        calculateAutomaticCycleLength(periodDays.toList())
    }

    fun moveOverdueTasks(entriesToMove: List<PastPendingTask>, targetDate: LocalDate) {
        if (entriesToMove.isEmpty()) return
        val groupedBySource = entriesToMove.groupBy { it.sourceDate }
        groupedBySource.forEach { (srcDate, list) ->
            val idsToRemove = list.map { it.item.id }.toSet()
            val currentSrcList = storage.loadCheckList("daily_tasks_$srcDate", emptyList())
                .filterNot { it.id in idsToRemove }
            storage.saveCheckList("daily_tasks_$srcDate", currentSrcList)
        }

        val targetKey = "daily_tasks_$targetDate"
        val targetList = storage.loadCheckList(targetKey, emptyList()).toMutableList()
        entriesToMove.reversed().forEach { pending ->
            targetList.add(
                0,
                pending.item.copy(
                    id = System.nanoTime(),
                    reminderTime = ""
                )
            )
        }
        storage.saveCheckList(targetKey, targetList)
        pastPendingTasks = scanPastPendingTasks(storage)
        dailySyncVersion++
        val label = if (targetDate == LocalDate.now()) "Hoje" else "Amanhã"
        Toast.makeText(
            context,
            "${entriesToMove.size} tarefa(s) movida(s) para $label!",
            Toast.LENGTH_SHORT
        ).show()
    }

    // ==================== MODAL DE TAREFAS ATRASADAS ====================
    if (showOverdueModal) {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val dateFmt = DateTimeFormatter.ofPattern("dd/MM")

        Dialog(onDismissRequest = { showOverdueModal = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.HistoryToggleOff, contentDescription = null, tint = TodayAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tarefas Pendentes (${pastPendingTasks.size})",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                        }
                        IconButton(onClick = { showOverdueModal = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextMuted)
                        }
                    }

                    Text(
                        text = "Reagende tarefas não concluídas de dias anteriores para Hoje ou Amanhã.",
                        fontSize = 12.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                    )

                    if (pastPendingTasks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    moveOverdueTasks(pastPendingTasks, today)
                                    selectedDate = today
                                    showOverdueModal = false
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RosePrimary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text("Todas p/ Hoje", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    moveOverdueTasks(pastPendingTasks, tomorrow)
                                    selectedDate = tomorrow
                                    showOverdueModal = false
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, RosePrimary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text("Todas p/ Amanhã", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RosePrimary)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (pastPendingTasks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nenhuma tarefa atrasada pendente!",
                                fontSize = 13.sp,
                                color = TextMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(pastPendingTasks, key = { "${it.sourceDate}_${it.item.id}" }) { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BgCream)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.item.text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextDark
                                        )
                                        Text(
                                            text = "De ${entry.sourceDate.format(dateFmt)}",
                                            fontSize = 11.sp,
                                            color = TodayAmber,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(RosePrimary)
                                                .clickable {
                                                    moveOverdueTasks(listOf(entry), today)
                                                    if (pastPendingTasks.isEmpty()) showOverdueModal = false
                                                }
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Text("Hoje", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(RoseLight)
                                                .clickable {
                                                    moveOverdueTasks(listOf(entry), tomorrow)
                                                    if (pastPendingTasks.isEmpty()) showOverdueModal = false
                                                }
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Text("Amanhã", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = RosePrimary)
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

    // ==================== MODAL CENTRAL DE RECORRÊNCIAS & ALARMES ====================
    if (showRecurrenceAndAlarmDialog) {
        val rulesList = remember {
            mutableStateListOf<RecurringTaskRule>().apply {
                addAll(storage.loadRecurringRules())
            }
        }

        Dialog(onDismissRequest = { showRecurrenceAndAlarmDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.EventRepeat, contentDescription = null, tint = RosePrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recorrências & Alarmes",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextDark
                            )
                        }
                        IconButton(onClick = { showRecurrenceAndAlarmDialog = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextMuted)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bloco de Permissão de Alarme Exato (SCHEDULE_EXACT_ALARM)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (exactAlarmAllowed) SageLight else TodaySoftBg)
                            .border(
                                1.dp,
                                if (exactAlarmAllowed) FertileSage.copy(alpha = 0.35f) else TodayAmber,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (exactAlarmAllowed) Icons.Rounded.AlarmOn else Icons.Rounded.AlarmOff,
                                contentDescription = null,
                                tint = if (exactAlarmAllowed) FertileSage else TodayAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (exactAlarmAllowed) "Alarmes Exatos Ativados" else "Permissão de Alarme Exato Pendente",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    text = if (exactAlarmAllowed) {
                                        "Notificações de remédios e tarefas tocarão no minuto exato."
                                    } else {
                                        "Autorize nas configurações para evitar atrasos nos lembretes."
                                    },
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }

                        if (!exactAlarmAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Abra as configurações do app para permitir alarmes.", Toast.LENGTH_LONG).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TodayAmber),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                Text("Autorizar Alarmes Exatos", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Regras de Tarefas Recorrentes (${rulesList.size})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    if (rulesList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 26.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nenhuma tarefa recorrente configurada.\nCrie uma escolhendo 'Todo dia', 'Seg a Sex', 'Semanal' ou 'Mensal' ao adicionar uma tarefa.",
                                fontSize = 12.sp,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(rulesList, key = { it.id }) { rule ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BgCream)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.text,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (rule.isPaused) TextMuted else TextDark
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 3.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(SageLight)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = rule.recurrence.label,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = FertileSage
                                                )
                                            }
                                            if (rule.isPaused) {
                                                Text(
                                                    text = "Pausada",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TodayAmber
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            val idx = rulesList.indexOf(rule)
                                            if (idx >= 0) {
                                                rulesList[idx] = rule.copy(isPaused = !rule.isPaused)
                                                storage.saveRecurringRules(rulesList)
                                                dailySyncVersion++
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (rule.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = if (rule.isPaused) "Retomar" else "Pausar",
                                            tint = if (rule.isPaused) FertileSage else TodayAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            rulesList.remove(rule)
                                            storage.saveRecurringRules(rulesList)
                                            dailySyncVersion++
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Excluir regra",
                                            tint = PeriodCoral,
                                            modifier = Modifier.size(18.dp)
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

    // ==================== DIALOG DE BUSCA GLOBAL ====================
    if (showSearchDialog) {
        var searchQuery by remember { mutableStateOf("") }
        val results = remember(searchQuery, selectedDate) {
            storage.searchAll(
                query = searchQuery,
                selectedDate = selectedDate,
                undatedTasks = undatedTasks,
                workTasks = workTasks,
                homeRoutines = homeRoutines,
                shoppingList = shoppingList,
                notesList = notesList,
                moodEntries = moodEntries,
                medications = medicationReminders,
                habits = habits
            )
        }

        Dialog(onDismissRequest = { showSearchDialog = false }) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp, max = 560.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Buscar no Meu Planner",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        IconButton(onClick = { showSearchDialog = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = TextMuted)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Tarefas, hábitos, diário, notas, compras...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = RosePrimary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BgCream,
                            unfocusedContainerColor = BgCream,
                            focusedBorderColor = RosePrimary,
                            unfocusedBorderColor = SandBeige
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (searchQuery.trim().length < 2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Digite pelo menos 2 letras para pesquisar em todas as seções.",
                                fontSize = 12.sp,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else if (results.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nenhum resultado encontrado para \"$searchQuery\".",
                                fontSize = 13.sp,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(results) { res ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(BgCream)
                                        .clickable {
                                            if (res.targetDate != null) selectedDate = res.targetDate
                                            if (res.targetSection != null) activeSection = res.targetSection
                                            viewMode = PlannerViewMode.DIARIO
                                            showSearchDialog = false
                                        }
                                        .padding(11.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(res.badgeColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = res.categoryLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = res.badgeColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = res.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (res.subtitle.isNotBlank()) {
                                        Text(
                                            text = res.subtitle,
                                            fontSize = 12.sp,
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
        }
    }

    // ==================== DIALOG DE PRIVACIDADE, PDF & BACKUP ====================
    if (showBackupDialog) {
        val currentYm = YearMonth.from(selectedDate)
        val localePt = Locale("pt", "BR")
        val currentMonthName = currentYm.month.getDisplayName(TextStyle.FULL, localePt)
            .replaceFirstChar { it.uppercase() }

        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = CardWhite,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = RosePrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Privacidade, PDF & Backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextDark
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BgCream)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Bloqueio por Biometria",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextDark
                                )
                                Text(
                                    text = "Exigir digital/rosto ao abrir",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                        Switch(
                            checked = isBiometricEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) {
                                    if (!BiometricLockHelper.canAuthenticate(context)) {
                                        Toast.makeText(
                                            context,
                                            "Cadastre uma digital ou senha nas configurações do aparelho primeiro.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else if (activity != null) {
                                        BiometricLockHelper.authenticate(
                                            activity = activity,
                                            title = "Ativar Bloqueio Biométrico",
                                            subtitle = "Confirme sua identidade para ativar a proteção",
                                            onSuccess = {
                                                storage.setBiometricLockEnabled(true)
                                                isBiometricEnabled = true
                                                Toast.makeText(context, "Bloqueio biométrico ativado!", Toast.LENGTH_SHORT).show()
                                            },
                                            onError = { err ->
                                                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                } else {
                                    storage.setBiometricLockEnabled(false)
                                    isBiometricEnabled = false
                                    Toast.makeText(context, "Bloqueio biométrico desativado.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = RosePrimary
                            )
                        )
                    }

                    Button(
                        onClick = {
                            showBackupDialog = false
                            PlannerPdfExporter.exportAndShareMonthlyReport(
                                context = context,
                                yearMonth = currentYm,
                                storage = storage,
                                habits = habits,
                                moodEntries = moodEntries,
                                periodDays = periodDays,
                                cycleDayLogs = cycleDayLogs,
                                autoCycleLength = autoCycleLength
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MoodDotViolet)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Resumo PDF ($currentMonthName)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    HorizontalDivider(color = SandBeige)

                    Text(
                        text = "Exporte ou restaure um arquivo completo com suas tarefas, hábitos, diário, fotos e ciclo.",
                        fontSize = 12.sp,
                        color = TextMuted
                    )

                    Button(
                        onClick = {
                            showBackupDialog = false
                            val todayTag = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                            exportBackupLauncher.launch("MeuPlanner_Backup_$todayTag.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Backup Completo (.json)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            showBackupDialog = false
                            importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, RosePrimary)
                    ) {
                        Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, tint = RosePrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurar Backup (.json)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RosePrimary)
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

    Scaffold(
        containerColor = BgCream,
        topBar = {
            PlannerHeader(
                selectedDate = selectedDate,
                viewMode = viewMode,
                onViewModeChange = { viewMode = it },
                hasAlarmWarning = !exactAlarmAllowed,
                onOpenRecurrenceAndAlarmClick = { showRecurrenceAndAlarmDialog = true },
                onOpenSearchClick = { showSearchDialog = true },
                onOpenBackupClick = { showBackupDialog = true }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (viewMode) {
                PlannerViewMode.DIARIO -> DailyViewWithPager(
                    selectedDate = selectedDate,
                    onDateChange = { selectedDate = it },
                    onGoToToday = { selectedDate = LocalDate.now() },
                    activeSection = activeSection,
                    onSectionChange = { activeSection = it },
                    storage = storage,
                    dailySyncVersion = dailySyncVersion,
                    overdueCount = pastPendingTasks.size,
                    onOpenOverdueModal = { showOverdueModal = true },
                    onQuickMoveOverdueToToday = {
                        moveOverdueTasks(pastPendingTasks, LocalDate.now())
                        selectedDate = LocalDate.now()
                    },
                    onDailyTasksModified = {
                        pastPendingTasks = scanPastPendingTasks(storage)
                    },
                    undatedTasks = undatedTasks,
                    onSaveUndatedTasks = { storage.saveCheckList("undated_tasks", undatedTasks) },
                    medicationReminders = medicationReminders,
                    onSaveMedications = { storage.saveMedications(medicationReminders) },
                    workTasks = workTasks,
                    onSaveWorkTasks = { storage.saveCheckList("work_tasks", workTasks) },
                    homeRoutines = homeRoutines,
                    onSaveHomeRoutines = { storage.saveCheckList("home_routines", homeRoutines) },
                    shoppingList = shoppingList,
                    onSaveShoppingList = { storage.saveCheckList("shopping_list", shoppingList) },
                    shoppingCategories = shoppingCategories,
                    onSaveShoppingCategories = { storage.saveStringList("shopping_categories", shoppingCategories) },
                    habits = habits,
                    onSaveHabits = { storage.saveHabits(habits) },
                    moodEntries = moodEntries,
                    onSaveMoods = { storage.saveMoods(moodEntries) },
                    notesList = notesList,
                    onSaveNotes = { storage.saveNotes(notesList) },
                    noteCategories = noteCategories,
                    onSaveNoteCategories = { storage.saveStringList("note_categories", noteCategories) }
                )

                PlannerViewMode.MENSAL -> MonthlyView(
                    selectedDate = selectedDate,
                    onDateSelected = { pickedDate ->
                        selectedDate = pickedDate
                        viewMode = PlannerViewMode.DIARIO
                    },
                    onMonthChange = { selectedDate = it },
                    storage = storage,
                    habits = habits,
                    moodEntries = moodEntries,
                    periodDays = periodDays,
                    onSetPeriodDay = { date, isPeriod ->
                        val iso = date.toString()
                        if (isPeriod) {
                            if (!periodDays.contains(iso)) periodDays.add(iso)
                        } else {
                            periodDays.remove(iso)
                        }
                        storage.savePeriodDays(periodDays.toSet())
                    },
                    cycleDayLogs = cycleDayLogs,
                    onSaveCycleDayLog = { date, log ->
                        val iso = date.toString()
                        if (log.hasAnyDetail()) cycleDayLogs[iso] = log
                        else cycleDayLogs.remove(iso)
                        storage.saveCycleDayLogs(cycleDayLogs)
                    },
                    autoCycleLength = autoCycleLength,
                    isCycleCalculatedFromHistory = isCycleCalculatedFromHistory
                )

                PlannerViewMode.ANUAL -> AnnualView(
                    selectedDate = selectedDate,
                    onYearChange = { newYear -> selectedDate = selectedDate.withYear(newYear) },
                    onMonthSelected = { pickedMonth ->
                        selectedDate = selectedDate.withMonth(pickedMonth.value).withDayOfMonth(1)
                        viewMode = PlannerViewMode.MENSAL
                    },
                    storage = storage,
                    periodDays = periodDays,
                    autoCycleLength = autoCycleLength,
                    isCycleCalculatedFromHistory = isCycleCalculatedFromHistory
                )
            }
        }
    }
}

// ==================== CABEÇALHO & COMPONENTES COMPARTILHADOS ====================
@Composable
fun PlannerHeader(
    selectedDate: LocalDate,
    viewMode: PlannerViewMode,
    onViewModeChange: (PlannerViewMode) -> Unit,
    hasAlarmWarning: Boolean = false,
    onOpenRecurrenceAndAlarmClick: () -> Unit = {},
    onOpenSearchClick: () -> Unit,
    onOpenBackupClick: () -> Unit
) {
    val localePt = Locale("pt", "BR")
    val monthName = selectedDate.month.getDisplayName(TextStyle.FULL, localePt)
        .replaceFirstChar { it.uppercase() }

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
                Text(
                    text = if (viewMode == PlannerViewMode.ANUAL) "Visão Geral de ${selectedDate.year}"
                    else "$monthName de ${selectedDate.year}",
                    fontSize = 14.sp,
                    color = TextMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(
                        onClick = onOpenRecurrenceAndAlarmClick,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (hasAlarmWarning) TodaySoftBg else CardWhite)
                            .border(1.dp, if (hasAlarmWarning) TodayAmber else SandBeige, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventRepeat,
                            contentDescription = "Recorrências e Alarmes",
                            tint = if (hasAlarmWarning) TodayAmber else RosePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (hasAlarmWarning) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(PeriodCoral)
                        )
                    }
                }

                IconButton(
                    onClick = onOpenSearchClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CardWhite)
                        .border(1.dp, SandBeige, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Buscar",
                        tint = RosePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onOpenBackupClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(RoseLight)
                        .border(1.dp, RosePrimary.copy(alpha = 0.25f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Privacidade, PDF & Backup",
                        tint = RosePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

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
                            modifier = Modifier.size(16.dp),
                            tint = if (isSelected) RosePrimary else TextMuted
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) RosePrimary else TextMuted
                        )
                    }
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
            .clip(RoundedCornerShape(18.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
            Text(text = subtitle, fontSize = 12.sp, color = TextMuted)
        }
    }
}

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
        categories.forEach { cat ->
            val isSelected = selectedCategory == cat
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) accentColor else BgCream)
                    .clickable { onSelectCategory(cat) }
                    .padding(start = 10.dp, end = if (categories.size > 1) 6.dp else 10.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cat,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else TextDark
                )
                if (categories.size > 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remover categoria",
                        tint = if (isSelected) Color.White.copy(alpha = 0.85f) else TextMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { onDeleteCategory(cat) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .clickable { onOpenNewCategoryDialog() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Nova categoria", tint = accentColor, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Nova", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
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
        title = { Text(text = title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextDark) },
        text = {
            OutlinedTextField(
                value = categoryName,
                onValueChange = { categoryName = it },
                placeholder = { Text(placeholder, fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = SandBeige
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { if (categoryName.isNotBlank()) onConfirm(categoryName) },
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
