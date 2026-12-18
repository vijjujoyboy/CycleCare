package com.example.domain.model

enum class CycleRegularity(val label: String) {
    REGULAR("Regular"),
    IRREGULAR("Irregular"),
    PCOS_PCOD("PCOS / PCOD"),
    NOT_SURE("I don't know"),
}

enum class SmokingStatus(val label: String) {
    UNSPECIFIED("Not set"),
    NON_SMOKER("Non-smoker"),
    SMOKER("Smoker");

    companion object {
        fun fromStored(raw: String?): SmokingStatus =
            raw?.let { token -> runCatching { valueOf(token) }.getOrNull() } ?: UNSPECIFIED
    }
}

enum class FlowIntensity(val label: String) {
    SPOTTING("Spotting"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
}

enum class AppLanguage(val code: String, val displayName: String, val isReady: Boolean) {
    ENGLISH("en", "English", true),
    TELUGU("te", "తెలుగు (Telugu)", true),
    KANNADA("kn", "ಕನ್ನಡ (Kannada)", true),
    TAMIL("ta", "தமிழ் (Tamil)", true),
    HINDI("hi", "हिन्दी (Hindi)", true),
}

enum class SymptomCategory(val label: String) {
    CRAMPS("Cramps"),
    HEADACHE("Headache"),
    BLOATING("Bloating"),
    NAUSEA("Nausea"),
    BREAST_TENDERNESS("Breast tenderness"),
    BACK_PAIN("Back pain"),
    FATIGUE("Fatigue"),
    ACNE_SKIN("Acne / skin changes"),
    DIGESTIVE("Digestive changes"),
    MOOD("Mood changes"),
    IRRITABILITY("Irritability"),
    STRESS("Stress"),
    SLEEP_QUALITY("Sleep quality"),
    ENERGY("Energy"),
    VAGINAL_OBSERVATION("Vaginal observations"),
}

enum class PainLocation(val label: String) {
    LOWER_ABDOMEN("Lower abdomen"),
    LOWER_BACK("Lower back"),
    THIGHS("Thighs"),
    PELVIC_AREA("Pelvic area"),
    MULTIPLE("Multiple locations"),
}

enum class PainType(val label: String) {
    CRAMPING("Cramping"),
    STABBING("Stabbing"),
    DULL_ACHE("Dull ache"),
    PRESSURE("Pressure"),
    OTHER("Other"),
}

enum class RemedyFeedbackOption(val label: String) {
    MUCH_BETTER("Much better"),
    A_LITTLE_BETTER("A little better"),
    NO_CHANGE("No change"),
    WORSE("Worse"),
}

enum class ReminderType(val title: String, val defaultLeadDays: Int) {
    EXPECTED_PERIOD("Expected period reminder", 2),
    CYCLE_CHECKIN("Cycle check-in", 0),
    SYMPTOM_CHECKIN("Symptom check-in", 0),
    FERTILE_WINDOW("Fertile window alert", 1),
}

enum class ProfileAvatarIcon(val label: String) {
    BLOOM("Lotus"),
    MOON("Moon"),
    HEART("Heart"),
    SUN("Sun"),
    LEAF("Leaf"),
    SPARKLE("Sparkle"),
    DROP("Dew"),
    SMILE("Smile"),
}

enum class DailyFlowLevel(val label: String, val flowIntensity: FlowIntensity?) {
    NONE("None", null),
    SPOTTING("Spotting", FlowIntensity.SPOTTING),
    LIGHT("Light", FlowIntensity.LIGHT),
    MEDIUM("Medium", FlowIntensity.MEDIUM),
    HEAVY("Heavy", FlowIntensity.HEAVY),
}

enum class DailyMoodOption(val label: String, val trendSeverity: Int) {
    CALM("Calm", 2),
    HAPPY("Happy", 2),
    SENSITIVE("Sensitive", 5),
    TIRED("Drained", 6),
    ANXIOUS("Anxious", 7),
    IRRITABLE("Irritable", 7),
    LOW("Low mood", 8),
}

enum class DailyEnergyLevel(val label: String, val score: Int) {
    DEPLETED("Depleted", 1),
    LOW("Low", 2),
    STEADY("Steady", 3),
    ENERGIZED("Energized", 4),
    VIBRANT("Vibrant", 5),
}

enum class PhysicalDiscomfortOption(
    val label: String,
    val symptomCategory: SymptomCategory,
) {
    CRAMPS("Cramps", SymptomCategory.CRAMPS),
    BACK_PAIN("Backache", SymptomCategory.BACK_PAIN),
    BLOATING("Bloating", SymptomCategory.BLOATING),
    HEADACHE("Headache", SymptomCategory.HEADACHE),
    BREAST_TENDERNESS("Breast tenderness", SymptomCategory.BREAST_TENDERNESS),
    NAUSEA("Nausea", SymptomCategory.NAUSEA),
    FATIGUE("Body fatigue", SymptomCategory.FATIGUE),
}

enum class DailyHabitCounterType(
    val label: String,
    val supportiveHint: String,
    val isSupportiveHabit: Boolean,
) {
    HERBAL_TEA("Warm herbal tea", "Warm fluids can soothe abdominal tension", true),
    BALANCED_MEAL("Iron-rich meal", "Leafy greens, lentils & nuts replenish energy", true),
    JUNK_FOOD("Junk / fried food", "Note to spot links with bloating or cramps", false),
    HIGH_SUGAR("Sugary snacks", "Note to track sugar cravings or energy dips", false),
    CAFFEINE("Caffeine / coffee", "Note to check sleep or cramp sensitivity", false),
    SMOKING("Smoking (cigarettes)", "Note to spot links with cramps, sleep, or cycle shifts", false),
}

enum class CyclePhase(
    val label: String,
    val shortDescription: String,
    val reflectionPrompts: List<String>,
) {
    MENSTRUAL(
        label = "Menstrual phase",
        shortDescription = "Bleeding days, lower energy, and physical comfort",
        reflectionPrompts = listOf(
            "What felt soothing or draining during flow today?",
            "How did sleep, rest, or workload affect your cramps and mood?",
            "What small comfort tool helped you ease through today?",
        ),
    ),
    FOLLICULAR(
        label = "Follicular phase",
        shortDescription = "Rising energy, fresh focus, and post-period reset",
        reflectionPrompts = listOf(
            "How are your energy and focus shifting after your period?",
            "What routines or movement felt energizing today?",
            "Anything on your mind that might be shaping your mood?",
        ),
    ),
    OVULATORY(
        label = "Mid-cycle / Ovulatory",
        shortDescription = "Peak social energy, warmth, and mid-cycle shifts",
        reflectionPrompts = listOf(
            "How are your social energy, confidence, or sensitivity today?",
            "Did you notice any mid-cycle physical cues or sleep changes?",
            "What external events or stress shaped how your body felt?",
        ),
    ),
    LUTEAL(
        label = "Luteal phase",
        shortDescription = "Pre-period wind-down, cravings, and emotional pacing",
        reflectionPrompts = listOf(
            "What stressors or commitments are weighing on your mood right now?",
            "How are sleep, cravings, or tension shifting ahead of your next period?",
            "What boundary or calming habit can support you over the next few days?",
        ),
    ),
    GENERAL(
        label = "General reflection",
        shortDescription = "Anytime reflection across your cycle and wellbeing",
        reflectionPrompts = listOf(
            "What context helps explain today's mood or physical symptoms?",
            "How did work stress, travel, or sleep shape how you felt today?",
            "What small win or self-care moment stood out today?",
        ),
    ),
}

enum class PhaseJournalTag(val label: String) {
    EMOTIONAL_SHIFT("Mood & emotions"),
    ENERGY_FLOW("Energy level"),
    WORK_STRESS("Work / study stress"),
    SLEEP_REST("Sleep & rest"),
    RELATIONSHIPS("Relationships"),
    NUTRITION_BODY("Food & body cues"),
    TRAVEL_ROUTINE("Routine / travel shift"),
    SELF_CARE("Self-care win"),
}

data class ComfortMeasure(
    val id: String,
    val title: String,
    val summary: String,
    val guidance: String,
    val safetyNote: String,
    val defaultDurationMinutes: Int?,
)

data class SampleCalendarMarker(
    val dayOfMonth: Int,
    val isLoggedPeriod: Boolean = false,
    val isPredictedPeriod: Boolean = false,
    val hasSymptom: Boolean = false,
    val isEstimatedFertile: Boolean = false,
    val noteSummary: String? = null,
)

data class SampleCycleBar(
    val label: String,
    val days: Int,
)

data class SampleRemedySummary(
    val dateLabel: String,
    val remedyTitle: String,
    val painBefore: Int,
    val painAfter: Int,
    val feedback: RemedyFeedbackOption,
)

object SamplePreviewData {
    const val IS_SAMPLE_PREVIEW = true
    const val PREVIEW_MONTH_TITLE = "November 2026"
    const val PREVIEW_CYCLE_DAY = 12
    const val PREVIEW_DAYS_TO_NEXT_PERIOD = 16
    const val PREVIEW_FERTILE_RANGE = "Nov 22 – Nov 26 (uncertain)"
    const val PREVIEW_AVG_CYCLE_DAYS = 28
    const val PREVIEW_AVG_PERIOD_DAYS = 5
    const val PREVIEW_CYCLE_VARIABILITY = "27 – 30 days"
    const val PREVIEW_VALID_CYCLES = 3

