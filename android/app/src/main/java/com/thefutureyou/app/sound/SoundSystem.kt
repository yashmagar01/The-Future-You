package com.thefutureyou.app.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import com.thefutureyou.app.R

// Sound effects for the app
enum class SoundEffect(val resourceId: Int, val volume: Float = 0.6f, val priority: Int = 1) {
    BUTTON_TAP(R.raw.sound_button_tap, 0.5f),
    BUTTON_LONG_PRESS(R.raw.sound_button_long_press, 0.4f),
    RECORDING_START(R.raw.sound_recording_start, 0.7f),
    RECORDING_STOP(R.raw.sound_recording_stop, 0.7f),
    RECORDING_COUNTDOWN(R.raw.sound_countdown_tick, 0.5f),
    RECORDING_COUNTDOWN_FINAL(R.raw.sound_countdown_final, 0.6f),
    TASK_COMPLETE(R.raw.sound_task_complete, 0.7f),
    ACHIEVEMENT_UNLOCK(R.raw.sound_achievement, 0.8f),
    STREAK_MILESTONE(R.raw.sound_streak, 0.7f),
    LEVEL_UP(R.raw.sound_level_up, 0.8f),
    CHARACTER_HAPPY(R.raw.sound_character_happy, 0.5f),
    CHARACTER_ENCOURAGE(R.raw.sound_character_encourage, 0.5f),
    CHARACTER_THINKING(R.raw.sound_character_thinking, 0.4f),
    TRANSITION_FORWARD(R.raw.sound_transition_forward, 0.4f),
    TRANSITION_BACK(R.raw.sound_transition_back, 0.4f),
    ERROR(R.raw.sound_error, 0.6f),
    SUCCESS(R.raw.sound_success, 0.6f),
    NOTIFICATION_GENTLE(R.raw.sound_notification_gentle, 0.5f)

// Companion object for resource ID mapping
// Actual raw resources need to be added to res/raw/
companion object {
    // Placeholder - replace with actual R.raw.* IDs when sounds are added
    private const val PLACEHOLDER_ID = 0
    
    fun getResourceId(effect: SoundEffect): Int = PLACEHOLDER_ID
}
}

// Sound manager using SoundPool for low-latency playback
class SoundManager(private val context: Context) : LifecycleObserver {
    private var soundPool: SoundPool? = null
    private val soundMap = mutableMapOf<SoundEffect, Int>()
    private var isEnabled = true
    private var masterVolume = 1.0f
    
    init {
        initializeSoundPool()
        loadSounds()
    }
    
    private fun initializeSoundPool() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attributes)
            .build()
    }
    
    private fun loadSounds() {
        soundPool?.let { pool ->
            SoundEffect.values().forEach { effect ->
                val soundId = pool.load(context, effect.resourceId, effect.priority)
                soundMap[effect] = soundId
            }
        }
    }
    
    fun play(effect: SoundEffect) {
        if (!isEnabled) return
        
        soundPool?.let { pool ->
            val soundId = soundMap[effect] ?: return
            val volume = effect.volume * masterVolume
            pool.play(soundId, volume, volume, effect.priority, 0, 1f)
        }
    }
    
    fun playWithHaptic(effect: SoundEffect, hapticType: HapticFeedbackType = HapticFeedbackType.LIGHT) {
        play(effect)
        // Haptic feedback would be triggered via View.performHapticFeedback
    }
    
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }
    
    fun isEnabled(): Boolean = isEnabled
    
    fun setMasterVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
    }
    
    fun getMasterVolume(): Float = masterVolume
    
    fun release() {
        soundPool?.release()
        soundPool = null
        soundMap.clear()
    }
    
    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() {
        release()
    }
}

// Haptic feedback types
enum class HapticFeedbackType {
    LIGHT,
    MEDIUM,
    HEAVY,
    SELECTION,
    SUCCESS,
    WARNING,
    ERROR
}

// Sound preferences stored in DataStore
data class SoundPreferences(
    val isEnabled: Boolean = true,
    val masterVolume: Float = 0.7f,
    val hapticsEnabled: Boolean = true
)

// Sound system interface for Compose
interface SoundSystem {
    fun play(effect: SoundEffect)
    fun playWithHaptic(effect: SoundEffect, hapticType: HapticFeedbackType)
    val isEnabled: Boolean
    val masterVolume: Float
    fun setEnabled(enabled: Boolean)
    fun setMasterVolume(volume: Float)
}

// Compose-friendly sound system wrapper
class ComposeSoundSystem(
    private val soundManager: SoundManager
) : SoundSystem {
    override fun play(effect: SoundEffect) = soundManager.play(effect)
    
    override fun playWithHaptic(effect: SoundEffect, hapticType: HapticFeedbackType) = 
        soundManager.playWithHaptic(effect, hapticType)
    
    override val isEnabled: Boolean get() = soundManager.isEnabled()
    
    override val masterVolume: Float get() = soundManager.getMasterVolume()
    
    override fun setEnabled(enabled: Boolean) = soundManager.setEnabled(enabled)
    
    override fun setMasterVolume(volume: Float) = soundManager.setMasterVolume(volume)
}