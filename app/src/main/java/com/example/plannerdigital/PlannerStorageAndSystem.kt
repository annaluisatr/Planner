package com.example.plannerdigital

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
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
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

// ==================== HELPERS DE AGENDAMENTO DE MEDICAÇÃO ====================
fun isMedicationScheduledForDate(med: MedicationReminderItem, targetDate: LocalDate): Boolean {
    val startDate = runCatching { LocalDate.parse(med.startDateIso) }.getOrNull() ?: LocalDate.now()
    if (targetDate.isBefore(startDate)) return false

    return when (MedicationScheduleType.fromCode(med.scheduleTypeCode)) {
        MedicationScheduleType.DAILY,
        MedicationScheduleType.INTERVAL_HOURS -> true

        MedicationScheduleType.WEEKDAYS -> {
            val days = med.selectedDaysOfWeek.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
            days.contains(targetDate.dayOfWeek.value)
        }

        MedicationScheduleType.CYCLE_21_7 -> {
            val active = med.cycleActiveDays.coerceAtLeast(1)
            val pause = med.cyclePauseDays.coerceAtLeast(0)
            val totalCycle = active + pause
            val diffDays = ChronoUnit.DAYS.between(startDate, targetDate).toInt()
            val posInCycle = Math.floorMod(diffDays, totalCycle)
            posInCycle < active
        }
    }
}

fun getMedicationDailyDoseTimes(med: MedicationReminderItem): List<String> {
    val type = MedicationScheduleType.fromCode(med.scheduleTypeCode)
    val safeHour = med.hour.coerceIn(0, 23)
    val safeMin = med.minute.coerceIn(0, 59)
    if (type != MedicationScheduleType.INTERVAL_HOURS) {
        return listOf(String.format(Locale.US, "%02d:%02d", safeHour, safeMin))
    }
    val step = med.intervalHours.coerceIn(1, 24)
    val startTotalMin = safeHour * 60 + safeMin
    val times = mutableListOf<String>()
    var curMin = startTotalMin
    var safety = 0
    while (safety < 24) {
        val h = (curMin / 60) % 24
        val m = curMin % 60
        val label = String.format(Locale.US, "%02d:%02d", h, m)
        if (times.contains(label)) break
        times.add(label)
        curMin += step * 60
        safety++
    }
    return times.sorted()
}

fun getMedicationDoseKey(dateIso: String, timeStr: String): String = "${dateIso}_$timeStr"

fun isMedicationFullyTakenOnDate(med: MedicationReminderItem, dateIso: String): Boolean {
    val times = getMedicationDailyDoseTimes(med)
    if (times.size <= 1) {
        val singleKey = getMedicationDoseKey(dateIso, times.firstOrNull() ?: "")
        return med.takenDates.contains(dateIso) || med.takenDates.contains(singleKey)
    }
    return times.all { t -> med.takenDates.contains(getMedicationDoseKey(dateIso, t)) }
}

fun formatMedicationScheduleSummary(med: MedicationReminderItem): String {
    return when (MedicationScheduleType.fromCode(med.scheduleTypeCode)) {
        MedicationScheduleType.DAILY -> "Todos os dias"
        MedicationScheduleType.WEEKDAYS -> {
            val labels = mapOf(
                1 to "Seg", 2 to "Ter", 3 to "Qua", 4 to "Qui",
                5 to "Sex", 6 to "Sáb", 7 to "Dom"
            )
            val sorted = med.selectedDaysOfWeek.distinct().sorted()
            if (sorted.size == 7) "Todos os dias"
            else if (sorted.isEmpty()) "Dias selecionados"
            else sorted.mapNotNull { labels[it] }.joinToString(", ")
        }
        MedicationScheduleType.INTERVAL_HOURS -> "A cada ${med.intervalHours.coerceIn(1, 24)}h"
        MedicationScheduleType.CYCLE_21_7 -> "Ciclo ${med.cycleActiveDays}d + ${med.cyclePauseDays}d pausa"
    }
}

fun formatMedicationDailyTimes(med: MedicationReminderItem): String {
    return getMedicationDailyDoseTimes(med).joinToString(" • ")
}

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

        val reqCode = reminderId.hashCode()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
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
            NotificationManagerCompat.from(context).notify(reqCode, notification)
        }

        if (isMedication) {
            val storage = PlannerStorage(context)
            val med = storage.loadMedications(emptyList()).find { it.id == reminderId }
            if (med != null && med.isActive) {
                ReminderScheduler.scheduleMedication(context = context, med = med, forceNextOccurrence = true)
            }
        }
    }
}

