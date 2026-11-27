package com.example.domain.model

import com.example.domain.CycleCalculator

enum class CycleTrackingMode(
    val label: String,
    val subtitle: String,
    val safetyNote: String,
) {
    STANDARD(
        label = "Cycle & wellness",
        subtitle = "Track periods, symptoms, pain comfort, habits, and reflections.",
        safetyNote = "Personal health tracking only — not medical advice or contraception.",
    ),
    TRYING_TO_CONCEIVE(
        label = "Trying to conceive",
        subtitle = "Log BBT (°C), cervical mucus, and LH/OPK test results alongside cycle dates.",
        safetyNote = "Fertility observations are educational logs only — never rely on estimates as contraception.",
    ),
    PREGNANCY(
        label = "Pregnancy companion",
        subtitle = "Follow estimated gestational weeks, checkups, and fetal movement notes.",
        safetyNote = "Never replaces prenatal care. Contact your obstetric provider immediately for warning signs.",
    ),
    PERIMENOPAUSE(
        label = "Perimenopause",
        subtitle = "Track hot flashes, night sweats, sleep shifts, and changing cycle intervals.",
        safetyNote = "Personal symptom log to share with your clinician — does not diagnose menopause.",
    ),
}

enum class CervicalMucusType(val label: String) {
    NONE("Not recorded"),
    DRY("Dry"),
    STICKY("Sticky"),
    CREAMY("Creamy / milky"),
    WATERY("Watery"),
    EGG_WHITE("Clear / stretchy (fertile-type)"),
}

enum class LhTestResult(val label: String) {
    NOT_TESTED("Not tested"),
    NEGATIVE("Negative / faint"),
    HIGH("High (rising)"),
    PEAK("Peak / positive"),
}

enum class HealthRecordCategory(val label: String) {
    DOCTOR_VISIT("Doctor / OB-GYN visit"),
    LAB_RESULT("Lab test result"),
    ULTRASOUND("Ultrasound / scan"),
    PRESCRIPTION_NOTE("Prescription / supplement note"),
    VACCINATION("Vaccination"),
    OTHER("Other health note"),
}

data class PregnancyMilestoneInfo(
    val gestationalWeeks: Int,
    val gestationalRemainderDays: Int,
    val totalDaysPregnant: Int,
    val trimester: Int,
    val estimatedDueDateIso: String,
    val lmpDateIso: String,
    val daysRemaining: Int,
    val milestoneNote: String,
)

object PregnancyCalculator {
    const val STANDARD_GESTATION_DAYS = 280

    fun estimateDueDateFromLmp(lmpDateIso: String): String? {
        if (!CycleCalculator.isValidIsoDate(lmpDateIso)) return null
        return CycleCalculator.addDays(lmpDateIso, STANDARD_GESTATION_DAYS)
    }

    fun estimateLmpFromDueDate(dueDateIso: String): String? {
        if (!CycleCalculator.isValidIsoDate(dueDateIso)) return null
        return CycleCalculator.addDays(dueDateIso, -STANDARD_GESTATION_DAYS)
    }

    fun calculateFromDates(
        lmpDateIso: String?,
        dueDateIso: String?,
        todayIso: String = CycleCalculator.todayIsoLocal(),
    ): PregnancyMilestoneInfo? {
        val resolvedLmp = when {
            !lmpDateIso.isNullOrBlank() && CycleCalculator.isValidIsoDate(lmpDateIso) -> lmpDateIso.trim()
            !dueDateIso.isNullOrBlank() && CycleCalculator.isValidIsoDate(dueDateIso) ->
                estimateLmpFromDueDate(dueDateIso.trim())
            else -> null
        } ?: return null

        val resolvedDueDate = when {
            !dueDateIso.isNullOrBlank() && CycleCalculator.isValidIsoDate(dueDateIso) -> dueDateIso.trim()
            else -> estimateDueDateFromLmp(resolvedLmp)
        } ?: return null

        val totalDays = CycleCalculator.daysBetween(resolvedLmp, todayIso) ?: return null
        val clampedDays = totalDays.coerceIn(0, 308)
        val weeks = clampedDays / 7
        val remainderDays = clampedDays % 7
        val trimester = when {
            weeks < 13 -> 1
            weeks < 28 -> 2
            else -> 3
        }
        val daysRemaining = (CycleCalculator.daysBetween(todayIso, resolvedDueDate) ?: 0).coerceAtLeast(0)

        val milestoneNote = when {
            weeks < 8 -> "Early first trimester: folic acid/prenatal vitamin check and initial prenatal visit planning."
            weeks < 13 -> "First trimester: routine prenatal screening & hydration/rest focus."
            weeks < 20 -> "Early second trimester: anatomy scan scheduling & gentle movement."
            weeks < 28 -> "Second trimester: glucose screening window & posture/comfort check-ins."
            weeks < 37 -> "Third trimester: routine checkups, fetal movement awareness, and birth plan prep."
            else -> "Full-term window: stay close to your care team's guidance and contact them promptly if labor signs or warning symptoms start."
        }

        return PregnancyMilestoneInfo(
            gestationalWeeks = weeks,
            gestationalRemainderDays = remainderDays,
            totalDaysPregnant = clampedDays,
            trimester = trimester,
            estimatedDueDateIso = resolvedDueDate,
            lmpDateIso = resolvedLmp,
            daysRemaining = daysRemaining,
            milestoneNote = milestoneNote,
        )
    }
}

