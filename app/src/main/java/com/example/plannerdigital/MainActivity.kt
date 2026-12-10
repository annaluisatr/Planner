package com.example.plannerdigital

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Paleta de Cores Clean & Feminina + Indicadores Bem Diferenciados
val BgCream = Color(0xFFFAF7F5)
val CardWhite = Color(0xFFFFFFFF)
val RosePrimary = Color(0xFFC87D87)
val RoseLight = Color(0xFFF6E6E8)

// Cores distintas para o calendário e legenda
val PeriodCoral = Color(0xFFC82333)
val PeriodSoftBg = Color(0xFFFADBD8)
val FertileSage = Color(0xFF2E7D32)
val FertileSoftBg = Color(0xFFE0F2E1)
val TodayAmber = Color(0xFFD97706)
val TodaySoftBg = Color(0xFFFEF3C7)
val TaskDotBlue = Color(0xFF2563EB)
val HabitDotGreen = Color(0xFF16A34A)
val MoodDotViolet = Color(0xFF7C3AED)
val CycleLogPink = Color(0xFFDB2777)

val SageAccent = Color(0xFF8FA893)
val SageLight = Color(0xFFE9F0EA)
val SandBeige = Color(0xFFEFE9E4)
val MoodLilac = Color(0xFF7C3AED)
val GoldWarm = Color(0xFFC99E76)
val SlateBlue = Color(0xFF8A9AB8)
val MedTeal = Color(0xFF6B9E9B)
val MedSoftBg = Color(0xFFE5F2F1)
val TextDark = Color(0xFF3E3636)
val TextMuted = Color(0xFF8C7F7F)

// ==================== RECEPTOR DE REINICIALIZAÇÃO (BOOT_COMPLETED) ====================
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val storage = PlannerStorage(context)
            storage.rescheduleAllActiveReminders()
        }
    }
}

// ==================== RECEPTOR DE NOTIFICAÇÕES ====================
class PlannerReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Lembrete do Planner"
        val message = intent.getStringExtra("message") ?: "Você tem um compromisso agendado."
        val isMedication = intent.getBooleanExtra("isMedication", false)
        val reminderId = intent.getLongExtra("reminderId", System.currentTimeMillis())
        val hour = intent.getIntExtra("hour", -1)
        val minute = intent.getIntExtra("minute", -1)

        val channelId = "planner_reminders_channel"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Lembretes de Medicações e Tarefas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alertas agendados no Meu Planner"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(if (isMedication) "💊 Medicação: $title" else "⏰ Tarefa: $title")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)
        }

        if (isMedication && hour in 0..23 && minute in 0..59) {
            ReminderScheduler.scheduleDailyMedication(
                context = context,
                id = reminderId,
                title = title,
                notes = message,
                hour = hour,
                minute = minute,
                forceTomorrow = true
            )
        }
    }
}