object ReminderScheduler {
    fun computeNextTrigger(
        med: MedicationReminderItem,
        now: LocalDateTime = LocalDateTime.now(),
        forceNext: Boolean = false
    ): LocalDateTime? {
        val type = MedicationScheduleType.fromCode(med.scheduleTypeCode)
        val threshold = if (forceNext) now.plusSeconds(65) else now

        if (type == MedicationScheduleType.INTERVAL_HOURS) {
            val dailyTimes = getMedicationDailyDoseTimes(med).mapNotNull {
                runCatching { LocalTime.parse(it) }.getOrNull()
            }.sorted()
            if (dailyTimes.isEmpty()) return null

            for (offset in 0..7) {
                val d = now.toLocalDate().plusDays(offset.toLong())
                if (isMedicationScheduledForDate(med, d)) {
                    for (t in dailyTimes) {
                        val candidate = LocalDateTime.of(d, t)
                        if (candidate.isAfter(threshold)) {
                            return candidate
                        }
                    }
                }
            }
            return null
        }

        val safeHour = med.hour.coerceIn(0, 23)
        val safeMinute = med.minute.coerceIn(0, 59)
        for (offset in 0..60) {
            val d = now.toLocalDate().plusDays(offset.toLong())
            if (isMedicationScheduledForDate(med, d)) {
                val candidate = LocalDateTime.of(d, LocalTime.of(safeHour, safeMinute))
                if (candidate.isAfter(threshold)) {
                    return candidate
                }
            }
        }
        return null
    }

