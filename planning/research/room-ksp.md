# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Room + KSP Notes

## Room + KSP Wiring

- **Dependencies** (Room 2.8.4, current as of 2026):
  - `implementation("androidx.room:room-runtime:$roomVersion")`
  - `ksp("androidx.room:room-compiler:$roomVersion")` — for Kotlin sources
  - `implementation("androidx.room:room-ktx:$roomVersion")` — coroutines/suspend support
  - Use `annotationProcessor` only for Java-only projects; **do not include both**
- **Build config**:
  - Apply KSP plugin: `id("com.google.devtools.ksp") version "<kotlin-version>-<ksp-version>" apply false` (project-level)
  - Apply in module: `id("com.google.devtools.ksp")`
  - KSP version matches Kotlin version (e.g., `2.1.20-2.0.1` for Kotlin 2.1.20)
- **KSP2** is the default since early 2025. Enable explicitly via `ksp.useKSP2=true` in `gradle.properties`
- Room Gradle Plugin added KSP2 support; Room 2.8+ targets Kotlin 2.0+ and requires KSP2
- **Migration from kapt**: Replace `kapt(...)` with `ksp(...)`; kapt is in maintenance mode. Can run both alongside during migration. ~2x faster build with KSP.
- Sources:
  - https://developer.android.com/training/data-storage/room
  - https://developer.android.com/build/migrate-to-ksp
  - https://github.com/google/ksp

## Schema Export & Migration

- Set `exportSchema = true` in `@Database` annotation
- With KSP, configure schema directory: `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`
- Schema files are JSON, stored per-version in `schemas/` directory — commit to version control
- **Auto-migrations** (Room 2.4.0+):
  - Declare in `@Database(autoMigrations = [...])` — Room infers simple changes (add column/table, etc.)
  - Fails if `exportSchema = false` or schema not yet compiled for new version
  - Room **cannot** detect table/column renames or deletions — requires `Migration` class for those
  - Test migrations with `room-testing` artifact
- Sources:
  - https://developer.android.com/training/data-storage/room/migrating-db-versions
  - https://medium.com/androiddevelopers/room-auto-migrations-d5370b0ca6eb

## `@Transaction` Patterns

- **Required** on DAO methods that execute multiple queries (e.g., `@Relation` queries, composite inserts)
- Room does **not** auto-wrap `@Relation` queries in transactions — manual `@Transaction` is mandatory
- Example:
  ```kotlin
  @Dao
  interface StudentDao {
      @Transaction
      @Query("SELECT * FROM students")
      suspend fun getStudentsWithCourses(): List<StudentWithCourses>
  }
  ```
- `@Transaction` ensures all queries in the method see a consistent snapshot of the database
- Sources:
  - https://dev.to/myougatheaxo/room-relations-guide-one-to-many-many-to-many-and-embedded-in-android-236a
  - https://commonsware.com/Room/pages/chap-roomrelations-005.html

## `Flow`-Returning Queries

- `@Query("...") fun getData(): Flow<T>` — emits whenever the queried data changes
- `@Query("...") fun getData(): Flow<List<T>>` — for list queries
- **No `suspend` needed** — `Flow` queries are inherently reactive
- Convert to `StateFlow` in ViewModel/Repository:
  ```kotlin
  val users: StateFlow<List<User>> = userDao.getAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
  ```
- Use `.distinctUntilChanged()` to avoid redundant emissions when unrelated rows change (SQLite triggers are table-level, not row-level)
- `LiveData` also supported but `Flow` is the Kotlin-coroutine-native recommendation
- Sources:
  - https://medium.com/androiddevelopers/room-flow-273acffe5b57
  - https://dev.to/myougatheaxo/local-db-design-patterns-room-repository-viewmodel-architecture-43bo

## Junction Tables with `@Relation`

- **Many-to-many**: define a junction entity with composite primary key and foreign keys:
  ```kotlin
  @Entity(
      tableName = "student_course",
      primaryKeys = ["studentId", "courseId"],
      foreignKeys = [
          ForeignKey(Student::class, ["id"], ["studentId"]),
          ForeignKey(Course::class, ["id"], ["courseId"])
      ]
  )
  data class StudentCourse(val studentId: Int, val courseId: Int)
  ```
- **Relation class** combining embedded entity + relation:
  ```kotlin
  data class StudentWithCourses(
      @Embedded val student: Student,
      @Relation(
          parentColumn = "id",
          entityColumn = "id",
          associateBy = Junction(StudentCourse::class, parentColumn = "studentId", entityColumn = "courseId")
      )
      val courses: List<Course>
  )
  ```
- `@Junction` specifies the cross-ref entity and column mappings for the join
- `@Relation.parentColumn` = column in parent entity; `entityColumn` = column in related entity
- Sources:
  - https://developer.android.com/training/data-storage/room/relationships/many-to-many
  - https://dev.to/myougatheaxo/room-relations-guide-one-to-many-many-to-many-and-embedded-in-android-236a

## Multi-Table Reactive Queries

- Use `@Relation` with `Flow` for reactive multi-table data:
  ```kotlin
  @Transaction
  @Query("SELECT * FROM users")
  fun getUsersWithOrders(): Flow<List<UserWithOrders>>
  ```
- For complex multi-table queries not covered by `@Relation`, write a single `@Query` with JOINs returning a custom data class
- Combine `Flow` from multiple DAOs using `combine {}` from kotlinx.coroutines.flow
- Sources:
  - https://developer.android.com/training/data-storage/room/relationships

## KSP2 Status (Confirmed 2026)

- KSP2 is **stable and the default** since early 2025
- Room Gradle Plugin supports KSP2 (schema directory handling fixed)
- Kotlin 2.0+ requires KSP2 — Room 2.8+ targets Kotlin 2.0+
- Enable via `gradle.properties`: `ksp.useKSP2=true` (explicit)
- KSP versioning: `kotlin-version-ksp-version` (e.g., `2.1.20-2.0.1`)
- KSP1 is in "best efforts" support mode — migration is strongly recommended
- Known issues: some edge cases with `@Serializable` entities and KSP2 (track on GitHub)
- Source:
  - https://github.com/google/ksp
  - https://developer.android.com/jetpack/androidx/releases/room
  - https://android-developers.googleblog.com/2023/12/ksp2-preview-kotlin-k2-standalone.html
