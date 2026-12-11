package com.thefutureyou.app.character

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

// Main Character ViewModel managing state machine and animations
class CharacterViewModel : ViewModel() {
    private val _currentState = mutableStateOf<CharacterState>(CharacterState.IDLE)
    val currentState: CharacterState
        get() = _currentState.value
    
    private val _isAnimating = mutableStateOf(false)
    val isAnimating: Boolean
        get() = _isAnimating.value
    
    private val _speechProgress = mutableStateOf(0f)
    val speechProgress: Float
        get() = _speechProgress.value
    
    private val _config = CharacterConfig()
    val config: CharacterConfig
        get() = _config
    
    private var idleJob: kotlinx.coroutines.Job? = null
    private var speakingJob: kotlinx.coroutines.Job? = null
    private var celebrationJob: kotlinx.coroutines.Job? = null
    
    init {
        startIdleBehavior()
    }
    
    // State transitions with smooth interpolation
    fun transitionTo(targetState: CharacterState) {
        if (_currentState.value == targetState) return
        
        _currentState.value = CharacterState.TRANSITIONING
        _isAnimating.value = true
        
        viewModelScope.launch {
            delay(_config.stateTransitionDuration)
            _currentState.value = targetState
            _isAnimating.value = false
            
            // Start state-specific behavior
            when (targetState) {
                CharacterState.IDLE -> startIdleBehavior()
                CharacterState.LISTENING -> startListeningBehavior()
                CharacterState.THINKING -> startThinkingBehavior()
                CharacterState.SPEAKING -> startSpeakingBehavior()
                CharacterState.ENCOURAGING -> startEncouragingBehavior()
                CharacterState.CELEBRATING -> startCelebrationBehavior()
                CharacterState.HAPPY -> startHappyBehavior()
                CharacterState.CONCERNED -> startConcernedBehavior()
                CharacterState.SLEEPING -> startSleepingBehavior()
                CharacterState.REACTING_POSITIVE -> startReactionBehavior(CharacterState.REACTING_POSITIVE)
                CharacterState.REACTING_NEUTRAL -> startReactionBehavior(CharacterState.REACTING_NEUTRAL)
                else -> {}
            }
        }
    }
    
    // Speak with mouth animation sync
    fun speak(text: String, duration: Long = 2000) {
        transitionTo(CharacterState.SPEAKING)
        speakingJob?.cancel()
        speakingJob = viewModelScope.launch {
            val words = text.split(" ").filter { it.isNotBlank() }
            val wordDuration = duration / words.size.coerceAtLeast(1)
            
            for (word in words) {
                _speechProgress.value = 1f
                delay(_config.speakingMouthOpenDuration)
                _speechProgress.value = 0f
                delay(wordDuration - _config.speakingMouthOpenDuration)
            }
            
            // Return to appropriate state after speaking
            delay(500)
            if (_currentState.value == CharacterState.SPEAKING) {
                transitionTo(CharacterState.IDLE)
            }
        }
    }
    
    // React to user action (completion, error, etc.)
    fun react(positive: Boolean) {
        transitionTo(if (positive) CharacterState.REACTING_POSITIVE else CharacterState.REACTING_NEUTRAL)
        viewModelScope.launch {
            delay(800)
            if (_currentState.value == CharacterState.REACTING_POSITIVE || 
                _currentState.value == CharacterState.REACTING_NEUTRAL) {
                transitionTo(CharacterState.IDLE)
            }
        }
    }
    
    // Celebrate achievement
    fun celebrate() {
        transitionTo(CharacterState.CELEBRATING)
        celebrationJob?.cancel()
        celebrationJob = viewModelScope.launch {
            delay(_config.celebrationDuration)
            if (_currentState.value == CharacterState.CELEBRATING) {
                transitionTo(CharacterState.HAPPY)
                delay(2000)
                if (_currentState.value == CharacterState.HAPPY) {
                    transitionTo(CharacterState.IDLE)
                }
            }
        }
    }
    
    // Encourage during practice
    fun encourage() {
        transitionTo(CharacterState.ENCOURAGING)
        viewModelScope.launch {
            delay(3000)
            if (_currentState.value == CharacterState.ENCOURAGING) {
                transitionTo(CharacterState.IDLE)
            }
        }
    }
    
    // Show thinking state
    fun think() {
        transitionTo(CharacterState.THINKING)
    }
    
    // Listen to user
    fun listen() {
        transitionTo(CharacterState.LISTENING)
    }
    
    // Stop listening
    fun stopListening() {
        if (_currentState.value == CharacterState.LISTENING) {
            transitionTo(CharacterState.IDLE)
        }
    }
    
    // Private behavior methods
    private fun startIdleBehavior() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            while (_currentState.value == CharacterState.IDLE) {
                // Blink
                triggerMicroAnimation(CharacterAnimation.IDLE_BLINK)
                delay(_config.idleBlinkInterval)
                
                // Breathe (continuous, handled by loop animation)
                
                // Look around occasionally
                if (kotlin.random.Random.nextFloat() < _config.personality.curiosity) {
                    delay(_config.idleLookAroundInterval)
                    if (_currentState.value == CharacterState.IDLE) {
                        triggerMicroAnimation(CharacterAnimation.IDLE_LOOK_AROUND)
                    }
                }
            }
        }
    }
    
    private fun startListeningBehavior() {
        // Lean forward slightly, maintain eye contact
        viewModelScope.launch {
            delay(2000)
            if (_currentState.value == CharacterState.LISTENING) {
                // Subtle nod to show active listening
                triggerMicroAnimation(CharacterAnimation.LISTENING_START)
            }
        }
    }
    
    private fun startThinkingBehavior() {
        viewModelScope.launch {
            delay(1500)
            if (_currentState.value == CharacterState.THINKING) {
                triggerMicroAnimation(CharacterAnimation.THINKING_START)
            }
        }
    }
    
    private fun startSpeakingBehavior() {
        // Handled by speak() method
    }
    
    private fun startEncouragingBehavior() {
        // Warm, supportive animation loops
    }
    
    private fun startCelebrationBehavior() {
        // One-shot celebration, then loop happy
    }
    
    private fun startHappyBehavior() {
        // Sustained gentle happiness
    }
    
    private fun startConcernedBehavior() {
        // Empathetic expression
    }
    
    private fun startSleepingBehavior() {
        // Eyes closed, slow breathing
    }
    
    private fun startReactionBehavior(state: CharacterState) {
        // Quick reaction, then return to idle
    }
    
    private fun triggerMicroAnimation(animation: CharacterAnimation) {
        // Trigger a one-shot animation overlay
        // This would be handled by the Compose layer observing state changes
    }
    
    override fun onCleared() {
        idleJob?.cancel()
        speakingJob?.cancel()
        celebrationJob?.cancel()
        super.onCleared()
    }
}

// Compose helper to use CharacterViewModel
@Composable
fun rememberCharacterViewModel(): CharacterViewModel {
    return androidx.lifecycle.viewmodel.compose.viewModel()
}