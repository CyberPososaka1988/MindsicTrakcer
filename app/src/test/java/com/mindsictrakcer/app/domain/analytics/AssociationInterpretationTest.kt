package com.mindsictrakcer.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Test

class AssociationInterpretationTest {
    @Test
    fun describesPositiveDirectionWithoutClaimingCausalityOrStrength() {
        assertEquals(
            "Большее число музыкальных событий: положительное направление — более высоким значениям показателя.",
            describeAssociationDirection(0.42, "Большее число музыкальных событий")
        )
    }

    @Test
    fun describesNegativeDirectionNeutrally() {
        assertEquals(
            "Дни с записью исполнителя: отрицательное направление — более низким значениям показателя.",
            describeAssociationDirection(-0.2, "Дни с записью исполнителя")
        )
    }

    @Test
    fun reportsExactZeroAsNoLinearDirection() {
        assertEquals(
            "Линейное направление связи не выражено (r = 0).",
            describeAssociationDirection(0.0, "Музыка")
        )
    }

    @Test
    fun doesNotInventDirectionWhenCoefficientIsUnavailable() {
        assertEquals(
            "Направление не оценивается: недостаточно данных или вариации.",
            describeAssociationDirection(null, "Музыка")
        )
    }
    @Test
    fun keepsNearZeroValidEstimatesVisibleWithoutStrengthLabels() {
        assertEquals(
            "Музыкальная активность: положительное направление — более высоким значениям показателя.",
            describeAssociationDirection(0.001, "Музыкальная активность")
        )
    }

    @Test
    fun rejectsNonFiniteCoefficientsFromPlainLanguageInterpretation() {
        val expected = "Направление не оценивается: коэффициент некорректен."
        assertEquals(expected, describeAssociationDirection(Double.NaN, "Музыка"))
        assertEquals(expected, describeAssociationDirection(Double.POSITIVE_INFINITY, "Музыка"))
    }

}
