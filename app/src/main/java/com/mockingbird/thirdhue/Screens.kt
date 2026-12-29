package com.mockingbird.thirdhue

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF17181C)
private val Panel = Color(0xFF2A2C33)
private val Ink = Color(0xFFF4F1EA)
private val Quiet = Color(0xFFB4B2AC)
private val Accent = Color(0xFFF2C14E)
private val Warn = Color(0xFFFF9B85)
private val shape = RoundedCornerShape(10.dp)

@Composable
private fun Label(text: String, size: TextUnit = 20.sp, color: Color = Ink, bold: Boolean = false, modifier: Modifier = Modifier) =
    BasicText(text, modifier, TextStyle(color, size, if (bold) FontWeight.Bold else FontWeight.Normal))

@Composable
private fun Btn(text: String, main: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val fill = if (main && enabled) Accent else Panel
    Box(
        Modifier.height(56.dp).clip(shape).background(fill).clickable(enabled) { onClick() }.padding(horizontal = 20.dp),
        Alignment.Center,
    ) { Label(text, 20.sp, if (!enabled) Quiet.copy(alpha = 0.5f) else if (main) Night else Ink, bold = main) }
}

/** The one obvious thing to do next. */
@Composable
private fun BigBtn(text: String, onClick: () -> Unit) =
    Box(
        Modifier.height(88.dp).clip(shape).background(Accent).clickable { onClick() }.padding(horizontal = 44.dp),
        Alignment.Center,
    ) { Label(text, 34.sp, Night, bold = true) }

/** Something rarely wanted: plain small text, but still easy to tap. */
@Composable
private fun QuietBtn(text: String, onClick: () -> Unit) =
    Box(
        Modifier.height(48.dp).clip(shape).clickable { onClick() }.padding(horizontal = 12.dp),
        Alignment.Center,
    ) { Label(text, 16.sp, Quiet) }

@Composable
private fun Field(value: String, hint: String, width: Dp, onDone: () -> Unit = {}, onChange: (String) -> Unit) =
    BasicTextField(
        value, { onChange(it.take(40)) }, Modifier.width(width),
        textStyle = TextStyle(Ink, 26.sp), singleLine = true, cursorBrush = SolidColor(Accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { inner ->
            Box(Modifier.height(56.dp).background(Panel, shape).padding(horizontal = 16.dp), Alignment.CenterStart) {
                if (value.isEmpty()) Label(hint, 22.sp, Quiet)
                inner()
            }
        },
    )

@Composable
fun App(table: Table) {
    val game = table.game
    Box(Modifier.fillMaxSize().background(Night).padding(10.dp)) {
        if (game.phase == Phase.HOME) Home(table) else key(game.rounds) { Round(table) }
        Scoreboard(game, Modifier.align(Alignment.TopEnd))
        // On top of the round rather than instead of it, so a half-typed cue is still there afterwards.
        if (table.inSettings) Settings(table)
    }
}

@Composable
private fun Settings(table: Table) {
    val links = LocalUriHandler.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var key by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val save = {
        wrong = !table.saveKey(key)
        if (!wrong) {
            key = ""
            keyboard?.hide()
            focus.clearFocus()
        }
    }
    BackHandler { table.showSettings(false) }
    Column(
        // Swallows taps, so they don't reach the board underneath.
        Modifier.fillMaxSize().background(Night).pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 40.dp, vertical = 20.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Label("Settings", 44.sp, Accent, bold = true)
        val ending = table.keyEnding
        Label(if (ending == null) "Claude API key: none yet" else "Claude API key: saved, ending in $ending", 24.sp)
        Line {
            BasicTextField(
                key, { key = it.take(300); wrong = false }, Modifier.width(620.dp),
                textStyle = TextStyle(Ink, 22.sp), singleLine = true, cursorBrush = SolidColor(Accent),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, false, KeyboardType.Password, ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                decorationBox = { inner ->
                    Box(Modifier.height(56.dp).background(Panel, shape).padding(horizontal = 16.dp), Alignment.CenterStart) {
                        if (key.isEmpty()) Label(if (ending == null) "Paste or type your key" else "Enter a new key to replace it", 22.sp, Quiet)
                        inner()
                    }
                },
            )
            Btn("Save", main = true, enabled = key.isNotBlank()) { save() }
            if (ending != null) Btn("Remove") { table.removeKey() }
        }
        if (wrong) Label("That doesn't look like a Claude API key. It should start with sk-ant-.", 18.sp, Warn)
        Label("Claude uses it to guess from your cues and to write its two-word cues. Your Anthropic account pays for each one.", 18.sp, Quiet)
        Label("It's encrypted on this tablet and only sent to Anthropic.", 18.sp, Quiet)
        Line {
            Btn("Back to the game", main = ending != null) { table.showSettings(false) }
            Btn("Get a key") { runCatching { links.openUri("https://platform.claude.com/settings/keys") } }
        }
        Spacer(Modifier.weight(1f))
        Label("Version ${BuildConfig.VERSION_NAME}, ${BuildConfig.BUILD_DATE}", 18.sp)
        Label("Made by Caleb Cohen. Free and open source, under the MIT License.", 18.sp, Quiet)
        Line {
            Btn("github.com/PittCaleb/ThirdHue") { runCatching { links.openUri("https://github.com/PittCaleb/ThirdHue") } }
            Label("An unofficial fan project, not connected to the makers of Hues and Cues.", 16.sp, Quiet)
        }
    }
}

/** The running score, on every screen. */
@Composable
private fun Scoreboard(game: Game, modifier: Modifier) =
    Row(
        modifier.background(Panel, shape).padding(horizontal = 16.dp, vertical = 4.dp),
        Arrangement.spacedBy(20.dp), Alignment.CenterVertically,
    ) {
        (0..2).forEach { p ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label(game.name(p).take(10), 14.sp, Quiet)
                Label("${game.total(p)}", 26.sp, bold = true)
            }
        }
    }

