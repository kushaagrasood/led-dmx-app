package com.kushaagra.leddmx.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ModeCatalogTest {

    @Test
    fun allModes_has211EntriesAndFixedTyposWithoutXml() {
        assertEquals(211, ModeCatalog.allModes.size)
        val expectedCodes = listOf(255) + (1..210).toList()
        assertEquals(expectedCodes, ModeCatalog.allModes.map { it.code })

        val autoMode = ModeCatalog.findByCode(ModeCatalog.AUTO_MODE_CODE)
        assertNotNull(autoMode)
        assertEquals("AUTO", autoMode!!.rawLabel)
        assertEquals("AUTO", autoMode.badgeLabel)
        assertEquals("AUTO", autoMode.displayTitle)

        assertEquals("198:Backward Swab CN", ModeCatalog.findByCode(198)?.rawLabel)
        assertEquals("200:Backward Swab VT", ModeCatalog.findByCode(200)?.rawLabel)
        assertEquals("202:Backward Swab WH", ModeCatalog.findByCode(202)?.rawLabel)
    }

    @Test
    fun allModes_matchesDmx03ModelXmlWithExactTypoFixes() {
        val xmlEntries = parseDmx03ModelXml()
        assertEquals(211, xmlEntries.size)
        assertEquals(211, ModeCatalog.allModes.size)

        val expectedCodes = listOf(255) + (1..210).toList()
        assertEquals(expectedCodes, ModeCatalog.allModes.map { it.code })
        assertEquals(expectedCodes, xmlEntries.map { it.second })

        val typoFixes = mapOf(
            198 to "198:Backward Swab CN",
            200 to "200:Backward Swab VT",
            202 to "202:Backward Swab WH",
        )

        ModeCatalog.allModes.zip(xmlEntries).forEach { (mode, xmlEntry) ->
            val (xmlLabel, xmlCode) = xmlEntry
            assertEquals("Code mismatch at $xmlLabel", xmlCode, mode.code)
            val expectedLabel = typoFixes[xmlCode] ?: xmlLabel
            assertEquals("Label mismatch for code $xmlCode", expectedLabel, mode.rawLabel)
            if (xmlCode == ModeCatalog.AUTO_MODE_CODE) {
                assertEquals("AUTO", mode.badgeLabel)
                assertEquals("AUTO", mode.displayTitle)
            } else {
                assertEquals("#%03d".format(xmlCode), mode.badgeLabel)
                assertEquals(expectedLabel.substringAfter(':'), mode.displayTitle)
            }
        }

        // Confirm stock XML actually has the 3 Forward typos we intentionally fixed.
        val xmlByCode = xmlEntries.associate { it.second to it.first }
        assertEquals("198:Forward Swab CN", xmlByCode[198])
        assertEquals("200:Forward Swab VT", xmlByCode[200])
        assertEquals("202:Forward Swab WH", xmlByCode[202])
    }

    @Test
    fun allModes_haveCategoriesAndPreviewColors() {
        ModeCatalog.allModes.forEach { mode ->
            assertTrue(
                "Mode ${mode.code} (${mode.rawLabel}) must have >= 1 category",
                mode.categories.isNotEmpty(),
            )
            assertTrue(
                "Mode ${mode.code} (${mode.rawLabel}) must have 2..4 preview colors, got ${mode.previewColors.size}",
                mode.previewColors.size in 2..4,
            )
        }
        assertTrue(ModeCategory.RAINBOW in ModeCatalog.findByCode(255)!!.categories)
        assertTrue(ModeCategory.BREATHING in ModeCatalog.findByCode(1)!!.categories)
        assertTrue(ModeCategory.RAINBOW in ModeCatalog.findByCode(1)!!.categories)
        assertTrue(ModeCategory.STROBE in ModeCatalog.findByCode(80)!!.categories)
        assertTrue(ModeCategory.CHASE in ModeCatalog.findByCode(25)!!.categories)
        assertTrue(ModeCategory.CHASE in ModeCatalog.findByCode(198)!!.categories)
    }

    @Test
    fun actionLabel_formatsSpecialAndModeCodes() {
        assertEquals("Turn Off", ModeCatalog.actionLabel(0))
        assertEquals("Turn On", ModeCatalog.actionLabel(254))
        assertEquals("AUTO Cycle", ModeCatalog.actionLabel(255))
        assertEquals("#001 · Forward Dreaming", ModeCatalog.actionLabel(1))
        assertEquals("#198 · Backward Swab CN", ModeCatalog.actionLabel(198))
        assertEquals("Mode 240", ModeCatalog.actionLabel(240))
    }

    @Test
    fun filterModes_supportsQueryCategoryAndFavorites() {
        val all = ModeCatalog.filterModes()
        assertEquals(211, all.size)

        val badgeMatch = ModeCatalog.filterModes(query = "#080")
        assertEquals(listOf(80), badgeMatch.map { it.code })

        val codeMatch = ModeCatalog.filterModes(query = "198")
        assertEquals(listOf(198), codeMatch.map { it.code })

        val titleMatch = ModeCatalog.filterModes(query = "backward swab")
        assertTrue(titleMatch.any { it.code == 198 })
        assertTrue(titleMatch.any { it.code == 200 })
        assertTrue(titleMatch.any { it.code == 202 })

        val strobes = ModeCatalog.filterModes(category = ModeCategory.STROBE)
        assertTrue(strobes.isNotEmpty())
        assertTrue(strobes.all { ModeCategory.STROBE in it.categories })

        val favs = ModeCatalog.filterModes(
            favoritesOnly = true,
            favoriteCodes = setOf(1, 80, 255),
        )
        assertEquals(listOf(255, 1, 80), favs.map { it.code })

        val combined = ModeCatalog.filterModes(
            query = "dream",
            category = ModeCategory.BREATHING,
            favoritesOnly = true,
            favoriteCodes = setOf(1, 80),
        )
        assertEquals(listOf(1), combined.map { it.code })
    }

    private fun parseDmx03ModelXml(): List<Pair<String, Int>> {
        val xmlFile = File("../docs/reference/arrays.xml").takeIf { it.exists() }
            ?: File("docs/reference/arrays.xml")
        org.junit.Assume.assumeTrue(
            "Skipping reference XML parity test: docs/reference/arrays.xml is absent",
            xmlFile.exists()
        )

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val arrays = doc.getElementsByTagName("array")
        var target: Element? = null
        for (i in 0 until arrays.length) {
            val node = arrays.item(i) as? Element ?: continue
            if (node.getAttribute("name") == "dmx03_model") {
                target = node
                break
            }
        }
        assertNotNull("<array name=\"dmx03_model\"> not found", target)

        val items = target!!.getElementsByTagName("item")
        return (0 until items.length).map { i ->
            val raw = items.item(i).textContent.trim()
            val commaIndex = raw.lastIndexOf(',')
            assertTrue("Missing comma in item: $raw", commaIndex > 0)
            val label = raw.substring(0, commaIndex)
            val code = raw.substring(commaIndex + 1).trim().toInt()
            label to code
        }
    }
}