    val comfortMeasures: List<ComfortMeasure> = listOf(
        ComfortMeasure(
            id = "heat_therapy",
            title = "Heat therapy",
            summary = "Warm pack or heating pad over lower abdomen or back for 15–20 minutes.",
            guidance = "Place a soft cloth barrier between the warm pack and your skin. Test temperature first and relax in a comfortable position.",
            safetyNote = "Avoid burns. Do not sleep with an unsafe or unguarded heating device.",
            defaultDurationMinutes = 15,
        ),
        ComfortMeasure(
            id = "gentle_movement",
            title = "Gentle movement",
            summary = "Slow, comfortable walking or light pelvic/lower-back stretching.",
            guidance = "Try slow knee-to-chest stretches, child's pose, or a relaxed 10-minute walk while breathing steadily.",
            safetyNote = "Stop immediately if pain sharpens or symptoms worsen.",
            defaultDurationMinutes = 10,
        ),
        ComfortMeasure(
            id = "relaxation",
            title = "Relaxation & breathing",
            summary = "Simple paced breathing to ease tension around discomfort.",
            guidance = "Inhale gently for 4 seconds, pause for 2 seconds, and exhale slowly for 6 seconds.",
            safetyNote = "Stop if you feel lightheaded and breathe naturally.",
            defaultDurationMinutes = 5,
        ),
        ComfortMeasure(
            id = "hydration",
            title = "Warm hydration",
            summary = "Sipping warm water or caffeine-free herbal infusions for general comfort.",
            guidance = "Keep water nearby throughout the day to stay comfortably hydrated.",
            safetyNote = "General comfort support only, not a medical treatment.",
            defaultDurationMinutes = null,
        ),
        ComfortMeasure(
            id = "gentle_massage",
            title = "Gentle massage",
            summary = "Light circular strokes on the lower abdomen or lower back.",
            guidance = "Use slow, gentle circular pressure only if touch feels soothing.",
            safetyNote = "Only if comfortable; stop if tenderness or pain increases.",
            defaultDurationMinutes = 10,
        ),
        ComfortMeasure(
            id = "ginger_info",
            title = "Ginger comfort note (educational)",
            summary = "Some people sip warm ginger tea for menstrual comfort.",
            guidance = "Evidence is limited and ginger may not suit everyone, especially with sensitive digestion or certain medications.",
            safetyNote = "Optional educational note only—not medical or dosage advice.",
            defaultDurationMinutes = null,
        ),
    )

