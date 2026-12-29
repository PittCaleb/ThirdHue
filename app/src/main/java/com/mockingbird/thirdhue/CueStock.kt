package com.mockingbird.thirdhue

import kotlin.random.Random

/** The one-word cues stored in the app: five for each square, best first (cues.tsv). */
class CueStock(private val cues: Map<Int, List<String>>) {
    data class Pick(val cell: Int, val cue: String, val used: Set<String>)

    val size get() = cues.values.sumOf { it.size }
    val squares get() = cues.keys

    /**
     * Picks a random square, then its next unused cue, moving to another square when that one is used
     * up. Starts over once everything has been used. Cues already heard this game are passed over.
     */
    fun pick(used: Set<String>, heard: Collection<String>, random: Random = Random): Pick? {
        val order = cues.keys.shuffled(random)
        fun next(used: Set<String>) = order.firstNotNullOfOrNull { cell ->
            cues.getValue(cell).find { id(cell, it) !in used && CueRules.allowed(it, 1, heard) }
                ?.let { Pick(cell, it, used + id(cell, it)) }
        }
        return next(used) ?: next(emptySet())
    }

    fun all() = cues.flatMap { (cell, list) -> list.map { cell to it } }

    companion object {
        private fun id(cell: Int, cue: String) = "${Board.name(cell)} $cue"

        fun load() = CueStock(
            CueStock::class.java.getResourceAsStream("/cues.tsv")?.bufferedReader()?.use { r ->
                r.readLines().filter { it.isNotBlank() }.map { it.split("\t") }
                    .associate { Board.parse(it[0])!! to it.drop(1) }
            }.orEmpty(),
        )
    }
}