object ReminderScheduler {
    fun scheduleDailyMedication(
        context: Context,
        id: Long,
        title: String,
        notes: String,
        hour: Int,
        minute: Int,
        forceTomorrow: Boolean = false
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        var triggerTime = LocalDateTime.of(LocalDate.now(), LocalTime.of(hour, minute))
        if (forceTomorrow || !triggerTime.isAfter(LocalDateTime.now())) {
            triggerTime = triggerTime.plusDays(1)
        }
        val triggerMillis = triggerTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(context, PlannerReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("message", notes.ifBlank { "Horário programado (${String.format("%02d:%02d", hour, minute)})" })
            putExtra("isMedication", true)
            putExtra("reminderId", id)
            putExtra("hour", hour)
            putExtra("minute", minute)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactSafe(alarmManager, triggerMillis, pendingIntent)
    }

    fun scheduleOneTimeTask(
        context: Context,
        id: Long,
        title: String,
        date: LocalDate,
        hour: Int,
        minute: Int
    ) {
        val triggerDateTime = LocalDateTime.of(date, LocalTime.of(hour, minute))
        if (!triggerDateTime.isAfter(LocalDateTime.now())) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMillis = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(context, PlannerReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("message", "Lembrete agendado para ${String.format("%02d:%02d", hour, minute)}")
            putExtra("isMedication", false)
            putExtra("reminderId", id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactSafe(alarmManager, triggerMillis, pendingIntent)
    }

    fun cancelReminder(context: Context, id: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PlannerReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun scheduleExactSafe(alarmManager: AlarmManager, triggerMillis: Long, pendingIntent: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
    }
}

// ==================== AUTENTICAÇÃO BIOMÉTRICA ====================
object BiometricLockHelper {
    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(ALLOWED_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "Desbloquear Meu Planner",
        subtitle: String = "Confirme sua biometria ou senha do aparelho",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) {
                    onError(errString.toString())
                }
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}

// ==================== GERADOR DE PDF NATIVO (MENSAL & DIÁRIO) ====================
object PlannerPdfExporter {
    fun exportAndShareMonthlyReport(
        context: Context,
        yearMonth: YearMonth,
        storage: PlannerStorage,
        habits: List<HabitItem>,
        moodEntries: List<MoodEntry>,
        periodDays: List<String>,
        cycleDayLogs: Map<String, CycleDayLog>,
        autoCycleLength: Int
    ) {
        try {
            val localePt = Locale("pt", "BR")
            val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, localePt)
                .replaceFirstChar { it.uppercase() }
            val monthPrefix = yearMonth.toString()

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            var page = pdf.startPage(pageInfo)
            var canvas: Canvas = page.canvas

            val titlePaint = Paint().apply {
                color = RosePrimary.toArgb()
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val sectionPaint = Paint().apply {
                color = TextDark.toArgb()
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = TextDark.toArgb()
                textSize = 11f
            }
            val mutedPaint = Paint().apply {
                color = TextMuted.toArgb()
                textSize = 10f
            }
            val linePaint = Paint().apply {
                color = SandBeige.toArgb()
                strokeWidth = 2f
            }

            var y = 52f
            fun ensureSpace(needed: Float) {
                if (y + needed > 790f) {
                    pdf.finishPage(page)
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 50f
                }
            }

            canvas.drawText("Meu Planner • Resumo de $monthName ${yearMonth.year}", 40f, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Gerado em ${LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}",
                40f,
                y,
                mutedPaint
            )
            y += 14f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 24f

            // Metas do mês
            val goals = storage.loadCheckList("monthly_goals_$monthPrefix", emptyList())
            canvas.drawText("1. Metas & Focos do Mês (${goals.size})", 40f, y, sectionPaint)
            y += 18f
            if (goals.isEmpty()) {
                canvas.drawText("Nenhuma meta registrada neste mês.", 48f, y, mutedPaint)
                y += 18f
            } else {
                goals.forEach { g ->
                    ensureSpace(18f)
                    val mark = if (g.isDone) "[✓]" else "[  ]"
                    canvas.drawText("$mark ${g.text}", 48f, y, bodyPaint)
                    y += 16f
                }
            }
            y += 12f

            // Contas fixas
            ensureSpace(40f)
            val bills = storage.loadBills("monthly_bills_$monthPrefix", emptyList())
            val totalBills = bills.sumOf { it.amount }
            val paidBills = bills.filter { it.isPaid }.sumOf { it.amount }
            canvas.drawText(
                "2. Contas Fixas (Pago: R$ ${String.format(localePt, "%.2f", paidBills)} / Total: R$ ${String.format(localePt, "%.2f", totalBills)})",
                40f,
                y,
                sectionPaint
            )
            y += 18f
            if (bills.isEmpty()) {
                canvas.drawText("Nenhuma conta fixa cadastrada.", 48f, y, mutedPaint)
                y += 18f
            } else {
                bills.forEach { b ->
                    ensureSpace(18f)
                    val status = if (b.isPaid) "PAGA" else "ABERTA"
                    val due = if (b.dueDay.isNotEmpty()) " • Venc. dia ${b.dueDay}" else ""
                    canvas.drawText(
                        "• ${b.title}: R$ ${String.format(localePt, "%.2f", b.amount)}$due ($status)",
                        48f,
                        y,
                        bodyPaint
                    )
                    y += 16f
                }
            }
            y += 12f

            // Hábitos
            ensureSpace(40f)
            val daysInMonth = yearMonth.lengthOfMonth()
            canvas.drawText("3. Constância de Hábitos", 40f, y, sectionPaint)
            y += 18f
            if (habits.isEmpty()) {
                canvas.drawText("Nenhum hábito cadastrado.", 48f, y, mutedPaint)
                y += 18f
            } else {
                habits.forEach { h ->
                    ensureSpace(18f)
                    val doneCount = h.completedDates.count { it.startsWith(monthPrefix) }
                    val pct = (doneCount * 100) / daysInMonth
                    canvas.drawText("• ${h.name}: $doneCount de $daysInMonth dias ($pct%)", 48f, y, bodyPaint)
                    y += 16f
                }
            }
            y += 12f

            // Ciclo menstrual
            ensureSpace(40f)
            val monthPeriodCount = periodDays.count { it.startsWith(monthPrefix) }
            val monthLogs = cycleDayLogs.values.filter { it.isoDate.startsWith(monthPrefix) && it.hasAnyDetail() }
            canvas.drawText("4. Saúde & Ciclo Menstrual (Média: $autoCycleLength dias)", 40f, y, sectionPaint)
            y += 18f
            canvas.drawText("• Dias de menstruação marcados no mês: $monthPeriodCount", 48f, y, bodyPaint)
            y += 16f
            monthLogs.sortedBy { it.isoDate }.forEach { log ->
                ensureSpace(18f)
                val dayStr = runCatching { LocalDate.parse(log.isoDate).format(DateTimeFormatter.ofPattern("dd/MM")) }.getOrDefault(log.isoDate)
                val details = buildList {
                    if (log.flowIntensity.isNotEmpty()) add("Fluxo: ${log.flowIntensity}")
                    if (log.cervicalMucus.isNotEmpty()) add("Muco: ${log.cervicalMucus}")
                    if (log.hadSex) add("Relação")
                    if (log.pmsSymptoms.isNotEmpty()) add("TPM: ${log.pmsSymptoms.joinToString(", ")}")
                }.joinToString(" | ")
                canvas.drawText("• Dia $dayStr: $details", 48f, y, bodyPaint)
                y += 16f
            }
            y += 12f

            // Páginas do diário no mês
            ensureSpace(40f)
            val monthDiaries = moodEntries.filter { it.isoDate.startsWith(monthPrefix) }.reversed()
            canvas.drawText("5. Registros do Diário no Mês (${monthDiaries.size})", 40f, y, sectionPaint)
            y += 18f
            if (monthDiaries.isEmpty()) {
                canvas.drawText("Nenhuma página escrita no diário neste mês.", 48f, y, mutedPaint)
            } else {
                monthDiaries.forEach { entry ->
                    ensureSpace(36f)
                    val header = "${entry.displayDate} • ${entry.moodEmoji} ${entry.moodLabel}" +
                        if (entry.title.isNotEmpty()) " — ${entry.title}" else ""
                    canvas.drawText(header, 48f, y, sectionPaint)
                    y += 15f
                    val snippet = entry.note.replace("\n", " ").take(95)
                    if (snippet.isNotEmpty()) {
                        canvas.drawText(snippet, 56f, y, bodyPaint)
                        y += 16f
                    }
                }
            }

            pdf.finishPage(page)

            val pdfDir = File(context.cacheDir, "pdfs")
            if (!pdfDir.exists()) pdfDir.mkdirs()
            val outFile = File(pdfDir, "MeuPlanner_${yearMonth}.pdf")
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
            pdf.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar ou Salvar PDF"))
        } catch (_: Exception) {
            Toast.makeText(context, "Não foi possível gerar o PDF agora.", Toast.LENGTH_LONG).show()
        }
    }
}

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
        "Organize prioridades, recorrências, horários e pendências sem data",
        Icons.Rounded.CheckCircleOutline,
        RosePrimary
    ),
    CASA(
        "Rotina da Casa",
        "Rotina da Casa",
        "Cuidados, limpeza e organização do lar",
        Icons.Rounded.Home,
        GoldWarm
    ),
    HABITOS(
        "Hábitos",
        "Habit Tracker",
        "Acompanhe sua constância semanal e mensal",
        Icons.Rounded.AutoAwesome,
        SageAccent
    ),
    SENTIMENTOS(
        "Diário",
        "Meu Diário & Sentimentos",
        "Registre como foi o seu dia com fotos, cores e formatação",
        Icons.Rounded.AutoStories,
        MoodLilac
    ),
    COMPRAS(
        "Compras",
        "Lista de Compras",
        "Organize seus itens por categoria do mercado ou loja",
        Icons.Rounded.ShoppingBag,
        Color(0xFFD1889E)
    ),
    NOTAS(
        "Notas",
        "Notas & Lembretes",
        "Anote e organize suas ideias por categoria",
        Icons.Rounded.EditNote,
        Color(0xFF9C8E86)
    ),
    TRABALHO(
        "Trabalho",
        "Tarefas do Trabalho",
        "Foco, reuniões e entregas profissionais",
        Icons.Rounded.WorkOutline,
        SlateBlue
    ),
    LEMBRETES(
        "Lembretes",
        "Medicações & Alertas",
        "Receba notificações no horário certo para remédios e avisos",
        Icons.Rounded.NotificationsActive,
        MedTeal
    )
}

enum class TaskRecurrence(val code: String, val label: String) {
    NONE("", "Uma vez"),
    DAILY("DAILY", "Todo dia"),
    WEEKDAYS("WEEKDAYS", "Seg a Sex"),
    WEEKLY("WEEKLY", "Semanal"),
    MONTHLY("MONTHLY", "Mensal");

    companion object {
        fun fromCode(code: String): TaskRecurrence =
            entries.find { it.code == code } ?: NONE
    }
}

data class RecurringTaskRule(
    val id: Long = System.nanoTime(),
    val text: String,
    val recurrence: TaskRecurrence,
    val startDateIso: String
)

data class CheckItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val isDone: Boolean = false,
    val tag: String = "",
    val reminderTime: String = "",
    val recurrenceCode: String = ""
)

data class MedicationReminderItem(
    val id: Long = System.nanoTime(),
    val name: String,
    val dosageOrNote: String = "",
    val hour: Int,
    val minute: Int,
    val isActive: Boolean = true,
    val takenDates: MutableList<String> = mutableStateListOf()
)

data class HabitItem(
    val id: Long = System.nanoTime(),
    val name: String,
    val completedDates: MutableList<String> = mutableStateListOf()
)

data class CycleDayLog(
    val isoDate: String,
    val flowIntensity: String = "",
    val cervicalMucus: String = "",
    val pmsSymptoms: List<String> = emptyList(),
    val hadSex: Boolean = false,
    val usedCondom: Boolean? = null,
    val notes: String = ""
) {
    fun hasAnyDetail(): Boolean {
        return flowIntensity.isNotEmpty() ||
            cervicalMucus.isNotEmpty() ||
            pmsSymptoms.isNotEmpty() ||
            hadSex ||
            notes.isNotBlank()
    }
}

data class RichSpanData(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val textColorArgb: Int? = null,
    val highlightColorArgb: Int? = null
)

data class MoodEntry(
    val id: Long = System.nanoTime(),
    val isoDate: String,
    val displayDate: String,
    val moodEmoji: String,
    val moodLabel: String,
    val title: String = "",
    val note: String,
    val spans: List<RichSpanData> = emptyList(),
    val photoPaths: List<String> = emptyList(),
    val cardBgArgb: Int = 0xFFFFFFFF.toInt()
)

data class NoteItem(
    val id: Long = System.nanoTime(),
    val title: String,
    val content: String,
    val date: String,
    val category: String = "Geral"
)

data class FixedBillItem(
    val id: Long = System.nanoTime(),
    val title: String,
    val amount: Double = 0.0,
    val dueDay: String = "",
    val isPaid: Boolean = false
)

data class MonthlyMemoryItem(
    val monthValue: Int,
    val highlight: String
)

data class GlobalSearchResult(
    val categoryLabel: String,
    val title: String,
    val subtitle: String,
    val badgeColor: Color,
    val targetDate: LocalDate? = null,
    val targetSection: PlannerSection? = null
)

// ==================== HELPERS DE TEXTO RICO & FOTOS ====================
fun buildRichAnnotatedString(text: String, spans: List<RichSpanData>): AnnotatedString {
    return buildAnnotatedString {
        append(text)
        spans.forEach { sp ->
            val safeStart = sp.start.coerceIn(0, text.length)
            val safeEnd = sp.end.coerceIn(safeStart, text.length)
            if (safeStart < safeEnd) {
                val decorations = mutableListOf<TextDecoration>()
                if (sp.underline) decorations.add(TextDecoration.Underline)
                if (sp.strikethrough) decorations.add(TextDecoration.LineThrough)
                addStyle(
                    style = SpanStyle(
                        fontWeight = if (sp.bold) FontWeight.Bold else null,
                        fontStyle = if (sp.italic) FontStyle.Italic else null,
                        textDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null,
                        color = sp.textColorArgb?.let { Color(it) } ?: Color.Unspecified,
                        background = sp.highlightColorArgb?.let { Color(it) } ?: Color.Unspecified
                    ),
                    start = safeStart,
                    end = safeEnd
                )
            }
        }
    }
}

fun adjustSpansForTextEdit(
    oldText: String,
    newText: String,
    oldSpans: List<RichSpanData>
): List<RichSpanData> {
    if (oldText == newText) return oldSpans
    var prefix = 0
    val minLen = minOf(oldText.length, newText.length)
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    var oldSuffix = oldText.length
    var newSuffix = newText.length
    while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
        oldSuffix--
        newSuffix--
    }
    val delta = newText.length - oldText.length
    return oldSpans.mapNotNull { sp ->
        var s = sp.start
        var e = sp.end
        if (s >= oldSuffix) s += delta else if (s > prefix) s = prefix
        if (e >= oldSuffix) e += delta else if (e > prefix) e = (prefix + (newSuffix - prefix)).coerceAtLeast(s)
        s = s.coerceIn(0, newText.length)
        e = e.coerceIn(s, newText.length)
        if (s < e) sp.copy(start = s, end = e) else null
    }
}

