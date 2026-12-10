package com.umrani.assistant.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AssistantPhase { IDLE, LISTENING, THINKING, SPEAKING, ERROR }

data class TranscriptLine(val fromUser: Boolean, val text: String)

data class AssistantUiState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val statusText: String = "Say 'Hey Umrani'",
    val amplitude: Float = 0f,
    val transcript: List<TranscriptLine> = emptyList(),
    val lastAnswer: String = ""
)

/** Single source of truth the UI observes; services and the Gemini client write here. */
object AssistantBus {
    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    fun setPhase(phase: AssistantPhase, status: String? = null) {
        _state.value = _state.value.copy(
            phase = phase,
            statusText = status ?: _state.value.statusText
        )
    }

    fun setAmplitude(value: Float) {
        _state.value = _state.value.copy(amplitude = value.coerceIn(0f, 1f))
    }

    fun addUserLine(text: String) {
        if (text.isBlank()) return
        _state.value = _state.value.copy(
            transcript = (_state.value.transcript + TranscriptLine(true, text)).takeLast(30)
        )
    }

    fun addAssistantLine(text: String) {
        if (text.isBlank()) return
        _state.value = _state.value.copy(
            transcript = (_state.value.transcript + TranscriptLine(false, text)).takeLast(30),
            lastAnswer = text
        )
    }

    fun clearTranscript() {
        _state.value = _state.value.copy(transcript = emptyList(), lastAnswer = "")
    }
}
