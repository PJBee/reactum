# Reactum Companion App - Planning Document

## Overview
A companion Android application for the Reactum IME that provides a visual interface for managing images, GIFs, tags, and categories.

---

## Architecture

### Technology Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Architecture Pattern**: MVVM (Model-View-ViewModel)
- **Navigation**: Jetpack Navigation Compose
- **Database**: Room (SQLite) for local storage
- **Dependency Injection**: Hilt/Dagger
- **Image Loading**: Coil

### Project Structure
```
com.reactum.companion/
├── data/                    # Data layer
│   ├── model/              # Data models
│   │   ├── Image.kt
│   │   ├── Tag.kt
│   │   └── Category.kt
│   ├── local/              # Local storage (Room)
│   │   ├── dao/
│   │   ├── database/
│   │   └── repository/
│   └── remote/             # Remote sync (future)
├── ui/                     # UI layer
│   ├── screens/            # Screen implementations
│   │   ├── LibraryScreen.kt
│   │   ├── ImportScreen.kt
│   │   ├── TagManagementScreen.kt
│   │   └── SettingsScreen.kt
│   ├── components/         # Reusable UI components
│   │   ├── ImageGrid.kt
│   │   ├── TagChip.kt
│   │   └── CategorySelector.kt
│   ├── theme/              # App theming
│   └── navigation/         # Navigation graph
├── viewmodel/              # ViewModels
│   ├── LibraryViewModel.kt
│   ├── ImportViewModel.kt
│   ├── TagViewModel.kt
│   └── SettingsViewModel.kt
└── di/                     # Dependency injection modules
```

---

## Data Models

### Image Entity
```kotlin
@Entity(tableName = "images")
data class ImageEntity(
    @PrimaryKey val id: String,
    val uri: String,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val width: Int,
    val height: Int,
    val dateAdded: Long,
    val categoryId: String?,
    val isFavorite: Boolean = false
)
```

### Tag Entity
```kotlin
@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#FF6200EE",
    val dateCreated: Long
)
```

### Image-Tag Relationship (Many-to-Many)
```kotlin
@Entity(
    tableName = "image_tags",
    primaryKeys = ["imageId", "tagId"],
    foreignKeys = [
        ForeignKey(entity = ImageEntity::class, parentColumns = ["id"], childColumns = ["imageId"]),
        ForeignKey(entity = TagEntity::class, parentColumns = ["id"], childColumns = ["tagId"])
    ]
)
data class ImageTagCrossRef(
    val imageId: String,
    val tagId: String
)
```

### Category Entity
```kotlin
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: String = "#FF6200EE",
    val sortOrder: Int = 0,
    val dateCreated: Long
)
```

---

## Screen Designs

### 1. Library Screen (Home)
**Purpose**: Display all images/GIFs in a grid layout

**Components**:
- Top app bar with search functionality
- Filter chips for categories/tags
- Masonry/grid image display
- Pull-to-refresh
- Empty state illustration

**Features**:
- Grid view (2/3 columns)
- Image preview with aspect ratio preservation
- Tap to select/view details
- Long press for multi-select actions
- Category/tag filtering
- Search by filename or tags

---

### 2. Tag Management Screen
**Purpose**: CRUD operations for tags

**Components**:
- List of all tags
- Add tag FAB (Floating Action Button)
- Tag item with edit/delete options
- Color picker for tag colors

**Features**:
- **Create**: Add new tag with name and color
- **Read**: Display all tags in scrollable list
- **Update**: Edit tag name/color inline or via dialog
- **Delete**: Remove tag (with confirmation)
- Bulk operations on multiple tags

---

### 3. Image Import Screen
**Purpose**: Add new images with metadata

**Flow**:
1. **Image Selection** - Choose from gallery/camera
2. **Preview** - Show selected image
3. **Metadata Assignment**:
   - Category selector (dropdown or chips)
   - Tag assignment (searchable multi-select)
4. **Confirmation** - Save with summary

**Components**:
- Image picker button (Gallery/Camera options)
- Image preview with zoom capability
- Category dropdown/chip selector
- Tag search and selection interface
- Import confirmation dialog

---

### 4. Settings Screen
**Purpose**: Configuration for future features

**Placeholder Sections**:
- Storage management
- Sync settings (future)
- Theme preferences
- IME connection status
- About/Version info

---

## Database Schema (Room)

```kotlin
@Database(entities = [ImageEntity::class, TagEntity::class, CategoryEntity::class, ImageTagCrossRef::class], version = 1)
abstract class CompanionDatabase : RoomDatabase() {
    abstract fun imageDao(): ImageDao
    abstract fun tagDao(): TagDao
    abstract fun categoryDao(): CategoryDao
}
```

---

## Key Features Implementation Notes

### Image Loading & Caching
- Use Coil for async image loading with memory/disk caching
- Implement placeholder and error states
- Handle large images efficiently (downsampling)

### Tag Management UX
- Swipe actions on tag items (edit/delete)
- Color-coded tags for visual distinction
- Search/filter tags by name

### Import Flow Optimization
- Show image dimensions after selection
- Auto-detect if GIF vs static image
- Suggest categories based on filename patterns (future ML feature)

---

## Future Enhancements (Settings Page)
- Cloud sync integration
- Backup/restore functionality
- Theme customization (light/dark/auto)
- Grid density settings
- Image compression options
- IME connection preferences

---

## Dependencies Required
```gradle
dependencies {
    // Jetpack Compose
    implementation("androidx.compose.ui:ui:1.5.0")
    implementation("androidx.compose.material3:material3:1.1.0")
    
    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.0")
    
    // Room Database
    implementation("androidx.room:room-runtime:2.5.2")
    kapt("androidx.room:room-compiler:2.5.2")
    
    // Hilt DI
    implementation("com.google.dagger:hilt-android:2.48")
    kapt("com.google.dagger:hilt-compiler:2.48")
    
    // Image Loading
    implementation("io.coil-kt:coil-compose:2.4.0")
    
    // Coroutines & Flow
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
```
