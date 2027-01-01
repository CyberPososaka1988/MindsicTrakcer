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
            "Коэффициент близок к нулю: заметное линейное направление не выражено.",
            describeAssociationDirection(0.001, "Музыкальная активность")
        )
    }

    @Test
    fun rejectsNonFiniteCoefficientsFromPlainLanguageInterpretation() {
        val expected = "Направление не оценивается: коэффициент некорректен."
        assertEquals(expected, describeAssociationDirection(Double.NaN, "Музыка"))
        assertEquals(expected, describeAssociationDirection(Double.POSITIVE_INFINITY, "Музыка"))
    }


    @Test
    fun distinguishesNoMatchedDaysFromAnInsufficientMatchedSample() {
        val empty = presentDailyAssociation(null, 0, "настроение")
        assertEquals("Нет совпавших дней", empty.headline)
        assertEquals(false, empty.coefficientsVisible)
        assertEquals("Нет сопоставленных наблюдений", empty.evidenceLabel)
    }

    @Test
    fun hidesNumericCoefficientsForEverySampleBelowEightDays() {
        (2..7).forEach { sampleSize ->
            val result = presentDailyAssociation(0.9, sampleSize, "стресс")
            assertEquals("Недостаточно наблюдений", result.headline)
            assertEquals(false, result.coefficientsVisible)
            assertEquals(true, result.explanation.contains("$sampleSize совпавших календарных дней"))
        }
    }

    @Test
    fun labelsNearZeroAsNoNoticeableLinearAssociationButKeepsEstimateVisible() {
        val result = presentDailyAssociation(0.01, 12, "энергия")
        assertEquals("Заметной линейной связи не видно", result.headline)
        assertEquals(true, result.coefficientsVisible)
    }

    @Test
    fun describesPositiveAndNegativeAssociationsInMetricLanguage() {
        assertEquals(
            "Положительное соответствие",
            presentDailyAssociation(0.31, 20, "настроение").headline
        )
        assertEquals(
            "Обратное соответствие",
            presentDailyAssociation(-0.29, 20, "стресс").headline
        )
    }

    @Test
    fun doesNotShowCoefficientsWhenMetricHasNoVariation() {
        val result = presentDailyAssociation(null, 12, "стресс")
        assertEquals("Связь не оценивается", result.headline)
        assertEquals(false, result.coefficientsVisible)
    }

    @Test
    fun describesArtistGroupComparisonWithoutCausalLanguage() {
        assertEquals(
            "В дни с записью исполнителя средняя оценка «стресс» была ниже.",
            describeGroupComparison(1.1, 3.2, "стресс")
        )
        assertEquals(
            "Средние оценки «настроение» в двух группах совпали.",
            describeGroupComparison(4.0, 4.0, "настроение")
        )
    }


    @Test
    fun reportsInsufficientSamplesSeparatelyForMoodEnergyAndStress() {
        listOf("настроение", "энергия", "стресс").forEach { metric ->
            val presentation = presentDailyAssociation(0.8, 3, metric)
            assertEquals("Недостаточно наблюдений", presentation.headline)
            assertEquals(false, presentation.coefficientsVisible)
            assertEquals(true, presentation.explanation.contains("3 совпавших календарных дней"))
        }
    }

    @Test
    fun keepsWeakValidAssociationsVisibleOnceSampleGuardIsMet() {
        val presentation = presentDailyAssociation(-0.01, 8, "стресс")
        assertEquals("Заметной линейной связи не видно", presentation.headline)
        assertEquals(true, presentation.coefficientsVisible)
        assertEquals("Предварительное наблюдение · 8 совпавших дней", presentation.evidenceLabel)
    }


    @Test
    fun explainsSameDayAndNextDayLagWithoutInventingWithinDayTime() {
        val sameDay = presentCalendarLag(0)
        assertEquals("тот же календарный день", sameDay.label)
        assertEquals(
            "Музыка и оценка относятся к одной календарной дате; порядок внутри дня неизвестен.",
            sameDay.explanation
        )
        val nextDay = presentCalendarLag(1)
        assertEquals("оценка на следующий календарный день", nextDay.label)
        assertEquals("Дата музыки — накануне даты эмоциональной оценки.", nextDay.explanation)
    }

    @Test
    fun explainsLongerCalendarLagAndRejectsUnsupportedValues() {
        assertEquals(
            "оценка через 3 календарных дня",
            presentCalendarLag(3).label
        )
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            presentCalendarLag(-1)
        }
        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            presentCalendarLag(8)
        }
    }


    @Test
    fun refusesNonFiniteAndOutOfRangeCoefficients() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, 1.2, -1.2).forEach { coefficient ->
            val presentation = presentDailyAssociation(coefficient, 12, "стресс")
            assertEquals("Связь не оценивается", presentation.headline)
            assertEquals(false, presentation.coefficientsVisible)
        }
    }


    @Test
    fun labelsTheEightNineteenTwentyAndThirtyDayEvidenceBoundaries() {
        assertEquals(
            "Предварительное наблюдение · 8 совпавших дней",
            presentDailyAssociation(0.2, 8, "стресс").evidenceLabel
        )
        assertEquals(
            "Предварительное наблюдение · 19 совпавших дней",
            presentDailyAssociation(0.2, 19, "стресс").evidenceLabel
        )
        assertEquals(
            "Исследовательское наблюдение · 20 совпавших дней",
            presentDailyAssociation(0.2, 20, "стресс").evidenceLabel
        )
        assertEquals(
            "Нужна отдельная проверка устойчивости · 30 совпавших дней",
            presentDailyAssociation(0.2, 30, "стресс").evidenceLabel
        )
    }

    @Test
    fun reportsSignedRawScaleGroupMeanDifference() {
        assertEquals(
            "Разница (с записью − без записи): +1.5",
            describeGroupMeanDifference(4.0, 2.5)
        )
        assertEquals(
            "Разница (с записью − без записи): -2.1",
            describeGroupMeanDifference(1.0, 3.1)
        )
        assertEquals(
            "Разница средних не рассчитывается: недостаточно данных.",
            describeGroupMeanDifference(null, 3.1)
        )
    }

    @Test
    fun usesMetricSpecificHumanLanguageForInverseAssociation() {
        val presentation = presentDailyAssociation(-0.29, 20, "стресс")
        assertEquals(
            "В дни с более высокой музыкальной активностью средняя оценка стресса в этой выборке чаще была ниже.",
            presentation.explanation
        )
    }

}
