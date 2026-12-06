package com.lexiflow

import com.lexiflow.ui.Routes
import org.junit.Assert.*
import org.junit.Test

class RoutesTest {
    @Test fun idsRoundTripThroughRoutes() {
        val ids = listOf("L-abc123:def456", "day-012/travel", "ünï cödé 日本語", "a b?c=d&e#f%20", "")
        for (id in ids) assertEquals(id, Routes.dec(Routes.enc(id)))
    }
    @Test fun encodedIdsContainNoRouteBreakingCharacters() {
        val r = Routes.item("x/y:z ?#%")
        assertTrue(r.removePrefix("item/").all { it in '0'..'9' || it in 'a'..'f' })
    }
    @Test fun badInputDecodesToEmptyInsteadOfCrashing() {
        assertEquals("", Routes.dec("zz"))
        assertEquals("", Routes.dec("abc"))
    }
    @Test fun mainNavigationIsExactlyTheSevenSectionsInOrder() {
        assertEquals(listOf("home", "lessons", "vocabulary", "phrases", "review", "quizzes", "progress"), Routes.MAIN)
        assertEquals(7, Routes.MAIN.size)
    }
    @Test fun settingsImportAndBackupAreNotMainSections() {
        for (r in listOf(Routes.SETTINGS, Routes.IMPORT, Routes.BACKUP)) assertFalse(r in Routes.MAIN)
    }
}
