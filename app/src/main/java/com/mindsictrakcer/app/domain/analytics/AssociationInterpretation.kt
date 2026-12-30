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
        pearson > 0.0 -> "$predictor наблюдается вместе с более высоким значением показателя."
        pearson < 0.0 -> "$predictor наблюдается вместе с более низким значением показателя."
        else -> "Линейное направление связи не выражено (r = 0)."
    }
}
