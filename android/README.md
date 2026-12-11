# The Future You - Android App

A native Android application for The Future You - an AI-powered communication, reflection, and personal growth platform.

## Features

- **Dashboard** - Personal growth space with animated character companion, progress tracking, and practice suggestions
- **Practice** - Multiple practice modes (Daily Reflection, Impromptu Speaking, Storytelling, etc.)
- **Recording** - Full-screen recording experience with countdown, live audio visualization, and character interaction
- **Analysis** - Detailed speech analysis with scores, metrics, insights, and transcript
- **AI Companion** - Chat with your AI companion for support and guidance
- **Progress** - Level system, XP, streaks, achievements, and session history
- **Profile** - User profile with stats, achievements, and account settings
- **Settings** - Sound, haptics, theme, reminders, privacy, and data management

## Architecture

### Technology Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3
- **Architecture**: MVVM with Hilt Dependency Injection
- **Navigation**: Navigation Compose
- **Local Storage**: Room Database + DataStore Preferences
- **Networking**: Retrofit + Moshi + OkHttp
- **Image Loading**: Coil
- **Animations**: Lottie Compose + Compose Animation APIs
- **Media**: Media3 (ExoPlayer) for audio playback
- **Camera**: CameraX for video recording
- **ML**: ML Kit Face Detection (for character reactions)

### Project Structure
```
android/
├── app/
│   ├── src/main/
│   │   ├── java/com/thefutureyou/app/
│   │   │   ├── TheFutureYouApplication.kt
│   │   │   ├── ui/
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── theme/          # Design system (colors, typography, shapes)
│   │   │   │   ├── components/     # Reusable UI components
│   │   │   │   ├── navigation/     # Navigation graph & routes
│   │   │   │   └── screens/        # Screen composables
│   │   │   │       ├── dashboard/
│   │   │   │       ├── practice/
│   │   │   │       ├── recording/
│   │   │   │       ├── analysis/
│   │   │   │       ├── companion/
│   │   │   │       ├── progress/
│   │   │   │       ├── onboarding/
│   │   │   │       ├── profile/
│   │   │   │       └── settings/
│   │   │   ├── character/          # Animated character system
│   │   │   ├── sound/              # Sound effects & haptics
│   │   │   ├── data/               # Data layer (repository, local, remote)
│   │   │   ├── domain/             # Domain layer (use cases, models)
│   │   │   ├── di/                 # Hilt modules
│   │   │   └── util/               # Utilities
│   │   ├── res/
│   │   │   ├── values/             # Strings, colors, themes
│   │   │   ├── xml/                # Config files
│   │   │   └── drawable/           # Vector drawables
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

### Design System

The app uses a custom design system inspired by the ReGain reference app:

- **Colors**: Warm teal primary, coral secondary, violet tertiary
- **Typography**: System fonts with Inter-like characteristics
- **Shapes**: Organic rounded corners (4-32dp)
- **Spacing**: 4dp base unit
- **Elevation**: Subtle shadows for depth

### Character System

The animated companion character (Lumina) supports multiple states:
- Idle, Breathing, Blinking, Looking Around
- Listening, Thinking, Speaking
- Encouraging, Celebrating, Happy, Concerned
- Reacting (Positive/Neutral), Sleeping

Implemented with both Lottie animations (primary) and custom Canvas rendering (fallback).

### Sound System

Subtle sound effects for:
- Button interactions
- Recording start/stop
- Task completion
- Achievements
- Character reactions
- Transitions

Includes master volume control, sound toggle, and haptic feedback integration.

## Building the App

### Prerequisites
- Android Studio Koala (2024.1.1) or later
- JDK 17
- Android SDK 34
- Gradle 8.7+

### Build Commands

```bash
# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Install debug APK to connected device
./gradlew installDebug

# Run tests
./gradlew test

# Run instrumented tests
./gradlew connectedAndroidTest
```

### APK Location
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

## Configuration

### API Endpoints
Configure in `local.properties` or build config:
```properties
api.base.url=https://api.thefutureyou.app/
supabase.url=https://lgfrnuzuyammbqxcqgyo.supabase.co
supabase.anon.key=your_anon_key
```

### Feature Flags
Enable/disable features in `gradle.properties`:
```properties
enableAnalytics=true
enableCrashlytics=false
enableCharacterAnimations=true
```

## Testing

### Unit Tests
```bash
./gradlew test
```

### UI Tests
```bash
./gradlew connectedAndroidTest
```

### Test Coverage
```bash
./gradlew jacocoTestReport
```

## Character Animation Assets

Lottie animation files should be placed in `app/src/main/res/raw/`:
- `character_idle.json`
- `character_idle_blink.json`
- `character_listening.json`
- `character_thinking.json`
- `character_speaking.json`
- `character_encouraging.json`
- `character_celebrating.json`
- `character_happy.json`
- `character_concerned.json`
- `character_sleeping.json`
- `character_react_positive.json`
- `character_react_neutral.json`

## Sound Assets

Sound files (Ogg/MP3) should be placed in `app/src/main/res/raw/`:
- `sound_button_tap.ogg`
- `sound_recording_start.ogg`
- `sound_recording_stop.ogg`
- `sound_task_complete.ogg`
- `sound_achievement.ogg`
- `sound_level_up.ogg`
- `sound_character_happy.ogg`
- `sound_transition_forward.ogg`
- `sound_error.ogg`
- `sound_success.ogg`

## Accessibility

- Full TalkBack support
- Dynamic font scaling
- High contrast support
- Reduced motion support
- Haptic feedback alternatives

## Performance

- Lazy lists for large datasets
- Image caching with Coil
- State hoisting for recomposition optimization
- Baseline profiles for startup optimization

## License

Proprietary - The Future You Team

---

**Branch**: `Regain` - Android native implementation
**Base**: `main` - Web application (React/Vite)