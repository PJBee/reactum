package app.pjb.reactum.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.pjb.reactum.data.backup.BackupArchive.Companion.DB_SCHEMA_VERSION
import app.pjb.reactum.data.backup.BackupArchive.Companion.FORMAT_VERSION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Archive format contract tests (instrumented: org.json is not on the JVM test classpath).
 * Every rejection reason the validator can emit is pinned here; the writer/validator pair
 * must round-trip a manifest with nullable fields and refuse every malformed variant.
 */
@RunWith(AndroidJUnit4::class)
class BackupArchiveTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var stagingDir: File
    private lateinit var tempDir: File
    private val archive = BackupArchive()

    @Before
    fun setUp() {
        stagingDir = File(context.cacheDir, "backup-test-staging").apply { deleteRecursively() }
        tempDir = File(context.cacheDir, "backup-test-files").apply { mkdirs() }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    private fun imageFile(
        name: String,
        bytes: ByteArray,
    ): File = File(tempDir, name).apply { writeBytes(bytes) }

    private fun manifest(
        images: List<BackupImageEntry>,
        tags: List<BackupTagEntry> = emptyList(),
        imageTags: List<BackupImageTagEntry> = emptyList(),
        smartTags: List<BackupSmartTagEntry> = emptyList(),
        settings: BackupSettings = BackupSettings("SYSTEM", false, "REVIEW", false, 3, 2),
        formatVersion: Int = FORMAT_VERSION,
        dbSchemaVersion: Int = DB_SCHEMA_VERSION,
    ) = BackupManifest(
        formatVersion = formatVersion,
        appVersionName = "0.1",
        dbSchemaVersion = dbSchemaVersion,
        createdAt = 1_893_456_000_000L,
        images = images,
        tags = tags,
        imageTags = imageTags,
        smartTags = smartTags,
        settings = settings,
    )

    private fun imageEntry(
        file: String,
        bytes: ByteArray,
        hash: String? = sha256(bytes),
        widthPx: Int? = 2,
        heightPx: Int? = 3,
        position: Int = 1,
    ) = BackupImageEntry(
        file = file,
        name = "img",
        mimeType = "image/png",
        widthPx = widthPx,
        heightPx = heightPx,
        sizeBytes = bytes.size.toLong(),
        position = position,
        createdAt = 1_893_400_000_000L,
        updatedAt = 1_893_400_000_000L,
        isAnimated = false,
        contentHash = hash,
    )

    private fun writeZip(
        manifest: BackupManifest,
        files: Map<String, File>,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        archive.write(manifest, files, out)
        return out.toByteArray()
    }

    /** Adversarial zips the writer cannot produce (bad entry names, extra entries). */
    private fun rawZip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun manifestOf(zip: ByteArray): BackupManifest {
        ZipInputStream(ByteArrayInputStream(zip)).use { zipIn ->
            while (true) {
                val entry = zipIn.nextEntry ?: break
                if (entry.name == "manifest.json") {
                    return BackupManifest.fromJson(
                        org.json.JSONObject(zipIn.readBytes().toString(Charsets.UTF_8)),
                    )
                }
            }
        }
        error("manifest.json missing from test zip")
    }

    @Test
    fun manifestRoundTripsAllFields() {
        val bytes = byteArrayOf(1, 2, 3)
        val entry =
            imageEntry(
                "images/a.png",
                bytes,
                hash = null, // nullable hash + dimensions must survive the round trip
                widthPx = null,
                heightPx = null,
            )
        val manifest =
            manifest(
                images = listOf(entry),
                tags = listOf(BackupTagEntry("memes", 1)),
                imageTags = listOf(BackupImageTagEntry("images/a.png", "memes")),
                smartTags = listOf(BackupSmartTagEntry("GIF", "ANIMATED", "{}", true)),
            )

        val parsed = manifestOf(writeZip(manifest, mapOf("images/a.png" to imageFile("a.png", bytes))))

        assertEquals(manifest, parsed)
        assertNull(parsed.images.first().contentHash)
        assertNull(parsed.images.first().widthPx)
    }

    /** Keyboard rows (TODO item 1) survive the backup round trip; backups written before
     *  the field existed (no `keyboardRows` key) parse as the one-row default. */
    @Test
    fun manifestRoundTripsKeyboardRowsAndLegacyDefaultsToOne() {
        val manifest =
            manifest(
                images = emptyList(),
                settings = BackupSettings("SYSTEM", false, "REVIEW", false, 3, 2, 2),
            )
        val parsed = BackupManifest.fromJson(manifest.toJson())
        assertEquals(2, parsed.settings.keyboardRows)

        val legacy = manifest.toJson()
        legacy.getJSONObject("settings").remove("keyboardRows")
        assertEquals(1, BackupManifest.fromJson(legacy).settings.keyboardRows)
    }

    /** 0.2 backups carry a `secureIme` settings key removed after 0.2; readers ignore unknown keys. */
    @Test
    fun manifestIgnoresRemovedSecureImeSettingsKey() {
        val manifest = manifest(images = emptyList())
        val json = manifest.toJson()
        json.getJSONObject("settings").put("secureIme", true)

        val parsed = BackupManifest.fromJson(json)

        assertEquals(manifest.settings, parsed.settings)
    }

    @Test
    fun validArchiveStagesImageFiles() {
        val bytes = byteArrayOf(9, 8, 7)
        val entry = imageEntry("images/a.png", bytes)
        val manifest = manifest(images = listOf(entry))

        val staged =
            archive.validateAndStage(
                ByteArrayInputStream(
                    writeZip(
                        manifest,
                        mapOf(
                            "images/a.png" to imageFile("a.png", bytes),
                        ),
                    ),
                ),
                stagingDir,
            )

        assertEquals(1, staged.manifest.images.size)
        assertTrue(File(staged.stagingDir, "images/a.png").readBytes().contentEquals(bytes))
    }

    /** Directory entries (as some zip tools write) are skipped, not rejected. */
    @Test
    fun directoryEntriesAreSkipped() {
        val bytes = byteArrayOf(9, 8, 7)
        val manifest = manifest(images = listOf(imageEntry("images/a.png", bytes)))
        val zip =
            rawZip(
                "manifest.json" to manifest.toJson().toString().toByteArray(),
                "images/" to byteArrayOf(),
                "images/a.png" to bytes,
            )

        val staged = archive.validateAndStage(ByteArrayInputStream(zip), stagingDir)

        assertEquals(1, staged.manifest.images.size)
    }

    @Test
    fun newerFormatVersionRejected() {
        val bytes = byteArrayOf(1)
        val entry = imageEntry("images/a.png", bytes)
        val files = mapOf("images/a.png" to imageFile("a.png", bytes))

        val newerFormat = manifest(images = listOf(entry), formatVersion = FORMAT_VERSION + 1)
        val newerSchema = manifest(images = listOf(entry), dbSchemaVersion = DB_SCHEMA_VERSION + 94)

        assertEquals(
            BackupRejection.NEWER_FORMAT,
            assertRejection {
                archive.validateAndStage(
                    ByteArrayInputStream(writeZip(newerFormat, files)),
                    stagingDir,
                )
            },
        )
        assertEquals(
            BackupRejection.NEWER_FORMAT,
            assertRejection {
                archive.validateAndStage(
                    ByteArrayInputStream(writeZip(newerSchema, files)),
                    stagingDir,
                )
            },
        )
    }

    @Test
    fun missingImageFileRejected() {
        val bytes = byteArrayOf(1)
        val entry = imageEntry("images/a.png", bytes)
        val manifest = manifest(images = listOf(entry))

        // Writer requires the file; build the manifest-only zip by hand instead.
        val zip =
            rawZip(
                "manifest.json" to manifest.toJson().toString().toByteArray(Charsets.UTF_8),
            )
        assertEquals(
            BackupRejection.MISSING_FILE,
            assertRejection { archive.validateAndStage(ByteArrayInputStream(zip), stagingDir) },
        )
    }

    @Test
    fun sizeMismatchRejected() {
        val bytes = byteArrayOf(1, 2, 3)
        val entry = imageEntry("images/a.png", bytes).copy(sizeBytes = bytes.size.toLong() + 1)
        val manifest = manifest(images = listOf(entry))

        assertEquals(
            BackupRejection.SIZE_MISMATCH,
            assertRejection {
                archive.validateAndStage(
                    ByteArrayInputStream(
                        writeZip(
                            manifest,
                            mapOf(
                                "images/a.png" to imageFile("a.png", bytes),
                            ),
                        ),
                    ),
                    stagingDir,
                )
            },
        )
    }

    @Test
    fun hashMismatchRejected() {
        val bytes = byteArrayOf(1, 2, 3)
        val entry = imageEntry("images/a.png", bytes, hash = sha256(byteArrayOf(9)))
        val manifest = manifest(images = listOf(entry))

        assertEquals(
            BackupRejection.HASH_MISMATCH,
            assertRejection {
                archive.validateAndStage(
                    ByteArrayInputStream(
                        writeZip(
                            manifest,
                            mapOf(
                                "images/a.png" to imageFile("a.png", bytes),
                            ),
                        ),
                    ),
                    stagingDir,
                )
            },
        )
    }

    @Test
    fun zipSlipEntryRejected() {
        val bytes = byteArrayOf(1)
        val entry = imageEntry("images/a.png", bytes)
        val manifest = manifest(images = listOf(entry))
        val manifestBytes = manifest.toJson().toString().toByteArray(Charsets.UTF_8)

        val parentTraversal =
            rawZip(
                "manifest.json" to manifestBytes,
                "images/a.png" to bytes,
                "images/../evil.png" to bytes,
            )
        val nestedPath = rawZip("manifest.json" to manifestBytes, "images/a.png" to bytes, "images/a/b.png" to bytes)

        assertEquals(
            BackupRejection.ZIP_SLIP,
            assertRejection { archive.validateAndStage(ByteArrayInputStream(parentTraversal), stagingDir) },
        )
        assertEquals(
            BackupRejection.ZIP_SLIP,
            assertRejection { archive.validateAndStage(ByteArrayInputStream(nestedPath), stagingDir) },
        )
    }

    @Test
    fun entryCountCapRejected() {
        val bytes = byteArrayOf(1, 2)
        val a = imageEntry("images/a.png", bytes, position = 1)
        val b = imageEntry("images/b.png", bytes, position = 2)
        val manifest = manifest(images = listOf(a, b))
        val capped = BackupArchive(maxBackupEntries = 2) // 2 images + manifest = 3 entries > cap

        assertEquals(
            BackupRejection.CAP_EXCEEDED,
            assertRejection {
                capped.validateAndStage(
                    ByteArrayInputStream(
                        writeZip(
                            manifest,
                            mapOf(
                                "images/a.png" to imageFile("a.png", bytes),
                                "images/b.png" to imageFile("b.png", bytes),
                            ),
                        ),
                    ),
                    stagingDir,
                )
            },
        )
    }

    @Test
    fun unknownSmartTagPredicateRejected() {
        val bytes = byteArrayOf(1)
        val entry = imageEntry("images/a.png", bytes)
        val manifest =
            manifest(
                images = listOf(entry),
                smartTags = listOf(BackupSmartTagEntry("WEIRD", "NOT_A_PREDICATE", "{}", false)),
            )

        assertEquals(
            BackupRejection.UNKNOWN_PREDICATE,
            assertRejection {
                archive.validateAndStage(
                    ByteArrayInputStream(
                        writeZip(
                            manifest,
                            mapOf(
                                "images/a.png" to imageFile("a.png", bytes),
                            ),
                        ),
                    ),
                    stagingDir,
                )
            },
        )
    }

    @Test
    fun unreferencedEntryRejected() {
        val bytes = byteArrayOf(1)
        val entry = imageEntry("images/a.png", bytes)
        val manifest = manifest(images = listOf(entry))
        val zip =
            rawZip(
                "manifest.json" to manifest.toJson().toString().toByteArray(Charsets.UTF_8),
                "images/a.png" to bytes,
                "images/extra.png" to bytes,
            )

        assertEquals(
            BackupRejection.INVALID,
            assertRejection { archive.validateAndStage(ByteArrayInputStream(zip), stagingDir) },
        )
    }

    private fun assertRejection(block: () -> StagedBackup): BackupRejection =
        try {
            block()
            error("expected rejection, got success")
        } catch (e: BackupRejectedException) {
            e.rejection
        }
}
