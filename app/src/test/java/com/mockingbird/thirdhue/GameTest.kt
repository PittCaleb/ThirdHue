package com.mockingbird.thirdhue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
    private fun at(name: String) = Board.parse(name)!!

    @Test fun boardIsComplete() {
        assertEquals(480, Board.rgb.size)
        assertEquals("A1", Board.name(0))
        assertEquals("P30", Board.name(479))
        (0 until 480).forEach { assertEquals(it, Board.parse(Board.name(it))) }
        assertEquals(null, Board.parse("Q1"))
        assertEquals(null, Board.parse("A31"))
    }

    @Test fun guessesScoreByRing() {
        assertEquals(3, Board.points(at("H14"), at("H14")))
        assertEquals(2, Board.points(at("G15"), at("H14")))
        assertEquals(1, Board.points(at("F12"), at("H14")))
        assertEquals(0, Board.points(at("H17"), at("H14")))
        // Column 30 of one row and column 1 of the next are not neighbors.
        assertEquals(0, Board.points(at("A30"), at("B1")))
    }

    @Test fun cueGiverScoresTwoPerPieceInFrame() {
        val g = Game().startRound(APP, at("H14")).withCue("kiwi")
            .mark(0, 1, at("H14")).mark(1, 1, at("G15")).withCue("fuzzy fruit").mark(0, 2, at("F12"))
        assertEquals(4, g.roundPoints(APP))
        assertEquals(4, g.roundPoints(0))
        assertEquals(2, g.roundPoints(1))
    }

    @Test fun scoresARoundWithAPersonGivingCues() {
        val g = Game(target = at("J4"), giver = 0, pieces = listOf(
            Piece(1, 1, at("J5")), Piece(1, 2, at("K5")), Piece(APP, 1, at("K4")), Piece(APP, 2, at("J6")),
        ))
        assertEquals(listOf(6, 4, 3), (0..2).map(g::roundPoints))
    }

    @Test fun keepsARunningScore() {
        fun totals(g: Game) = (0..2).map(g::total)
        val round = Game(giver = 0, pieces = listOf(Piece(1, 1, at("J5")), Piece(APP, 1, at("J6"))), scores = listOf(6, 4), appScore = 3)
        assertEquals(listOf(6, 4, 3), totals(round))
        val revealed = round.reveal(at("J4"))
        assertEquals(listOf(8, 6, 4), totals(revealed))
        // Finishing the round must not count it twice, and quitting must not count it at all.
        assertEquals(listOf(8, 6, 4), totals(revealed.finishRound()))
        assertEquals(listOf(6, 4, 3), totals(revealed.copy(phase = Phase.HOME)))
        assertEquals(listOf(8, 6, 4), totals(revealed.finishRound().startRound(1)))
        assertEquals(listOf(0, 0, 0), totals(revealed.newGame()))
        assertEquals(listOf(0, 5, 3), totals(round.addPoints(0, -9).addPoints(1, 1)))
    }

    /** Games saved before people's scores were kept must still open. */
    @Test fun opensOlderSavedGames() {
        val old = kotlinx.serialization.json.Json.decodeFromString<Game>("""{"names":["a","b"],"rounds":3,"appScore":5}""")
        assertEquals(listOf(0, 0, 5), (0..2).map(old::total))
    }

    @Test fun appMovesOffTakenSquares() {
        val g = Game().startRound(0).withCue("lemon").withAppGuess(at("G5"))
        assertEquals(at("G5"), g.piece(APP, 1))
        val refused = g.refuseAppGuess()
        assertNotEquals(at("G5"), refused.piece(APP, 1))
        assertNotEquals(refused.piece(APP, 1), refused.refuseAppGuess().piece(APP, 1))
        val marked = g.mark(1, 1, at("G5"))
        assertEquals(at("G5"), marked.piece(1, 1))
        assertNotEquals(at("G5"), marked.piece(APP, 1))
    }

    @Test fun secondGuessNeverReusesASquare() {
        val g = Game().startRound(0).withCue("lemon").withAppGuess(at("G5")).withCue("sour fruit").withAppGuess(at("G5"))
        assertEquals(at("G5"), g.piece(APP, 1))
        assertNotEquals(at("G5"), g.piece(APP, 2))
        // The first-round piece is already down, so nobody can take its square now.
        assertEquals(g, g.mark(1, 2, at("G5")))
    }

    @Test fun markingTwiceLiftsThePiece() {
        val g = Game().startRound(0).mark(1, 1, 7)
        assertEquals(7, g.piece(1, 1))
        assertEquals(null, g.mark(1, 1, 7).piece(1, 1))
        assertEquals(9, g.mark(1, 1, 9).piece(1, 1))
    }

    @Test fun everyPlayerHasAnInitialWhateverTheNames() {
        fun initials(a: String, b: String) = Game(names = listOf(a, b)).let { g -> (0..2).map(g::initial) }
        assertEquals(listOf("A", "B", "★"), initials("Ann", " bo"))
        assertEquals(listOf("1", "2", "★"), initials("Ann", "Al"))
        assertEquals(listOf("1", "2", "★"), initials("Ann", " "))
    }

    @Test fun readsClaudesGuesses() {
        assertEquals(at("A14"), Brain.parseGuess("""{"color":"${Board.hex(at("A14"))}"}"""))
        assertEquals(at("A14"), Brain.parseGuess("""{"color":" ${Board.hex(at("A14")).drop(1).lowercase()} (cherry)"}"""))
        assertEquals(null, Brain.parseGuess("""{"color":"cherry"}"""))
        assertEquals(null, Brain.parseGuess("""{"answers":["#CC3333","#EE8888"]}"""))
        // Out of order, one unreadable and one missing.
        val some = """{"guesses":[{"square":3,"color":"${Board.hex(5)}"},{"square":1,"color":"${Board.hex(9)}"},{"square":2,"color":"?"}]}"""
        assertEquals(mapOf(2 to 5, 0 to 9), Brain.parseGuesses(some))
        assertEquals(emptyMap<Int, Int>(), Brain.parseGuesses("oops"))
    }

    @Test fun picksTheCueThatLandsClosest() {
        val cues = listOf("wet moss", "ripe fig", "old penny")
        assertEquals("old penny", Brain.pickCue(cues, mapOf(0 to at("P30"), 2 to at("C3")), at("C2")))
        assertEquals("wet moss", Brain.pickCue(cues, emptyMap(), at("C2")))
    }

    @Test fun spotsABadlyPastedKey() {
        assertTrue(KeyBox.looksRight("sk-ant-" + "aB3_-".repeat(10)))
        listOf("", "sk-ant-", "sk-ant-short", "hello", "x sk-ant-" + "a".repeat(40)).forEach { assertFalse(it, KeyBox.looksRight(it)) }
    }

    @Test fun cueRules() {
        assertTrue(CueRules.allowed("Lavender", 1, emptyList()))
        assertTrue(CueRules.allowed("incredible", 1, emptyList()))
        assertFalse(CueRules.allowed("blueberry", 1, emptyList()))
        assertFalse(CueRules.allowed("Red wine", 2, emptyList()))
        assertFalse(CueRules.allowed("darker plum", 2, emptyList()))
        assertFalse(CueRules.allowed("wet moss", 1, emptyList()))
        assertFalse(CueRules.allowed("Moss", 1, listOf("moss")))
        assertFalse(CueRules.allowed("", 1, emptyList()))
    }

    @Test fun everyStoredCueIsUsedOnceBeforeAnyRepeats() {
        val stock = CueStock(mapOf(0 to listOf("fig", "moss"), 31 to listOf("sky"), 62 to listOf("plum", "coal", "sand")))
        var used = emptySet<String>()
        val seen = List(6) { stock.pick(used, emptyList())!!.also { used = it.used }.cue }
        assertEquals(setOf("fig", "moss", "sky", "plum", "coal", "sand"), seen.toSet())
        assertEquals(1, stock.pick(used, emptyList())!!.used.size)
        assertNotEquals("fig", stock.pick(emptySet(), listOf("Fig"))!!.cue)
    }

    @Test fun describesHowToCorrectAGuess() {
        assertTrue("darker" in Brain.difference(at("H14"), at("A1")))
        assertTrue("keep" in Brain.difference(at("H14"), at("H15")))
    }

    @Test fun storedCuesAreComplete() {
        val stock = CueStock.load()
        assertEquals(Board.SIZE, stock.squares.size)
        assertEquals(Board.SIZE * 5, stock.size)
        stock.all().forEach { (cell, cue) -> assertTrue("${Board.name(cell)} $cue", CueRules.allowed(cue, 1, emptyList())) }
    }
}
