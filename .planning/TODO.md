# Reactum IME - Development TODO Checklist

> **Purpose**: Granular, actionable tasks optimized for local LLM execution with clear verification criteria.

---

## 📋 Phase 1: Project Setup & Configuration (Priority: HIGH)

### 1.1 Gradle Configuration
- [ ] Create `settings.gradle.kts` with multi-module structure (`:core`, `:data`, `:keyboard`, `:app`)
- [ ] Configure Kotlin version in `build.gradle.kts` (recommend 1.9.x or newer)
- [ ] Add Android Gradle Plugin dependency
- [ ] Configure Hilt plugin for DI
- [ ] Add Roborazzi plugin configuration for snapshot testing
- [ ] **Verify**: Run `./gradlew tasks --all` to confirm modules are recognized

### 1.2 Dependencies Setup
- [ ] Add Room dependencies (`room-runtime`, `room-ktx`, `room-compiler`) in `:data`
- [ ] Add Coil dependency for image loading in `:keyboard` and `:app`
- [ ] Add Hilt dependencies in all modules
- [ ] Add Kotlin Coroutines dependencies in shared modules
- [ ] **Verify**: Run `./gradlew :core:dependencies --configuration releaseCompileClasspath`

### 1.3 Package Structure Creation
- [ ] Create package structure for `:core` (models, repositories, plugins)
- [ ] Create package structure for `:data` (database, dao, entities)
- [ ] Create package structure for `:keyboard` (ime, compose components)
- [ ] Create package structure for `:app` (screens, viewmodels)
- [ ] **Verify**: All packages exist with correct hierarchy

---

## 📋 Phase 2: Core Domain Models & Database (Priority: HIGH)

### 2.1 ImageAsset Model (`:core/models/ImageAsset.kt`)
- [ ] Create data class with fields: `id`, `uri`, `title`, `tags` (List<String>), `category`
- [ ] Add Room entity annotations if used directly in database
- [ ] Implement `equals()` and `hashCode()` for equality comparison
- [ ] **Test**: Write unit test verifying object serialization/deserialization

### 2.2 Tag Model (`:core/models/Tag.kt`)
- [ ] Create data class with fields: `id`, `name`, `colorCode`
- [ ] Add validation for color code format (hex string)
- [ ] **Test**: Write unit test verifying tag creation and comparison

### 2.3 Room Database Setup (`:data/database/AppDatabase.kt`)
- [ ] Create abstract class extending `RoomDatabase`
- [ ] Define DAOs as abstract methods
- [ ] Add database migration strategy (start with version 1)
- [ ] **Test**: Verify in-memory database creation succeeds

### 2.4 Image DAO (`:data/dao/ImageDao.kt`)
- [ ] Create interface extending `BaseDao`
- [ ] Implement `@Insert` for single image
- [ ] Implement `@Delete` by ID
- [ ] Implement `@Update` for modifications
- [ ] Implement `@Query("SELECT * FROM images")` returning Flow
- [ ] Implement `@Query("SELECT * FROM images WHERE tag IN (:tags)")` for filtering
- [ ] **Test**: Write DAO tests using in-memory Room database

### 2.5 Tag DAO (`:data/dao/TagDao.kt`)
- [ ] Create interface extending `BaseDao`
- [ ] Implement insert, delete, update operations
- [ ] Implement query returning all tags as Flow
- [ ] **Test**: Write DAO tests for CRUD operations

### 2.6 Repository Layer (`:core/repositories/`)
- [ ] Define `ImageRepository` interface with abstract methods
- [ ] Define `TagRepository` interface with abstract methods
- [ ] Implement `LocalImageRepository` using Room DAOs
- [ ] Implement `LocalTagRepository` using Room DAOs
- [ ] **Test**: Write repository tests mocking DAOs

---

## 📋 Phase 3: IME Service Foundation (Priority: HIGH)

### 3.1 InputMethodService Setup (`:keyboard/ime/ReactumIME.kt`)
- [ ] Create class extending `InputMethodService`
- [ ] Implement `onCreate()` with Hilt injection setup
- [ ] Integrate `ServiceLifecycleDispatcher` for Compose compatibility
- [ ] Override `onStartInputView()` to initialize keyboard UI
- [ ] Override `onDestroy()` for cleanup
- [ ] **Test**: Write integration test verifying service lifecycle events

### 3.2 IME Manifest Configuration (`:keyboard/AndroidManifest.xml`)
- [ ] Add `<service>` declaration with `android:permission="android.permission.BIND_INPUT_METHOD"`
- [ ] Add `<meta-data>` for IME settings
- [ ] Configure input method subtypes (if needed)
- [ ] **Verify**: Check manifest merges correctly in build output

---

## 📋 Phase 4: Keyboard UI Components (Priority: MEDIUM)

### 4.1 Keyboard Shell (`:keyboard/compose/KeyboardShell.kt`)
- [ ] Create Composable function for keyboard container
- [ ] Implement basic layout with padding and background
- [ ] Add placeholder state for empty keyboard
- [ ] **Test**: Write snapshot test using Roborazzi

