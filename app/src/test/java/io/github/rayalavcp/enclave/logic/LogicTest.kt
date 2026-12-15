package io.github.rayalavcp.enclave.logic

import io.github.rayalavcp.enclave.data.ScreenTime
import io.github.rayalavcp.enclave.search.AppSearch
import io.github.rayalavcp.enclave.search.Calculator
import io.github.rayalavcp.enclave.ui.indexLetter
import io.github.rayalavcp.enclave.widgets.countdownText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Plain logic, no phone needed: ./gradlew testDebugUnitTest */
class LogicTest {

    // ── Search ────────────────────────────────────────────────
    private val apps = listOf("Google Maps", "Maps.me", "Gmail", "Messages", "Calculator", "Café Paris", "Camera")

    @Test fun search_prefixBeatsWordBeatsInitials() {
        assertEquals(listOf("Maps.me", "Google Maps"), AppSearch.rank(apps, "map") { it }.take(2))
        // "Gmail" starts with "gm", so it comes first; "Google Maps" follows by its first letters.
        assertEquals(listOf("Gmail", "Google Maps"), AppSearch.rank(apps, "gm") { it })
    }

    @Test fun search_ignoresCaseAndAccents() {
        assertEquals(listOf("Café Paris"), AppSearch.rank(apps, "CAFE") { it })
    }

    @Test fun search_subsequenceNeedsThreeLetters() {
        assertTrue(AppSearch.rank(apps, "msg") { it }.contains("Messages"))
        assertNull(AppSearch.score("Messages", "x"))
        assertNull(AppSearch.score("Messages", "   "))
    }

    // ── Calculator ────────────────────────────────────────────
    @Test fun calc_basics() {
        assertEquals("96", Calculator.evaluate("12*8")?.let(Calculator::format))
        assertEquals("14", Calculator.evaluate("2+3*4")?.let(Calculator::format))
        assertEquals("20", Calculator.evaluate("(2+3)*4")?.let(Calculator::format))
        assertEquals("512", Calculator.evaluate("2^3^2")?.let(Calculator::format)) // right-associative
        assertEquals("-5", Calculator.evaluate("-2-3")?.let(Calculator::format))
        assertEquals("15", Calculator.evaluate("10% * 150")?.let(Calculator::format))
        assertEquals("0.333333333333", Calculator.evaluate("1/3")?.let(Calculator::format))
        assertEquals("12", Calculator.evaluate("3 × 4")?.let(Calculator::format))
        assertEquals("2.5", Calculator.evaluate("5 ÷ 2")?.let(Calculator::format))
    }

    @Test fun calc_rejectsNonSums() {
        assertNull(Calculator.evaluate("maps"))
        assertNull(Calculator.evaluate("42"))          // a lone number
        assertNull(Calculator.evaluate("1/0"))         // infinity
        assertNull(Calculator.evaluate("2+"))          // incomplete
        assertNull(Calculator.evaluate("(1+2"))        // unbalanced
        assertNull(Calculator.evaluate("1+2)"))
        assertNull(Calculator.evaluate("1..2+3"))
        assertNull(Calculator.evaluate("(".repeat(30) + "1" + ")".repeat(30) + "+1")) // too deep
        assertNull(Calculator.evaluate("1+" + "1".repeat(200)))                      // too long
    }

    // ── Screen time ───────────────────────────────────────────
    private val R = 1 // UsageEvents.Event.ACTIVITY_RESUMED
    private val P = 2 // UsageEvents.Event.ACTIVITY_PAUSED

    @Test fun screenTime_addsForegroundSpans() {
        val e = listOf(Triple("a", R, 100L), Triple("a", P, 400L), Triple("b", R, 500L), Triple("b", P, 600L))
        assertEquals(400L, ScreenTime.total(e, start = 0, now = 1000))
    }

    @Test fun screenTime_handlesMidnightOpenAndOverlap() {
        val e = listOf(
            Triple("a", P, 50L),                          // open since before midnight → 50
            Triple("b", R, 100L), Triple("b", R, 150L),   // two activities of one app
            Triple("b", P, 160L), Triple("b", P, 300L),   // counted once: 200
            Triple("me", R, 300L), Triple("me", P, 900L), // the launcher itself: excluded
            Triple("c", R, 950L),                         // still open → until now: 50
        )
        assertEquals(300L, ScreenTime.total(e, start = 0, now = 1000, exclude = "me"))
    }

    @Test fun recents_newestFirstAndDistinct() {
        val events = listOf("maps" to 10L, "mail" to 20L, "maps" to 30L, "me" to 40L, "chat" to 25L)
        assertEquals(listOf("maps", "chat", "mail"), ScreenTime.byLastUse(events, exclude = "me"))
    }

    @Test fun screenTime_format() {
        assertEquals("45 min", ScreenTime.format(45 * 60_000L))
        assertEquals("2 h 14 min", ScreenTime.format((2 * 60 + 14) * 60_000L))
    }

    // ── Small helpers ─────────────────────────────────────────
    @Test fun indexLetters() {
        assertEquals('G', indexLetter("gmail"))
        assertEquals('#', indexLetter("1Password"))
        assertEquals('#', indexLetter(""))
    }

    @Test fun countdown() {
        val today = LocalDate.of(2026, 12, 15)
        assertEquals("10 days until holiday", countdownText("holiday", today.plusDays(10).toEpochDay(), today = today))
        assertEquals("Holiday is tomorrow", countdownText("holiday", today.plusDays(1).toEpochDay(), today = today))
        assertNull(countdownText("x", null, today = today))
    }
}