object DiaryPhotoStorage {
    fun getPhotosDir(context: Context): File {
        val dir = File(context.filesDir, "diary_photos")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun copyAndCompressUriToInternal(context: Context, uri: Uri): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val originalBitmap = BitmapFactory.decodeStream(input)
            input.close()
            if (originalBitmap == null) return null

            val maxDim = 1280
            val width = originalBitmap.width
            val height = originalBitmap.height
            val scale = if (width > maxDim || height > maxDim) {
                maxDim.toFloat() / maxOf(width, height).toFloat()
            } else {
                1f
            }
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            val scaledBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(originalBitmap, targetW, targetH, true)
            } else {
                originalBitmap
            }

            val fileName = "diary_${System.currentTimeMillis()}_${(100..999).random()}.jpg"
            val outFile = File(getPhotosDir(context), fileName)
            FileOutputStream(outFile).use { fos ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            if (scaledBitmap != originalBitmap) scaledBitmap.recycle()
            originalBitmap.recycle()
            fileName
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmap(context: Context, fileName: String): Bitmap? {
        return try {
            val file = File(getPhotosDir(context), fileName)
            if (!file.exists()) return null
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun deletePhotoFile(context: Context, fileName: String) {
        runCatching {
            val file = File(getPhotosDir(context), fileName)
            if (file.exists()) file.delete()
        }
    }
}

fun calculateAutomaticCycleLength(periodDays: List<String>, fallbackLength: Int = 28): Pair<Int, Boolean> {
    val sortedDates = periodDays
        .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        .distinct()
        .sorted()

    val cycleStarts = sortedDates.filter { d -> !sortedDates.contains(d.minusDays(1)) }
    if (cycleStarts.size < 2) return fallbackLength to false

    val intervals = cycleStarts
        .zipWithNext { startA, startB -> ChronoUnit.DAYS.between(startA, startB).toInt() }
        .filter { it in 18..55 }

    return if (intervals.isEmpty()) fallbackLength to false else Math.round(intervals.average()).toInt() to true
}

// ==================== PERSISTÊNCIA LOCAL + BUSCA + RECORRÊNCIA ====================
class PlannerStorage(private val context: Context) {
    private val prefs = context.getSharedPreferences("planner_digital_prefs", Context.MODE_PRIVATE)

    fun isBiometricLockEnabled(): Boolean = prefs.getBoolean("biometric_lock_enabled", false)

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("biometric_lock_enabled", enabled).apply()
    }

    fun saveRecurringRules(rules: List<RecurringTaskRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("text", r.text)
                    put("recurrence", r.recurrence.code)
                    put("startDateIso", r.startDateIso)
                }
            )
        }
        prefs.edit().putString("recurring_task_rules_v1", arr.toString()).apply()
    }

    fun loadRecurringRules(): List<RecurringTaskRule> {
        val raw = prefs.getString("recurring_task_rules_v1", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val obj = arr.getJSONObject(i)
                RecurringTaskRule(
                    id = obj.optLong("id", System.nanoTime() + i),
                    text = obj.getString("text"),
                    recurrence = TaskRecurrence.fromCode(obj.optString("recurrence", "")),
                    startDateIso = obj.optString("startDateIso", LocalDate.now().toString())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getTasksForDateWithRecurrence(date: LocalDate, defaultToday: List<CheckItem>): List<CheckItem> {
        val key = "daily_tasks_$date"
        val existing = loadCheckList(key, defaultToday).toMutableList()
        val rules = loadRecurringRules()
        var modified = false

        rules.forEach { rule ->
            val startDate = runCatching { LocalDate.parse(rule.startDateIso) }.getOrNull() ?: return@forEach
            if (!date.isBefore(startDate)) {
                val matches = when (rule.recurrence) {
                    TaskRecurrence.NONE -> false
                    TaskRecurrence.DAILY -> true
                    TaskRecurrence.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
                    TaskRecurrence.WEEKLY -> date.dayOfWeek == startDate.dayOfWeek
                    TaskRecurrence.MONTHLY -> date.dayOfMonth == startDate.dayOfMonth
                }
                if (matches && existing.none { it.text.equals(rule.text, ignoreCase = true) }) {
                    existing.add(
                        CheckItem(
                            text = rule.text,
                            recurrenceCode = rule.recurrence.code
                        )
                    )
                    modified = true
                }
            }
        }

        if (modified) {
            saveCheckList(key, existing)
        }
        return existing
    }

    fun searchAll(
        query: String,
        selectedDate: LocalDate,
        undatedTasks: List<CheckItem>,
        workTasks: List<CheckItem>,
        homeRoutines: List<CheckItem>,
        shoppingList: List<CheckItem>,
        notesList: List<NoteItem>,
        moodEntries: List<MoodEntry>,
        medications: List<MedicationReminderItem>,
        habits: List<HabitItem>
    ): List<GlobalSearchResult> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val results = mutableListOf<GlobalSearchResult>()
        val selectedIso = selectedDate.toString()
        val formattedSelectedDay = selectedDate.format(DateTimeFormatter.ofPattern("dd/MM"))

        // 0. Hábitos do dia
        habits.filter { it.name.lowercase().contains(q) }.forEach { habit ->
            val isDoneToday = habit.completedDates.contains(selectedIso)
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Hábito ($formattedSelectedDay)",
                    title = habit.name,
                    subtitle = if (isDoneToday) "Concluído neste dia" else "Pendente neste dia",
                    badgeColor = HabitDotGreen,
                    targetDate = selectedDate,
                    targetSection = PlannerSection.HABITOS
                )
            )
        }

        // 1. Tarefas com data salvas
        prefs.all.keys.filter { it.startsWith("daily_tasks_") }.sortedDescending().forEach { key ->
            val dateStr = key.removePrefix("daily_tasks_")
            val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull()
            val formattedDay = parsedDate?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: dateStr
            loadCheckList(key, emptyList()).forEach { item ->
                if (item.text.lowercase().contains(q)) {
                    results.add(
                        GlobalSearchResult(
                            categoryLabel = "Tarefa ($formattedDay)",
                            title = item.text,
                            subtitle = if (item.isDone) "Concluída" else "Pendente",
                            badgeColor = RosePrimary,
                            targetDate = parsedDate,
                            targetSection = PlannerSection.TAREFAS
                        )
                    )
                }
            }
        }

        // 2. Tarefas sem data
        undatedTasks.filter { it.text.lowercase().contains(q) }.forEach {
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Sem data",
                    title = it.text,
                    subtitle = "Pendência geral",
                    badgeColor = RosePrimary,
                    targetSection = PlannerSection.TAREFAS
                )
            )
        }

        // 3. Diário
        moodEntries.filter {
            it.title.lowercase().contains(q) || it.note.lowercase().contains(q) || it.moodLabel.lowercase().contains(q)
        }.forEach { entry ->
            val parsedDate = runCatching { LocalDate.parse(entry.isoDate) }.getOrNull()
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Diário (${entry.displayDate})",
                    title = entry.title.ifBlank { "${entry.moodEmoji} ${entry.moodLabel}" },
                    subtitle = entry.note.take(70),
                    badgeColor = MoodDotViolet,
                    targetDate = parsedDate,
                    targetSection = PlannerSection.SENTIMENTOS
                )
            )
        }

        // 4. Notas
        notesList.filter {
            it.title.lowercase().contains(q) || it.content.lowercase().contains(q) || it.category.lowercase().contains(q)
        }.forEach { note ->
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Nota • ${note.category}",
                    title = note.title,
                    subtitle = note.content.take(70),
                    badgeColor = Color(0xFF9C8E86),
                    targetSection = PlannerSection.NOTAS
                )
            )
        }

        // 5. Compras
        shoppingList.filter { it.text.lowercase().contains(q) || it.tag.lowercase().contains(q) }.forEach { item ->
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Compras • ${item.tag}",
                    title = item.text,
                    subtitle = if (item.isDone) "No carrinho" else "Falta comprar",
                    badgeColor = Color(0xFFD1889E),
                    targetSection = PlannerSection.COMPRAS
                )
            )
        }

        // 6. Rotina da Casa & Trabalho
        homeRoutines.filter { it.text.lowercase().contains(q) }.forEach {
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Rotina da Casa",
                    title = it.text,
                    subtitle = it.tag.ifBlank { "Casa" },
                    badgeColor = GoldWarm,
                    targetSection = PlannerSection.CASA
                )
            )
        }
        workTasks.filter { it.text.lowercase().contains(q) }.forEach {
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Trabalho",
                    title = it.text,
                    subtitle = it.tag.ifBlank { "Profissional" },
                    badgeColor = SlateBlue,
                    targetSection = PlannerSection.TRABALHO
                )
            )
        }

        // 7. Medicações
        medications.filter { it.name.lowercase().contains(q) || it.dosageOrNote.lowercase().contains(q) }.forEach { med ->
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Medicação (${String.format("%02d:%02d", med.hour, med.minute)})",
                    title = med.name,
                    subtitle = med.dosageOrNote,
                    badgeColor = MedTeal,
                    targetSection = PlannerSection.LEMBRETES
                )
            )
        }

        return results.take(40)
    }

    fun rescheduleAllActiveReminders() {
        val meds = loadMedications(emptyList())
        meds.filter { it.isActive }.forEach { med ->
            ReminderScheduler.scheduleDailyMedication(
                context = context,
                id = med.id,
                title = med.name,
                notes = med.dosageOrNote,
                hour = med.hour,
                minute = med.minute
            )
        }

        val today = LocalDate.now()
        prefs.all.keys
            .filter { it.startsWith("daily_tasks_") }
            .forEach { key ->
                val datePart = key.removePrefix("daily_tasks_")
                val taskDate = runCatching { LocalDate.parse(datePart) }.getOrNull() ?: return@forEach
                if (!taskDate.isBefore(today)) {
                    val tasks = loadCheckList(key, emptyList())
                    tasks.filter { !it.isDone && it.reminderTime.contains(":") }.forEach { task ->
                        val parts = task.reminderTime.split(":")
                        val h = parts.getOrNull(0)?.toIntOrNull()
                        val m = parts.getOrNull(1)?.toIntOrNull()
                        if (h != null && m != null) {
                            ReminderScheduler.scheduleOneTimeTask(
                                context = context,
                                id = task.id,
                                title = task.text,
                                date = taskDate,
                                hour = h,
                                minute = m
                            )
                        }
                    }
                }
            }
    }

    fun exportAllToJson(): String {
        val root = JSONObject()
        root.put("app", "MeuPlanner")
        root.put("version", 3)
        root.put("exportedAt", LocalDateTime.now().toString())

        val stringsObj = JSONObject()
        val stringSetsObj = JSONObject()

        prefs.all.forEach { (key, value) ->
            when (value) {
                is String -> stringsObj.put(key, value)
                is Set<*> -> {
                    val arr = JSONArray()
                    value.forEach { item -> if (item is String) arr.put(item) }
                    stringSetsObj.put(key, arr)
                }
            }
        }

        val photosObj = JSONObject()
        val photosDir = DiaryPhotoStorage.getPhotosDir(context)
        photosDir.listFiles()?.forEach { file ->
            if (file.isFile) {
                runCatching {
                    val bytes = file.readBytes()
                    photosObj.put(file.name, Base64.encodeToString(bytes, Base64.NO_WRAP))
                }
            }
        }

        root.put("strings", stringsObj)
        root.put("stringSets", stringSetsObj)
        root.put("diaryPhotosBase64", photosObj)
        return root.toString(2)
    }

    fun importAllFromJson(rawJson: String): Boolean {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("app") != "MeuPlanner") return false

            val keepLockSetting = isBiometricLockEnabled()
            val editor = prefs.edit()
            editor.clear()
            editor.putBoolean("biometric_lock_enabled", keepLockSetting)

            val stringsObj = root.optJSONObject("strings")
            if (stringsObj != null) {
                val keys = stringsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    editor.putString(key, stringsObj.getString(key))
                }
            }

            val stringSetsObj = root.optJSONObject("stringSets")
            if (stringSetsObj != null) {
                val keys = stringSetsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val arr = stringSetsObj.getJSONArray(key)
                    val set = mutableSetOf<String>()
                    for (i in 0 until arr.length()) set.add(arr.getString(i))
                    editor.putStringSet(key, set)
                }
            }

            val photosObj = root.optJSONObject("diaryPhotosBase64")
            if (photosObj != null) {
                val photosDir = DiaryPhotoStorage.getPhotosDir(context)
                val pKeys = photosObj.keys()
                while (pKeys.hasNext()) {
                    val fileName = pKeys.next()
                    val b64 = photosObj.getString(fileName)
                    runCatching {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        File(photosDir, fileName).writeBytes(bytes)
                    }
                }
            }

            val saved = editor.commit()
            if (saved) rescheduleAllActiveReminders()
            saved
        } catch (_: Exception) {
            false
        }
    }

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
                put("reminderTime", item.reminderTime)
                put("recurrenceCode", item.recurrenceCode)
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
                    reminderTime = obj.optString("reminderTime", ""),
                    recurrenceCode = obj.optString("recurrenceCode", "")
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveMedications(list: List<MedicationReminderItem>) {
        val array = JSONArray()
        list.forEach { med ->
            val takenArr = JSONArray()
            med.takenDates.forEach { takenArr.put(it) }
            val obj = JSONObject().apply {
                put("id", med.id)
                put("name", med.name)
                put("dosageOrNote", med.dosageOrNote)
                put("hour", med.hour)
                put("minute", med.minute)
                put("isActive", med.isActive)
                put("takenDates", takenArr)
            }
            array.put(obj)
        }
        prefs.edit().putString("medication_reminders_v1", array.toString()).apply()
    }

    fun loadMedications(defaultItems: List<MedicationReminderItem>): List<MedicationReminderItem> {
        val raw = prefs.getString("medication_reminders_v1", null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                val takenJson = obj.optJSONArray("takenDates") ?: JSONArray()
                val takenState = mutableStateListOf<String>()
                for (t in 0 until takenJson.length()) takenState.add(takenJson.getString(t))
                MedicationReminderItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    name = obj.getString("name"),
                    dosageOrNote = obj.optString("dosageOrNote", ""),
                    hour = obj.getInt("hour"),
                    minute = obj.getInt("minute"),
                    isActive = obj.optBoolean("isActive", true),
                    takenDates = takenState
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun hasDailyTasksForDate(date: LocalDate): Boolean {
        val raw = prefs.getString("daily_tasks_$date", null) ?: return false
        return try {
            JSONArray(raw).length() > 0
        } catch (_: Exception) {
            false
        }
    }

    fun countTasksInMonth(yearMonth: YearMonth): Int {
        var total = 0
        for (day in 1..yearMonth.lengthOfMonth()) {
            val date = yearMonth.atDay(day)
            val raw = prefs.getString("daily_tasks_$date", null) ?: continue
            total += runCatching { JSONArray(raw).length() }.getOrDefault(0)
        }
        return total
    }

    fun saveBills(key: String, list: List<FixedBillItem>) {
        val array = JSONArray()
        list.forEach { bill ->
            val obj = JSONObject().apply {
                put("id", bill.id)
                put("title", bill.title)
                put("amount", bill.amount)
                put("dueDay", bill.dueDay)
                put("isPaid", bill.isPaid)
            }
            array.put(obj)
        }
        prefs.edit().putString(key, array.toString()).apply()
    }

    fun loadBills(key: String, defaultItems: List<FixedBillItem>): List<FixedBillItem> {
        val raw = prefs.getString(key, null) ?: return defaultItems
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                FixedBillItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    title = obj.getString("title"),
                    amount = obj.optDouble("amount", 0.0),
                    dueDay = obj.optString("dueDay", ""),
                    isPaid = obj.optBoolean("isPaid", false)
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun saveMemories(year: Int, list: List<MonthlyMemoryItem>) {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("monthValue", item.monthValue)
                put("highlight", item.highlight)
            }
            array.put(obj)
        }
        prefs.edit().putString("annual_memories_$year", array.toString()).apply()
    }

    fun loadMemories(year: Int): List<MonthlyMemoryItem> {
        val raw = prefs.getString("annual_memories_$year", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val obj = array.getJSONObject(i)
                MonthlyMemoryItem(
                    monthValue = obj.getInt("monthValue"),
                    highlight = obj.getString("highlight")
                )
            }
        } catch (_: Exception) {
            emptyList()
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
                for (d in 0 until datesJson.length()) stateDates.add(datesJson.getString(d))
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
            val spansArr = JSONArray()
            entry.spans.forEach { sp ->
                val sObj = JSONObject().apply {
                    put("start", sp.start)
                    put("end", sp.end)
                    put("bold", sp.bold)
                    put("italic", sp.italic)
                    put("underline", sp.underline)
                    put("strikethrough", sp.strikethrough)
                    if (sp.textColorArgb != null) put("textColorArgb", sp.textColorArgb)
                    if (sp.highlightColorArgb != null) put("highlightColorArgb", sp.highlightColorArgb)
                }
                spansArr.put(sObj)
            }
            val photosArr = JSONArray()
            entry.photoPaths.forEach { photosArr.put(it) }
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("isoDate", entry.isoDate)
                put("displayDate", entry.displayDate)
                put("moodEmoji", entry.moodEmoji)
                put("moodLabel", entry.moodLabel)
                put("title", entry.title)
                put("note", entry.note)
                put("spans", spansArr)
                put("photoPaths", photosArr)
                put("cardBgArgb", entry.cardBgArgb)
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
                val spansJson = obj.optJSONArray("spans") ?: JSONArray()
                val parsedSpans = List(spansJson.length()) { sIdx ->
                    val sObj = spansJson.getJSONObject(sIdx)
                    RichSpanData(
                        start = sObj.getInt("start"),
                        end = sObj.getInt("end"),
                        bold = sObj.optBoolean("bold", false),
                        italic = sObj.optBoolean("italic", false),
                        underline = sObj.optBoolean("underline", false),
                        strikethrough = sObj.optBoolean("strikethrough", false),
                        textColorArgb = if (sObj.has("textColorArgb")) sObj.getInt("textColorArgb") else null,
                        highlightColorArgb = if (sObj.has("highlightColorArgb")) sObj.getInt("highlightColorArgb") else null
                    )
                }
                val photosJson = obj.optJSONArray("photoPaths") ?: JSONArray()
                val parsedPhotos = List(photosJson.length()) { pIdx -> photosJson.getString(pIdx) }
                MoodEntry(
                    id = obj.optLong("id", System.nanoTime() + i),
                    isoDate = obj.optString("isoDate", LocalDate.now().toString()),
                    displayDate = obj.optString("displayDate", obj.optString("date", "")),
                    moodEmoji = obj.getString("moodEmoji"),
                    moodLabel = obj.getString("moodLabel"),
                    title = obj.optString("title", ""),
                    note = obj.getString("note"),
                    spans = parsedSpans,
                    photoPaths = parsedPhotos,
                    cardBgArgb = obj.optInt("cardBgArgb", 0xFFFFFFFF.toInt())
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

    fun loadPeriodDays(): Set<String> = prefs.getStringSet("menstrual_days", emptySet()) ?: emptySet()

    fun saveCycleDayLogs(logsMap: Map<String, CycleDayLog>) {
        val root = JSONObject()
        logsMap.forEach { (isoDate, log) ->
            if (log.hasAnyDetail()) {
                val pmsArr = JSONArray()
                log.pmsSymptoms.forEach { pmsArr.put(it) }
                val obj = JSONObject().apply {
                    put("isoDate", log.isoDate)
                    put("flowIntensity", log.flowIntensity)
                    put("cervicalMucus", log.cervicalMucus)
                    put("pmsSymptoms", pmsArr)
                    put("hadSex", log.hadSex)
                    if (log.usedCondom != null) put("usedCondom", log.usedCondom)
                    put("notes", log.notes)
                }
                root.put(isoDate, obj)
            }
        }
        prefs.edit().putString("menstrual_cycle_logs_v1", root.toString()).apply()
    }

    fun loadCycleDayLogs(): Map<String, CycleDayLog> {
        val raw = prefs.getString("menstrual_cycle_logs_v1", null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, CycleDayLog>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.getJSONObject(key)
                val pmsJson = obj.optJSONArray("pmsSymptoms") ?: JSONArray()
                val pmsList = List(pmsJson.length()) { idx -> pmsJson.getString(idx) }
                val condomVal = if (obj.has("usedCondom")) obj.getBoolean("usedCondom") else null
                result[key] = CycleDayLog(
                    isoDate = obj.optString("isoDate", key),
                    flowIntensity = obj.optString("flowIntensity", ""),
                    cervicalMucus = obj.optString("cervicalMucus", ""),
                    pmsSymptoms = pmsList,
                    hadSex = obj.optBoolean("hadSex", false),
                    usedCondom = condomVal,
                    notes = obj.optString("notes", "")
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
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
                                text = "Digite pelo menos 2 letras para pesquisar em todo o planner.",
                                fontSize = 13.sp,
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
                                            if (res.targetDate != null) {
                                                selectedDate = res.targetDate
                                            }
                                            if (res.targetSection != null) {
                                                activeSection = res.targetSection
                                            }
                                            viewMode = PlannerViewMode.DIARIO
                                            showSearchDialog = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(res.badgeColor.copy(alpha = 0.15f))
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
                                        color = TextDark
                                    )
                                    if (res.subtitle.isNotBlank()) {
                                        Text(
                                            text = res.subtitle,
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
        }
    }

    // ==================== DIALOG DE BACKUP & PDF ====================
    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = CardWhite,
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(RoseLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = RosePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Backup & Exportação PDF",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextDark
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Exporte um relatório PDF do mês atual para imprimir/compartilhar ou salve uma cópia completa dos seus dados.",
                        fontSize = 13.sp,
                        color = TextMuted
                    )

                    Button(
                        onClick = {
                            showBackupDialog = false
                            PlannerPdfExporter.exportAndShareMonthlyReport(
                                context = context,
                                yearMonth = YearMonth.from(selectedDate),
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
                        Text("Gerar PDF do Mês", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            showBackupDialog = false
                            val stamp = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                            exportBackupLauncher.launch("meu_planner_backup_$stamp.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RosePrimary)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Exportar Backup (JSON)", fontWeight = FontWeight.Bold)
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
                        Icon(
                            Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = RosePrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurar Backup (Importar)", fontWeight = FontWeight.Bold, color = RosePrimary)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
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
                onGoToToday = {
                    selectedDate = LocalDate.now()
                    viewMode = PlannerViewMode.DIARIO
                },
                onOpenSearch = { showSearchDialog = true },
                onOpenBackup = { showBackupDialog = true },
                isBiometricEnabled = isBiometricEnabled,
                onToggleBiometricLock = {
                    if (!isBiometricEnabled) {
                        if (!BiometricLockHelper.canAuthenticate(context)) {
                            Toast.makeText(
                                context,
                                "Cadastre uma digital ou senha de tela nas configurações do celular primeiro.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else if (activity != null) {
                            BiometricLockHelper.authenticate(
                                activity = activity,
                                title = "Ativar bloqueio do Planner",
                                subtitle = "Confirme sua biometria para proteger o aplicativo",
                                onSuccess = {
                                    storage.setBiometricLockEnabled(true)
                                    isBiometricEnabled = true
                                    Toast.makeText(context, "Bloqueio por biometria ativado!", Toast.LENGTH_SHORT).show()
                                },
                                onError = { err -> Toast.makeText(context, err, Toast.LENGTH_SHORT).show() }
                            )
                        }
                    } else {
                        if (activity != null && BiometricLockHelper.canAuthenticate(context)) {
                            BiometricLockHelper.authenticate(
                                activity = activity,
                                title = "Desativar bloqueio",
                                subtitle = "Confirme sua biometria para remover a trava",
                                onSuccess = {
                                    storage.setBiometricLockEnabled(false)
                                    isBiometricEnabled = false
                                    Toast.makeText(context, "Bloqueio desativado.", Toast.LENGTH_SHORT).show()
                                },
                                onError = {}
                            )
                        } else {
                            storage.setBiometricLockEnabled(false)
                            isBiometricEnabled = false
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            when (viewMode) {
                PlannerViewMode.ANUAL -> {
                    AnnualView(
                        selectedDate = selectedDate,
                        onYearChange = { newYear -> selectedDate = selectedDate.withYear(newYear) },
                        onMonthSelected = { month ->
                            selectedDate = selectedDate.withMonth(month.value).withDayOfMonth(1)
                            viewMode = PlannerViewMode.MENSAL
                        },
                        storage = storage,
                        periodDays = periodDays,
                        autoCycleLength = autoCycleLength,
                        isCycleCalculatedFromHistory = isCycleCalculatedFromHistory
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
                        onSaveCycleDayLog = { date, updatedLog ->
                            val iso = date.toString()
                            if (updatedLog.hasAnyDetail()) cycleDayLogs[iso] = updatedLog
                            else cycleDayLogs.remove(iso)
                            storage.saveCycleDayLogs(cycleDayLogs.toMap())
                        },
                        autoCycleLength = autoCycleLength,
                        isCycleCalculatedFromHistory = isCycleCalculatedFromHistory
                    )
                }

                PlannerViewMode.DIARIO -> {
                    DailyViewWithPager(
                        selectedDate = selectedDate,
                        onDateChange = { selectedDate = it },
                        onGoToToday = { selectedDate = LocalDate.now() },
                        activeSection = activeSection,
                        onSectionChange = { activeSection = it },
                        storage = storage,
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
    onOpenSearch: () -> Unit,
    onOpenBackup: () -> Unit,
    isBiometricEnabled: Boolean,
    onToggleBiometricLock: () -> Unit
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
                        text = if (viewMode == PlannerViewMode.ANUAL) {
                            "Planejamento ${selectedDate.year}"
                        } else {
                            "$monthName ${selectedDate.year}"
                        },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isToday || viewMode != PlannerViewMode.DIARIO) {
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(TodaySoftBg)
                                .border(1.dp, TodayAmber, RoundedCornerShape(11.dp))
                                .clickable { onGoToToday() }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Hoje",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TodayAmber
                            )
                        }
                    }

                    // Lupa de Busca Global
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(BgCream)
                            .border(1.dp, SandBeige, RoundedCornerShape(11.dp))
                            .clickable { onOpenSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = TextDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Cadeado Biométrico
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (isBiometricEnabled) RoseLight else BgCream)
                            .border(
                                1.dp,
                                if (isBiometricEnabled) RosePrimary else SandBeige,
                                RoundedCornerShape(11.dp)
                            )
                            .clickable { onToggleBiometricLock() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBiometricEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "Bloqueio",
                            tint = if (isBiometricEnabled) RosePrimary else TextMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // Backup & PDF
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(BgCream)
                            .border(1.dp, SandBeige, RoundedCornerShape(11.dp))
                            .clickable { onOpenBackup() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudSync,
                            contentDescription = "Backup e PDF",
                            tint = RosePrimary,
                            modifier = Modifier.size(18.dp)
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

        val pageDailyTasks = remember(pageDate) {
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
            onSaveDailyTasks = { storage.saveCheckList(dailyTasksKey, pageDailyTasks) },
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
                spans = diarySpans,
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
                items = workTasks,
                onListChanged = onSaveWorkTasks,
                onClearInput = { simpleInputText = "" }
            )

            PlannerSection.LEMBRETES -> medicationRemindersItems(
                context = context,
                pageDate = pageDate,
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
    spans: List<RichSpanData>,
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

// ==================== TAREFAS DO DIA COM RECORRÊNCIA + SININHO DE LEMBRETE ====================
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
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    onClearInput: () -> Unit
) {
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

    items(items, key = { it.id }) { item ->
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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    if (item.reminderTime.isNotEmpty() || recObj != TaskRecurrence.NONE) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (item.reminderTime.isNotEmpty()) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        contentDescription = "Definir lembrete",
                        tint = if (item.reminderTime.isNotEmpty()) RosePrimary else TextMuted,
                        modifier = Modifier.size(20.dp)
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// ==================== ABA LEMBRETES ====================
fun LazyListScope.medicationRemindersItems(
    context: Context,
    pageDate: LocalDate,
    medNameInput: String,
    onMedNameChange: (String) -> Unit,
    medDoseInput: String,
    onMedDoseChange: (String) -> Unit,
    medHour: Int,
    medMinute: Int,
    onTimePicked: (Int, Int) -> Unit,
    onClearInputs: () -> Unit,
    medications: MutableList<MedicationReminderItem>,
    onMedicationsChanged: () -> Unit,
    scheduledDailyTasks: List<CheckItem>,
    onClearTaskReminder: (CheckItem) -> Unit
) {
    val pageIso = pageDate.toString()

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
                    .padding(horizontal = 10.dp, vertical = 8.dp),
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
                            textDecoration = if (isTakenOnPageDate) TextDecoration.LineThrough else TextDecoration.None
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
                    modifier = Modifier.size(30.dp)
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

// ==================== CHECKLISTS SIMPLES, COMPRAS, HÁBITOS E NOTAS ====================
fun LazyListScope.simpleChecklistItems(
    placeholder: String,
    accentColor: Color,
    inputText: String,
    onInputChange: (String) -> Unit,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit,
    onClearInput: () -> Unit
) {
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

    items(items, key = { it.id }) { item ->
        Card(
            modifier = Modifier.padding(horizontal = 16.dp),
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
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(20.dp))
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
    categories: List<String>,
    onOpenNewCategoryDialog: () -> Unit,
    onDeleteCategory: (String) -> Unit,
    items: MutableList<CheckItem>,
    onListChanged: () -> Unit
) {
    val filteredItems = if (filterCategory == "Todas") items.toList()
    else items.filter { it.tag.equals(filterCategory, ignoreCase = true) }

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

    if (filteredItems.isEmpty()) {
        item(key = "shopping_empty") {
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
            modifier = Modifier.padding(horizontal = 16.dp),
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
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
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
                IconButton(onClick = {
                    items.remove(item)
                    onListChanged()
                }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover", tint = TextMuted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

enum class HabitConsistencyMode(val label: String) {
    SEMANAL("Semanal"),
    MENSAL("Mensal")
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) accentColor else BgCream)
                    .clickable { onSelectCategory(cat) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cat,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else TextDark
                )
                if (categories.size > 1 && isSelected) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Excluir categoria",
                        tint = Color.White,
                        modifier = Modifier
                            .size(13.dp)
                            .clickable { onDeleteCategory(cat) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .clickable { onOpenNewCategoryDialog() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = "+ Nova",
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
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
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
                onClick = { if (text.isNotBlank()) onConfirm(text) },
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
            .clip(RoundedCornerShape(18.dp))
            .background(accentColor.copy(alpha = 0.12f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(32.dp)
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