@Composable
private fun Home(table: Table) {
    val game = table.game
    var asking by remember { mutableStateOf(false) }
    var fixing by remember { mutableStateOf(false) }
    val next = if (game.rounds == 0) null else (game.giver + 1) % 3
    Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 20.dp), Arrangement.spacedBy(20.dp)) {
        Label("Third Hue", 44.sp, Accent, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Label("Clockwise around the table:", 22.sp, Quiet)
            listOf(0, 1).forEach { i ->
                Field(game.names[i], "Player ${i + 1}", 240.dp) { text ->
                    table.update { g -> g.copy(names = g.names.toMutableList().also { it[i] = text }) }
                }
            }
            Label("then Claude", 22.sp, Quiet)
        }
        when {
            game.rounds >= 6 -> {
                Label("That was everyone's second cue, so the game is over.", 28.sp)
                BigBtn("New game") { table.update { it.newGame() } }
                Line {
                    Label("Or play on with cues from:", 16.sp, Quiet)
                    (0..2).forEach { p -> QuietBtn(game.name(p)) { table.start(p) } }
                }
            }
            next == null -> {
                Label("Round 1 of 6. Who gives the cues?", 28.sp)
                Line { (0..2).forEach { p -> Btn(game.name(p)) { table.start(p) } } }
            }
            else -> {
                Label("Round ${game.rounds + 1} of 6", 28.sp)
                BigBtn("Next round: ${game.name(next)} gives the cues") { table.start(next) }
                Line {
                    Label("Or cues from:", 16.sp, Quiet)
                    (0..2).filter { it != next }.forEach { p -> QuietBtn(game.name(p)) { table.start(p) } }
                }
            }
        }
        if (table.keyEnding == null) Line {
            Label("Claude can't guess or give two-word cues without an API key.", 18.sp, Warn)
            Btn("Add a key") { table.showSettings(true) }
        }
        Spacer(Modifier.weight(1f))
        if (fixing) Line {
            (0..2).forEach { p ->
                Btn("−") { table.update { it.addPoints(p, -1) } }
                Label("${game.name(p).take(10)} ${game.total(p)}", 20.sp)
                Btn("+") { table.update { it.addPoints(p, 1) } }
            }
            Btn("Done", main = true) { fixing = false }
        } else if (asking) Line {
            Label("Clear the score and start over?", 18.sp, Quiet)
            Btn("Keep playing") { asking = false }
            QuietBtn("Yes, new game") { asking = false; table.update { it.newGame() } }
        } else Line {
            QuietBtn("Settings") { table.showSettings(true) }
            QuietBtn("Fix scores") { fixing = true }
            if (game.rounds in 1..5) QuietBtn("New game") { asking = true }
        }
    }
}

