package com.example.plannerdigital

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.LocalDate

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
    SEMANAL("Semanal", Icons.Rounded.ViewWeek),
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
        "Organize prioridades, subtarefas, recorrências e pendências",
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
        "Receba notificações no horário e frequência personalizados",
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

enum class MedicationScheduleType(val code: String, val label: String) {
    DAILY("DAILY", "Todos os dias"),
    WEEKDAYS("WEEKDAYS", "Dias da semana"),
    INTERVAL_HOURS("INTERVAL_HOURS", "A cada X horas"),
    CYCLE_21_7("CYCLE_21_7", "Ciclo (21 dias + 7 pausa)");

    companion object {
        fun fromCode(code: String): MedicationScheduleType =
            entries.find { it.code == code } ?: DAILY
    }
}

enum class HabitConsistencyMode(val label: String) {
    SEMANAL("Semanal"),
    MENSAL("Mensal")
}

enum class ListSortOption(val label: String) {
    DEFAULT("Padrão"),
    TIME("Horário"),
    PRIORITY("Prioridade")
}

data class RecurringTaskRule(
    val id: Long = System.nanoTime(),
    val text: String,
    val recurrence: TaskRecurrence,
    val startDateIso: String,
    val isPaused: Boolean = false,
    val excludedDatesIso: List<String> = emptyList()
)

data class SubTaskItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val isDone: Boolean = false
)

data class CheckItem(
    val id: Long = System.nanoTime(),
    val text: String,
    val isDone: Boolean = false,
    val tag: String = "",
    val reminderTime: String = "",
    val recurrenceCode: String = "",
    val recurringRuleId: Long? = null,
    val priority: Int = 0, // 0 = Normal, 1 = Média, 2 = Alta
    val subtasks: List<SubTaskItem> = emptyList()
)

data class PastPendingTask(
    val sourceDate: LocalDate,
    val item: CheckItem
)

data class MedicationReminderItem(
    val id: Long = System.nanoTime(),
    val name: String,
    val dosageOrNote: String = "",
    val hour: Int,
    val minute: Int,
    val isActive: Boolean = true,
    val takenDates: MutableList<String> = mutableStateListOf(),
    val scheduleTypeCode: String = MedicationScheduleType.DAILY.code,
    val selectedDaysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7), // DayOfWeek.value (1=Seg .. 7=Dom)
    val intervalHours: Int = 8,
    val cycleActiveDays: Int = 21,
    val cyclePauseDays: Int = 7,
    val startDateIso: String = LocalDate.now().toString()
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
