package com.dailymind.app.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class AssistantErrorTextTest {

    @Test
    fun `a slow reply is not reported as a lost connection`() {
        assertEquals("That took too long. Try again.", assistantErrorText(SocketTimeoutException("timeout")))
    }

    @Test
    fun `no network still says so`() {
        assertEquals("No connection. Check your internet and try again.", assistantErrorText(IOException("offline")))
    }
}
