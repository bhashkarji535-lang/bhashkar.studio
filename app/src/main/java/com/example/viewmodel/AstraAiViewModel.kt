package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AstraGeminiService
import com.example.data.GeminiStreamEvent
import com.example.model.AstraMode
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.example.model.MessageStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AstraAiViewModel(
    private val geminiService: AstraGeminiService = AstraGeminiService()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _currentMode = MutableStateFlow(AstraMode.FAST_REPLY)
    val currentMode: StateFlow<AstraMode> = _currentMode.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _selectedImage = MutableStateFlow<Bitmap?>(null)
    val selectedImage: StateFlow<Bitmap?> = _selectedImage.asStateFlow()

    private val _currentError = MutableStateFlow<String?>(null)
    val currentError: StateFlow<String?> = _currentError.asStateFlow()

    private val _activeModelName = MutableStateFlow(AstraMode.FAST_REPLY.preferredModel)
    val activeModelName: StateFlow<String> = _activeModelName.asStateFlow()

    private var currentGenerationJob: Job? = null

    fun selectMode(mode: AstraMode) {
        if (_currentMode.value != mode) {
            _currentMode.value = mode
            _activeModelName.value = mode.preferredModel
        }
    }

    fun setSelectedImage(bitmap: Bitmap?) {
        _selectedImage.value = bitmap
    }

    fun clearSelectedImage() {
        _selectedImage.value = null
    }

    fun clearError() {
        _currentError.value = null
    }

    fun clearChat() {
        stopGeneration()
        _messages.value = emptyList()
        _selectedImage.value = null
        _currentError.value = null
    }

    fun startFastResearch(topic: String) {
        selectMode(AstraMode.FAST_RESEARCH)
        sendMessage("Conduct deep research and provide a structured report on: $topic")
    }

    fun stopGeneration() {
        currentGenerationJob?.cancel()
        currentGenerationJob = null
        _isGenerating.value = false
        _messages.update { currentList ->
            currentList.map { msg ->
                if (msg.status == MessageStatus.STREAMING || msg.status == MessageStatus.SENDING) {
                    if (msg.content.isNotBlank()) {
                        msg.copy(status = MessageStatus.SUCCESS)
                    } else {
                        msg.copy(status = MessageStatus.ERROR, errorMessage = "Generation stopped.")
                    }
                } else msg
            }
        }
    }

    fun sendMessage(userPrompt: String) {
        val trimmedPrompt = userPrompt.trim()
        val attachedImage = _selectedImage.value

        if (trimmedPrompt.isBlank() && attachedImage == null) return
        if (_isGenerating.value) return

        clearError()

        // Snapshot previous history BEFORE appending the current turn.
        val previousHistory = _messages.value.filter {
            it.status == MessageStatus.SUCCESS && it.content.isNotBlank()
        }

        val userMsg = ChatMessage(
            role = MessageRole.USER,
            content = trimmedPrompt,
            imageBitmap = attachedImage,
            status = MessageStatus.SUCCESS
        )

        val modelMsg = ChatMessage(
            role = MessageRole.MODEL,
            content = "",
            status = MessageStatus.STREAMING
        )

        _messages.update { it + userMsg + modelMsg }
        _selectedImage.value = null
        _isGenerating.value = true

        startInference(modelMsg.id, trimmedPrompt, attachedImage, previousHistory)
    }

    fun retryLastMessage() {
        val lastUserMessage = _messages.value.findLast { it.role == MessageRole.USER } ?: return
        clearError()

        _messages.update { list ->
            if (list.isNotEmpty() && list.last().role == MessageRole.MODEL && list.last().status == MessageStatus.ERROR) {
                list.dropLast(1)
            } else {
                list
            }
        }

        val userIndex = _messages.value.indexOfLast { it.id == lastUserMessage.id }
        val previousHistory = if (userIndex > 0) {
            _messages.value.subList(0, userIndex).filter {
                it.status == MessageStatus.SUCCESS && it.content.isNotBlank()
            }
        } else {
            emptyList()
        }

        val newModelMsg = ChatMessage(
            role = MessageRole.MODEL,
            content = "",
            status = MessageStatus.STREAMING
        )

        _messages.update { it + newModelMsg }
        _isGenerating.value = true

        startInference(newModelMsg.id, lastUserMessage.content, lastUserMessage.imageBitmap, previousHistory)
    }

    private fun startInference(
        modelMsgId: String,
        prompt: String,
        imageBitmap: Bitmap?,
        previousHistory: List<ChatMessage>
    ) {
        currentGenerationJob?.cancel()
        val mode = _currentMode.value

        currentGenerationJob = viewModelScope.launch {
            try {
                geminiService.streamResponse(
                    mode = mode,
                    prompt = prompt,
                    imageBitmap = imageBitmap,
                    previousHistory = previousHistory
                ).collect { event ->
                    when (event) {
                        is GeminiStreamEvent.Loading -> {
                            _activeModelName.value = event.modelName
                        }
                        is GeminiStreamEvent.Chunk -> {
                            _activeModelName.value = event.modelName
                            updateStreamingMessage(modelMsgId, event.accumulated, MessageStatus.STREAMING)
                        }
                        is GeminiStreamEvent.Success -> {
                            _activeModelName.value = event.modelName
                            val followUps = generateSmartFollowUps(mode)
                            updateSuccessMessage(modelMsgId, event.fullText, followUps)
                        }
                        is GeminiStreamEvent.Error -> {
                            _currentError.value = event.error.userMessage
                            updateStreamingError(modelMsgId, event.error.userMessage)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isGenerating.value = false
            }
        }
    }

    private fun generateSmartFollowUps(mode: AstraMode): List<String> {
        return when (mode) {
            AstraMode.FAST_RESEARCH -> listOf(
                "Key challenges & limitations?",
                "Give concrete real-world examples",
                "Explain in simpler terms / सरल भाषा में",
                "Actionable recommendations"
            )
            AstraMode.FAST_REPLY -> listOf(
                "Tell me more details",
                "Give an example",
                "Translate to Hindi / हिंदी में बताओ",
                "Summary in 3 points"
            )
            AstraMode.CODE_STUDIO -> listOf(
                "Optimize this code",
                "Write unit tests for this",
                "Add error handling",
                "Explain step-by-step"
            )
            AstraMode.DEEP_THINK -> listOf(
                "Counterarguments?",
                "Real-world application",
                "Mathematical intuition",
                "Summarize key takeaway"
            )
            else -> listOf(
                "Tell me more",
                "Give an example",
                "Explain in Hindi",
                "What's next?"
            )
        }
    }

    private fun updateStreamingMessage(id: String, content: String, status: MessageStatus) {
        _messages.update { list ->
            list.map { msg ->
                if (msg.id == id) {
                    msg.copy(content = content, status = status)
                } else msg
            }
        }
    }

    private fun updateSuccessMessage(id: String, content: String, followUps: List<String>) {
        _messages.update { list ->
            list.map { msg ->
                if (msg.id == id) {
                    msg.copy(content = content, status = MessageStatus.SUCCESS, suggestedFollowUps = followUps)
                } else msg
            }
        }
    }

    private fun updateStreamingError(id: String, errorText: String) {
        _messages.update { list ->
            list.map { msg ->
                if (msg.id == id) {
                    msg.copy(status = MessageStatus.ERROR, errorMessage = errorText)
                } else msg
            }
        }
    }
}