### 4.2 Tag Selector (`:keyboard/compose/TagSelector.kt`)
- [ ] Create Composable accepting `List<Tag>` parameter
- [ ] Implement horizontal scrolling with `LazyRow`
- [ ] Add click handler to update selected tag state
- [ ] Style selected vs unselected tags differently
- [ ] **Test**: Write snapshot test for different tag counts (0, 1, many)

### 4.3 Image Grid (`:keyboard/compose/ImageGrid.kt`)
- [ ] Create Composable accepting `List<ImageAsset>` parameter
- [ ] Implement `LazyVerticalGrid` with configurable span count
- [ ] Integrate Coil's `AsyncImage` for loading images
- [ ] Add placeholder and error state handling
- [ ] **Test**: Write snapshot test for grid layout variations

### 4.4 Input Connection Handler (`:keyboard/ime/InputHandler.kt`)
- [ ] Create utility class with access to current `InputConnection`
- [ ] Implement method to commit image URI as text
- [ ] Handle IME constraints (max text length, content type)
- [ ] **Test**: Write mock test verifying input connection calls

---

## 📋 Phase 5: Companion App Foundation (Priority: MEDIUM)

### 5.1 App Entry Point (`:app/App.kt`)
- [ ] Create Application class with Hilt setup
- [ ] Initialize database instance for shared access
- [ ] Configure Coil image loader singleton
- [ ] **Verify**: App launches without crashes

### 5.2 Image Import Screen (`:app/screens/ImportScreen.kt`)
- [ ] Create Composable with "Pick Images" button
- [ ] Implement `Intent.ACTION_GET_CONTENT` for file picker
- [ ] Handle result in Activity to retrieve URIs
- [ ] **Test**: Write UI snapshot test for import screen state

### 5.3 Tag Management Screen (`:app/screens/TagManagementScreen.kt`)
- [ ] Create list view of existing tags
- [ ] Add "Add Tag" button with dialog form
- [ ] Implement edit/delete functionality per tag
- [ ] **Test**: Write snapshot test for empty vs populated states

### 5.4 Image Detail Screen (`:app/screens/ImageDetailScreen.kt`)
- [ ] Create screen showing selected image preview
- [ ] Add form fields for tags and category selection
- [ ] Implement save functionality to update database
- [ ] **Test**: Write snapshot test for detail view layout

---

## 📋 Phase 6: Plugin Architecture (Priority: LOW)

### 6.1 Plugin Interface (`:core/plugins/ImageSearchPlugin.kt`)
- [ ] Define interface with `pluginId`, `version`, `search()`, `supportsFilter()` methods
- [ ] Create `PluginMetadata` data class for registration info
- [ ] Define `PluginException` hierarchy for error handling
- [ ] **Test**: Write unit tests for interface contract validation

### 6.2 Plugin Loader (`:core/plugins/PluginLoader.kt`)
- [ ] Implement file-based loading from plugin directory
- [ ] Add network-based loading capability (optional)
- [ ] Create isolated `ClassLoader` for each plugin
- [ ] **Test**: Write mock tests for loader behavior

### 6.3 Plugin Registry (`:core/plugins/PluginRegistry.kt`)
- [ ] Implement singleton pattern for runtime discovery
- [ ] Add ServiceLoader integration for automatic registration
- [ ] Implement version compatibility checking
- [ ] **Test**: Write unit tests for registry operations

---

## 📋 Phase 7: Testing & Quality Assurance (Priority: HIGH)

### 7.1 Unit Tests (`:core/test/`, `:data/test/`)
- [ ] Write tests for all domain models
- [ ] Write tests for DAOs using in-memory Room database
- [ ] Write tests for repositories with mocked dependencies
- [ ] **Target**: Achieve >80% code coverage on core modules

### 7.2 Snapshot Tests (`:keyboard/test/`, `:app/test/`)
- [ ] Configure Roborazzi for screenshot comparison
- [ ] Write snapshot tests for all major UI components
- [ ] Establish baseline images for regression detection
- [ ] **Target**: All snapshots pass on clean build

### 7.3 Integration Tests (`:keyboard/test/`, `:app/test/`)
- [ ] Write IME lifecycle tests using `createComposeRule()`
- [ ] Test image grid click → input connection flow
- [ ] Test companion app data sync with Room database
- [ ] **Target**: Critical user flows covered

---

## 📋 Phase 8: Polish & Optimization (Priority: LOW)

### 8.1 Performance Tuning
- [ ] Profile image loading with Coil for smooth scrolling
- [ ] Implement pagination for large image datasets
- [ ] Optimize database queries for common access patterns
- [ ] **Verify**: Scrolling performance >50fps on target devices

### 8.2 Error Handling & UX
- [ ] Add user-friendly error messages for failed imports
- [ ] Implement plugin failure recovery mechanisms
- [ ] Add loading states and progress indicators
- [ ] **Verify**: Graceful degradation on all error paths

---

## ✅ Completion Criteria

| Phase | Success Metric |
|-------|----------------|
| 1-2 | All unit tests pass, database CRUD verified |
| 3-4 | IME service starts, basic UI renders correctly |
| 5 | Companion app can import and manage images |
| 6 | Plugin system loads and discovers plugins |
| 7 | >80% test coverage, all snapshot tests green |
| 8 | Performance meets targets on reference device |

---

**Last Updated**: 2026-05-03
**Status**: Ready for implementation