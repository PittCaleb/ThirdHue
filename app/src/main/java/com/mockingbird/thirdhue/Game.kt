package com.mockingbird.thirdhue

import kotlinx.serialization.Serializable

/** Players are numbered in turn order. The app itself always sits third. */
const val APP = 2

@Serializable
enum class Phase { HOME, FIRST_CUE, FIRST_GUESS, SECOND_GUESS, REVEAL }

@Serializable
data class Piece(val player: Int, val slot: Int, val cell: Int)

/**
 * One game, as an immutable value.
 *
 * When a person gives the cues: FIRST_CUE (they type it), FIRST_GUESS (the app has guessed, and
 * they type the second), SECOND_GUESS (the app has guessed again), REVEAL.
 * When the app gives them: FIRST_GUESS (its cue is up), SECOND_GUESS (its second cue is up), REVEAL.
 */
@Serializable
data class Game(
    val names: List<String> = listOf("", ""),
    val phase: Phase = Phase.HOME,
    val giver: Int = 0,
    val rounds: Int = 0,
    val cues: List<String> = emptyList(),
    val pieces: List<Piece> = emptyList(),
    /** The square the app would really like, before moving off anything already taken. */
    val aim: Int? = null,
    /** Squares the players said were taken without saying by whom. */
    val refused: Set<Int> = emptySet(),
    val target: Int? = null,
    val usedCues: List<String> = emptyList(),
    val appScore: Int = 0,
    /** The two people's scores from finished rounds. */
    val scores: List<Int> = listOf(0, 0),
) {
    val slot get() = if (phase == Phase.SECOND_GUESS) 2 else 1
    val guessers get() = (0..2).filter { it != giver }
    val occupied get() = pieces.map { it.cell }.toSet()

    fun name(player: Int) = if (player == APP) "Claude" else names[player].ifBlank { "Player ${player + 1}" }
    /** What goes on a piece: a star for the app, else an initial, or a number when that wouldn't tell people apart. */
    fun initial(player: Int): String {
        if (player == APP) return "★"
        val letters = names.map { it.trim().take(1).uppercase() }
        return if ("" in letters || letters[0] == letters[1]) "${player + 1}" else letters[player]
    }

    fun piece(player: Int, slot: Int) = pieces.find { it.player == player && it.slot == slot }?.cell

    fun startRound(giver: Int, target: Int? = null) = copy(
        phase = Phase.FIRST_CUE, giver = giver, cues = emptyList(), pieces = emptyList(),
        aim = null, refused = emptySet(), target = target,
    )

    fun withCue(cue: String) = copy(
        cues = cues + cue,
        usedCues = usedCues + cue,
        phase = if (cues.isEmpty()) Phase.FIRST_GUESS else Phase.SECOND_GUESS,
    )

    /** The app's guess: the free square closest in color to the one it wants. */
    fun withAppGuess(aim: Int): Game {
        val others = copy(pieces = pieces.filterNot { it.player == APP && it.slot == slot })
        val cell = Board.nearest(Board.lab[aim], others.occupied + refused)
        return others.copy(aim = aim, pieces = others.pieces + Piece(APP, slot, cell))
    }

    /** Someone is already on the app's square, so it takes the next best one. */
    fun refuseAppGuess(): Game {
        val cell = piece(APP, slot) ?: return this
        return copy(refused = refused + cell).withAppGuess(aim!!)
    }

    /** Puts a person's piece on the board, moves it, or lifts it when tapped again. */
    fun mark(player: Int, slot: Int, cell: Int): Game {
        if (piece(player, slot) == cell) return copy(pieces = pieces - Piece(player, slot, cell))
        val blocker = pieces.find { it.cell == cell }
        if (blocker != null && !(blocker.player == APP && blocker.slot == this.slot)) return this
        val marked = copy(
            pieces = pieces.filterNot { it.cell == cell || (it.player == player && it.slot == slot) } +
                Piece(player, slot, cell),
        )
        return if (blocker != null) marked.withAppGuess(aim!!) else marked
    }

    /** In a three-player game the cue giver scores 2 for each piece inside the frame. */
    fun roundPoints(player: Int): Int {
        val target = target ?: return 0
        return if (player == giver) pieces.count { Board.steps(it.cell, target) <= 1 } * 2
        else pieces.filter { it.player == player }.sumOf { Board.points(it.cell, target) }
    }

    /** The running score, including the round on screen once it has been revealed. */
    fun total(player: Int) =
        (if (player == APP) appScore else scores[player]) + if (phase == Phase.REVEAL) roundPoints(player) else 0

    fun addPoints(player: Int, points: Int) =
        if (player == APP) copy(appScore = maxOf(0, appScore + points))
        else copy(scores = scores.mapIndexed { i, old -> if (i == player) maxOf(0, old + points) else old })

    fun reveal(target: Int) = copy(target = target, phase = Phase.REVEAL)

    fun finishRound() = (0..2).fold(this) { game, p -> game.addPoints(p, roundPoints(p)) }
        .copy(phase = Phase.HOME, rounds = rounds + 1)

    fun newGame() = Game(names = names)
}

/** The rulebook's limits on cues, as far as a program can check them. */
object CueRules {
    private val colors = listOf("purple", "blue", "green", "pink", "yellow", "orange", "brown", "white", "black")
    private val words = setOf(
        "red", "grey", "gray", "light", "lighter", "dark", "darker", "bright", "brighter", "pale", "paler",
        "deeper", "left", "right", "up", "down", "above", "below", "row", "column", "top", "bottom", "edge", "corner",
    )

    fun allowed(cue: String, wordCount: Int, used: Collection<String>): Boolean {
        val clean = normal(cue)
        val parts = clean.split(' ')
        return parts.size == wordCount && parts.all { p -> p.isNotEmpty() && p.all { it.isLetter() || it == '\'' } } &&
            colors.none { it in clean } && parts.none { it in words } && used.none { normal(it) == clean }
    }

    private fun normal(cue: String) = cue.trim().lowercase()
}
