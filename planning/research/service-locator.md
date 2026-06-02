# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Service Locator vs Hilt/Koin Tradeoffs

## Service Locator Pattern

- Class retrieves its own dependencies from a central registry rather than receiving them via constructor
- On Android, `Context.getSystemService()` is a built-in service locator
- Can be implemented with Kotlin `Context.xxx()` extension functions on `Application` or via a global `ServiceLocator` singleton
- **Pros:** Simple, minimal boilerplate, fast build times, small APK footprint, good for small projects or prototyping
- **Cons:** No compile-time safety (runtime errors), hidden dependencies, harder to test, tightly coupled to locator implementation, cross-dependencies between services complicate initialization order (`ServiceLocator` pattern in Android, Novak 2023)
- **Not recommended** for medium/large apps or when testability is required

## Context.xxx() Extension Pattern (Idiomatic Service Locator)

```kotlin
// In Application class
val Context.app: MyApp get() = application as MyApp

// Extension functions for common services
val Context.repository: UserRepository get() = app.di.getUserRepository()
val Context.database: AppDatabase get() = app.di.getDatabase()
```

- Access via `someContext.repository` from anywhere that has a `Context`
- Requires `Application` subclass to initialize services
- **Pitfall:** Must use `applicationContext`, never `activityContext`, in static/globals to avoid memory leaks
- **Pitfall:** `lateinit` properties on Application can throw `UninitializedPropertyAccessException` if accessed before `onCreate()` completes
- Works well for simple apps; becomes fragile as dependency graph grows

## Hilt (Dagger-Hilt) — 2026 Status

- Google's recommended DI framework for Android; actively maintained (latest: 2.51+)
- Uses **KSP** (not KAPT) since Hilt 2.48 — significantly faster compilation
- Supports **KSP2** in beta with Kotlin 2.0+ toolchain (Dagger 2.53+)
- **Does NOT support Kotlin Multiplatform** — this is a key differentiator vs Koin
- **Setup:** `@HiltAndroidApp` on Application, `@AndroidEntryPoint` on Activity/Fragment, `@HiltViewModel` + `hiltViewModel()` in Compose
- **Compile-time safety:** Full — missing bindings are compile errors
- **Performance:** Compile-time code generation adds ~10-30s to build times; runtime overhead is negligible
- **Learning curve:** Steep — many annotations (`@Inject`, `@Module`, `@Provides`, `@Binds`, `@InstallIn`, scoping annotations)
- **Best for:** Large teams, Google-first ecosystems, projects already using Dagger, when compile-time guarantees are critical

## Koin — 2026 Status

- **Version 4.2** (as of 2026); actively maintained by Kotzilla
- Pure Kotlin DSL — no annotations required, no code generation, no Gradle plugins (though Compiler Plugin is now recommended)
- **Supports Kotlin Multiplatform** — major advantage over Hilt
- **Compiler Plugin** (replaces KSP) provides compile-time safety: validates definitions, call sites, and full graph at compile time
- **Setup:** `startKoin { modules(...) }` in Application; `by inject()` for injection; `koinViewModel()` in Compose
- **Dynamic features:** Can load/unload modules at runtime, lazy background loading, feature flag injection — impossible with Hilt
- **Testing:** `KoinTest` + `KoinTestRule.create { modules(...) }` + `declareMock<T>()` (supports Mockito, MockK, any framework)
- **Learning curve:** Minutes to learn DSL; Compiler Plugin adds a small config step
- **Best for:** Small/mid teams, KMP projects, rapid prototyping, when runtime flexibility is needed

## Hilt vs Koin Comparison

| Aspect | Hilt | Koin |
|---|---|---|
| Compile-time safety | Always | With Compiler Plugin |
| KMP support | No | Yes |
| Build speed impact | High (code gen) | Low (DSL) / Medium (Compiler Plugin) |
| Runtime flexibility | None | Dynamic module loading/unloading |
| Boilerplate | High (annotations) | Low (DSL) |
| Learning curve | Steep | Shallow |
| Multi-module setup | Manual `@InstallIn` per module | Auto-discovery via `@Configuration` |
| Interface binding | Requires `@Binds` | Automatic |
| Error messages | Long stack traces | Clear, direct |

## Testing Patterns

### Hilt
- **Unit tests:** No Hilt needed — pass dependencies via constructor directly
- **Android instrumented tests:** `@HiltAndroidTest` + `HiltAndroidRule(this)` + `hiltRule.inject()`
- **Mocking:** `@BindValue @JvmField` for field-level injection in tests; `@TestInstallIn(replaces = [...])` to swap modules
- **ViewModel tests:** Direct constructor injection — Hilt not required

