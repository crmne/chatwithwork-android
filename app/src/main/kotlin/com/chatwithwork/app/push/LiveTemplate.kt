package com.chatwithwork.app.push

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.chatwithwork.app.R
import java.io.ByteArrayOutputStream

/**
 * A Live Update in Android 16's own template, the one the system promotes:
 * a chip in the status bar (the bot mark's face and a word,
 * [LivePresentation.chip]), the top of the lock screen and the shade, and
 * whatever a phone maker builds on promoted notifications (OnePlus and OPPO's
 * Live Alerts capsule, Samsung's Now Bar, Xiaomi's island).
 *
 * The system promotes only an ongoing notification that asks for it, with a
 * title, a standard style, no custom views and no colorized background
 * (`Notification.hasPromotableCharacteristics`), so the drawn card
 * ([LiveCard]) stays below Android 16, where nothing is promoted.
 *
 * Laid out like the best of them (a ride's car on its way): a bold line of
 * what it's doing, the steps under it, the road with the bot walking it, and
 * the bot in its pose ([LivePoses]) on its own paper as the picture on the right,
 * the bot alone with its eyes walking the road. The road is
 * [LivePresentation.road]: a segment per step, as long as the time it took,
 * the bot always at the same place with the open road ahead, so it never
 * reads as how far along it is. A wait for the person turns the road ahead
 * amber and says so in a chip; a finished road is green and walked to its
 * end; a failed or stopped one is flat grey. In a person's chat Chat with
 * Work's mark walks it, and there's no picture: the header has the logo.
 */
object LiveTemplate {
    @get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.BAKLAVA)
    val promotes: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    /** The picture beside the words, in pixels: Android shows it at 48dp at most, room for the whole scene. */
    private const val PICTURE_PX = 192
    private const val PICTURE_DP = 48f

    /** Room left at each side of the picture, so the bot fills it as a ride's driver photo does, never clipped. */
    private const val PICTURE_INSET = 0.03f

    /** The middle of the bubble's rows (2 to 15) in the mark's grid, which the drawing centres on. */
    private const val BODY_MIDDLE = 8.5f

    /** The bot on the road: Android draws the tracker at most 24dp tall, too small for a scene. */
    private const val TRACKER_PX = 96
    private const val TRACKER_DP = 24f

    fun dress(
        builder: NotificationCompat.Builder,
        context: Context,
        shown: LivePresentation,
        title: String,
        text: String?,
        open: PendingIntent
    ): NotificationCompat.Builder {
        val road = shown.road
        builder.setStyle(
            NotificationCompat.ProgressStyle()
                .setProgressSegments(
                    road.stretches.map {
                        NotificationCompat.ProgressStyle.Segment(it.length).setColor(color(context, it.tone))
                    }
                )
                .setProgress(road.at)
                .setProgressTrackerIcon(IconCompat.createFromIcon(context, tracker(context, shown)))
        )
        builder.setContentTitle(bold(title))
        builder.setContentText(subtitle(context, shown, text))
        if (!shown.isChat) {
            builder.setLargeIcon(pose(context, shown, PICTURE_DP, PICTURE_PX, PICTURE_INSET))
        }
        shown.chip?.let { builder.setShortCriticalText(context.getString(it)) }
        shown.action?.let { builder.addAction(0, context.getString(it), open) }
        return builder.setSmallIcon(shown.templateIcon)
    }

    private fun color(context: Context, tone: LivePresentation.Tone): Int = ContextCompat.getColor(
        context,
        when (tone) {
            LivePresentation.Tone.WALKED, LivePresentation.Tone.AHEAD -> R.color.lw_live_ink
            LivePresentation.Tone.WAITING -> R.color.lw_attention_ink
            LivePresentation.Tone.ARRIVED -> R.color.lw_positive_ink
            LivePresentation.Tone.REFUSED, LivePresentation.Tone.FLAT -> R.color.lw_ink_muted
        }
    )

    private fun tracker(context: Context, shown: LivePresentation): Icon =
        shown.tracker?.let { Icon.createWithResource(context, it) } ?: pose(context, shown, TRACKER_DP, TRACKER_PX, 0f)

    private fun bold(title: String): CharSequence = SpannableStringBuilder(title).apply {
        setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /**
     * The steps, after what it waits for when it waits for the person. Plain
     * words: Android 16 drops colour from a promoted notification's text, so
     * the amber is the road ahead's and the status bar chip's word.
     */
    private fun subtitle(context: Context, shown: LivePresentation, text: String?): String? {
        // Under a chat's title, the line already starts with what it waits for.
        if (!shown.isWaiting || shown.chatTitle != null) return text
        val steps = shown.walked.takeIf { it > 0 }?.let {
            context.resources.getQuantityString(R.plurals.live_update_steps, it, it)
        }
        return listOfNotNull(context.getString(R.string.live_update_waiting_for_you), steps).joinToString(" · ")
    }

    /**
     * The bot in its pose ([LivePoses]) on its paper, drawn [px] pixels square for a place [dp] tall: the scene, or
     * in a place too small for it the bot alone with its eyes. The scene's width fits inside [inset] at each side,
     * whole pixels per square so its edges stay sharp, its bubble's rows (2 to 15) centred, as the grid's top rows
     * are empty. As PNG data, a few hundred bytes, never a bitmap in the notification.
     */
    private fun pose(context: Context, shown: LivePresentation, dp: Float, px: Int, inset: Float): Icon {
        val poses = LivePoses.of(context)
        val pose = poses.pose(shown.pose)
        val bitmap = createBitmap(px, px)
        val square = (px * (1 - 2 * inset) / LivePoses.width(pose, dp)).toInt().coerceAtLeast(1)
        val left = (px - square * LivePoses.width(pose, dp)) / 2
        val top = (px / 2f - BODY_MIDDLE * square).toInt()
        val frame = LivePoses.frames(pose, dp).first()
        LivePoses.draw(
            Canvas(bitmap),
            poses,
            frame,
            left.toFloat(),
            top.toFloat(),
            square.toFloat(),
            ContextCompat.getColor(context, shown.paperColor)
        )
        val png = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, png)
        bitmap.recycle()
        return Icon.createWithData(png.toByteArray(), 0, png.size())
    }
}
