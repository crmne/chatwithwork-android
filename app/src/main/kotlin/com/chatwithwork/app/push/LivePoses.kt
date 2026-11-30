package com.chatwithwork.app.push

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.annotation.ColorInt
import com.chatwithwork.app.R
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A bot at work, as the web draws it (`BotMark::Pose` in crmne/chatwithwork,
 * docs/ui/native-apps.md there, "What a bot is doing, on the phones"): one of
 * nine little scenes of the bot with the thing it works with in front of it,
 * in whole frames shown [Pose.pace] seconds each. The squares come from the
 * server's own `BotMark::Pose.export`, bundled as `res/raw/bot_poses.json` by
 * `script/bot-poses`, so the Live Update draws exactly what the web draws.
 *
 * Five kinds of square, the same in both themes, like the mark: ink (`#`,
 * black), the bot's paper (`o`, its colour, white for the assistant), a
 * thing's paper (`w`, white), faded ink (`f`, black at 30%), and nothing.
 * Under every frame the bot's own squares ([Catalog.bubble]) are filled with its
 * paper and the squares a thing covers outside it (`under`) with white, so
 * scaling leaves no seam between them.
 */
object LivePoses {
    /** A frame's squares of one kind, as runs of whole squares in the bot's grid. */
    data class Run(val x: Int, val y: Int, val width: Int, val height: Int)

    data class Frame(
        val ink: List<Run>,
        val paper: List<Run>,
        val white: List<Run>,
        val faded: List<Run>,
        val under: List<Run>
    )

    /** [pace] is null for a still pose (done, failed). [width] is the scene's, in squares, 16 or more. */
    data class Pose(val pace: Double?, val width: Int, val frames: List<Frame>, val small: List<Frame>)

    data class Catalog(
        val source: String,
        val side: Int,
        val bubble: List<Run>,
        val steps: Map<String, String>,
        val states: Map<String, String>,
        val poses: Map<String, Pose>
    ) {
        fun pose(name: String): Pose = poses[name] ?: poses.getValue(THINKING)
    }

    const val THINKING = "thinking"
    const val ASKING = "asking"
    const val DONE = "done"
    const val FAILED = "failed"

    /** The poses' rows: every frame fits the bot's 16-square grid. */
    const val SIDE = 16

    /** The mark too small for a scene: at most this many dp tall, the bot alone with its eyes (`small`). */
    const val SMALL_BELOW_DP = 40f

    /** Faded ink's alpha, black at 30% as the web draws it. */
    private const val FADED_ALPHA = 77

    @Volatile
    private var loaded: Catalog? = null

    fun of(context: Context): Catalog = loaded ?: synchronized(this) {
        loaded ?: parse(
            context.resources.openRawResource(R.raw.bot_poses).bufferedReader().use { it.readText() }
        ).also { loaded = it }
    }

    fun parse(json: String): Catalog {
        val root = Json.parseToJsonElement(json).jsonObject
        fun frame(value: JsonObject) = Frame(
            ink = runs(value["#"]?.jsonPrimitive?.content),
            paper = runs(value["o"]?.jsonPrimitive?.content),
            white = runs(value["w"]?.jsonPrimitive?.content),
            faded = runs(value["f"]?.jsonPrimitive?.content),
            under = runs(value["under"]?.jsonPrimitive?.content)
        )
        fun names(key: String) = root.getValue(key).jsonObject.mapValues { it.value.jsonPrimitive.content }
        return Catalog(
            source = root.getValue("source").jsonPrimitive.content,
            side = root.getValue("side").jsonPrimitive.int,
            bubble = runs(root.getValue("bubble").jsonPrimitive.content),
            steps = names("steps"),
            states = names("states"),
            poses = root.getValue("poses").jsonObject.mapValues { (_, pose) ->
                val fields = pose.jsonObject
                Pose(
                    pace = fields["pace"]?.jsonPrimitive?.doubleOrNull,
                    width = fields.getValue("width").jsonPrimitive.double.toInt(),
                    frames = fields.getValue("frames").jsonArray.map { frame(it.jsonObject) },
                    small = fields.getValue("small").jsonArray.map { frame(it.jsonObject) }
                )
            }
        )
    }

    /** `M<x> <y>h<w>v<h>h-<w>z`, repeated, as the server writes every run of squares. */
    fun runs(path: String?): List<Run> = path.orEmpty().split('z').filter { it.isNotBlank() }.map { shape ->
        val numbers = shape.split('M', 'h', 'v', ' ').filter { it.isNotEmpty() }.map { it.toInt() }
        Run(numbers[0], numbers[1], numbers[2], numbers[3])
    }

    /**
     * The frames a mark [sizeDp] tall draws: the scene, or below [SMALL_BELOW_DP] the bot alone with its eyes.
     * [width] is how many squares wide they are.
     */
    fun frames(pose: Pose, sizeDp: Float): List<Frame> = if (sizeDp < SMALL_BELOW_DP) pose.small else pose.frames

    fun width(pose: Pose, sizeDp: Float): Int = if (sizeDp < SMALL_BELOW_DP) SIDE else pose.width

    /** Frame [index] of these, counted round: the stepper's count never runs off the end. */
    fun at(frames: List<Frame>, index: Int): Frame = frames[Math.floorMod(index, frames.size)]

    /**
     * Draws [frame] on [canvas] with its grid's top left at ([x], [y]), [square] a side of one square in the
     * canvas's units, the bot on [paper]. Whole device pixels a square keep its edges sharp: pass such a square.
     */
    fun draw(canvas: Canvas, catalog: Catalog, frame: Frame, x: Float, y: Float, square: Float, @ColorInt paper: Int) {
        val paint = Paint().apply { isAntiAlias = false }
        fun fill(runs: List<Run>, @ColorInt color: Int) {
            paint.color = color
            for (run in runs) {
                canvas.drawRect(
                    x + run.x * square,
                    y + run.y * square,
                    x + (run.x + run.width) * square,
                    y + (run.y + run.height) * square,
                    paint
                )
            }
        }
        fill(catalog.bubble, paper)
        fill(frame.under, Color.WHITE)
        fill(frame.paper, paper)
        fill(frame.white, Color.WHITE)
        fill(frame.faded, Color.argb(FADED_ALPHA, 0, 0, 0))
        fill(frame.ink, Color.BLACK)
    }
}