enum class EducationCategory(val label: String) {
    CYCLE_BASICS("Cycle phases"),
    PCOS_CARE("PCOS / irregular cycles"),
    FERTILITY_LITERACY("Fertility awareness"),
    PREGNANCY_SAFETY("Pregnancy & warning signs"),
    PERIMENOPAUSE("Perimenopause"),
}

data class EducationArticle(
    val id: String,
    val category: EducationCategory,
    val title: String,
    val summary: String,
    val keyPoints: List<String>,
    val whenToSeekCare: String,
    val reviewStatusTag: String = CLINICAL_REVIEW_TAG,
) {
    companion object {
        const val CLINICAL_REVIEW_TAG = "Educational only · Pending qualified clinician review"
    }
}

object EducationLibraryCatalog {
    val articles: List<EducationArticle> = listOf(
        EducationArticle(
            id = "edu_cycle_phases",
            category = EducationCategory.CYCLE_BASICS,
            title = "Understanding the four menstrual cycle phases",
            summary = "How menstrual, follicular, ovulatory, and luteal shifts commonly influence energy, sleep, and physical comfort.",
            keyPoints = listOf(
                "Cycle Day 1 is counted from the first day of menstrual bleeding (light, medium, or heavy flow), not isolated pre-period spotting.",
                "Normal adult cycle lengths commonly range from 21 to 35 days; occasional variation of a few days is normal.",
                "Phase journaling helps connect work stress, sleep changes, and nutrition with cramps or mood shifts.",
            ),
            whenToSeekCare = "Consult a healthcare provider if periods suddenly stop for 90+ days, occur more often than every 21 days, or cause pain that disrupts daily life.",
        ),
        EducationArticle(
            id = "edu_pcos_awareness",
            category = EducationCategory.PCOS_CARE,
            title = "Navigating irregular cycles and PCOS / PCOD",
            summary = "When cycle lengths vary widely, adaptive uncertainty bands and consistent symptom logs provide clearer context for clinician visits.",
            keyPoints = listOf(
                "Irregular ovulation can make calendar-based fertile predictions unreliable; CycleCare widens or withholds narrow windows when cycles vary.",
                "Tracking sleep, movement, acne/skin changes, and cycle gaps gives your doctor objective multi-month patterns.",
                "CycleCare never diagnoses PCOS/PCOD—diagnosis requires clinical evaluation, labs, or ultrasound by a qualified clinician.",
            ),
            whenToSeekCare = "See a gynecologist or physician for persistent cycles shorter than 21 days or longer than 35–45 days, heavy prolonged bleeding, or unexplained pelvic pain.",
        ),
        EducationArticle(
            id = "edu_fertility_observations",
            category = EducationCategory.FERTILITY_LITERACY,
            title = "Basal body temperature, cervical mucus, and LH tests",
            summary = "How TTC observation signals fit together—and why calendar estimates must never be used to prevent pregnancy.",
            keyPoints = listOf(
                "Basal body temperature (BBT) typically rises slightly (around 0.2–0.5°C) after ovulation has already occurred; fever or poor sleep can skew readings.",
                "Clear, stretchy (egg-white) cervical mucus and a positive LH/OPK surge often occur 1–2 days before ovulation.",
                "Safety boundary: CycleCare never identifies 'safe days' and must not be used for contraception or pregnancy prevention.",
            ),
            whenToSeekCare = "If you have been trying to conceive for 12 months (or 6 months if age 35 or older) or notice absent periods, consult a fertility or OB-GYN specialist.",
        ),
        EducationArticle(
            id = "edu_pregnancy_warning_signs",
            category = EducationCategory.PREGNANCY_SAFETY,
            title = "Prenatal wellness & urgent obstetric warning signs",
            summary = "Key milestones across trimesters and urgent symptoms that warrant immediate medical evaluation.",
            keyPoints = listOf(
                "Gestational age is commonly estimated from the first day of the last menstrual period (LMP) or an ultrasound-confirmed Estimated Due Date (EDD).",
                "Noting prenatal visits, blood pressure checks, and fetal movement patterns keeps your visit vault organized.",
                "CycleCare provides informational tracking only and does not replace scheduled antenatal appointments or clinical fetal monitoring.",
            ),
            whenToSeekCare = "Seek urgent medical care immediately for vaginal bleeding, severe abdominal pain, persistent severe headache, vision changes, sudden facial/hand swelling, fever, fluid leakage, or noticeably reduced fetal movement.",
        ),
        EducationArticle(
            id = "edu_perimenopause_shifts",
            category = EducationCategory.PERIMENOPAUSE,
            title = "Recognizing perimenopause transitions",
            summary = "Perimenopause often brings gradual shifts in cycle spacing, flow heaviness, hot flashes, night sweats, and sleep quality.",
            keyPoints = listOf(
                "Cycles may become noticeably shorter or longer, with skipped periods becoming more common over several years before menopause.",
                "Logging vasomotor symptoms (hot flashes, night sweats) alongside caffeine, sleep, and stress helps you evaluate triggers.",
                "Sudden heavy bleeding or bleeding after 12 consecutive period-free months should always be checked by a doctor.",
            ),
            whenToSeekCare = "Seek medical evaluation promptly for soaking through pads/tampons hourly for 2+ hours, bleeding between periods, or any bleeding after 12 months without a period.",
        ),
    )
}
