package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AstraMode
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.example.model.MessageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Astra AI", appName)
    }

    @Test
    fun `verify ChatMessage model creation`() {
        val message = ChatMessage(
            role = MessageRole.USER,
            content = "Hello Astra",
            status = MessageStatus.SUCCESS
        )
        assertNotNull(message.id)
        assertEquals("Hello Astra", message.content)
        assertEquals(MessageRole.USER, message.role)
    }

    @Test
    fun `verify AstraMode options`() {
        assertEquals(6, AstraMode.entries.size)
        assertEquals("⚡ Fast Reply", AstraMode.FAST_REPLY.title)
        assertEquals("🔬 Fast Research", AstraMode.FAST_RESEARCH.title)
        assertEquals("General Astra", AstraMode.GENERAL.title)
    }
}