@Composable
private fun Round(table: Table) {
    val game = table.game
    val people = game.guessers.filter { it != APP }
    var marking by remember { mutableIntStateOf(people.first()) }
    var pick by remember { mutableStateOf<Int?>(null) }
    var revealing by remember { mutableStateOf(false) }
    val humanCue = game.giver != APP
    val markable = game.phase != Phase.REVEAL && !(game.giver == APP && game.phase == Phase.FIRST_CUE)

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(224.dp)) {
            when {
                game.phase == Phase.REVEAL -> Result(table)
                revealing -> PickTarget(pick, { revealing = false; pick = null }) { table.update { it.reveal(pick!!) } }
                humanCue -> HumanRound(table) { revealing = true }
                else -> AppRound(table, marking) { marking = it }
            }
        }
        BoardView(
            game, if (revealing) pick else null, Modifier.fillMaxWidth().weight(1f),
        ) { cell ->
            when {
                revealing -> pick = cell
                markable && table.thinking == null -> {
                    table.update { it.mark(marking, it.slot, cell) }
                    // Move on to whoever hasn't been marked yet.
                    people.find { table.game.piece(it, table.game.slot) == null }?.let { marking = it }
                }
            }
        }
    }
}

@Composable
private fun Status(table: Table) {
    table.thinking?.let { Label("$it…", 24.sp, Accent) }
    table.error?.let {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (table.keyEnding == null) Btn("Add a key", main = true) { table.showSettings(true) }
            else Btn("Try again", main = true) { table.tryAgain() }
            Label(it, 18.sp, Warn)
        }
    }
}

@Composable
private fun Line(content: @Composable RowScope.() -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun HumanRound(table: Table, onReveal: () -> Unit) {
    val game = table.game
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val other = game.guessers.first { it != APP }
    val idle = table.thinking == null
    val first = game.phase == Phase.FIRST_CUE
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(28.dp)) {
        game.piece(APP, game.slot)?.let { Guess(if (game.slot == 1) "Claude's first piece" else "Claude's second piece", it) }
        Column(Modifier.fillMaxHeight(), Arrangement.spacedBy(10.dp)) {
            if (game.phase == Phase.SECOND_GUESS) {
                Label("“${game.cues[0]}”, then “${game.cues[1]}”", 26.sp)
                Label("Tap the board to show Claude where ${game.name(other)} went.", 18.sp, Quiet)
            } else key(game.phase) {
                var text by remember { mutableStateOf("") }
                val send = { if (text.isNotBlank() && idle) { keyboard?.hide(); focus.clearFocus(); table.humanCue(text) } }
                Label(
                    if (first) "${game.name(game.giver)}, what's your one-word cue?"
                    else "“${game.cues[0]}”. What's the two-word cue?", 26.sp,
                )
                Line {
                    Field(text, if (first) "One word" else "Two words", 420.dp, send) { text = it }
                    Btn("Guess", main = true, enabled = idle && text.isNotBlank()) { send() }
                }
            }
            Line {
                if (!first) {
                    Btn("Square is taken", enabled = idle) { table.update { it.refuseAppGuess() } }
                    Btn(
                        if (game.phase == Phase.FIRST_GUESS) "No second cue" else "Score it",
                        main = game.phase == Phase.SECOND_GUESS, enabled = idle,
                    ) { keyboard?.hide(); focus.clearFocus(); onReveal() }
                } else Label("Optional: tap where ${game.name(other)} already guessed.", 18.sp, Quiet)
                Btn("Quit round") { table.abandonRound() }
            }
            Status(table)
        }
    }
}

@Composable
private fun Guess(title: String, cell: Int) = Column(Modifier.width(230.dp).fillMaxHeight()) {
    Label(title, 18.sp, Quiet)
    Label(Board.name(cell), 84.sp, Accent, bold = true)
    Box(Modifier.fillMaxWidth().height(40.dp).background(Color(0xFF000000 or Board.rgb[cell].toLong()), shape))
}

@Composable
private fun AppRound(table: Table, marking: Int, onMark: (Int) -> Unit) {
    val game = table.game
    val idle = table.thinking == null
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
        if (game.cues.isNotEmpty()) {
            Label(if (game.cues.size == 1) "Claude's cue" else "Claude's second cue, after “${game.cues[0]}”", 18.sp, Quiet)
            Label(game.cues.last(), 56.sp, Accent, bold = true)
            Line {
                Label("Tap the board to mark", 18.sp, Quiet)
                game.guessers.forEach { Btn((if (it == marking) "● " else "○ ") + game.name(it)) { onMark(it) } }
                val first = game.phase == Phase.FIRST_GUESS
                if (first) Btn("Second cue", main = true, enabled = idle) { table.appSecondCue() }
                Btn(if (first) "Reveal now" else "Reveal", main = !first, enabled = idle) { table.update { it.reveal(it.target!!) } }
                Btn("Cue not allowed", enabled = idle) { table.replaceAppCue() }
                Btn("Quit round") { table.abandonRound() }
            }
        } else Btn("Quit round") { table.abandonRound() }
        Status(table)
    }
}

