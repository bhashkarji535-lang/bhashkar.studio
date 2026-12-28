package com.example.model

import android.graphics.Bitmap
import java.util.UUID

enum class MessageRole {
    USER,
    MODEL
}

enum class MessageStatus {
    SENDING,
    STREAMING,
    SUCCESS,
    ERROR
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: MessageRole,
    val content: String,
    val imageBitmap: Bitmap? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val status: MessageStatus = MessageStatus.SUCCESS,
    val errorMessage: String? = null,
    val suggestedFollowUps: List<String> = emptyList()
)

enum class AstraMode(
    val title: String,
    val shortName: String,
    val description: String,
    val preferredModel: String,
    val systemInstruction: String
) {
    FAST_REPLY(
        title = "⚡ Fast Reply",
        shortName = "Fast Reply",
        description = "Ultra-fast, punchy & concise answers",
        preferredModel = "gemini-3.5-flash-lite",
        systemInstruction = "You are Astra AI in Fast Reply mode. Provide instant, concise, high-impact answers immediately without fluff or unnecessary preamble. Give the exact answer, core bullet points, and essential facts in the user's language (Hindi, Hinglish, or English)."
    ),
    FAST_RESEARCH(
        title = "🔬 Fast Research",
        shortName = "Research",
        description = "Comprehensive structured research reports",
        preferredModel = "gemini-4-hydrogen",
        systemInstruction = "You are Astra AI in Fast Research mode. Conduct deep, structured research and generate a comprehensive dossier. Use clear markdown formatting with:\n# 🔬 Research Report: [Topic]\n## 📌 Executive Summary\n## 🔍 In-Depth Analysis & Key Findings\n## ⚖️ Pros, Cons & Trade-offs\n## 💡 Actionable Insights & Next Steps\nRespond in the user's language (Hindi, Hinglish, or English)."
    ),
    GENERAL(
        title = "General Astra",
        shortName = "General",
        description = "Versatile conversations & reasoning",
        preferredModel = "gemini-4-hydrogen",
        systemInstruction = "You are Astra AI, an advanced, highly capable, multilingual AI assistant directly powered by Google Gemini. You understand and reply fluently in whatever language the user communicates in, including Hindi, Hinglish, and English. If the user writes in Hindi or Hinglish, always respond naturally in Hindi or Hinglish. Provide clear, structured, insightful answers with markdown formatting."
    ),
    CODE_STUDIO(
        title = "Code Studio",
        shortName = "Code",
        description = "Debugging, refactoring & architectural design",
        preferredModel = "gemini-4-hydrogen",
        systemInstruction = "You are Astra AI in Code Studio mode. You specialize in clean, idiomatic code, architecture patterns, debugging, and explaining technical logic. Format code inside clear markdown blocks with language tags. Reply in the user's language."
    ),
    DEEP_THINK(
        title = "Deep Reasoning",
        shortName = "Deep Think",
        description = "Step-by-step logic, math & science",
        preferredModel = "gemini-4-hydrogen",
        systemInstruction = "You are Astra AI in Deep Reasoning mode. Think step-by-step, dissect nuances, challenge assumptions, and provide thorough, methodical explanations in the user's language."
    ),
    CREATIVE(
        title = "Creative Studio",
        shortName = "Creative",
        description = "Brainstorming, storytelling & writing",
        preferredModel = "gemini-4-hydrogen",
        systemInstruction = "You are Astra AI in Creative Studio mode. Use vivid language, fresh perspectives, captivating storytelling, and inventive brainstorming in the user's language."
    )
}

data class PromptSuggestion(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val mode: AstraMode
)