    // November 2026 starts on Sunday (Nov 1). Monday-first calendar.
    val novemberMarkers: Map<Int, SampleCalendarMarker> = mapOf(
        10 to SampleCalendarMarker(10, isLoggedPeriod = true, hasSymptom = true, noteSummary = "Sample: Period day 1 (medium flow), mild cramps"),
        11 to SampleCalendarMarker(11, isLoggedPeriod = true, noteSummary = "Sample: Period day 2 (medium flow)"),
        12 to SampleCalendarMarker(12, isLoggedPeriod = true, hasSymptom = true, noteSummary = "Sample: Period day 3 (light flow), fatigue"),
        13 to SampleCalendarMarker(13, isLoggedPeriod = true, noteSummary = "Sample: Period day 4 (light flow)"),
        14 to SampleCalendarMarker(14, isLoggedPeriod = true, noteSummary = "Sample: Period day 5 (spotting)"),
        18 to SampleCalendarMarker(18, hasSymptom = true, noteSummary = "Sample: Headache recorded"),
        22 to SampleCalendarMarker(22, isEstimatedFertile = true, noteSummary = "Sample: Estimated fertile window (uncertain)"),
        23 to SampleCalendarMarker(23, isEstimatedFertile = true, noteSummary = "Sample: Estimated fertile window (uncertain)"),
        24 to SampleCalendarMarker(24, isEstimatedFertile = true, noteSummary = "Sample: Estimated fertile window (uncertain)"),
        25 to SampleCalendarMarker(25, isEstimatedFertile = true, noteSummary = "Sample: Estimated fertile window (uncertain)"),
        26 to SampleCalendarMarker(26, isEstimatedFertile = true, noteSummary = "Sample: Estimated fertile window (uncertain)"),
    )

    val recentCycles: List<SampleCycleBar> = listOf(
        SampleCycleBar("Aug – Sep", 29),
        SampleCycleBar("Sep – Oct", 27),
        SampleCycleBar("Oct – Nov", 28),
    )

    val recentSymptomSummaries: List<String> = listOf(
        "Nov 18 · Headache (intensity 4/10) — sample preview",
        "Nov 12 · Fatigue, cramps (intensity 5/10) — sample preview",
        "Nov 10 · Lower abdomen cramps — sample preview",
    )

    val recentRemedySummaries: List<SampleRemedySummary> = listOf(
        SampleRemedySummary(
            dateLabel = "Nov 10",
            remedyTitle = "Heat therapy (15 min)",
            painBefore = 6,
            painAfter = 3,
            feedback = RemedyFeedbackOption.A_LITTLE_BETTER,
        ),
    )
}