    fun scheduleMedication(
        context: Context,
        med: MedicationReminderItem,
        forceNextOccurrence: Boolean = false
    ) {
        if (!med.isActive) {
            cancelReminder(context, med.id)
            return
        }
        val triggerTime = computeNextTrigger(med, LocalDateTime.now(), forceNextOccurrence) ?: return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMillis = triggerTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val timeFormatted = String.format(Locale.US, "%02d:%02d", triggerTime.hour, triggerTime.minute)
        val scheduleLabel = formatMedicationScheduleSummary(med)
        val msg = if (med.dosageOrNote.isNotBlank()) {
            "${med.dosageOrNote} • $scheduleLabel ($timeFormatted)"
        } else {
            "Horário programado ($timeFormatted) • $scheduleLabel"
        }

        val intent = Intent(context, PlannerReminderReceiver::class.java).apply {
            putExtra("title", med.name)
            putExtra("message", msg)
            putExtra("isMedication", true)
            putExtra("reminderId", med.id)
            putExtra("hour", triggerTime.hour)
            putExtra("minute", triggerTime.minute)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            med.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactSafe(alarmManager, triggerMillis, pendingIntent)
    }

    fun scheduleDailyMedication(
        context: Context,
        id: Long,
        title: String,
        notes: String,
        hour: Int,
        minute: Int,
        forceTomorrow: Boolean = false
    ) {
        val tempMed = MedicationReminderItem(
            id = id,
            name = title,
            dosageOrNote = notes,
            hour = hour,
            minute = minute,
            isActive = true
        )
        scheduleMedication(context, tempMed, forceTomorrow)
    }

    fun scheduleOneTimeTask(
        context: Context,
        id: Long,
        title: String,
        date: LocalDate,
        hour: Int,
        minute: Int
    ) {
        val triggerDateTime = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!triggerDateTime.isAfter(LocalDateTime.now())) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerMillis = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val intent = Intent(context, PlannerReminderReceiver::class.java).apply {
            putExtra("title", title)
            putExtra("message", "Lembrete agendado para ${String.format(Locale.US, "%02d:%02d", hour, minute)}")
            putExtra("isMedication", false)
            putExtra("reminderId", id)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        scheduleExactSafe(alarmManager, triggerMillis, pendingIntent)
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun cancelReminder(context: Context, id: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, PlannerReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id.hashCode(),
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

// ==================== GERADOR DE PDF NATIVO ====================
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
        val pdf = PdfDocument()
        try {
            val localePt = Locale("pt", "BR")
            val monthName = yearMonth.month.getDisplayName(TextStyle.FULL, localePt)
                .replaceFirstChar { it.uppercase() }
            val monthPrefix = yearMonth.toString()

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

            ensureSpace(40f)
            val monthPeriodCount = periodDays.count { it.startsWith(monthPrefix) }
            val monthLogs = cycleDayLogs.values.filter { it.isoDate.startsWith(monthPrefix) && it.hasAnyDetail() }
            canvas.drawText("4. Saúde & Ciclo Menstrual (Média: $autoCycleLength dias)", 40f, y, sectionPaint)
            y += 18f
            canvas.drawText("• Dias de menstruação marcados no mês: $monthPeriodCount", 48f, y, bodyPaint)
            y += 16f
            monthLogs.sortedBy { it.isoDate }.forEach { log ->
                ensureSpace(18f)
                val dayStr = runCatching {
                    LocalDate.parse(log.isoDate).format(DateTimeFormatter.ofPattern("dd/MM"))
                }.getOrDefault(log.isoDate)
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

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("MeuPlanner_${yearMonth}.pdf", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Compartilhar ou Salvar PDF").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is FragmentActivity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Erro ao gerar PDF: ${e.localizedMessage ?: "tente novamente"}",
                Toast.LENGTH_LONG
            ).show()
        } finally {
            runCatching { pdf.close() }
        }
    }
}

// ==================== HELPERS DE TEXTO RICO, FOTOS & CICLO ====================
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

fun trimTextAndSpans(rawText: String, rawSpans: List<RichSpanData>): Pair<String, List<RichSpanData>> {
    val leadingSpaces = rawText.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) rawText.length else it }
    val trimmed = rawText.trim()
    val adjusted = rawSpans.mapNotNull { sp ->
        val s = (sp.start - leadingSpaces).coerceIn(0, trimmed.length)
        val e = (sp.end - leadingSpaces).coerceIn(s, trimmed.length)
        if (s < e) sp.copy(start = s, end = e) else null
    }
    return trimmed to adjusted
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

    fun loadBitmap(context: Context, fileName: String, maxReqSize: Int = 512): Bitmap? {
        return try {
            val file = File(getPhotosDir(context), fileName)
            if (!file.exists()) return null
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxReqSize || boundsOpts.outHeight / sampleSize > maxReqSize) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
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
    if (sortedDates.size < 2) return fallbackLength to false

    val cycleStarts = sortedDates.filter { d -> !sortedDates.contains(d.minusDays(1)) }
    if (cycleStarts.size < 2) return fallbackLength to false

    val intervals = cycleStarts
        .zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }
        .filter { it in 20..45 }

    return if (intervals.isNotEmpty()) {
        intervals.average().toInt().coerceIn(21, 40) to true
    } else {
        fallbackLength to false
    }
}

fun calculateCycleDayForDate(
    targetDate: LocalDate,
    periodDays: List<String>,
    cycleLength: Int
): Int? {
    val sortedDates = periodDays
        .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
        .distinct()
        .sorted()
    if (sortedDates.isEmpty()) return null

    val cycleStarts = sortedDates.filter { d -> !sortedDates.contains(d.minusDays(1)) }
    val lastStartBeforeOrOn = cycleStarts.lastOrNull { !it.isAfter(targetDate) } ?: return null
    val diff = ChronoUnit.DAYS.between(lastStartBeforeOrOn, targetDate).toInt() + 1
    return if (diff in 1..(cycleLength + 14)) diff else null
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
            val exclArr = JSONArray()
            r.excludedDatesIso.forEach { exclArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("text", r.text)
                    put("recurrence", r.recurrence.code)
                    put("startDateIso", r.startDateIso)
                    put("isPaused", r.isPaused)
                    put("excludedDatesIso", exclArr)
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
                val exclJson = obj.optJSONArray("excludedDatesIso") ?: JSONArray()
                val excluded = List(exclJson.length()) { idx -> exclJson.getString(idx) }
                RecurringTaskRule(
                    id = obj.optLong("id", System.nanoTime() + i),
                    text = obj.getString("text"),
                    recurrence = TaskRecurrence.fromCode(obj.optString("recurrence", "")),
                    startDateIso = obj.optString("startDateIso", LocalDate.now().toString()),
                    isPaused = obj.optBoolean("isPaused", false),
                    excludedDatesIso = excluded
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun excludeDateFromRecurringRule(ruleId: Long, date: LocalDate) {
        val iso = date.toString()
        val updated = loadRecurringRules().map { rule ->
            if (rule.id == ruleId && !rule.excludedDatesIso.contains(iso)) {
                rule.copy(excludedDatesIso = rule.excludedDatesIso + iso)
            } else {
                rule
            }
        }
        saveRecurringRules(updated)
    }

        fun deleteDailyTaskWithRecurrence(task: CheckItem, date: LocalDate) {
        val key = "daily_tasks_$date"
        val current = loadCheckList(key, emptyList()).toMutableList()
        current.removeAll { it.id == task.id }
        saveCheckList(key, current)
        ReminderScheduler.cancelReminder(context, task.id)

        if (task.recurringRuleId != null) {
            excludeDateFromRecurringRule(task.recurringRuleId, date)
        }
    }


    private fun ruleAppliesToDate(rule: RecurringTaskRule, date: LocalDate): Boolean {
        if (rule.isPaused) return false
        if (rule.excludedDatesIso.contains(date.toString())) return false
        val startDate = runCatching { LocalDate.parse(rule.startDateIso) }.getOrNull() ?: return false
        if (date.isBefore(startDate)) return false
        return when (rule.recurrence) {
            TaskRecurrence.NONE -> false
            TaskRecurrence.DAILY -> true
            TaskRecurrence.WEEKDAYS -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
            TaskRecurrence.WEEKLY -> date.dayOfWeek == startDate.dayOfWeek
            TaskRecurrence.MONTHLY -> date.dayOfMonth == startDate.dayOfMonth
        }
    }

    fun previewTasksForDate(date: LocalDate, defaultToday: List<CheckItem> = emptyList()): List<CheckItem> {
        val key = "daily_tasks_$date"
        val existing = loadCheckList(key, defaultToday).toMutableList()
        val rules = loadRecurringRules()

        rules.forEachIndexed { idx, rule ->
            if (ruleAppliesToDate(rule, date)) {
                val alreadyExists = existing.any {
                    (it.recurringRuleId != null && it.recurringRuleId == rule.id) ||
                        (it.recurringRuleId == null && it.text.equals(rule.text, ignoreCase = true))
                }
                if (!alreadyExists) {
                    val deterministicId = (rule.id * 31L) + date.toEpochDay() + idx
                    existing.add(
                        CheckItem(
                            id = deterministicId,
                            text = rule.text,
                            recurrenceCode = rule.recurrence.code,
                            recurringRuleId = rule.id
                        )
                    )
                }
            }
        }
        return existing
    }

    fun getTasksForDateWithRecurrence(date: LocalDate, defaultToday: List<CheckItem>): List<CheckItem> {
        val key = "daily_tasks_$date"
        val hadSavedKey = prefs.contains(key)
        val existing = loadCheckList(key, defaultToday).toMutableList()
        val rules = loadRecurringRules()
        var modified = !hadSavedKey && existing.isNotEmpty()

        rules.forEachIndexed { idx, rule ->
            if (ruleAppliesToDate(rule, date)) {
                val alreadyExists = existing.any {
                    (it.recurringRuleId != null && it.recurringRuleId == rule.id) ||
                        (it.recurringRuleId == null && it.text.equals(rule.text, ignoreCase = true))
                }
                if (!alreadyExists) {
                    val deterministicId = (rule.id * 31L) + date.toEpochDay() + idx
                    existing.add(
                        CheckItem(
                            id = deterministicId,
                            text = rule.text,
                            recurrenceCode = rule.recurrence.code,
                            recurringRuleId = rule.id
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

    fun moveTaskBetweenDates(task: CheckItem, sourceDate: LocalDate, targetDate: LocalDate) {
        if (sourceDate == targetDate) return
        val srcKey = "daily_tasks_$sourceDate"
        val dstKey = "daily_tasks_$targetDate"

        val srcList = loadCheckList(srcKey, emptyList()).toMutableList()
        srcList.removeAll { it.id == task.id || (task.recurringRuleId != null && it.recurringRuleId == task.recurringRuleId) }
        saveCheckList(srcKey, srcList)

        if (task.recurringRuleId != null) {
            excludeDateFromRecurringRule(task.recurringRuleId, sourceDate)
        }

        val dstList = loadCheckList(dstKey, emptyList()).toMutableList()
        val movedTask = task.copy(
            id = System.nanoTime(),
            recurrenceCode = "",
            recurringRuleId = null
        )
        dstList.add(movedTask)
        saveCheckList(dstKey, dstList)

        ReminderScheduler.cancelReminder(context, task.id)
        if (!movedTask.isDone && movedTask.reminderTime.contains(":")) {
            val parts = movedTask.reminderTime.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()
            val m = parts.getOrNull(1)?.toIntOrNull()
            if (h != null && m != null) {
                ReminderScheduler.scheduleOneTimeTask(
                    context = context,
                    id = movedTask.id,
                    title = movedTask.text,
                    date = targetDate,
                    hour = h,
                    minute = m
                )
            }
        }
    }

    fun getPastPendingTasks(beforeDate: LocalDate, lookbackDays: Long = 30): List<PastPendingTask> {
        val startLimit = beforeDate.minusDays(lookbackDays)
        val result = mutableListOf<PastPendingTask>()

        prefs.all.keys
            .filter { it.startsWith("daily_tasks_") }
            .forEach { key ->
                val datePart = key.removePrefix("daily_tasks_")
                val d = runCatching { LocalDate.parse(datePart) }.getOrNull() ?: return@forEach
                if (d.isBefore(beforeDate) && !d.isBefore(startLimit)) {
                    val tasks = loadCheckList(key, emptyList())
                    tasks.filter { !it.isDone && it.recurrenceCode.isEmpty() }.forEach { pending ->
                        result.add(PastPendingTask(sourceDate = d, item = pending))
                    }
                }
            }

        return result.sortedByDescending { it.sourceDate }
    }

    fun migratePendingTasksToDate(tasksToMove: List<PastPendingTask>, targetDate: LocalDate): Int {
        if (tasksToMove.isEmpty()) return 0
        val targetKey = "daily_tasks_$targetDate"
        val targetList = loadCheckList(targetKey, emptyList()).toMutableList()
        var movedCount = 0
        val baseNano = System.nanoTime()

        val bySource = tasksToMove.groupBy { it.sourceDate }
        bySource.forEach { (srcDate, entries) ->
            val srcKey = "daily_tasks_$srcDate"
            val srcList = loadCheckList(srcKey, emptyList()).toMutableList()
            entries.forEach { entry ->
                srcList.removeAll { it.id == entry.item.id }
                ReminderScheduler.cancelReminder(context, entry.item.id)
                if (targetList.none { it.text.equals(entry.item.text, ignoreCase = true) && !it.isDone }) {
                    targetList.add(0, entry.item.copy(id = baseNano + movedCount + 1L, reminderTime = ""))
                    movedCount++
                }
            }
            saveCheckList(srcKey, srcList)
        }

        saveCheckList(targetKey, targetList)
        return movedCount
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

        val allTaskKeys = prefs.all.keys.filter { it.startsWith("daily_tasks_") }.sortedDescending()
        allTaskKeys.forEach { key ->
            val dateStr = key.removePrefix("daily_tasks_")
            val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull()
            val formattedDay = parsedDate?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: dateStr
            loadCheckList(key, emptyList()).forEach { item ->
                val subMatch = item.subtasks.any { it.text.lowercase().contains(q) }
                if (item.text.lowercase().contains(q) || subMatch) {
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

        undatedTasks.filter {
            it.text.lowercase().contains(q) || it.subtasks.any { s -> s.text.lowercase().contains(q) }
        }.forEach {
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

        homeRoutines.filter {
            it.text.lowercase().contains(q) || it.subtasks.any { s -> s.text.lowercase().contains(q) }
        }.forEach {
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
        workTasks.filter {
            it.text.lowercase().contains(q) || it.subtasks.any { s -> s.text.lowercase().contains(q) }
        }.forEach {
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

        medications.filter { it.name.lowercase().contains(q) || it.dosageOrNote.lowercase().contains(q) }.forEach { med ->
            results.add(
                GlobalSearchResult(
                    categoryLabel = "Medicação (${formatMedicationDailyTimes(med)})",
                    title = med.name,
                    subtitle = "${formatMedicationScheduleSummary(med)} ${med.dosageOrNote}".trim(),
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
            ReminderScheduler.scheduleMedication(
                context = context,
                med = med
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
        root.put("version", 5)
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
        val maxSinglePhotoBytes = 1_500_000L
        photosDir.listFiles()?.forEach { file ->
            if (file.isFile && file.length() <= maxSinglePhotoBytes) {
                runCatching {
                    val bytes = file.readBytes()
                    photosObj.put(file.name, Base64.encodeToString(bytes, Base64.NO_WRAP))
                }
            }
        }

        root.put("strings", stringsObj)
        root.put("stringSets", stringSetsObj)
        root.put("diaryPhotosBase64", photosObj)
        return root.toString()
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

            val photosDir = DiaryPhotoStorage.getPhotosDir(context)
            photosDir.listFiles()?.forEach { oldFile -> runCatching { oldFile.delete() } }

            val photosObj = root.optJSONObject("diaryPhotosBase64")
            if (photosObj != null) {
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
            val subArr = JSONArray()
            item.subtasks.forEach { sub ->
                subArr.put(
                    JSONObject().apply {
                        put("id", sub.id)
                        put("text", sub.text)
                        put("isDone", sub.isDone)
                    }
                )
            }
            val obj = JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("isDone", item.isDone)
                put("tag", item.tag)
                put("reminderTime", item.reminderTime)
                put("recurrenceCode", item.recurrenceCode)
                if (item.recurringRuleId != null) put("recurringRuleId", item.recurringRuleId)
                put("priority", item.priority)
                put("subtasks", subArr)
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
                val subJson = obj.optJSONArray("subtasks") ?: JSONArray()
                val parsedSubs = List(subJson.length()) { sIdx ->
                    val sObj = subJson.getJSONObject(sIdx)
                    SubTaskItem(
                        id = sObj.optLong("id", System.nanoTime() + sIdx),
                        text = sObj.getString("text"),
                        isDone = sObj.optBoolean("isDone", false)
                    )
                }
                val ruleId = if (obj.has("recurringRuleId")) obj.optLong("recurringRuleId") else null
                CheckItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    text = obj.getString("text"),
                    isDone = obj.optBoolean("isDone", false),
                    tag = obj.optString("tag", ""),
                    reminderTime = obj.optString("reminderTime", ""),
                    recurrenceCode = obj.optString("recurrenceCode", ""),
                    recurringRuleId = ruleId,
                    priority = obj.optInt("priority", 0),
                    subtasks = parsedSubs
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
            val daysArr = JSONArray()
            med.selectedDaysOfWeek.forEach { daysArr.put(it) }
            val obj = JSONObject().apply {
                put("id", med.id)
                put("name", med.name)
                put("dosageOrNote", med.dosageOrNote)
                put("hour", med.hour)
                put("minute", med.minute)
                put("isActive", med.isActive)
                put("takenDates", takenArr)
                put("scheduleTypeCode", med.scheduleTypeCode)
                put("selectedDaysOfWeek", daysArr)
                put("intervalHours", med.intervalHours)
                put("cycleActiveDays", med.cycleActiveDays)
                put("cyclePauseDays", med.cyclePauseDays)
                put("startDateIso", med.startDateIso)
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

                val daysJson = obj.optJSONArray("selectedDaysOfWeek")
                val parsedDays = if (daysJson != null) {
                    List(daysJson.length()) { d -> daysJson.getInt(d) }
                } else {
                    listOf(1, 2, 3, 4, 5, 6, 7)
                }

                MedicationReminderItem(
                    id = obj.optLong("id", System.nanoTime() + i),
                    name = obj.getString("name"),
                    dosageOrNote = obj.optString("dosageOrNote", ""),
                    hour = obj.getInt("hour").coerceIn(0, 23),
                    minute = obj.getInt("minute").coerceIn(0, 59),
                    isActive = obj.optBoolean("isActive", true),
                    takenDates = takenState,
                    scheduleTypeCode = obj.optString("scheduleTypeCode", MedicationScheduleType.DAILY.code),
                    selectedDaysOfWeek = parsedDays,
                    intervalHours = obj.optInt("intervalHours", 8).coerceIn(1, 24),
                    cycleActiveDays = obj.optInt("cycleActiveDays", 21).coerceAtLeast(1),
                    cyclePauseDays = obj.optInt("cyclePauseDays", 7).coerceAtLeast(0),
                    startDateIso = obj.optString("startDateIso", LocalDate.now().toString())
                )
            }
        } catch (_: Exception) {
            defaultItems
        }
    }

    fun hasDailyTasksForDate(date: LocalDate): Boolean {
        return previewTasksForDate(date).isNotEmpty()
    }

    fun countTasksInMonth(yearMonth: YearMonth): Int {
        var total = 0
        for (day in 1..yearMonth.lengthOfMonth()) {
            val date = yearMonth.atDay(day)
            total += previewTasksForDate(date).size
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
                        textColorArgb = if (sObj.has("textColorArgb")) sObj.optLong("textColorArgb").toInt() else null,
                        highlightColorArgb = if (sObj.has("highlightColorArgb")) sObj.optLong("highlightColorArgb").toInt() else null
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
                    cardBgArgb = obj.optLong("cardBgArgb", 0xFFFFFFFFL).toInt()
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
