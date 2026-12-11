package com.thefutureyou.app.character

// Character emotional/behavioral states
enum class CharacterState {
    IDLE,              // Neutral, breathing, occasional blink
    LISTENING,         // Attentive, slight lean forward, eye contact
    THINKING,          // Processing, subtle head tilt, "thinking" expression
    SPEAKING,          // Mouth moving, expressive, animated
    ENCOURAGING,       // Warm smile, nodding, supportive
    CELEBRATING,       // Joyful animation, confetti, excitement
    HAPPY,             // Sustained happiness, gentle smile
    CONCERNED,         // Empathetic, slight furrow, caring
    SLEEPING,          // Eyes closed, slow breathing (idle timeout)
    REACTING_POSITIVE, // Quick positive reaction (thumbs up, clap)
    REACTING_NEUTRAL,  // Quick neutral reaction (blink, small nod)
    TRANSITIONING      // Between states, smooth interpolation
}

// Character personality traits that affect behavior
data class CharacterPersonality(
    val name: String = "Lumina",
    val energyLevel: Float = 0.7f,        // 0.0 - 1.0
    val expressiveness: Float = 0.8f,     // How exaggerated animations are
    val responsiveness: Float = 0.9f,     // How quickly it reacts
    val warmth: Float = 0.85f,            // Emotional warmth
    val curiosity: Float = 0.75f          // How often it "looks around"
)

// Character configuration
data class CharacterConfig(
    val personality: CharacterPersonality = CharacterPersonality(),
    val idleBlinkInterval: Long = 3000,           // ms between blinks
    val idleBreathCycle: Long = 4000,             // ms per breath cycle
    val idleLookAroundInterval: Long = 8000,      // ms between look-around
    val stateTransitionDuration: Long = 300,      // ms for state transitions
    val speakingMouthOpenDuration: Long = 150,    // ms mouth stays open per syllable
    val celebrationDuration: Long = 3000,         // ms for celebration animation
    val listeningLeanAmount: Float = 0.15f,       // How much to lean when listening
    val thinkingTiltAmount: Float = 0.12f         // Head tilt when thinking
)

// Animation specifications for Lottie
enum class CharacterAnimation(val resourceName: String, val loop: Boolean = true) {
    IDLE("character_idle"),
    IDLE_BLINK("character_idle_blink", false),
    IDLE_BREATHE("character_idle_breathe"),
    IDLE_LOOK_AROUND("character_idle_look_around", false),
    LISTENING("character_listening"),
    LISTENING_START("character_listening_start", false),
    LISTENING_END("character_listening_end", false),
    THINKING("character_thinking"),
    THINKING_START("character_thinking_start", false),
    SPEAKING("character_speaking"),
    SPEAKING_START("character_speaking_start", false),
    ENCOURAGING("character_encouraging"),
    ENCOURAGING_LOOP("character_encouraging_loop"),
    CELEBRATING("character_celebrating", false),
    CELEBRATING_LOOP("character_celebrating_loop"),
    HAPPY("character_happy"),
    CONCERNED("character_concerned"),
    SLEEPING("character_sleeping"),
    REACTING_POSITIVE("character_react_positive", false),
    REACTING_NEUTRAL("character_react_neutral", false)
}

// State -> Animation mapping
val CharacterStateAnimationMap: Map<CharacterState, CharacterAnimation> = mapOf(
    CharacterState.IDLE to CharacterAnimation.IDLE,
    CharacterState.LISTENING to CharacterAnimation.LISTENING,
    CharacterState.THINKING to CharacterAnimation.THINKING,
    CharacterState.SPEAKING to CharacterAnimation.SPEAKING,
    CharacterState.ENCOURAGING to CharacterAnimation.ENCOURAGING_LOOP,
    CharacterState.CELEBRATING to CharacterAnimation.CELEBRATING,
    CharacterState.HAPPY to CharacterAnimation.HAPPY,
    CharacterState.CONCERNED to CharacterAnimation.CONCERNED,
    CharacterState.SLEEPING to CharacterAnimation.SLEEPING,
    CharacterState.REACTING_POSITIVE to CharacterAnimation.REACTING_POSITIVE,
    CharacterState.REACTING_NEUTRAL to CharacterAnimation.REACTING_NEUTRAL,
    CharacterState.TRANSITIONING to CharacterAnimation.IDLE
)