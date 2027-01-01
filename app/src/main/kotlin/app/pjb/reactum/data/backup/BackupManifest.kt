package app.pjb.reactum.data.backup

import app.pjb.reactum.data.prefs.DEFAULT_KEYBOARD_ROWS
import org.json.JSONArray
import org.json.JSONObject

/** One image in a backup: metadata + pointer to the ZIP entry holding the bytes. */
data class BackupImageEntry(
    /** ZIP entry name, always `images/<basename>`; the only path source for staging. */
    val file: String,
    val name: String,
    val mimeType: String,
    val widthPx: Int?, // probe may have failed at import time
    val heightPx: Int?,
    val sizeBytes: Long,
    val position: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val isAnimated: Boolean,
    /** SHA-256 hex or null (legacy row not yet backfilled: excluded from dedupe on restore). */
    val contentHash: String?,
)

/** Manual tag with its persisted rank; merge appends new tags after existing ones. */
data class BackupTagEntry(
    val name: String,
    val sortOrder: Int,
)

/** Image-to-tag link, keyed by the image's ZIP entry name (ids do not survive restore). */
data class BackupImageTagEntry(
    val image: String,
    val tag: String,
)

/** Criteria tag state, including per-tag keyboard visibility. */
data class BackupSmartTagEntry(
    val name: String,
    val predicate: String,
    val params: String, // "{}" in v1
    val hiddenOnKeyboard: Boolean,
)

/** User settings snapshot; `seededImages` (debug-only) is never part of it. */
data class BackupSettings(
    val theme: String,
    val wallpaperColors: Boolean,
    val shareInMode: String,
    val previewExpanded: Boolean,
    val gridColumns: Int,
    val keyboardHeightStep: Int,
    /** Grid row count 1..2 (TODO item 1); default 1 so pre-rows backups restore sanely. */
    val keyboardRows: Int = DEFAULT_KEYBOARD_ROWS,
)

/**
 * `manifest.json` of a backup archive. Serialized with platform org.json (no dependency);
 * [counts] is derived and written for human inspection, ignored on read.
 */
data class BackupManifest(
    val formatVersion: Int,
    val appVersionName: String,
    val dbSchemaVersion: Int,
    val createdAt: Long,
    val images: List<BackupImageEntry>,
    val tags: List<BackupTagEntry>,
    val imageTags: List<BackupImageTagEntry>,
    val smartTags: List<BackupSmartTagEntry>,
    val settings: BackupSettings,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("formatVersion", formatVersion)
            .put("appVersionName", appVersionName)
            .put("dbSchemaVersion", dbSchemaVersion)
            .put("createdAt", createdAt)
            .put(
                "counts",
                JSONObject()
                    .put("images", images.size)
                    .put("tags", tags.size),
            ).put(
                "images",
                JSONArray().apply {
                    images.forEach { put(it.toJson()) }
                },
            ).put(
                "tags",
                JSONArray().apply {
                    tags.forEach { put(it.toJson()) }
                },
            ).put(
                "imageTags",
                JSONArray().apply {
                    imageTags.forEach { put(it.toJson()) }
                },
            ).put(
                "smartTags",
                JSONArray().apply {
                    smartTags.forEach { put(it.toJson()) }
                },
            ).put("settings", settings.toJson())

    companion object {
        /** Strict parse: a missing/malformed required field throws (caller maps to INVALID). */
        fun fromJson(json: JSONObject): BackupManifest {
            fun nullableInt(
                obj: JSONObject,
                key: String,
            ): Int? = if (obj.has(key) && !obj.isNull(key)) obj.getInt(key) else null

            fun nullableString(
                obj: JSONObject,
                key: String,
            ): String? = if (obj.has(key) && !obj.isNull(key)) obj.getString(key) else null

            fun <T> JSONArray.map(parse: (JSONObject) -> T): List<T> = List(length()) { i -> parse(getJSONObject(i)) }

            return BackupManifest(
                formatVersion = json.getInt("formatVersion"),
                appVersionName = json.getString("appVersionName"),
                dbSchemaVersion = json.getInt("dbSchemaVersion"),
                createdAt = json.getLong("createdAt"),
                images =
                    json.getJSONArray("images").map { o ->
                        BackupImageEntry(
                            file = o.getString("file"),
                            name = o.getString("name"),
                            mimeType = o.getString("mimeType"),
                            widthPx = nullableInt(o, "widthPx"),
                            heightPx = nullableInt(o, "heightPx"),
                            sizeBytes = o.getLong("sizeBytes"),
                            position = o.getInt("position"),
                            createdAt = o.getLong("createdAt"),
                            updatedAt = o.getLong("updatedAt"),
                            isAnimated = o.getBoolean("isAnimated"),
                            contentHash = nullableString(o, "contentHash"),
                        )
                    },
                tags =
                    json.getJSONArray("tags").map { o ->
                        BackupTagEntry(name = o.getString("name"), sortOrder = o.getInt("sortOrder"))
                    },
                imageTags =
                    json.getJSONArray("imageTags").map { o ->
                        BackupImageTagEntry(image = o.getString("image"), tag = o.getString("tag"))
                    },
                smartTags =
                    json.getJSONArray("smartTags").map { o ->
                        BackupSmartTagEntry(
                            name = o.getString("name"),
                            predicate = o.getString("predicate"),
                            params = o.getString("params"),
                            hiddenOnKeyboard = o.optBoolean("hiddenOnKeyboard", false),
                        )
                    },
                settings =
                    json.getJSONObject("settings").let { o ->
                        BackupSettings(
                            theme = o.getString("theme"),
                            wallpaperColors = o.getBoolean("wallpaperColors"),
                            shareInMode = o.getString("shareInMode"),
                            previewExpanded = o.optBoolean("previewExpanded", false),
                            gridColumns = o.getInt("gridColumns"),
                            keyboardHeightStep = o.getInt("keyboardHeightStep"),
                            // Pre-rows backups omit the field: default 1 row.
                            keyboardRows = o.optInt("keyboardRows", 1),
                        )
                    },
            )
        }
    }
}

internal fun BackupImageEntry.toJson(): JSONObject =
    JSONObject()
        .put("file", file)
        .put("name", name)
        .put("mimeType", mimeType)
        .put("widthPx", widthPx ?: JSONObject.NULL)
        .put("heightPx", heightPx ?: JSONObject.NULL)
        .put("sizeBytes", sizeBytes)
        .put("position", position)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
        .put("isAnimated", isAnimated)
        .put("contentHash", contentHash ?: JSONObject.NULL)

internal fun BackupTagEntry.toJson(): JSONObject =
    JSONObject()
        .put("name", name)
        .put("sortOrder", sortOrder)

internal fun BackupImageTagEntry.toJson(): JSONObject =
    JSONObject()
        .put("image", image)
        .put("tag", tag)

internal fun BackupSmartTagEntry.toJson(): JSONObject =
    JSONObject()
        .put("name", name)
        .put("predicate", predicate)
        .put("params", params)
        .put("hiddenOnKeyboard", hiddenOnKeyboard)

internal fun BackupSettings.toJson(): JSONObject =
    JSONObject()
        .put("theme", theme)
        .put("wallpaperColors", wallpaperColors)
        .put("shareInMode", shareInMode)
        .put("previewExpanded", previewExpanded)
        .put("gridColumns", gridColumns)
        .put("keyboardHeightStep", keyboardHeightStep)
        .put("keyboardRows", keyboardRows)
