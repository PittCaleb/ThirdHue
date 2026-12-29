package com.mockingbird.thirdhue

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import java.time.Duration
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class BrainException(message: String) : Exception(message)

/** Claude's guesses and two-word cues. Its one-word cues are stored in CueStock. Calls block, so keep them off the main thread. */
class Brain(
    apiKey: String,
    private val model: String = "claude-haiku-5-5",
) {
    private val client: AnthropicClient =
        AnthropicOkHttpClient.builder().apiKey(apiKey).timeout(Duration.ofSeconds(40)).build()

    @Serializable private data class Guess(val color: String)
    @Serializable private data class Numbered(val square: Int, val color: String)
    @Serializable private data class Guesses(val guesses: List<Numbered>)
    @Serializable private data class Cues(val cues: List<String>)

    /** Where Claude would like to put its piece. The game moves it if the square is taken. */
    fun guess(cues: List<String>, mine: Int?, others: List<Int>): Int {
        val text = buildString {
            append("Cue: \"${cues[0]}\"")
            if (cues.size > 1) {
                append("\nSecond cue, for the same color: \"${cues[1]}\"")
                mine?.let { append("\nAfter the first cue you guessed ${describe(it)}. The cue giver saw that before choosing the second cue.") }
            }
            if (others.isNotEmpty()) append("\nAnother player's guesses, which may be wrong: ${others.joinToString { describe(it) }}")
        }
        // Claude occasionally answers badly, so try twice before bothering the players.
        return parseGuess(ask(GUESS_RULES, text, ONE_COLOR))
            ?: ask(GUESS_RULES, text, ONE_COLOR).let { parseGuess(it) ?: throw BrainException("Claude's answer didn't make sense: ${it.take(120)}") }
    }

    /**
     * A two-word cue that should pull the players from where they guessed to the target. Each idea is
     * tried on a fresh guesser that can't see the answer, and the one that lands closest wins.
     */
    fun secondCue(target: Int, first: String, guesses: List<Int>, used: List<String>): String {
        val ask = buildString {
            append("The color: ${describe(target)}\nYour one-word cue was \"$first\".\n")
            guesses.forEach { append("A player guessed ${describe(it)}. The real color is ${difference(it, target)}.\n") }
            append("\nGive 8 different TWO-word cues (exactly two words each), best first. ")
            append("Pick real things whose own color corrects those guesses, never words that say which way to move.")
            if (used.isNotEmpty()) append("\nAlready used this game, so not allowed: ${used.joinToString()}.")
        }
        repeat(2) {
            val cues = json.decodeFromString<Cues>(ask(CUE_RULES, ask, CUES)).cues
                .map { it.trim() }.filter { CueRules.allowed(it, 2, used) }
            if (cues.isNotEmpty()) {
                val landed = tryOut(cues.map { "Cue: \"$first\"\nSecond cue, for the same color: \"$it\"" })
                return pickCue(cues, landed, target)
            }
        }
        throw BrainException("Claude couldn't think of a legal cue. Try again.")
    }

    /** Guesses for several unrelated squares in one call, by position. Any that Claude skipped are missing. */
    private fun tryOut(prompts: List<String>): Map<Int, Int> {
        val text = "These are ${prompts.size} separate, unrelated secret squares. Give one color for each, with its number.\n\n" +
            prompts.mapIndexed { i, p -> "Square ${i + 1}\n$p" }.joinToString("\n\n")
        return parseGuesses(ask(GUESS_RULES, text, MANY_COLORS))
    }

    private fun ask(system: String, user: String, schema: JsonOutputFormat.Schema): String {
        val message = client.messages().create(
            MessageCreateParams.builder()
                .model(model)
                .maxTokens(8000L)
                .system(system)
                .addUserMessage(user)
                .outputConfig(
                    OutputConfig.builder()
                        .effort(OutputConfig.Effort.LOW)
                        .format(JsonOutputFormat.builder().schema(schema).build())
                        .build(),
                )
                .build(),
        )
        val stop = message.stopReason().orElse(null)
        if (stop != StopReason.END_TURN) throw BrainException("Claude didn't finish its answer ($stop). Try again.")
        return message.content().mapNotNull { it.text().orElse(null)?.text() }.last()
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val HEX = Regex("(?<![0-9A-Fa-f])[0-9A-Fa-f]{6}(?![0-9A-Fa-f])")

        /** Claude names a color and the app finds the closest square. */
        private fun square(color: String) = HEX.find(color)?.let { Board.nearest(labOf(it.value.toInt(16))) }

        internal fun parseGuess(reply: String): Int? =
            runCatching { square(json.decodeFromString<Guess>(reply).color) }.getOrNull()

        internal fun parseGuesses(reply: String): Map<Int, Int> =
            runCatching { json.decodeFromString<Guesses>(reply).guesses }.getOrDefault(emptyList())
                .mapNotNull { g -> square(g.color)?.let { g.square - 1 to it } }.toMap()

        /** The cue whose trial guess landed closest. Cues come best first, so without any trials take the first. */
        internal fun pickCue(cues: List<String>, landed: Map<Int, Int>, target: Int): String =
            cues.indices.filter { it in landed }.minByOrNull { Board.miss(landed.getValue(it), target) }?.let { cues[it] } ?: cues[0]

        fun describe(cell: Int) = "${Board.name(cell)} (${Board.hex(cell)})"

        private const val INTRO = "You are playing the board game Hues and Cues with two adults in the US. The board is " +
            "a grid of 480 printed color squares. One player describes a secret square with a one-word cue, then a " +
            "two-word cue, and the others guess the square."

        /** How the target differs from a guess, in words the model can act on. */
        fun difference(guess: Int, target: Int): String {
            val from = Board.lab[guess]
            val to = Board.lab[target]
            val parts = buildList {
                if (to.l - from.l > 0.03) add("lighter")
                if (to.l - from.l < -0.03) add("darker")
                if (to.chroma - from.chroma > 0.025) add("more vivid")
                if (to.chroma - from.chroma < -0.025) add("more muted")
                if (to.a - from.a > 0.025) add("redder")
                if (to.a - from.a < -0.025) add("greener")
                if (to.b - from.b > 0.025) add("yellower")
                if (to.b - from.b < -0.025) add("bluer")
            }
            return when {
                Board.steps(guess, target) <= 1 -> "almost exactly that, so keep them there"
                parts.isEmpty() -> "very slightly different"
                else -> parts.joinToString(", ")
            }
        }

        private const val GUESS_ADVICE = "Think of the most typical color of the thing itself, the one most people would " +
            "point to, not the literal name of a paint. If it has several colors, use the one people think of first. " +
            "When there are two cues, both describe one color: usually the second corrects guesses made after the first."

        private const val GUESS_RULES = "$INTRO\n\nYou are guessing. $GUESS_ADVICE\n\nThe board is printed, so its colors are a " +
            "little muted. It has no white, grey or black. Answer with one hex color such as #A1B2C3 for each " +
            "secret square. Two cues for the same square still get one color: the single shade that fits both together."

        private const val CUE_RULES = "$INTRO\n\nYou are giving the cues. You score when the others land on the exact " +
            "square or right beside it, so choose things nearly everyone pictures in one specific shade: foods, animals, " +
            "plants, materials, places, brands, characters. Be playful, but accuracy comes first.\n\nRules for cues:\n" +
            "- Never use the words purple, blue, green, red, pink, yellow, orange, brown, white, black or grey, even " +
            "inside a longer word such as blueberry. Names like lavender or teal are fine.\n" +
            "- Never say lighter, darker or anything about where the square is on the board.\n" +
            "- Avoid things likely to be in the room, such as furniture, clothes and drinks on the table.\n" +
            "- Only use things nearly every adult knows. No paint or pigment names such as verdigris, and no " +
            "obscure minerals or flowers.\n" +
            "- Letters only: no digits, hyphens or punctuation."

        private val STRING = mapOf("type" to "string")
        private val STRINGS = mapOf("type" to "array", "items" to STRING)
        private val ONE_COLOR = schema("color" to STRING)
        private val MANY_COLORS = schema(
            "guesses" to mapOf(
                "type" to "array",
                "items" to objectOf("square" to mapOf("type" to "integer"), "color" to STRING),
            ),
        )
        private val CUES = schema("cues" to STRINGS)
        private fun objectOf(vararg fields: Pair<String, Any>) = mapOf(
            "type" to "object",
            "properties" to mapOf(*fields),
            "required" to fields.map { it.first },
            "additionalProperties" to false,
        )

        private fun schema(vararg fields: Pair<String, Any>): JsonOutputFormat.Schema =
            JsonOutputFormat.Schema.builder()
                .putAllAdditionalProperties(objectOf(*fields).mapValues { JsonValue.from(it.value) })
                .build()
    }
}
