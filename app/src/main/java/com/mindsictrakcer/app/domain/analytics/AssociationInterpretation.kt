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
