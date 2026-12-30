package com.unipilot.app.data

import com.unipilot.app.data.importer.ScheduleImporter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ScheduleImporterParserTest {

    @Test
    fun `demo_schedule json parses all four summer 2027 courses cleanly`() {
        val assetFile = File("src/main/assets/demo_schedule.json")
        val rawJson = assetFile.readText(Charsets.UTF_8)
        val payload = ScheduleImporter.parseScheduleJson(rawJson)

        assertEquals(1, payload.version)
        assertEquals("2027-Verano", payload.term)
        assertEquals(75, payload.wakeUpLeadMinutes)
        assertEquals(4, payload.courses.size)
        assertEquals(11, payload.courses.sumOf { it.credits })

        val mat = payload.courses.first { it.id == "mat-1" }
        assertEquals("Matemática I", mat.name)
        assertEquals(2, mat.schedule.size)
        assertEquals(4, mat.maxAbsencesAllowed)

        val crt = payload.courses.first { it.id == "crt-1" }
        assertEquals("ASYNC_24_7", crt.modality)
        assertEquals(0, crt.maxAbsencesAllowed)
    }
}