@Composable
private fun PickTarget(pick: Int?, onBack: () -> Unit, onDone: () -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Label("Tap the secret color on the board.", 28.sp)
        Label(pick?.let { Board.name(it) } ?: "…", 56.sp, Accent, bold = true)
        Line {
            Btn("Score it", main = true, enabled = pick != null, onClick = onDone)
            Btn("Back", onClick = onBack)
        }
    }

@Composable
private fun Result(table: Table) {
    val game = table.game
    val target = game.target ?: return
    val marked = game.pieces.count { it.player != APP }
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(28.dp)) {
        Guess("Center the frame on", target)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("This round", 18.sp, Quiet)
            Label((0..2).joinToString("     ") { "${game.name(it).take(10)} +${game.roundPoints(it)}" }, 30.sp, bold = true)
            Label(
                "${game.name(game.giver)} gets 2 for each piece inside the frame." +
                    if (marked == (if (game.giver == APP) 2 else 1) * game.cues.size) "" else " Only pieces marked here are counted.",
                18.sp, Quiet,
            )
            Line {
                BigBtn("Next round") { table.update { it.finishRound() } }
                QuietBtn("Not right? Quit and score by hand") { table.abandonRound() }
            }
        }
    }
}

@Composable
private fun BoardView(game: Game, pick: Int?, modifier: Modifier, onTap: (Int) -> Unit) {
    val measurer = rememberTextMeasurer(cacheSize = 80)
    val tap by rememberUpdatedState(onTap)
    val left = 26.dp
    val top = 20.dp
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { at ->
                val col = ((at.x - left.toPx()) / ((size.width - left.toPx()) / Board.COLS))
                val row = ((at.y - top.toPx()) / ((size.height - top.toPx()) / Board.ROWS))
                if (col >= 0 && row >= 0 && col < Board.COLS && row < Board.ROWS) tap(row.toInt() * Board.COLS + col.toInt())
            }
        },
    ) {
        val w = (size.width - left.toPx()) / Board.COLS
        val h = (size.height - top.toPx()) / Board.ROWS
        fun corner(cell: Int) = Offset(left.toPx() + Board.col(cell) * w, top.toPx() + Board.row(cell) * h)
        fun centered(text: String, style: TextStyle, at: Offset) {
            val t = measurer.measure(text, style)
            drawText(t, topLeft = Offset(at.x - t.size.width / 2f, at.y - t.size.height / 2f))
        }
        val label = TextStyle(Quiet, 13.sp)
        repeat(Board.COLS) { centered("${it + 1}", label, Offset(left.toPx() + (it + 0.5f) * w, top.toPx() / 2)) }
        repeat(Board.ROWS) { centered("${'A' + it}", label, Offset(left.toPx() / 2, top.toPx() + (it + 0.5f) * h)) }
        repeat(Board.SIZE) { cell ->
            drawRect(Color(0xFF000000 or Board.rgb[cell].toLong()), corner(cell), Size(w - 1.5f, h - 1.5f))
        }
        (if (game.phase == Phase.REVEAL) game.target else pick)?.let { t ->
            val c = corner(t)
            drawRect(Color.White, Offset(c.x - w, c.y - h), Size(3 * w, 3 * h), style = Stroke(4.dp.toPx()))
            drawRect(Color.Black, c, Size(w, h), style = Stroke(4.dp.toPx()))
        }
        game.pieces.forEach { p ->
            val at = corner(p.cell) + Offset(w / 2, h / 2)
            val mine = p.player == APP
            val now = p.slot == game.slot || game.phase == Phase.REVEAL
            drawCircle(if (mine) Color.White else Color.Black, h * 0.44f, at, alpha = if (now) 1f else 0.6f)
            centered(game.initial(p.player), TextStyle(if (mine) Color.Black else Color.White, 17.sp, FontWeight.Bold), at)
        }
    }
}
