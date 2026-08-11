package com.example.data.repository

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ExtractedMemoryEntity
import com.example.data.local.MessageTurnEntity
import com.example.domain.ContextEngine
import com.example.domain.ContextStrategy
import com.example.domain.ProcessedContext
import com.example.domain.ScenarioPreset
import com.example.domain.ScenarioPresets
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatLabUiState(
    val sessions: List<ChatSessionEntity> = emptyList(),
    val activeSession: ChatSessionEntity? = null,
    val turns: List<MessageTurnEntity> = emptyList(),
    val memories: List<ExtractedMemoryEntity> = emptyList(),
    val isGenerating: Boolean = false,
    val selectedStrategy: ContextStrategy = ContextStrategy.ENTITY_MEMORY,
    val windowSize: Int = 4,
    val activeProcessedContext: ProcessedContext? = null,
    val inspectedTurn: MessageTurnEntity? = null,
    val isInspectorOpen: Boolean = false,
    val activeScenario: ScenarioPreset? = null,
    val currentScenarioStepIndex: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class ContextFlowViewModel(private val repository: ContextFlowRepository) : ViewModel() {

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    private val _selectedStrategy = MutableStateFlow(ContextStrategy.ENTITY_MEMORY)
    private val _windowSize = MutableStateFlow(4)
    private val _inspectedTurn = MutableStateFlow<MessageTurnEntity?>(null)
    private val _isInspectorOpen = MutableStateFlow(false)
    private val _activeProcessedContext = MutableStateFlow<ProcessedContext?>(null)
    private val _activeScenario = MutableStateFlow<ScenarioPreset?>(null)
    private val _currentScenarioStepIndex = MutableStateFlow(0)

    val allSessions: StateFlow<List<ChatSessionEntity>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val turnsFlow = _activeSessionId.flatMapLatest { id ->
        if (id != null) repository.getTurns(id) else flowOf(emptyList())
    }

    private val memoriesFlow = _activeSessionId.flatMapLatest { id ->
        if (id != null) repository.getMemories(id) else flowOf(emptyList())
    }

    private val configState = combine(
        allSessions,
        _activeSessionId,
        _isGenerating,
        _selectedStrategy,
        _windowSize
    ) { sessions, activeId, isGenerating, strategy, windowSize ->
        val activeSession = sessions.find { it.id == activeId }
        ChatLabUiState(
            sessions = sessions,
            activeSession = activeSession,
            isGenerating = isGenerating,
            selectedStrategy = strategy,
            windowSize = windowSize
        )
    }

    private val inspectorState = combine(
        _activeProcessedContext,
        _inspectedTurn,
        _isInspectorOpen,
        _activeScenario,
        _currentScenarioStepIndex
    ) { processedCtx, inspected, isInspectorOpen, scenario, scenarioStep ->
        Tuple5(processedCtx, inspected, isInspectorOpen, scenario, scenarioStep)
    }

    val uiState: StateFlow<ChatLabUiState> = combine(
        configState,
        inspectorState,
        turnsFlow,
        memoriesFlow
    ) { config, inspector, turns, memories ->
        config.copy(
            turns = turns,
            memories = memories,
            activeProcessedContext = inspector.v1,
            inspectedTurn = inspector.v2,
            isInspectorOpen = inspector.v3,
            activeScenario = inspector.v4,
            currentScenarioStepIndex = inspector.v5
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ChatLabUiState()
    )

    init {
        // Initialize default session if none exists
        viewModelScope.launch {
            repository.allSessions.collect { list ->
                if (list.isEmpty() && _activeSessionId.value == null) {
                    val defaultSession = repository.createSession(
                        title = "Context Memory Studio",
                        systemInstruction = "You are a helpful assistant with explicit context memory tracking.",
                        strategy = ContextStrategy.ENTITY_MEMORY,
                        windowSize = 4
                    )
                    _activeSessionId.value = defaultSession.id
                } else if (_activeSessionId.value == null && list.isNotEmpty()) {
                    _activeSessionId.value = list.first().id
                    val s = list.first()
                    _selectedStrategy.value = ContextStrategy.fromString(s.strategy)
                    _windowSize.value = s.windowSize
                }
            }
        }
    }

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
        val session = uiState.value.sessions.find { it.id == sessionId }
        if (session != null) {
            _selectedStrategy.value = ContextStrategy.fromString(session.strategy)
            _windowSize.value = session.windowSize
        }
    }

    fun createNewSession(title: String = "Custom Context Flow") {
        viewModelScope.launch {
            val session = repository.createSession(
                title = title,
                strategy = _selectedStrategy.value,
                windowSize = _windowSize.value
            )
            _activeSessionId.value = session.id
            _activeScenario.value = null
            _currentScenarioStepIndex.value = 0
        }
    }

    fun setStrategy(strategy: ContextStrategy) {
        _selectedStrategy.value = strategy
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionStrategy(id, strategy, _windowSize.value)
        }
    }

    fun setWindowSize(size: Int) {
        _windowSize.value = size
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionStrategy(id, _selectedStrategy.value, size)
        }
    }

    fun setSystemInstruction(instruction: String) {
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionSystemInstruction(id, instruction)
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        val sessionId = _activeSessionId.value ?: return
        _isGenerating.value = true

        viewModelScope.launch {
            try {
                val (_, processedCtx) = repository.sendUserMessage(sessionId, text)
                _activeProcessedContext.value = processedCtx
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun loadScenario(scenario: ScenarioPreset) {
        viewModelScope.launch {
            val session = repository.createSession(
                title = scenario.title,
                systemInstruction = scenario.systemInstruction,
                strategy = scenario.recommendedStrategy,
                windowSize = 4
            )
            _activeSessionId.value = session.id
            _selectedStrategy.value = scenario.recommendedStrategy
            _activeScenario.value = scenario
            _currentScenarioStepIndex.value = 0
        }
    }

    fun executeNextScenarioStep() {
        val scenario = _activeScenario.value ?: return
        val nextIndex = _currentScenarioStepIndex.value
        if (nextIndex < scenario.steps.size) {
            val step = scenario.steps[nextIndex]
            sendMessage(step.userPrompt)
            _currentScenarioStepIndex.value = nextIndex + 1
        }
    }

    fun openInspectorForTurn(turn: MessageTurnEntity) {
        _inspectedTurn.value = turn
        _isInspectorOpen.value = true
    }

    fun closeInspector() {
        _isInspectorOpen.value = false
        _inspectedTurn.value = null
    }

    fun clearHistory() {
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.clearSessionTurns(id)
            _activeProcessedContext.value = null
            _currentScenarioStepIndex.value = 0
        }
    }

    fun deleteCurrentSession() {
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            repository.deleteSession(id)
            val remaining = repository.allSessions.firstOrNull() ?: emptyList()
            if (remaining.isNotEmpty()) {
                selectSession(remaining.first().id)
            } else {
                createNewSession("New Session")
            }
        }
    }

    class Factory(private val repository: ContextFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ContextFlowViewModel(repository) as T
        }
    }
}

private data class Tuple5<A, B, C, D, E>(
    val v1: A,
    val v2: B,
    val v3: C,
    val v4: D,
    val v5: E
)
