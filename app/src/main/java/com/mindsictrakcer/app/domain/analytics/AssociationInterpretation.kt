package com.mindsictrakcer.app.domain.analytics

/**
 * Neutral, descriptive wording for a Pearson coefficient.
 * It describes direction only; it deliberately does not infer strength,
 * significance, causality, or a clinical meaning for the measured scale.
 */
fun describeAssociationDirection(pearson: Double?, predictor: String): String {
    require(predictor.isNotBlank())
    return when {
        pearson == null -> "Направление не оценивается: недостаточно данных или вариации."
        !pearson.isFinite() -> "Направление не оценивается: коэффициент некорректен."
        pearson == 0.0 -> "Линейное направление связи не выражено (r = 0)."
        kotlin.math.abs(pearson) < 0.005 -> "Коэффициент близок к нулю: заметное линейное направление не выражено."
        pearson > 0.0 -> "$predictor: положительное направление — более высоким значениям показателя."
        pearson < 0.0 -> "$predictor: отрицательное направление — более низким значениям показателя."
        else -> "Направление не оценивается."
    }
}

/**
 * Presentation-only interpretation for day-level music/mood associations.
 * The 0.10 boundary is a neutral display band around zero, not a significance
 * threshold or a claim about practical/clinical importance.
 */
data class AssociationPresentation(
    val headline: String,
    val explanation: String,
    val evidenceLabel: String,
    val coefficientsVisible: Boolean
)

fun presentDailyAssociation(
    pearson: Double?,
    sampleSize: Int,
    metric: String
): AssociationPresentation {
    require(metric.isNotBlank())
    if (sampleSize <= 0) {
        return AssociationPresentation(
            headline = "Нет совпавших дней",
            explanation = "За выбранный период нет календарных дней, в которых одновременно есть датированная музыкальная активность и эмоциональная оценка.",
            evidenceLabel = "Нет сопоставленных наблюдений",
            coefficientsVisible = false
        )
    }
    val evidence = when {
        sampleSize < StatisticalAnalysis.MINIMUM_ASSOCIATION_DAYS ->
            "Недостаточно наблюдений · ${sampleSize} из 8 необходимых календарных дней"
        sampleSize < 20 -> "Предварительное наблюдение · ${sampleSize} совпавших дней"
        sampleSize < 30 -> "Исследовательское наблюдение · ${sampleSize} совпавших дней"
        else -> "Нужна отдельная проверка устойчивости · ${sampleSize} совпавших дней"
    }
    if (sampleSize < StatisticalAnalysis.MINIMUM_ASSOCIATION_DAYS) {
        return AssociationPresentation(
            headline = "Недостаточно наблюдений",
            explanation = "Сейчас есть ${sampleSize} совпавших календарных дней. Для показа коэффициентов нужно не менее 8. События прослушивания не считаются отдельными независимыми днями.",
            evidenceLabel = evidence,
            coefficientsVisible = false
        )
    }
    if (pearson == null || !pearson.isFinite() || pearson !in -1.0..1.0) {
        return AssociationPresentation(
            headline = "Связь не оценивается",
            explanation = "За выбранный период один из показателей не менялся или данные некорректны.",
            evidenceLabel = evidence,
            coefficientsVisible = false
        )
    }
    val metricGenitive = when (metric.lowercase(java.util.Locale.forLanguageTag("ru"))) {
        "настроение" -> "настроения"
        "энергия" -> "энергии"
        "стресс" -> "стресса"
        else -> metric
    }
    val headline: String
    val explanation: String
    when {
        kotlin.math.abs(pearson) < 0.10 -> {
            headline = "Заметной линейной связи не видно"
            explanation = "Изменение музыкальной активности почти не совпадало с изменением оценки $metricGenitive."
        }
        pearson > 0.0 -> {
            headline = "Положительное соответствие"
            explanation = "В дни с более высокой музыкальной активностью средняя оценка $metricGenitive в этой выборке чаще была выше."
        }
        else -> {
            headline = "Обратное соответствие"
            explanation = "В дни с более высокой музыкальной активностью средняя оценка $metricGenitive в этой выборке чаще была ниже."
        }
    }
    return AssociationPresentation(
        headline = headline,
        explanation = explanation,
        evidenceLabel = evidence,
        coefficientsVisible = true
    )
}

/** Plain-language description of observed group means; it is not an inferential test. */
fun describeGroupComparison(
    meanWhenPresent: Double?,
    meanWhenAbsent: Double?,
    metric: String
): String {
    require(metric.isNotBlank())
    if (meanWhenPresent == null || meanWhenAbsent == null ||
        !meanWhenPresent.isFinite() || !meanWhenAbsent.isFinite()
    ) return "Недостаточно данных для сравнения средних оценок."
    return when {
        meanWhenPresent > meanWhenAbsent ->
            "В дни с записью исполнителя средняя оценка «${metric}» была выше."
        meanWhenPresent < meanWhenAbsent ->
            "В дни с записью исполнителя средняя оценка «${metric}» была ниже."
        else -> "Средние оценки «${metric}» в двух группах совпали."
    }
}

/** Raw-scale difference between the two observed group means (artist present minus absent). */
fun describeGroupMeanDifference(
    meanWhenPresent: Double?,
    meanWhenAbsent: Double?
): String {
    if (meanWhenPresent == null || meanWhenAbsent == null ||
        !meanWhenPresent.isFinite() || !meanWhenAbsent.isFinite()
    ) return "Разница средних не рассчитывается: недостаточно данных."
    val difference = meanWhenPresent - meanWhenAbsent
    return "Разница (с записью − без записи): ${String.format(java.util.Locale.US, "%+.1f", difference)}"
}

data class CalendarLagPresentation(
    val label: String,
    val explanation: String
)

/** Positive lag means that the music calendar date precedes the mood date. */
fun presentCalendarLag(lagDays: Int): CalendarLagPresentation {
    require(lagDays in 0..7) { "Задержка должна быть от 0 до 7 календарных дней." }
    return when (lagDays) {
        0 -> CalendarLagPresentation(
            label = "тот же календарный день",
            explanation = "Музыка и оценка относятся к одной календарной дате; порядок внутри дня неизвестен."
        )
        1 -> CalendarLagPresentation(
            label = "оценка на следующий календарный день",
            explanation = "Дата музыки — накануне даты эмоциональной оценки."
        )
        else -> CalendarLagPresentation(
            label = "оценка через $lagDays календарных дня",
            explanation = "Дата эмоциональной оценки на $lagDays календарных дня позже даты музыки."
        )
    }
}
