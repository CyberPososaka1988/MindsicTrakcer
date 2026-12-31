package com.mindsictrakcer.app.data.importer

/** Guards an uncommitted CSV preview from being discarded by a second document selection. */
internal object CsvPreviewReplacementPolicy {
    fun requiresConfirmation(
        hasPreview: Boolean,
        currentUri: String?,
        selectedUri: String
    ): Boolean = hasPreview && currentUri != selectedUri
}
