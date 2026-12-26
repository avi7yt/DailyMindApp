package com.dailymind.app.feature.assistant

import com.dailymind.app.core.assistant.EncodedPhoto
import com.dailymind.app.core.network.ChatTurnDto
import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantPhotoTest {

    private val photo = EncodedPhoto(byteArrayOf(1, 2, 3))

    @Test
    fun `photo turns go into history as text only`() {
        val history = historyOf(
            listOf(
                ChatMessage(fromUser = true, text = "", photo = photo),
                ChatMessage(fromUser = false, text = "Found 3 tasks"),
                ChatMessage(fromUser = true, text = "move the last one", photo = null),
            )
        )
        assertEquals(
            listOf(
                ChatTurnDto("user", "[Photo]"),
                ChatTurnDto("assistant", "Found 3 tasks"),
                ChatTurnDto("user", "move the last one"),
            ),
            history
        )
    }

    @Test
    fun `typed text with a photo is kept`() {
        assertEquals(
            listOf(ChatTurnDto("user", "[Photo] add these")),
            historyOf(listOf(ChatMessage(fromUser = true, text = "add these", photo = photo)))
        )
    }

    @Test
    fun `failed replies are left out of history`() {
        assertEquals(
            listOf(ChatTurnDto("user", "hi")),
            historyOf(
                listOf(
                    ChatMessage(fromUser = true, text = "hi"),
                    ChatMessage(fromUser = false, text = "No connection", isError = true, retryText = "hi"),
                )
            )
        )
    }
}
