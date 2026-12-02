package com.chatwithwork.app.push

import androidx.annotation.DrawableRes
import com.chatwithwork.app.R

/**
 * What a Live Update shows, from what the server said and nothing else: no
 * percentage, no estimate, no planned stages. Its headline is the chat's
 * title where the app could ask for it ([chatTitle]). The same state drives the
 * card ([LiveCard]), its road ([LiveArtwork]) and the status bar icon.
 */
data class LivePresentation(
    val phase: String,
    val step: String? = null,
    val steps: Int = 0,
    val trail: String? = null,
    val service: String? = null,
    val services: List<String> = emptyList(),
    val agents: Int? = null,
    val pace: String? = null,
    /** Who's at work, as the server says it: `chat` draws the logo, anything else the bot. */
    val assistant: String? = null,
    /** The bot's colour, the paper of its mark (`Bot::Colours`), by name; chalk, the white sticker, when unknown. */
    val paper: String? = null,
    /**
     * The headline: the chat's title, or a bot's name and the title ([LiveTitles]),
     * with the step's words under it. Null when the app doesn't know it, and
     * the step's words lead as they always did.
     */
    val chatTitle: String? = null
) {
    enum class State { STARTING, WORKING, AGENTS, WRITING, DECISION, INPUT, FINISHED, FAILED, STOPPED, QUIET }

    /**
     * How a stretch of Android 16's road is coloured: steps walked in the live
     * colour, refused ones grey, the road ahead of the bot in the colour of
     * what it waits on, a finished road green, and a failed or stopped one flat.
     */
    enum class Tone { WALKED, REFUSED, AHEAD, WAITING, ARRIVED, FLAT }

    /** One stretch of the template's road: as long as the time its steps took, never a share of a whole. */
    data class Stretch(val length: Int, val tone: Tone)

    /**
     * The road as Android 16's template draws it ([LiveTemplate]): [stretches]
     * oldest first, and the bot (the tracker) at [at], the end of the road
     * walked. It sits at the same place however long the answer runs, with the
     * open road ahead of it, so it never creeps towards an end like progress:
     * the steps behind it get shorter as more come. Only a finished road is
     * walked to its end.
     */
    data class Road(val stretches: List<Stretch>, val at: Int) {
        val length: Int get() = stretches.sumOf { it.length }
    }

    /** One step seen, as tall as the time it took where the server says. [refused]: it failed or was turned down. */
    data class Tick(val height: Float, val refused: Boolean)

    /** The bot's face as an alpha mask for the status bar below Android 16. */
    enum class Face(@param:DrawableRes val chip: Int) {
        OPEN(R.drawable.live_chip_open),
        RIGHT(R.drawable.live_chip_right),
        LEFT(R.drawable.live_chip_left),
        DOWN(R.drawable.live_chip_down),
        UP(R.drawable.live_chip_up),
        FOCUS(R.drawable.live_chip_focus),
        WIDE(R.drawable.live_chip_wide),
        BROW(R.drawable.live_chip_brow),
        HAPPY(R.drawable.live_chip_happy),
        FLAT(R.drawable.live_chip_flat)
    }

    /**
     * The bot mark's face as the Rails app draws it (`BotMark::FACES`), for
     * Android 16's status bar chip ([LiveTemplate]), an alpha mask. Failed is
     * always flat, never crossed-out eyes. The bot itself is its [pose].
     */
    enum class Mark(@param:DrawableRes val chip: Int) {
        THINKING(R.drawable.live_mark_thinking),
        WRITING(R.drawable.live_mark_writing),
        WAITING(R.drawable.live_mark_waiting),
        HAPPY(R.drawable.live_mark_happy),
        FLAT(R.drawable.live_mark_flat)
    }

    val isWorking: Boolean get() = phase == LiveProgress.ANSWERING

    /** Steps seen, by the count or by the trail where an end message lost the count. */
    val walked: Int get() = maxOf(steps, trail?.length ?: 0)

    val state: State get() = when (phase) {
        LiveProgress.ANSWERING -> when {
            walked == 0 && step == "answer" -> State.STARTING
            (agents ?: 0) >= 2 -> State.AGENTS
            step == "write" -> State.WRITING
            else -> State.WORKING
        }

        "approval_waiting" -> State.DECISION

        "input_requested" -> State.INPUT

        "answered" -> State.FINISHED

        "failed" -> State.FAILED

        "stopped" -> State.STOPPED

        else -> State.QUIET
    }

    val face: Face get() = when (state) {
        State.STARTING -> Face.OPEN

        State.AGENTS, State.WORKING, State.WRITING -> when (step) {
            "search" -> Face.RIGHT
            "list" -> Face.LEFT
            "read", "write" -> Face.DOWN
            "use", "run" -> Face.FOCUS
            "ask" -> Face.BROW
            else -> Face.UP
        }

        State.DECISION -> Face.WIDE

        State.INPUT -> Face.BROW

        State.FINISHED -> Face.HAPPY

        // Calm on purpose: a failure may be serious, and x eyes would joke about it. Flat, never closed.
        State.FAILED, State.STOPPED, State.QUIET -> Face.FLAT
    }

    /**
     * The bot's pose ([LivePoses]), as the server maps them (`BotMark::Pose::STEPS` and `STATES`): each step's,
     * thinking before the first and while agents run, asking while it waits for the person, done when it's ready,
     * and failed (flat eyes) when it failed, was stopped, or is in a phase this build doesn't know.
     */
    val pose: String get() = when (state) {
        State.STARTING, State.AGENTS -> LivePoses.THINKING
        State.WORKING, State.WRITING -> STEP_POSES[step] ?: LivePoses.THINKING
        State.DECISION, State.INPUT -> LivePoses.ASKING
        State.FINISHED -> LivePoses.DONE
        State.FAILED, State.STOPPED, State.QUIET -> LivePoses.FAILED
    }

    /** In a person's chat it's Chat with Work's logo, which has no faces, and the words say the state. */
    val isChat: Boolean get() = assistant == "chat"

    /** The status bar's alpha mask below Android 16: the logo's silhouette, or the bot's face. */
    val cardIcon: Int get() = if (isChat) R.drawable.ic_notification else face.chip

    /** The status bar's mask in Android 16's template. */
    val templateIcon: Int get() = if (isChat) R.drawable.ic_notification else mark.chip

    /** Who walks the template's road in a person's chat: Chat with Work's mark. A bot walks it in its pose. */
    val tracker: Int? get() = if (isChat) R.drawable.ic_mark else null

    /** The paper of the bot's mark, a colour resource: only the palette's colours pass, anything else is chalk. */
    val paperColor: Int get() = PAPERS[paper] ?: PAPERS.getValue("chalk")

    val mark: Mark get() = when (state) {
        State.STARTING, State.AGENTS, State.WORKING -> if (step == "read") Mark.WRITING else Mark.THINKING

        State.WRITING -> Mark.WRITING

        State.DECISION, State.INPUT -> Mark.WAITING

        State.FINISHED -> Mark.HAPPY

        // A phase this build doesn't know: no claim of work, like its grey road.
        State.FAILED, State.STOPPED, State.QUIET -> Mark.FLAT
    }

    /**
     * The status bar chip's word beside the mark, at most seven letters: what
     * it's doing or what it needs. None once it's over, when nothing is
     * promoted, nor for a phase this build doesn't know (the chip shows the clock).
     */
    val chip: Int? get() = when (state) {
        State.DECISION -> R.string.live_update_chip_review

        State.INPUT -> R.string.live_update_chip_reply

        State.FINISHED, State.FAILED, State.STOPPED, State.QUIET -> null

        State.AGENTS -> R.string.live_update_chip_agents

        else -> when (step) {
            "search" -> R.string.live_update_chip_search
            "list" -> R.string.live_update_chip_browse
            "read" -> R.string.live_update_chip_read
            "use" -> R.string.live_update_chip_use
            "plan" -> R.string.live_update_chip_plan
            "run" -> R.string.live_update_chip_run
            "ask" -> R.string.live_update_chip_ask
            "write" -> R.string.live_update_chip_write
            else -> R.string.live_update_chip_think
        }
    }

    /**
     * The template's road: a stretch per step, as long as its tick is tall,
     * so length is time spent. Android draws a plain bar in place of more
     * than [MAX_STRETCHES] segments, so the oldest steps join into the first,
     * which keeps the whole road's time, and one is the road ahead.
     */
    val road: Road get() {
        val flat = state == State.FAILED || state == State.STOPPED || state == State.QUIET
        val walked = ticks.map { tick ->
            val tone = when {
                flat -> Tone.FLAT
                tick.refused -> Tone.REFUSED
                state == State.FINISHED -> Tone.ARRIVED
                else -> Tone.WALKED
            }
            Stretch(tick.height.toInt(), tone)
        }.let { all ->
            if (all.size < MAX_STRETCHES) {
                all
            } else {
                val older = all.dropLast(MAX_STRETCHES - 2)
                val tone = older.map { it.tone }.distinct().singleOrNull() ?: older.last().tone
                listOf(Stretch(older.sumOf { it.length }, tone)) + all.takeLast(MAX_STRETCHES - 2)
            }
        }
        val behind = walked.sumOf { it.length }
        if (state == State.FINISHED) {
            // An answer that ended before the card heard a step still arrived.
            return if (behind > 0) Road(walked, behind) else Road(listOf(Stretch(1, Tone.ARRIVED)), 1)
        }
        val ahead = Tone.WAITING.takeIf { isWaiting } ?: if (flat || state == State.FINISHED) Tone.FLAT else Tone.AHEAD
        val aheadLength = if (behind == 0) 1 else maxOf(1, behind * AHEAD_PARTS / BEHIND_PARTS)
        return Road(walked + Stretch(aheadLength, ahead), behind)
    }

    val isWaiting: Boolean get() = state == State.DECISION || state == State.INPUT

    /** The card ends in a band when it needs the person, or has gone wrong. */
    val hasBand: Boolean get() = isWaiting || state == State.FAILED

    /** The road's ticks: the trail's, or as many even ones as steps where an older server sends no trail. */
    val ticks: List<Tick> get() {
        val letters = trail ?: return List(minOf(steps, MAX_TICKS)) { Tick(EVEN_HEIGHT, false) }
        val heights =
            pace?.takeIf { it.length == letters.length }?.map { PACE_HEIGHTS[it] }?.takeIf { null !in it }
        return letters.mapIndexed { index, letter ->
            Tick(heights?.get(index) ?: EVEN_HEIGHT, letter.isUpperCase())
        }.takeLast(MAX_TICKS)
    }

    /** The trail is drawn compressed, with its origin scrolled off, from here. */
    val isDeep: Boolean get() = ticks.size >= DEEP_AFTER

    /** Services behind the bot, oldest first. The one it's in now is the words' or the held card's. */
    val stops: List<String> get() =
        services.distinct().filter { it != service && LiveServices.of(it) != null }.takeLast(MAX_STOPS)

    /** Bots drawn side by side on a fork, and the rest, which read as `+n`. */
    val agentBots: Int get() = minOf(agents ?: 0, MAX_AGENT_BOTS)
    val moreAgents: Int get() = maxOf((agents ?: 0) - MAX_AGENT_BOTS, 0)

    /** The words before and after [service]'s logo: "Searching" and "Drive", or null when they don't name it. */
    fun split(message: String): Pair<String, String>? {
        val name = LiveServices.of(service)?.name?.takeIf { it.isNotEmpty() } ?: return null
        return listOf(" in $name", " $name").firstNotNullOfOrNull { suffix ->
            message.takeIf { it.endsWith(suffix) && it.length > suffix.length }
                ?.let { it.removeSuffix(suffix) to name }
        }
    }

    val headline: Int get() = when (phase) {
        "answered" -> R.string.live_update_ready

        "approval_waiting" -> R.string.live_update_approval

        "input_requested" -> R.string.live_update_input

        "failed" -> R.string.live_update_failed

        "stopped" -> R.string.live_update_stopped

        "answering" -> when (step) {
            "search" -> R.string.live_update_searching
            "list" -> R.string.live_update_browsing
            "read" -> R.string.live_update_reading
            "use" -> R.string.live_update_using_tools
            "plan" -> R.string.live_update_planning
            "run" -> R.string.live_update_running
            "ask" -> R.string.live_update_asking
            "write" -> R.string.live_update_writing
            else -> R.string.live_update_answering
        }

        else -> R.string.live_update_unknown
    }

    /**
     * What TalkBack is given for the card, in every state: the chat's title
     * first where the app knows it and the person shows words in notifications
     * ([chatTitle] is null otherwise), else [fallback] (the organization, as the
     * card heads itself), then the step's words ([step]) and [text] (steps, or
     * what it waits for).
     */
    fun spoken(step: String, text: String?, fallback: String): String =
        listOfNotNull(chatTitle ?: fallback.takeIf { it.isNotBlank() }, step, text?.takeIf { it.isNotBlank() })
            .distinct()
            .joinToString(". ")

    /**
     * The collapsed card's one line: the chat's title, then the step's words,
     * cut at the end where there's no room, so the title is the last to go.
     */
    fun collapsedLine(step: String): String = listOfNotNull(chatTitle, step).joinToString(" · ")

    /** Only a working step uses the server's content-free activity label. */
    fun title(message: String?, string: (Int) -> String): String {
        val named = LiveServices.of(service)?.name?.takeIf { it.isNotEmpty() }
        return when {
            state == State.STARTING -> string(R.string.live_update_starting)
            isWorking -> message?.trim()?.takeIf { it.isNotEmpty() } ?: string(headline)
            state == State.DECISION && named != null -> string(R.string.live_update_approval_in).format(named)
            else -> string(headline)
        }
    }

    /** The one button a card carries, when it needs the person. It only ever opens the chat. */
    val action: Int? get() = when (state) {
        State.DECISION -> R.string.live_update_review
        State.INPUT -> R.string.live_update_reply
        State.FAILED -> R.string.live_update_open
        else -> if (phase in KNOWN_PHASES) null else R.string.live_update_open
    }

    val color: Int get() = when (phase) {
        "answered" -> R.color.lw_positive_ink
        "approval_waiting", "input_requested" -> R.color.lw_attention_ink
        "failed" -> R.color.lw_negative_ink
        "stopped" -> R.color.lw_ink_muted
        "answering" -> R.color.lw_live_ink
        else -> R.color.lw_ink_muted
    }

    companion object {
        private const val MAX_TICKS = 48

        /** `BotMark::Pose::STEPS`, the pose of each step; `bot_poses.json` carries the same, which a test checks. */
        val STEP_POSES = mapOf(
            "answer" to "thinking",
            "run" to "thinking",
            "search" to "searching",
            "list" to "reading",
            "read" to "reading",
            "use" to "using",
            "write" to "writing",
            "make" to "writing",
            "plan" to "planning",
            "ask" to "asking"
        )

        /** The Rails app's `Bot::Colours::PALETTE` by name, as colour resources the same in both themes. */
        val PAPERS = mapOf(
            "chalk" to R.color.bot_paper_chalk,
            "peach" to R.color.bot_paper_peach,
            "sand" to R.color.bot_paper_sand,
            "sage" to R.color.bot_paper_sage,
            "mist" to R.color.bot_paper_mist,
            "lilac" to R.color.bot_paper_lilac,
            "rose" to R.color.bot_paper_rose,
            "stone" to R.color.bot_paper_stone
        )

        /** Android 16 draws one plain bar in place of more segments than this. */
        private const val MAX_STRETCHES = 10

        /** Where the bot stands on the template's road: two parts walked to one ahead, always. */
        private const val BEHIND_PARTS = 2
        private const val AHEAD_PARTS = 1

        private const val DEEP_AFTER = 24
        private const val MAX_STOPS = 5
        private const val MAX_AGENT_BOTS = 3
        private const val EVEN_HEIGHT = 14f
        private val PACE_HEIGHTS = mapOf('1' to 6f, '2' to 13f, '3' to 21f, '4' to 29f)
        private val KNOWN_PHASES = setOf("answering", "approval_waiting", "input_requested", "answered", "stopped")
    }
}
