package com.example

import android.graphics.Bitmap
import com.example.data.AstraGeminiService
import com.example.data.GeminiErrorType
import com.example.data.MODEL_FLASH_LITE
import com.example.data.MODEL_HYDROGEN
import com.example.model.AstraMode
import com.example.model.ChatMessage
import com.example.model.MessageRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AstraGeminiServiceTest {

    @Test
    fun `buildAlternatingHistory keeps valid alternating turns ending with model`() {
        val messages = listOf(
            ChatMessage(role = MessageRole.USER, content = "Hi"),
            ChatMessage(role = MessageRole.MODEL, content = "Hello!"),
            ChatMessage(role = MessageRole.USER, content = "What is Kotlin?"),
            ChatMessage(role = MessageRole.MODEL, content = "A modern JVM/multiplatform language."),
            ChatMessage(role = MessageRole.USER, content = "Trailing user msg")
        )

        val history = AstraGeminiService.buildAlternatingHistory(messages)
        assertEquals(4, history.size)
        assertEquals("user", history[0].role)
        assertEquals("model", history[1].role)
        assertEquals("user", history[2].role)
        assertEquals("model", history[3].role)
    }

    @Test
    fun `buildAlternatingHistory skips consecutive same-role and blank messages`() {
        val messages = listOf(
            ChatMessage(role = MessageRole.MODEL, content = "Orphan model turn"),
            ChatMessage(role = MessageRole.USER, content = "   "),
            ChatMessage(role = MessageRole.USER, content = "First question"),
            ChatMessage(role = MessageRole.USER, content = "Duplicate user"),
            ChatMessage(role = MessageRole.MODEL, content = "Answer")
        )

        val history = AstraGeminiService.buildAlternatingHistory(messages)
        assertEquals(2, history.size)
        assertEquals("user", history[0].role)
        assertEquals("model", history[1].role)
    }

    @Test
    fun `prepareImageForUpload preserves small bitmaps and downscales large ones`() {
        val small = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        assertSame(small, AstraGeminiService.prepareImageForUpload(small))

        val large = Bitmap.createBitmap(3200, 1600, Bitmap.Config.ARGB_8888)
        val scaled = AstraGeminiService.prepareImageForUpload(large)
        assertEquals(1600, scaled.width)
        assertEquals(800, scaled.height)
    }

    @Test
    fun `classifyError identifies App Check 403 and rate limit 429 cleanly`() {
        val appCheckErr = AstraGeminiService.classifyError(Exception("HTTP 403 App Check token rejected"))
        assertEquals(GeminiErrorType.APP_CHECK_FAILURE, appCheckErr.type)

        val quotaErr = AstraGeminiService.classifyError(Exception("HTTP 429 resource exhausted quota"))
        assertEquals(GeminiErrorType.QUOTA_EXCEEDED, quotaErr.type)

        val invalidErr = AstraGeminiService.classifyError(Exception("HTTP 400 Invalid argument"))
        assertEquals(GeminiErrorType.INVALID_REQUEST, invalidErr.type)

        val busyErr = AstraGeminiService.classifyError(Exception("HTTP 503 Service unavailable"))
        assertEquals(GeminiErrorType.SERVER_UNAVAILABLE, busyErr.type)
    }

    @Test
    fun `AstraMode uses supported Gemini 4 Hydrogen and Flash Lite models`() {
        assertEquals(MODEL_FLASH_LITE, AstraMode.FAST_REPLY.preferredModel)
        assertEquals(MODEL_HYDROGEN, AstraMode.FAST_RESEARCH.preferredModel)
        assertEquals(MODEL_HYDROGEN, AstraMode.GENERAL.preferredModel)
        assertTrue(AstraMode.entries.all { it.preferredModel == MODEL_HYDROGEN || it.preferredModel == MODEL_FLASH_LITE })
    }
}
