# Navigation: Type-Safe Routes via @Serializable

## Setup Requirements (Navigation 2.8.0+)

-   **Navigation Compose**: `androidx.navigation:navigation-compose` 2.8.0+ (stable type-safe APIs as of 2.8.0; 2.9.0 adds KClass-based non-reified overloads and value class support)
-   **Kotlin Serialization plugin**: `org.jetbrains.kotlin.plugin.serialization`
-   **kotlinx-serialization-json**: `org.jetbrains.kotlinx:kotlinx-serialization-json`

## Route Definitions

-   **Routes without arguments**: Use `@Serializable object`
    ```kotlin
    @Serializable object Home
    ```
-   **Routes with arguments**: Use `@Serializable data class`
    ```kotlin
    @Serializable data class Profile(val userId: String)
    ```
-   **KClass<T>**: Use if no arguments needed but you have a class (all params have defaults), e.g. `Profile::class`
-   **Sealed hierarchies**: Group routes via `sealed class/interface` with `@Serializable` subclasses for organization

## Building the Navigation Graph

```kotlin
NavHost(navController, startDestination = Home) {
    composable<Home> {
        HomeScreen(onNavigate = { id -> navController.navigate(Profile(id)) })
    }
    composable<Profile> { backStackEntry ->
        val profile: Profile = backStackEntry.toRoute<Profile>()
        ProfileScreen(profile.userId)
    }
}
```

Key points:
-   `composable<T>` takes a type parameter (no route strings)
-   `backStackEntry.toRoute<T>()` reconstructs the route object from args
-   `toRoute()` also available on `SavedStateHandle` for ViewModels
-   `navController.navigate(Profile(id))` is type-safe (compiler enforces correct types)
-   `popBackStack<T>()` pops all instances of type T; `popBackStack(Profile(42))` pops to a specific instance with matching args

## Deep Links to @Serializable Destinations

```kotlin
val uri = "https://www.example.com"
composable<Profile>(
    deepLinks = listOf(
        navDeepLink<Profile>(basePath = "$uri/profile/{id}")
    )
) { backStackEntry ->
    val profile: Profile = backStackEntry.toRoute<Profile>()
    ProfileScreen(profile.userId)
}
```

-   `navDeepLink<T>(basePath = "...")` infers URI pattern from `@Serializable` class properties
-   Non-optional properties become path parameters (e.g. `{id}`)
-   Optional properties (default values or nullable) are appended as query parameters
-   **Manifest**: Add `<intent-filter>` + `<data android:scheme="https" android:host="www.example.com" android:pathPrefix="/profile"/>` inside `<activity>` for external deep links
-   Can also create `PendingIntent` via `navDeepLink.createPendingIntent()` for notifications/shortcuts

## Passing Complex Arguments

### List<String> / primitive collections

-   **Built-in support**: Navigation 2.8+ includes built-in `NavType` for primitive types and their `List`/`Array` equivalents (String, Int, Long, Boolean, Float, etc.)
-   `List<String>` works out of the box — no custom `NavType` needed for `List<String>`
-   For `List<CustomType>` where CustomType is not a primitive, you need a custom `NavType`

### Custom NavType for complex types

```kotlin
val SearchFilterType = object : NavType<SearchFilter>(isNullableAllowed = false) {
    override fun get(bundle: Bundle, key: String): SearchFilter? =
        Json.decodeFromString(bundle.getString(key) ?: return null)
    override fun parseValue(value: String): SearchFilter =
        Json.decodeFromString(Uri.decode(value))
    override fun serializeAsValue(value: SearchFilter): String =
        Uri.encode(Json.encodeToString(value))
    override fun put(bundle: Bundle, key: String, value: SearchFilter) {
        bundle.putString(key, Json.encodeToString(value))
    }
}
```

Register it in the graph:
```kotlin
composable<Search>(
    typeMap = mapOf(typeOf<SearchFilter>() to SearchFilterType),
    deepLinks = listOf(
        navDeepLink<Search>(
            basePath = DEFAULT_URI,
            typeMap = mapOf(typeOf<SearchFilter>() to SearchFilterType)
        )
    )
) { ... }
```

-   `typeMap` must be passed to **both** `composable<T>()` and `navDeepLink<T>()`
-   Built-in helpers: `NavType.SerializableArrayType`, `NavType.EnumType()`
-   `navTypeOf<T>()` for types that already have a registered NavType (e.g. `LinkedHashSet`)

### Nested serializable objects

-   Nest `@Serializable` data classes as properties — kotlinx-serialization handles nested serialization automatically
-   Still need custom `NavType` in `typeMap` for non-primitive nested types

### Optional arguments

-   Properties with default values → optional in route (become query params)
-   Nullable properties (`val query: String?`) → optional
-   Navigation library automatically handles serialization of optional args

## Gotchas

-   **Serialization plugin required**: `kotlin("plugin.serialization")` must be applied; `@Serializable` alone is insufficient
-   **typeMap duplication**: Custom `NavType` entries must be registered in both `composable<T>` and `navDeepLink<T>` — the `typeMap` is not shared
-   **List<CustomType> needs custom NavType**: `List<String>` works natively, but `List<MyCustomClass>` requires a custom `NavType` — there is no generic `NavType.SerializableListType`
-   **Back stack behavior**: `popBackStack<T>()` (class) pops all instances; `popBackStack(instance)` (object) pops to exact match — important distinction for routes with args
-   **Circular navigation**: Navigating to same destination type with same args triggers no-op (no new back stack entry)
-   **ViewModel integration**: `savedStateHandle.toRoute<T>()` works for extracting route params in ViewModels
-   **Navigation 2.9.0**: Adds non-reified `KClass<T>` overloads for `composable` (useful for reflection/proguard scenarios) and value class support
-   **Argument validation**: No compile-time validation that passed args match destination expectations beyond type checking — runtime mismatches can still occur if `typeMap` is misconfigured
-   **Bundle size limits**: Large serialized objects in navigation args may hit Bundle size limits (~1MB); consider passing IDs and fetching data instead

## Sources

-   https://developer.android.com/guide/navigation/design/type-safety
-   https://developer.android.com/guide/navigation/type-safe-destinations
-   https://developer.android.com/develop/ui/compose/navigation
-   https://medium.com/androiddevelopers/navigation-compose-meet-type-safety-e081fb3cf2f8 (Ian Lake, Android Developers)
-   https://medium.com/androiddevelopers/type-safe-navigation-for-compose-105325a97657
-   https://developer.android.com/jetpack/androidx/releases/navigation (changelog)
-   https://stackoverflow.com/questions/78858250/type-safe-navigation-custom-list-navtype
-   https://stackoverflow.com/questions/79243296/android-compose-typesafe-navigation-passing-a-list
