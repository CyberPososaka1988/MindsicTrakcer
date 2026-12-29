package com.mindsictrakcer.app.data.importer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvPreviewReplacementPolicyTest {
    @Test
    fun doesNotAskWhenThereIsNoExistingPreview() {
        assertFalse(CsvPreviewReplacementPolicy.requiresConfirmation(false, null, "content://new"))
    }

    @Test
    fun doesNotAskWhenTheSameDocumentIsReopenedForMapping() {
        assertFalse(
            CsvPreviewReplacementPolicy.requiresConfirmation(
                hasPreview = true,
                currentUri = "content://same",
                selectedUri = "content://same"
            )
        )
    }

    @Test
    fun asksBeforeReplacingAnExistingPreviewWithAnotherDocument() {
        assertTrue(
            CsvPreviewReplacementPolicy.requiresConfirmation(
                hasPreview = true,
                currentUri = "content://old",
                selectedUri = "content://new"
            )
        )
    }

    @Test
    fun asksWhenAnExistingPreviewHasNoRecoverableSourceUri() {
        assertTrue(CsvPreviewReplacementPolicy.requiresConfirmation(true, null, "content://new"))
    }
}
