package app.tela.sms.telephony.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateSamplesTest {

    @Test
    fun `every sample has a unique id and usable body`() {
        val ids = TemplateSamples.samples.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        TemplateSamples.samples.forEach { sample ->
            assertTrue("blank body for ${sample.id}", sample.body.isNotBlank())
            assertTrue("blank context for ${sample.id}", sample.context.isNotBlank())
            assertTrue("body too short for ${sample.id}", sample.body.length >= 4)
        }
    }

    @Test
    fun `every listed language has samples`() {
        assertTrue(TemplateSamples.languages.isNotEmpty())
        TemplateSamples.languages.forEach { language ->
            val samples = TemplateSamples.forLanguage(language)
            assertTrue("no samples for $language", samples.isNotEmpty())
            assertTrue(
                "samples for $language have a different language label",
                samples.all { it.language == language },
            )
        }
        assertEquals(
            TemplateSamples.samples.map { it.language }.distinct(),
            TemplateSamples.languages,
        )
    }

    @Test
    fun `the seven Indian languages are covered`() {
        assertTrue(
            TemplateSamples.languages.containsAll(
                listOf("Hindi", "Marathi", "Tamil", "Telugu", "Bengali", "Gujarati", "Kannada"),
            ),
        )
    }

    @Test
    fun `forLanguage returns an empty list for unknown languages`() {
        assertTrue(TemplateSamples.forLanguage("Klingon").isEmpty())
    }
}