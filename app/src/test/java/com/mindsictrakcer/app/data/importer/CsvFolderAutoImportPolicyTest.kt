package com.mindsictrakcer.app.data.importer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvFolderAutoImportPolicyTest {
    @Test fun acceptsCsvExtensionCaseInsensitively() {
        assertTrue(CsvFolderAutoImportPolicy.isCsv("export.csv"))
        assertTrue(CsvFolderAutoImportPolicy.isCsv("EXPORT.CSV"))
        assertFalse(CsvFolderAutoImportPolicy.isCsv("export.csv.tmp"))
        assertFalse(CsvFolderAutoImportPolicy.isCsv("export.xlsx"))
    }

    @Test fun refusesAmbiguousColumnMapping() {
        assertFalse(CsvFolderAutoImportPolicy.canImport("Несколько колонок «Дата»", 12))
    }

    @Test fun refusesPreviewWithoutAcceptedRows() {
        assertFalse(CsvFolderAutoImportPolicy.canImport(null, 0))
    }

    @Test fun acceptsOnlyValidatedNonEmptyPreview() {
        assertTrue(CsvFolderAutoImportPolicy.canImport(null, 1))
        assertTrue(CsvFolderAutoImportPolicy.canImport(null, 25))
    }
}
