package com.lexiflow

import com.lexiflow.importer.ImportPlan
import com.lexiflow.importer.LessonParser
import com.lexiflow.importer.LessonPlan
import org.junit.Assert.*
import org.junit.Test

class Stage2ParserTest {
    @Test fun plainTextLessonKeepsFullTextAndHasStableId() {
        val a = LessonParser.parsePlainText("Hello world", "General", "My lesson", 3)
        val b = LessonParser.parsePlainText("Hello world", "General", "My lesson", 3)
        assertEquals(a.id, b.id)
        assertEquals("Hello world", a.originalText)
        assertEquals("Hello world", a.items.single().body)
        assertEquals("UNCATEGORIZED", a.items.single().type)
    }
    @Test fun differentPlainTextGivesDifferentLessonId() {
        val a = LessonParser.parsePlainText("one", "T", "L", null)
        val b = LessonParser.parsePlainText("two", "T", "L", null)
        assertNotEquals(a.id, b.id)
    }
    @Test fun topLevelArrayOfLessonsIsAccepted() {
        val r = LessonParser.parse("""[{"topic":"T","title":"A","originalText":"x","vocabulary":[{"word":"w"}]}]""")
        assertNull(r.error)
        assertEquals(1, r.lessons.single().items.size)
    }
    @Test fun importPlanCountsOnlyNewItems() {
        val l = LessonParser.parse("""{"lessons":[{"topic":"T","title":"A","originalText":"x",
            "vocabulary":[{"word":"a"},{"word":"b"}],"phrases":[{"phrase":"p"}]}]}""").lessons.single()
        val plan = ImportPlan(listOf(LessonPlan(l, alreadyImported = true, newItems = l.items.take(1), existingItemCount = 2)), emptyList())
        assertEquals(1, plan.newItemCount)
        assertEquals(1, plan.duplicateLessonCount)
        assertFalse(plan.nothingToAdd)
        val none = ImportPlan(listOf(LessonPlan(l, true, emptyList(), 3)), emptyList())
        assertTrue(none.nothingToAdd)
    }
}

class ParserDuplicateRulesTest {
    private fun items(json: String) = LessonParser.parse(json).lessons.single().items
    @Test fun sameHeadwordDifferentContentKeepsBothWithDistinctIds() {
        val l = items("""{"lessons":[{"topic":"T","title":"A","originalText":"x","vocabulary":[
            {"word":"bank","meaning":"money"},{"word":"bank","meaning":"river side"}]}]}""")
        assertEquals(2, l.size)
        assertEquals(2, l.map { it.id }.toSet().size)
    }
    @Test fun exactDuplicateIsDroppedAndCounted() {
        val r = LessonParser.parse("""{"lessons":[{"topic":"T","title":"A","originalText":"x","vocabulary":[
            {"word":"bank","meaning":"money"},{"word":"bank","meaning":"money"},{"word":"bank","meaning":"money"}]}]}""")
        assertEquals(1, r.lessons.single().items.size)
        assertEquals(2, r.lessons.single().exactDuplicatesInFile)
    }
    @Test fun firstItemIdUsesHeadwordOnlyFormat() {
        val l = LessonParser.parse("""{"lessons":[{"id":"L1","topic":"T","title":"A","originalText":"x","vocabulary":[{"word":"Bank "}]}]}""").lessons.single()
        assertEquals("L1:" + LessonParser.hash("VOCAB|" + LessonParser.norm("Bank ")), l.items.single().id)
    }
}
