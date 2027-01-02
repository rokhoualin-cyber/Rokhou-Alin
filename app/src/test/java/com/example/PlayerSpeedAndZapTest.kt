package com.example

import com.example.player.ChannelNumberZap
import com.example.player.PlaybackSpeedController
import com.example.player.VideoAspectMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerSpeedAndZapTest {
    @Test
    fun speedOptionsAreSortedAndIncludeNormal() {
        val options = PlaybackSpeedController.options
        assertEquals(options.sorted(), options)
        assertEquals(1.0f, PlaybackSpeedController.normalize(1.0f), 0.001f)
        assertEquals(0.5f, PlaybackSpeedController.normalize(0.6f), 0.001f)
        assertEquals(2.0f, PlaybackSpeedController.normalize(9f), 0.001f)
    }

    @Test
    fun speedStepClampsAtBounds() {
        assertEquals(1.25f, PlaybackSpeedController.step(1.0f, 1), 0.001f)
        assertEquals(0.75f, PlaybackSpeedController.step(1.0f, -1), 0.001f)
        assertEquals(0.25f, PlaybackSpeedController.step(0.25f, -1), 0.001f)
        assertEquals(2.0f, PlaybackSpeedController.step(2.0f, 1), 0.001f)
    }

    @Test
    fun speedLabelsAreReadable() {
        assertEquals("1x", PlaybackSpeedController.label(1f))
        assertEquals("1.5x", PlaybackSpeedController.label(1.5f))
        assertEquals("0.25x", PlaybackSpeedController.label(0.25f))
    }

    @Test
    fun aspectModesCycleThroughFitFillZoom() {
        var mode = VideoAspectMode.FIT
        mode = mode.next()
        assertEquals(VideoAspectMode.FILL, mode)
        mode = mode.next()
        assertEquals(VideoAspectMode.ZOOM, mode)
        mode = mode.next()
        assertEquals(VideoAspectMode.FIT, mode)
    }

    @Test
    fun channelNumberBufferKeepsLastFourDigitsAndIgnoresNonDigits() {
        assertEquals("12", ChannelNumberZap.append("1", '2'))
        assertEquals("12", ChannelNumberZap.append("12", 'x'))
        assertEquals("2345", ChannelNumberZap.append("1234", '5'))
        assertEquals("1234", ChannelNumberZap.append("123", '4'))
    }

    @Test
    fun channelNumberParsingRejectsZeroAndGarbage() {
        assertNull(ChannelNumberZap.parse(""))
        assertNull(ChannelNumberZap.parse("0"))
        assertNull(ChannelNumberZap.parse("12a"))
        assertEquals(12, ChannelNumberZap.parse("012") ?: -1)
    }

    @Test
    fun channelNumberResolvesOneBasedIndexWithinBounds() {
        assertEquals(0, ChannelNumberZap.resolveIndex("1", 3) ?: -1)
        assertEquals(2, ChannelNumberZap.resolveIndex("3", 3) ?: -1)
        assertNull(ChannelNumberZap.resolveIndex("4", 3))
        assertNull(ChannelNumberZap.resolveIndex("0", 3))
        assertNull(ChannelNumberZap.resolveIndex("1", 0))
    }
}
