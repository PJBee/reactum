# FlorisBoard Architecture Analysis

## Project Overview
**FlorisBoard** is a modern, open-source Android keyboard application written in Kotlin. It demonstrates excellent architectural patterns for complex input methods.

---

## Key Architectural Patterns

### 1. **Modular Library Structure**
```
lib/
├── android/     - Android-specific utilities
├── color/       - Color management system
├── compose/     - Jetpack Compose components
├── kotlin/      - Core Kotlin utilities
├── native/      - Native code bindings (JNI)
└── snygg/       - Custom styling engine
```
**Insight for Reactum**: Consider similar modular separation for platform-specific vs. core logic.

### 2. **IME Component Architecture**
The main IME is organized into functional modules:
- `clipboard` - Clipboard management with history
- `core` - Subtype management, language handling
- `dictionary` - User dictionary and spell checking
- `editor` - Text editing operations
- `input` - Haptic feedback, input modes
- `keyboard` - Keyboard rendering engine
- `popup` - Character popup system
- `smartbar` - Quick actions toolbar
- `text` - Text composition, gestures, key handling
- `theme` - Theming and customization
- `window` - IME window controller (resize/move)

**Insight for Reactum**: Clear separation of concerns with single-responsibility modules.

### 3. **Configuration Management**
```kotlin
// Externalized via gradle.properties
val projectMinSdk: String by project
val projectTargetSdk: String by project
```
Uses Gradle properties for build configuration, allowing easy customization per environment.

### 4. **Persistence Layer**
SQLite databases with Room:
- `ClipboardFilesDatabase` - Clipboard file storage
- `FlorisUserDictionaryDatabase` - User dictionary
- `ClipboardHistoryDatabase` - Clipboard history

**Insight for Reactum**: Consider similar database abstraction patterns.

### 5. **Extension System**
- Addons Store integration (beta.addons.florisboard.org)
- Supports themes, language packs, keyboard extensions
- API versioning: `FLADDONS_API_VERSION = "v~draft2"`

**Insight for Reactum**: Plugin/extension architecture enables community contributions.

### 6. **UI Architecture**
- Jetpack Compose for modern UI
- Separate landscape input handling
- Popup UI controller with mapping system
- Gesture recognition engine

### 7. **NLP Integration**
```nlp/
├── han/      - Chinese/Japanese/Korean NLP
└── latin/    - Latin script NLP
```
Modular language processing for different scripts.

---

## Technical Stack
- **Language**: Kotlin (JVM 11)
- **Build System**: Gradle KTS with plugins
- **UI Framework**: Jetpack Compose
- **Database**: Room + SQLite
- **Testing**: Kotest framework
- **Code Coverage**: Kover plugin
- **Serialization**: Kotlinx serialization
- **Dependency Injection**: KSP (Kotlin Symbol Processing)

---

## Key Design Decisions Worth Noting

1. **Privacy-first approach** - No telemetry, fully offline capable
2. **Extensibility through addons** - Community-driven feature expansion
3. **Advanced theming engine** - Snygg custom styling system
4. **Native code integration** - libnative for performance-critical operations
5. **Comprehensive testing** - Unit tests with Kotest, arbitraries for property-based testing
6. **Multi-channel distribution** - F-Droid, Google Play, Obtainium, manual APKs
7. **Crowdin localization** - Community-driven translation management

---

## Potential Reactum Inspirations

1. **Modular plugin architecture** - Like FlorisBoard's addon system
2. **Clean separation of concerns** - Each module has clear responsibilities
3. **Configuration externalization** - Environment-specific settings
4. **Database abstraction layer** - Room for persistence management
5. **Theme/styling engine** - Custom styling system (Snygg)
6. **NLP/language processing modules** - Script-specific processors
7. **Extension marketplace concept** - Community-driven feature distribution
8. **Property-based testing** - Kotest arbitraries for robust validation
9. **Native code optimization** - JNI for performance-critical paths
10. **Multi-platform UI abstraction** - Compose for cross-platform consistency
