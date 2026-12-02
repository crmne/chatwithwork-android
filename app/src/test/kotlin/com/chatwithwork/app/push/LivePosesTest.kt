package com.chatwithwork.app.push

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/** The bundled poses are the server's (`BotMark::Pose.export`, `script/bot-poses`), whole and drawable. */
class LivePosesTest {
    private val catalog = LivePoses.parse(File("src/main/res/raw/bot_poses.json").readText())

    @Test
    fun `the nine poses are there, each with its frames, its pace, and the bot alone for small marks`() {
        assertThat(catalog.side).isEqualTo(LivePoses.SIDE)
        assertThat(catalog.poses.keys).containsExactly(
            "thinking", "searching", "reading", "using", "writing", "planning", "asking", "done", "failed"
        )
        catalog.poses.forEach { (name, pose) ->
            assertThat(pose.frames).isNotEmpty()
            assertThat(pose.small).isNotEmpty()
            assertThat(pose.width).isAtLeast(LivePoses.SIDE)
            if (pose.frames.size > 1) assertThat(pose.pace).isNotNull() else assertThat(name).isAnyOf("done", "failed")
        }
        assertThat(catalog.pose("reading").frames).hasSize(2)
        assertThat(catalog.pose("writing").frames).hasSize(4)
        assertThat(catalog.pose("planning").frames).hasSize(8)
        assertThat(catalog.pose("planning").pace).isEqualTo(0.4)
    }

    @Test
    fun `every square of every frame fits the scene's width and the bot's sixteen rows`() {
        catalog.poses.values.forEach { pose ->
            (pose.frames + pose.small).forEach { frame ->
                (frame.ink + frame.paper + frame.white + frame.faded + frame.under).forEach { run ->
                    assertThat(run.x).isAtLeast(0)
                    assertThat(run.y).isIn(0 until LivePoses.SIDE)
                    assertThat(run.x + run.width).isAtMost(pose.width)
                }
            }
            pose.small.forEach { frame -> frame.ink.forEach { assertThat(it.x + it.width).isAtMost(LivePoses.SIDE) } }
        }
    }

    @Test
    fun `this build maps steps to poses as the bundled poses do`() {
        assertThat(LivePresentation.STEP_POSES).isEqualTo(catalog.steps)
        assertThat(catalog.states).containsEntry("waiting", "asking")
        assertThat(catalog.states).containsEntry("failed", "failed")
    }

    @Test
    fun `a mark under forty dp draws the bot alone, and frames count round`() {
        val reading = catalog.pose("reading")
        assertThat(LivePoses.frames(reading, 42.7f)).isSameInstanceAs(reading.frames)
        assertThat(LivePoses.frames(reading, 24f)).isSameInstanceAs(reading.small)
        assertThat(LivePoses.width(catalog.pose("using"), 24f)).isEqualTo(LivePoses.SIDE)
        assertThat(LivePoses.width(catalog.pose("using"), 48f)).isEqualTo(22)
        assertThat(LivePoses.at(reading.frames, 3)).isEqualTo(reading.frames[1])
    }

    @Test
    fun `runs read the server's path data`() {
        assertThat(LivePoses.runs("M1 2h14v1h-14zM0 3h1v1h-1z"))
            .containsExactly(LivePoses.Run(1, 2, 14, 1), LivePoses.Run(0, 3, 1, 1)).inOrder()
        assertThat(LivePoses.runs("")).isEmpty()
    }

    @Test
    fun `the card's bot stands on the road in whole squares, its sixteenth row inside the picture`() {
        val height = 58f
        val road = height - 2
        // Density 1: the 42.67dp bot rounds to 3dp squares, and its scene's last row would fall below the picture.
        val top = LiveArtwork.botTop(road, 3f, height)
        assertThat(top + LivePoses.SIDE * 3f).isAtMost(height)
        assertThat(top + (LivePoses.SIDE - 1) * 3f).isAtMost(road)
        // A small bot well above the bottom keeps its feet exactly on its lane.
        assertThat(LiveArtwork.botTop(30.5f, 18f / 16, height)).isEqualTo(30.5f - 15 * 18f / 16)
    }
}
