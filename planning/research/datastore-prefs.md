# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# DataStore Preferences — Research Notes

## Dependencies (2026, current version 1.1.x–1.2.x)

- `implementation("androidx.datastore:datastore-preferences:1.1.7")` (or latest 1.2.x)
- No separate `datastore-preferences-core` artifact needed — keys are in the main artifact
- Optional: `androidx.datastore:datastore-tink` for encryption (replaces deprecated `EncryptedSharedPreferences` from `security-crypto:1.1.0-alpha07`)

## Typed Keys with `preferencesKey<T>()`

- Define keys as top-level `val` using type-specific delegates:
  - `stringPreferencesKey("key")` → `String?`
  - `intPreferencesKey("key")` → `Int?`
  - `booleanPreferencesKey("key")` → `Boolean?`
  - `floatPreferencesKey("key")` → `Float?`
  - `longPreferencesKey("key")` → `Long?`
  - `stringSetPreferencesKey("key")` → `Set<String>?`
- Group keys in a companion object or sealed object for discoverability:
  ```kotlin
  object PreferenceKeys {
      val DARK_MODE = booleanPreferencesKey("dark_mode")
      val USERNAME = stringPreferencesKey("username")
      val FONT_SIZE = intPreferencesKey("font_size")
  }
  ```
- Preferences DataStore is **not** schema-enforced — wrong key = `null` at runtime, no compile-time safety (unlike Proto DataStore)

## `DataStore<Preferences>` Singleton Scope

- **Top-level property delegate** (recommended by official docs):
  ```kotlin
  val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
  ```
  - Must call once at top level of a Kotlin file
  - Under the hood uses `Lazy` — only instantiated on first access
  - Uses `Application` context implicitly via `Context.createDataStore()`
- **Do not create multiple instances** with the same name in the same process — DataStore guarantees one instance per name per process
- **Hilt pattern**:
  ```kotlin
  @Module
  @InstallIn(SingletonComponent::class)
  object DataStoreModule {
      @Provides
      @Singleton
      fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> {
          return context.settingsDataStore
      }
  }
  ```
- Inject `DataStore<Preferences>` into repositories/ViewModels via constructor injection
- **Alternative (manual)**: `context.createDataStore(name = "settings")` — gives more control (custom serializers, migrations) but requires manual singleton management

## `collectAsStateWithLifecycle` Integration

- Requires `implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0+")`
- Converts a `Flow<T>` into `State<T>` in a lifecycle-aware manner:
  ```kotlin
  val darkModeState = settingsRepository.darkModeFlow
      .collectAsStateWithLifecycle(initial = false)
  ```
- **Pauses collection** when composable is not visible (saved/hidden), resuming when visible again — saves battery and resources
- **Prefer over** `collectAsState()` (which is not lifecycle-aware and collects even when off-screen)
- For `Flow` → `State<T>` mapping in repository:
  ```kotlin
  val darkModeFlow: Flow<Boolean> = dataStore.data
      .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
      .map { preferences -> preferences[DARK_MODE] ?: false }
  ```
- `initial` parameter is critical — prevents flashing default UI on first composition
- In ViewModels, use plain `.collect()` in `viewModelScope` or expose as `StateFlow`

## Gotchas & Best Practices

- **All I/O is on background threads** — DataStore uses `Dispatchers.IO` internally; never blocks main thread
- **Corruption handling**: `IOException` is caught in the flow; use `.catch { emit(emptyPreferences()) }` to recover gracefully
- **Initial value**: `dataStore.data` emits `emptyPreferences()` on first read — always provide sensible defaults via `?:` in `.map {}`
- **`edit {}` is transactional** — concurrent writes are serialized; no race conditions within a single DataStore instance
- **`first()` on `.data` flow** is a common anti-pattern (blocks coroutine until first emit); prefer `.catch { emit(emptyPreferences()) }` pattern
- **SharedPreferences migration**:
  ```kotlin
  val dataStore = context.createDataStore(
      name = "settings",
      migrations = listOf(SharedPreferencesMigration(context, "old_shared_prefs_name"))
  )
  ```
  - Migration runs automatically on first read; only runs if old keys exist
- **`EncryptedSharedPreferences` is deprecated** (security-crypto 1.1.0-alpha07); migrate to `datastore-tink` for encrypted storage
- **Multi-process**: DataStore is not designed for multi-process access; use `MultiProcessDataStore` if needed (rare)

## Sources

- https://developer.android.com/topic/libraries/architecture/datastore (official docs, updated 2026-04-07)
- https://developer.android.com/jetpack/androidx/releases/datastore (release notes, updated 2026-04-22)
- https://developer.android.com/develop/ui/compose/state (Compose state docs)
- https://medium.com/androiddevelopers/consuming-flows-safely-in-jetpack-compose-cde014d0d5a3 (Google blog on lifecycle-aware collection)
- https://medium.com/@ramadan123sayed/10-essential-patterns-for-datastore-in-android-preferences-proto-migration-from-db81771dc415 (2026 patterns guide)
- https://www.droidcon.com/2025/12/16/goodbye-encryptedsharedpreferences-a-2026-migration-guide/ (encryption deprecation)
- https://developer.android.com/kotlin/multiplatform/datastore (KMP setup, updated 2026-04-22)
