# Reactum IME - Project Requirements Checklist

## 1. Overview
Reactum is a custom Android Input Method Editor (IME) built with Kotlin and Jetpack Compose. Unlike traditional keyboards, Reactum focuses on image-based input.

**Package ID**: `ee.pjb.reactum`

### Core Features
- [ ] **Image-Centric Input**: Users can import, categorize, and tag images via a companion app.
- [ ] **IME Interface**: When activated, the IME displays a scrollable grid of images and a horizontal list of tags.
- [ ] **Companion App**: Allows management (import/tag/category) of the image database.

## 2. Architecture
The project will follow a multi-module Gradle structure:

- [ ] `:core`: Shared domain models (`ImageAsset`, `Tag`) and Repository interfaces.
- [ ] `:data`: Room Database implementation for local storage of images and metadata.
- [ ] `:keyboard`: The IME module containing the `InputMethodService` and Compose UI.
- [ ] `:app`: The companion Android App for image management.

### Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose (for both App and IME)
- **Database**: Room DB
- **Image Loading**: Coil
- **DI**: Hilt
- **Async**: Kotlin Coroutines & Flow

### Plugin Architecture
The system supports extensible plugin modules for image search and enrichment:

- [ ] **Plugin Interface**: Define `ImageSearchPlugin` interface with standardized contract
- [ ] **Plugin Loader**: Dynamic loading of plugins from local files or remote sources
- [ ] **Plugin Registry**: Runtime registration and discovery of available plugins
- [ ] **Plugin Sandboxing**: Isolated execution context for security
- [ ] **Plugin Marketplace**: Optional integration for community plugin distribution

## 3. Development Methodology: TDD
All development will follow Test-Driven Development principles:
1. [ ] **Unit Tests**: Write tests for ViewModels and Repository interfaces before implementation.
2. [ ] **Snapshot Testing**: Use Roborazzi for Compose UI screenshot testing to prevent visual regressions.
3. [ ] **Integration Tests**: Use `createComposeRule()` to test IME state flows in isolation.

## 4. Phased Implementation Plan

### Phase 1: Foundation & Data Layer (TDD)
- [ ] Define domain models (`ImageAsset`, `Tag`).
- [ ] Implement Room DAOs and Repository interfaces.
**Goal**: Verified CRUD operations for images/tags in memory.

### Phase 2: IME Core & Basic UI
- [ ] Setup `InputMethodService` with Compose lifecycle integration.
- [ ] Create the "Shell" of the keyboard (empty state).
- [ ] Implement the horizontal Tag selector (mocked data).
**Goal**: Service lifecycle verified, basic Compose composition working.

### Phase 3: Image Grid & Input Integration
- [ ] Implement `LazyVerticalGrid` for images with Coil loading.
- [ ] Connect "Click on Image" event to `InputConnection.commitText()`.
**Goal**: Clicking an image triggers the correct input connection method.

### Phase 4: Companion App
- [ ] Build the UI for importing images (File Picker/Intent).
- [ ] Implement tagging/categorization screens.
- [ ] Sync data to the shared Room database.
**Goal**: Full image management workflow functional.

## 5. Technical Constraints & Best Practices
- [ ] **Memory Management**: Use Coil for automatic memory management and downsampling of images.
- [ ] **Lifecycle**: Properly integrate `InputMethodService` lifecycle with Compose using `ServiceLifecycleDispatcher`.
- [ ] **Window Types**: Rely on `InputMethodService` to manage window types; do not use overlay permissions.
- [ ] **Plugin Security**: Sandboxed plugin execution with permission boundaries.
- [ ] **Material You Design System**: Implement Material 3 design principles throughout the application for adaptive theming and modern UI consistency.
- [ ] **Dark Mode Support**: Full dark theme implementation following Material You dynamic color extraction from wallpaper, ensuring accessibility compliance across all screens.