### Koin
- **Unit tests:** `class MyTest : KoinTest` + `KoinTestRule.create { modules(testModule) }`
- **Mocking:** `declareMock<T>()` with any mock framework (MockK recommended for Kotlin)
- **Override definitions:** `declare { factory { FakeService() } }` to replace real implementations
- **Module verification:** `myModule.verify()` (deprecated in favor of Compiler Plugin validation)
- **JUnit5:** `KoinTestExtension.create { modules(...) }` as `@RegisterExtension`

### Service Locator / Context extensions
- **Unit tests:** Pass `MockApplication` or `MockContext` via constructor; no DI framework to configure
- **Compose tests:** `createComposeLocal { LocalContext.current.applicationContext }` override
- **Simplest testing surface** but requires manual wiring in every test

## Known Pitfalls

### Memory Leaks
- **Static `Context` references:** Never store `Activity` context in `companion object` or `static` fields — use `applicationContext` only
- **Singleton holding `Context`:** If a singleton holds an `Activity` context, the Activity cannot be GC'd after rotation/destruction (ProAndroidDev memory leak guide)
- **Service Locator with Application context:** Generally safe IF it stores `applicationContext`, not `activityContext`
- **Long-lived Coroutines/Flow:** Collectors holding `ViewModel` or `Activity` references leak if not cancelled on lifecycle destroy — use `lifecycleScope` or `viewModelScope`

### Lifecycle Issues
- **`lateinit` before initialization:** `ServiceLocator.repository` throws if accessed before `Application.onCreate()` — guard with `::repository.isInitialized` or use `by lazy`
- **Configuration changes:** Service locator must survive `onCreate`/`onDestroy` cycles — `Application`-scoped services do; `Activity`-scoped do not
- **Process death:** Static/globals are lost on process death — DI frameworks handle re-injection; service locator must re-initialize

### Runtime Errors
- **Missing dependencies:** Service locator throws at runtime, not compile time — only caught during execution
- **Initialization order:** If Service A depends on Service B, B must be initialized first — no automatic topological sort like DI frameworks
- **No type safety:** String-based or interface-based lookups can silently return wrong type

### Hilt-Specific
- **Missing `@AndroidEntryPoint`:** Injected fields are `null` — common crash when copying Fragments
- **KSP version mismatch:** Hilt 2.x requires matching KSP version (e.g., `2.1.10-1.0.29` for Kotlin 2.1.10)
- **KSP2 not stable:** Dagger 2.53+ supports KSP2 but it's still beta and not enabled by default

### Koin-Specific
- **Global state:** `startKoin()` creates a global instance — test isolation requires `stopKoin()` between tests
- **Compiler Plugin required for safety:** Without the Compiler Plugin, Koin has no compile-time checks (pure runtime like classic service locator)
- **Compose integration:** Must use `koinViewModel()` or `get()` from `LocalContext.current` — not `hiltViewModel()`

## Sources

- [Dependency injection in Android — Android Developers](https://developer.android.com/training/dependency-injection)
- [Koin vs Hilt/Dagger — Official Koin Docs (v4.2)](https://insert-koin.io/docs/intro/koin-vs-hilt/)
- [Is Koin a DI Framework or a Service Locator? — kotzilla.io](https://blog.kotzilla.io/is-koin-a-dependency-injection-framework-or-a-service-locator)
- [Koin Testing — Official Koin Docs](https://insert-koin.io/docs/reference/koin-test/testing)
- [Memory Leaks in Android — ProAndroidDev](https://proandroiddev.com/memory-leaks-in-android-a-guide-for-android-developers-448fa86ced27)
- [Android Context and Memory Leaks — Stack Overflow](https://stackoverflow.com/questions/3346080/android-references-to-a-context-and-memory-leaks)
- [Hilt with KSP instead of KAPT — Stack Overflow](https://stackoverflow.com/questions/78316045/hilt-with-ksp-instead-of-kapt)
- [How to Properly Setup Hilt in Compose 2025 — DEV Community](https://dev.to/abdul_rehman_2050/how-to-properly-setup-hilt-in-android-jetpack-compose-project-in-2025-o56)
- [Service Locator Pattern in Android — Novak, INLOOPX](https://medium.com/inloopx/service-locator-pattern-in-android-af3830924c69)
- [Service Locator as Alternative to DI — Ng, Medium](https://medium.com/@austin17ng/service-locator-pattern-an-alternative-solution-for-dependency-injection-in-android-c16566f13afb)
- [Dagger/Hilt Release Notes — Android Developers](https://developer.android.com/jetpack/androidx/releases/hilt)
