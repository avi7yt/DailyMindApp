package com.dailymind.app.core.assistant

import com.dailymind.app.core.network.AssistantImageDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class PhotoEncoderTest {

    @Test
    fun `landscape photo is scaled to the long edge`() {
        assertEquals(1600 to 1200, scaledSize(4000, 3000, 1600))
    }

    @Test
    fun `portrait photo is scaled to the long edge`() {
        assertEquals(1200 to 1600, scaledSize(3000, 4000, 1600))
    }

    @Test
    fun `small photo is never enlarged`() {
        assertEquals(800 to 600, scaledSize(800, 600, 1600))
    }

    @Test
    fun `a very thin photo keeps at least one pixel`() {
        assertEquals(1600 to 1, scaledSize(10000, 2, 1600))
    }

    @Test
    fun `photo turn text marks the photo`() {
        assertEquals("[Photo]", photoTurnText(""))
        assertEquals("[Photo]", photoTurnText("   "))
        assertEquals("[Photo] dates?", photoTurnText("dates?"))
    }

    @Test
    fun `encoded photo becomes a base64 jpeg`() {
        assertEquals(AssistantImageDto("image/jpeg", "QUJD"), EncodedPhoto(byteArrayOf(65, 66, 67)).toDto())
    }

    @Test
    fun `big photos are decoded small enough to stay under twice the target`() {
        assertEquals(1, sampleSizeFor(800, 1600))
        assertEquals(1, sampleSizeFor(3000, 1600))
        assertEquals(2, sampleSizeFor(4000, 1600)) // 12 MP: decoded at 2000px, not 4000px
        assertEquals(4, sampleSizeFor(12000, 1600)) // 108 MP: decoded at 3000px
    }

    @Test
    fun `a saved capture is kept`() {
        val file = File.createTempFile("capture", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertEquals(file, keptCapture(file.path, saved = true))
        file.delete()
    }

    @Test
    fun `a cancelled or empty capture is deleted`() {
        val cancelled = File.createTempFile("capture", ".jpg").apply { writeBytes(byteArrayOf(1)) }
        assertNull(keptCapture(cancelled.path, saved = false))
        assertFalse(cancelled.exists())

        val empty = File.createTempFile("capture", ".jpg")
        assertNull(keptCapture(empty.path, saved = true))
        assertFalse(empty.exists())

        assertNull(keptCapture(null, saved = true))
    }
}
