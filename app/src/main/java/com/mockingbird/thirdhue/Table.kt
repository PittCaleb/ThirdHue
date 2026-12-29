package com.mockingbird.thirdhue

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Holds the current game, saves it after every change, and runs the calls to Claude. */
class Table(app: Application) : AndroidViewModel(app) {
    private val file = File(app.filesDir, "game.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val keyBox = KeyBox(app)
    private var brain: Brain? = null
    private val stock by lazy { CueStock.load() }
    private var job: Job? = null
    private var retry: (() -> Unit)? = null

    /** Stored cues already played on this tablet. Kept across games until every one has been used. */
    private val usedFile = File(app.filesDir, "used-cues.json")
    private var used: Set<String> = runCatching { json.decodeFromString<Set<String>>(usedFile.readText()) }.getOrDefault(emptySet())

    var game by mutableStateOf(load())
        private set
    var thinking by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** The last few characters of the saved API key, which is all that is ever shown. Null without a key. */
    var keyEnding by mutableStateOf<String?>(null)
        private set
    var inSettings by mutableStateOf(false)
        private set

    init {
        keyBox.load()?.let(::use)
    }

    private fun use(key: String) {
        brain = Brain(key)
        keyEnding = key.takeLast(4)
    }

    /** False if it doesn't look like a key. */
    fun saveKey(typed: String): Boolean {
        val key = typed.filterNot { it.isWhitespace() }
        if (!KeyBox.looksRight(key)) return false
        keyBox.save(key)
        use(key)
        return true
    }

    fun removeKey() {
        keyBox.clear()
        brain = null
        keyEnding = null
    }

    fun showSettings(show: Boolean) {
        inSettings = show
        if (thinking == null) error = null
    }

    private fun load(): Game = runCatching { json.decodeFromString<Game>(file.readText()) }.getOrDefault(Game())

    fun update(change: (Game) -> Game) {
        game = change(game)
        file.writeText(json.encodeToString(Game.serializer(), game))
    }

    fun start(giver: Int) {
        update { it.startRound(giver) }
        if (giver == APP) appFirstCue()
    }

    fun abandonRound() {
        job?.cancel()
        thinking = null
        error = null
        update { it.copy(phase = Phase.HOME) }
    }

    /** A person's cue: ask Claude first, and only move the game on once there is an answer. */
    fun humanCue(cue: String) = think("Claude is looking at the board") { claude ->
        val g = game
        val others = g.pieces.filter { it.player != APP }.map { it.cell }
        val aim = io { claude.guess(g.cues + cue, g.piece(APP, 1), others) }
        // Keep pieces that were marked while Claude was thinking.
        update { it.withCue(cue.trim()).withAppGuess(aim) }
    }

    private fun appFirstCue() {
        val pick = stock.pick(used, game.usedCues)
        if (pick == null) {
            error = "This build has no stored cues."
            return
        }
        used = pick.used
        usedFile.writeText(json.encodeToString(used))
        update { it.copy(target = pick.cell).withCue(pick.cue) }
    }

    fun appSecondCue() = think("Claude is choosing a two-word cue") { claude ->
        val g = game
        val cue = io { claude.secondCue(g.target!!, g.cues[0], g.pieces.filter { it.slot == 1 }.map { it.cell }, g.usedCues) }
        update { it.withCue(cue) }
    }

    /** The cue broke a rule only the players can judge, such as naming something in the room. */
    fun replaceAppCue() {
        if (game.phase == Phase.SECOND_GUESS) {
            update { g -> g.copy(cues = g.cues.take(1), pieces = g.pieces.filter { it.slot == 1 }, phase = Phase.FIRST_GUESS) }
            appSecondCue()
        } else {
            update { it.startRound(APP) }
            appFirstCue()
        }
    }

    fun tryAgain() = retry?.invoke()

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun think(what: String, work: suspend (Brain) -> Unit) {
        if (thinking != null) return
        error = null
        val claude = brain
        if (claude == null) {
            error = "Claude needs an API key for this."
            return
        }
        retry = { think(what, work) }
        thinking = what
        job = viewModelScope.launch {
            try {
                work(claude)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = explain(e)
            }
            thinking = null
        }
    }

    private fun explain(e: Exception) = when (e) {
        is BrainException -> e.message!!
        is UnauthorizedException -> "Claude rejected the API key. Check it in Settings."
        is PermissionDeniedException -> "The API key isn't allowed to use this model."
        is RateLimitException -> "Claude is busy or the key hit its limit. Wait a moment and try again."
        is AnthropicServiceException -> "Claude had a problem (${e.statusCode()}): ${e.message}"
        is AnthropicIoException -> "Can't reach Claude. Check the tablet's Wi-Fi."
        else -> "Something went wrong: ${e.message}"
    }
}
