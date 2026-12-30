package app.pjb.reactum.provider

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.UiTestFixtures
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.MIGRATION_1_2
import app.pjb.reactum.data.db.MIGRATION_2_3
import app.pjb.reactum.data.db.MIGRATION_3_4
import app.pjb.reactum.data.db.SmartTagEntity
import app.pjb.reactum.data.db.SmartTagPredicate
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.ThemeMode
import app.pjb.reactum.keyboard.GridCache
import app.pjb.reactum.keyboard.LibraryClient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.FileNotFoundException

@RunWith(AndroidJUnit4::class)
class ProviderContractTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db: LibraryDatabase by lazy {
        Room
            .databaseBuilder(context, LibraryDatabase::class.java, "reactum.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }

    @Before
    fun clearLibrary() = runBlocking { db.imageDao().deleteByIds(allIds()) }

    /** Hermetic built-in: the GIF smart tag must exist AND be keyboard-visible regardless of
     * migration/startup seeding order (or a visibility test that just ran). */
    @Before
    fun ensureBuiltInSmartTag() =
        runBlocking {
            if (db.smartTagDao().getByName("GIF") == null) {
                db.smartTagDao().insert(
                    SmartTagEntity(name = "GIF", predicate = SmartTagPredicate.ANIMATED.name, params = "{}"),
                )
            }
            db.smartTagDao().setHiddenOnKeyboard("GIF", false)
        }

    @After
    fun clearLibraryAfter() = runBlocking { db.imageDao().deleteByIds(allIds()) }

    private fun allIds(): List<Long> =
        runBlocking {
            db
                .imageDao()
                .observeAll()
                .first()
                .map { it.image.id }
        }

    private fun seed(
        name: String,
        position: Int,
        tags: List<String> = emptyList(),
        isAnimated: Boolean = false,
    ): Long {
        val id =
            UiTestFixtures.seedImage(
                db,
                name,
                position,
                tags,
                widthPx = 1,
                heightPx = 2,
                sizeBytes = 3L,
                isAnimated = isAnimated,
            )
        java.io.File(context.filesDir, "images").mkdirs()
        java.io.File(context.filesDir, "images/$name").writeBytes(byteArrayOf(9, 8, 7))
        return id
    }

    @Test
    fun metadataQueryReturnsRowsInPositionOrderWithConcatenatedTags() {
        seed("beta.png", 2)
        seed("alpha.png", 1, tags = listOf("pets"))
        checkNotNull(context.contentResolver.query(LibraryContract.BASE_URI, null, null, null, null)).use { cursor ->
            val names = mutableListOf<String>()
            val tagsByName = mutableMapOf<String, String>()
            while (cursor.moveToNext()) {
                names += cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_NAME))
                tagsByName[names.last()] =
                    cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_TAGS)).orEmpty()
            }
            assertEquals(listOf("alpha.png", "beta.png"), names)
            assertEquals("pets", tagsByName["alpha.png"])
            assertEquals("", tagsByName["beta.png"])
        }
    }

    /**
     * Smart tags (design decision 8): the provider evaluates criteria in SQL and emits
     * matching names in the separate smart_tags column; manual tags stay in tags.
     */
    @Test
    fun animatedRowCarriesGifSmartTagStaticRowCarriesNone() {
        seed("static.png", 1)
        seed("anim.png", 2, isAnimated = true)
        checkNotNull(context.contentResolver.query(LibraryContract.BASE_URI, null, null, null, null)).use { cursor ->
            val tagsByName = mutableMapOf<String, String>()
            val smartTagsByName = mutableMapOf<String, String>()
            while (cursor.moveToNext()) {
                val name = cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_NAME))
                tagsByName[name] = cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_TAGS)).orEmpty()
                smartTagsByName[name] =
                    cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_SMART_TAGS)).orEmpty()
            }
            assertEquals("GIF", smartTagsByName["anim.png"])
            assertEquals("", smartTagsByName["static.png"])
            assertEquals("", tagsByName["anim.png"])
            assertEquals("", tagsByName["static.png"])
        }
    }

    /** Reserved-name safety at the provider layer: smart names never leak into the manual tags column. */
    @Test
    fun manualTagsStayInTagsColumnBesideSmartTag() {
        seed("anim.png", 1, tags = listOf("pets"), isAnimated = true)
        checkNotNull(context.contentResolver.query(LibraryContract.BASE_URI, null, null, null, null)).use { cursor ->
            cursor.moveToFirst()
            assertEquals(
                "pets",
                cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_TAGS)),
            )
            assertEquals(
                "GIF",
                cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_SMART_TAGS)),
            )
        }
    }

    /**
     * 2026-12-27 fix (user-reported chip-order divergence): the library chip row and the IME
     * chip row must list tags in the SAME order for the same library. Library side =
     * [LibraryRepository.observeAllTagsUnified]; IME side = provider rows through
     * [GridCache] (the exact pipeline [LibraryClient] feeds the keyboard). Both route through
     * `TagOrdering`: smart first alphabetical, then manual in the persisted `sortOrder`
     * (settled tag-manager spec: insertion/drag order — NOT alphabetical).
     */
    @Test
    fun libraryOrderMatchesImeChipOrderForSeededLibrary() =
        runBlocking {
            // Hermetic manual-tag slate: earlier runs leave tag rows behind (only images are
            // cleared), and the unified listing never filters manual tags.
            db.tagDao().deleteByName(
                db
                    .tagDao()
                    .observeAll()
                    .first()
                    .map { it.name },
            )
            // Insertion order drives sortOrder: "zeta" first ⇒ chip order zeta, alpha.
            seed("anim.gif", 1, tags = listOf("zeta", "alpha"), isAnimated = true)
            val repository =
                LibraryRepository(context, ImageStorage(context), db.imageDao(), db.tagDao(), db.smartTagDao(), db)
            val libraryOrder = repository.observeAllTagsUnified().first().map { it.name }
            // The IME side exactly as the keyboard runs it: provider rows → GridCache → tags().
            val cache = GridCache(LibraryClient(context), this)
            cache.show()
            val imeOrder = cache.tags()
            assertEquals(listOf("GIF", "zeta", "alpha"), libraryOrder)
            assertEquals(libraryOrder, imeOrder)
            db.tagDao().deleteByName(listOf("zeta", "alpha"))
        }

    /**
     * Per-smart-tag keyboard visibility (settled spec 2026-12-27): hiding a smart tag removes
     * it from the provider's smart_tags column (the IME's chip source) while the image row
     * itself stays in the library — chip-only visibility.
     */
    @Test
    fun hiddenSmartTagIsAbsentFromProviderSmartTagsColumn() =
        runBlocking {
            val id = seed("anim.png", 1, isAnimated = true)
            db.smartTagDao().setHiddenOnKeyboard("GIF", true)
            checkNotNull(
                context.contentResolver.query(LibraryContract.imageUri(id), null, null, null, null),
            ).use { cursor ->
                cursor.moveToFirst()
                assertEquals(
                    "",
                    cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_SMART_TAGS)).orEmpty(),
                )
            }
            // Base query too: the row is still there (images stay under "All"), just no smart tag.
            checkNotNull(
                context.contentResolver.query(LibraryContract.BASE_URI, null, null, null, null),
            ).use { cursor ->
                cursor.moveToFirst()
                assertEquals("anim.png", cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_NAME)))
                assertEquals(
                    "",
                    cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_SMART_TAGS)).orEmpty(),
                )
            }
        }

    @Test
    fun singleRowQueryIncludesSmartTagsColumn() {
        val id = seed("anim.png", 1, isAnimated = true)
        checkNotNull(
            context.contentResolver.query(LibraryContract.imageUri(id), null, null, null, null),
        ).use { cursor ->
            cursor.moveToFirst()
            assertEquals("GIF", cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_SMART_TAGS)))
            assertEquals("", cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_TAGS)).orEmpty())
        }
    }

    @Test
    fun limitIsHonored() {
        seed("a.png", 1)
        seed("b.png", 2)
        seed("c.png", 3)
        checkNotNull(
            context.contentResolver.query(LibraryContract.BASE_URI, null, "limit", arrayOf("2"), null),
        ).use { assertEquals(2, it.count) }
    }

    @Test
    fun singleRowFetchReturnsOneRow() {
        val id = seed("solo.png", 1)
        checkNotNull(
            context.contentResolver.query(LibraryContract.imageUri(id), null, null, null, null),
        ).use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals("solo.png", cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_NAME)))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow(LibraryContract.COL_WIDTH)))
        }
    }

    @Test
    fun openFileUriReturnsBytesWithRowMimeType() {
        val id = seed("bytes.png", 1)
        checkNotNull(context.contentResolver.openFileDescriptor(LibraryContract.fileUri(id), "r")).use { pfd ->
            val bytes = java.io.FileInputStream(pfd.fileDescriptor).readBytes()
            assertArrayEquals(byteArrayOf(9, 8, 7), bytes)
        }
        assertEquals("image/png", context.contentResolver.getType(LibraryContract.fileUri(id)))
    }

    // Audit §3.3 negative paths — see assertOpenFileRejected KDoc for the reject contract.
    // URIs derive from LibraryContract.AUTHORITY (not a literal) so an authority rename cannot
    // make these pass vacuously against an unknown authority; only the malformed path shapes are raw.
    @Test
    fun openFileRejectsNonNumericId() {
        val uri = android.net.Uri.parse("content://${LibraryContract.AUTHORITY}/images/abc/file")
        assertOpenFileRejected(uri)
    }

    @Test
    fun openFileRejectsExtraSegments() {
        val uri = android.net.Uri.parse("content://${LibraryContract.AUTHORITY}/images/1/file/extra")
        assertOpenFileRejected(uri)
    }

    @Test
    fun openFileRejectsUnknownId() {
        val uri = android.net.Uri.parse("content://${LibraryContract.AUTHORITY}/images/999999/file")
        assertOpenFileRejected(uri)
    }

    /** Audit §3.3 reject contract: the openFile guards decline malformed file URIs with null —
     * no crash, no path leak. Verified on device (API 36 probe) AND against AOSP from android-12
     * onward: ContentResolver.openFileDescriptor is @Nullable and returns null when the provider
     * declines — FNF survives only for partial-file/legacy-scheme edge cases, never a decline. */
    private fun assertOpenFileRejected(uri: android.net.Uri) {
        try {
            assertNull(context.contentResolver.openFileDescriptor(uri, "r"))
        } catch (
            @Suppress("SwallowedException") e: FileNotFoundException,
        ) {
            // Provider decline is the null return asserted above; a FileNotFoundException
            // here is the tolerated partial-file/legacy-scheme edge — equally a rejection,
            // nothing leaked.
        }
    }

    /** Feature A: the settings query exposes the stored grid column count to the IME. */
    @Test
    fun settingsQueryReflectsStoredGridColumns() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()

        fun queryColumns(): Int =
            checkNotNull(
                context.contentResolver.query(LibraryContract.SETTINGS_URI, null, null, null, null),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                cursor.getInt(cursor.getColumnIndexOrThrow(LibraryContract.COL_GRID_COLUMNS))
            }

        runBlocking { repository.setGridColumns(3) }
        assertEquals(3, queryColumns())
        runBlocking { repository.setGridColumns(4) }
        assertEquals(4, queryColumns())
    }

    /** Brand palette task: the settings query exposes the Material You opt-in (0/1) to the IME. */
    @Test
    fun settingsQueryReflectsStoredWallpaperColors() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()

        fun queryFlag(): Int =
            checkNotNull(
                context.contentResolver.query(LibraryContract.SETTINGS_URI, null, null, null, null),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                cursor.getInt(cursor.getColumnIndexOrThrow(LibraryContract.COL_WALLPAPER_COLORS))
            }

        try {
            // Default is brand (0); the stored flag must surface verbatim.
            runBlocking { repository.setWallpaperColors(false) }
            assertEquals(0, queryFlag())
            runBlocking { repository.setWallpaperColors(true) }
            assertEquals(1, queryFlag())
        } finally {
            runBlocking { repository.setWallpaperColors(false) }
        }
    }

    /** 2026-12-27 keyboard-size seam: the settings query exposes the stored step to the IME. */
    @Test
    fun settingsQueryReflectsStoredKeyboardHeightStep() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()

        fun queryStep(): Int =
            checkNotNull(
                context.contentResolver.query(LibraryContract.SETTINGS_URI, null, null, null, null),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                cursor.getInt(cursor.getColumnIndexOrThrow(LibraryContract.COL_KEYBOARD_HEIGHT_STEP))
            }

        try {
            // Default is the settled middle stop (2).
            runBlocking { repository.setKeyboardHeightStep(2) }
            assertEquals(2, queryStep())
            runBlocking { repository.setKeyboardHeightStep(0) }
            assertEquals(0, queryStep())
            runBlocking { repository.setKeyboardHeightStep(3) }
            assertEquals(3, queryStep())
        } finally {
            runBlocking { repository.setKeyboardHeightStep(2) }
        }
    }

    /** F-26: the settings query exposes the FLAG_SECURE opt-in (0/1) to the IME. */
    @Test
    fun settingsQueryReflectsStoredSecureIme() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()

        fun queryFlag(): Int =
            checkNotNull(
                context.contentResolver.query(LibraryContract.SETTINGS_URI, null, null, null, null),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                cursor.getInt(cursor.getColumnIndexOrThrow(LibraryContract.COL_SECURE_IME))
            }

        try {
            // Default is off (0 = screenshots allowed); the stored flag must surface verbatim.
            runBlocking { repository.setSecureIme(false) }
            assertEquals(0, queryFlag())
            runBlocking { repository.setSecureIme(true) }
            assertEquals(1, queryFlag())
        } finally {
            runBlocking { repository.setSecureIme(false) }
        }
    }

    /** Gap 4: the settings query also exposes the stored ThemeMode name to the IME. */
    @Test
    fun settingsQueryReflectsStoredThemeMode() {
        val repository =
            org.koin.core.context.GlobalContext
                .get()
                .get<SettingsRepository>()

        fun queryTheme(): String =
            checkNotNull(
                context.contentResolver.query(LibraryContract.SETTINGS_URI, null, null, null, null),
            ).use { cursor ->
                assertEquals(1, cursor.count)
                cursor.moveToFirst()
                cursor.getString(cursor.getColumnIndexOrThrow(LibraryContract.COL_THEME))
            }

        try {
            runBlocking { repository.setTheme(ThemeMode.DARK) }
            assertEquals("DARK", queryTheme())
            runBlocking { repository.setTheme(ThemeMode.LIGHT) }
            assertEquals("LIGHT", queryTheme())
        } finally {
            runBlocking { repository.setTheme(ThemeMode.SYSTEM) }
        }
        assertEquals("SYSTEM", queryTheme())
    }

    @Test
    fun fiveHundredRowsQueryInChunksWithoutFailure() {
        repeat(500) { i -> seed("img-$i.png", i + 1) }
        checkNotNull(context.contentResolver.query(LibraryContract.BASE_URI, null, null, null, null)).use {
            assertEquals(500, it.count)
        }
    }
}
