# Reactum IME - Detailed Task Breakdown

This document breaks down the `REQUIREMENTS.md` phases into smaller, actionable steps.

## Phase 1: Foundation & Data Layer (TDD)

### Step 1.1: Domain Models
- [ ] Create `ImageAsset.kt` data class with fields: `id`, `uri`, `title`, `tags` (List<String>), `category`.
- [ ] Create `Tag.kt` data class with fields: `id`, `name`, `colorCode`.
- [ ] Write Unit Tests for `ImageAsset` and `Tag` (equality, serialization).

### Step 1.2: Database Schema & DAOs
- [ ] Define Room Entity classes for `ImageAssetEntity` and `TagEntity`.
- [ ] Create `AppDatabase.kt` with tables for images and tags.
- [ ] Implement `ImageDao.kt`:
    - [ ] `insertImage(ImageAsset)`
    - [ ] `deleteImage(id: Int)`
    - [ ] `updateImage(ImageAsset)`
    - [ ] `getAllImages(): Flow<List<ImageAsset>>`
    - [ ] `getImagesByTag(tagName: String): Flow<List<ImageAsset>>`
- [ ] Implement `TagDao.kt`:
    - [ ] `insertTag(Tag)`
    - [ ] `deleteTag(id: Int)`
    - [ ] `getAllTags(): Flow<List<Tag>>`
- [ ] Write Unit Tests for DAOs using an in-memory Room database.

### Step 1.3: Repository Interfaces & Implementations
- [ ] Define `ImageRepository` interface with methods from `ImageDao`.
- [ ] Define `TagRepository` interface with methods from `TagDao`.
- [ ] Implement `LocalImageRepository` and `LocalTagRepository` using Room.
- [ ] Write Unit Tests for Repositories mocking the DAOs.

## Phase 2: IME Core & Basic UI

### Step 2.1: InputMethodService Setup
- [ ] Create `ReactumIME.kt` extending `InputMethodService`.
- [ ] Implement `onCreate()`, `onStartInputView()`, `onDestroy()` lifecycle methods.
- [ ] Integrate `ServiceLifecycleDispatcher` for Compose compatibility.
- [ ] Write Integration Tests using `createComposeRule()` to verify service start/stop.

### Step 2.2: Keyboard Shell UI
- [ ] Create `KeyboardShell.kt` Composable.
- [ ] Implement empty state layout (placeholder for grid/tags).
- [ ] Add basic styling (padding, background color) matching design specs.

### Step 2.3: Tag Selector Component
- [ ] Create `TagSelector.kt` Composable.
- [ ] Accept a list of mock tags as parameters.
- [ ] Implement horizontal scrolling behavior (`LazyRow`).
- [ ] Add click listeners to select a tag (update local state).
- [ ] Write Snapshot Tests using Roborazzi for different tag counts.

## Phase 3: Image Grid & Input Integration

### Step 3.1: Image Grid Component
- [ ] Create `ImageGrid.kt` Composable.
- [ ] Implement `LazyVerticalGrid` with configurable span count.
- [ ] Integrate Coil for image loading (`AsyncImage`).
- [ ] Handle placeholder and error states for images.

### Step 3.2: Input Connection Logic
- [ ] Create `InputHandler.kt` utility class.
- [ ] Implement method to get current `InputConnection` from the service.
- [ ] Implement `commitImageAsText(image: ImageAsset)`:
    - [ ] Convert image URI to Base64 or send file path (depending on IME constraints).
    - [ ] Call `inputConnection.commitText()` with appropriate content type.

### Step 3.3: Integration & State Management
- [ ] Connect `TagSelector` selection to filter images in `ImageGrid`.
- [ ] Wire up click events in `ImageGrid` to call `InputHandler.commitImageAsText()`.
- [ ] Write Integration Tests verifying that clicking an image triggers the correct input connection method.

## Phase 4: Companion App

### Step 4.1: Image Import UI
- [ ] Create `ImportScreen.kt` Composable.
- [ ] Implement "Pick Images" button triggering system intent (`Intent.ACTION_GET_CONTENT`).
- [ ] Handle result in Activity/Fragment to get URIs.

### Step 4.2: Tagging & Categorization Screens
- [ ] Create `TagManagementScreen.kt`:
    - [ ] List existing tags.
    - [ ] Add/Edit/Delete tags.
- [ ] Create `ImageDetailScreen.kt`:
    - [ ] Display selected image.
    - [ ] Form to add/remove tags and change category.

### Step 4.3: Data Sync & Database Access
- [ ] Ensure Companion App shares the same Room database schema as the IME (using a shared library module or code generation).
- [ ] Implement logic in `ImportScreen` to save imported images to the local database via `ImageRepository`.
- [ ] Verify that changes made in the App are reflected in the IME (Room observers/Flow).

## Phase 5: Polish & Optimization

### Step 5.1: Performance Tuning
- [ ] Profile image loading with Coil to ensure smooth scrolling.
- [ ] Implement pagination for image grid if dataset is large.

### Step 5.2: Error Handling
- [ ] Add user-friendly error messages for failed imports or database issues.

### Step 5.3: Final Testing
- [ ] Run full suite of Unit, Snapshot, and Integration tests.
- [ ] Perform manual testing on various Android versions/devices.