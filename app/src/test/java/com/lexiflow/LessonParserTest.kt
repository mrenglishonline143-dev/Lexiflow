package com.lexiflow

import com.lexiflow.importer.LessonParser
import org.junit.Assert.*
import org.junit.Test

class LessonParserTest {
    private val json = """{"lessons":[{"topic":"T","title":"L","day":1,"originalText":"orig",
        "vocabulary":[{"word":"alpha","meaning":"m","examples":["e1"],"custom":"kept"},{"word":"alpha","meaning":"m","examples":["e1"],"custom":"kept"}],
        "mystery":"x"}]}"""

    @Test fun parsesAndKeepsEverything() {
        val r = LessonParser.parse(json)
        assertNull(r.error)
        val l = r.lessons.single()
        assertEquals("orig", l.originalText)
        assertEquals(1, l.exactDuplicatesInFile)               // exact duplicate inside the file
        assertTrue(l.items.any { it.headword == "alpha" && it.body.contains("custom: kept") })
        assertTrue(l.items.any { it.type == "UNCATEGORIZED" && it.headword == "mystery" })
    }
    @Test fun idsAreStableAcrossParses() {
        assertEquals(LessonParser.parse(json).lessons.single().id, LessonParser.parse(json).lessons.single().id)
        assertEquals(LessonParser.parse(json).lessons.single().items.map { it.id },
            LessonParser.parse(json).lessons.single().items.map { it.id })
    }
    @Test fun rejectsTemplateAndBadJson() {
        assertNotNull(LessonParser.parse("""{"_template":true,"lessons":[]}""").error)
        assertNotNull(LessonParser.parse("not json").error)
    }
}
