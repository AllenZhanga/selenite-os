package os.selenite.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrystalSchemaTest {

    @Test
    fun `round-trip encoding and validation succeeds for templates`() {
        val original = CrystalTemplates.tokyoTripTemplate(12345L)
        val encoded = MicroAppJsonCodec.encode(original)
        val decoded = MicroAppSchemaParser.parseAndValidate(encoded).getOrThrow()

        assertEquals(CRYSTAL_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(original.title, decoded.title)
        assertEquals(4, decoded.blocks.size)
        assertTrue(decoded.blocks.first() is CrystalBlock.CurrencyConverterBlock)
    }

    @Test
    fun `parser strips markdown json code fences from LLM output`() {
        val fenced = """
            ```json
            {
              "schemaVersion": "selenite.microapp.v1",
              "title": "周末露营清单",
              "origin": "DeepSeek 结晶",
              "blocks": [
                {
                  "type": "checklist",
                  "id": "camp-1",
                  "heading": "装备",
                  "items": [
                    { "id": "i1", "label": "帐篷", "done": false },
                    { "id": "i2", "label": "防潮垫", "done": true }
                  ]
                }
              ]
            }
            ```
        """.trimIndent()

        val result = MicroAppSchemaParser.parseAndValidate(fenced)
        assertTrue(result.isSuccess)
        val app = result.getOrThrow()
        assertEquals("周末露营清单", app.title)
        assertEquals(1, app.blocks.size)
    }

    @Test
    fun `parser rejects wrong schema version and clamps numeric bounds`() {
        val wrongVersion = """{"schemaVersion":"other.v9","title":"x","blocks":[{"type":"progress_counter","id":"p","label":"x","current":1,"goal":2,"unit":"c"}]}"""
        assertTrue(MicroAppSchemaParser.parseAndValidate(wrongVersion).isFailure)

        val outOfBounds = """
            {
              "schemaVersion": "selenite.microapp.v1",
              "title": "分账测试",
              "blocks": [
                { "type": "bill_split", "id": "b1", "totalAmount": 500.0, "peopleCount": 99, "paidFlags": [] }
              ]
            }
        """.trimIndent()
        val parsed = MicroAppSchemaParser.parseAndValidate(outOfBounds).getOrThrow()
        val split = parsed.blocks.first() as CrystalBlock.BillSplitBlock
        assertEquals(20, split.peopleCount)
        assertEquals(20, split.paidFlags.size)
    }

    @Test
    fun `archive summary preserves snapshot json for undo restore`() {
        val trip = CrystalTemplates.tokyoTripTemplate(1000L)
        val archived = MicroAppSchemaParser.toArchiveSummary(trip, 2000L)
        assertTrue(archived.summaryMarkdown.contains("东京 4 天行程微应用"))
        assertTrue(archived.summaryMarkdown.contains("1/3 完成"))
        val restored = MicroAppSchemaParser.parseAndValidate(archived.snapshotJson).getOrThrow()
        assertEquals(trip.title, restored.title)
    }
}
