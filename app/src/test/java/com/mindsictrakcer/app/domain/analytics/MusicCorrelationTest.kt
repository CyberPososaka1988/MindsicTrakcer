package com.mindsictrakcer.app.domain.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicCorrelationTest {
    @Test
    fun computesPerfectPositiveAssociationAndSampleSize() {
        val result = MusicCorrelation.pearson(listOf(1.0 to 2.0, 2.0 to 4.0, 3.0 to 6.0))
        assertEquals(1.0, result!!.first, 1e-9)
        assertEquals(3, result.second)
    }

    @Test
    fun returnsNullWhenThereAreTooFewMatchedDays() {
        assertNull(MusicCorrelation.pearson(listOf(1.0 to 2.0, 2.0 to 3.0)))
    }

    @Test
    fun returnsNullForConstantMetric() {
        assertNull(MusicCorrelation.pearson(listOf(1.0 to 2.0, 1.0 to 3.0, 1.0 to 4.0)))
    }
}
