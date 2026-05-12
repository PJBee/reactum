package app.pjb.reactum

import kotlinx.serialization.Serializable

@Serializable
object Library

@Serializable
object Tags

@Serializable
data class Import(val uris: List<String>)

@Serializable
data class ImageDetail(val imageId: Long)

@Serializable
data class Settings(val deepLink: String = "") {
    companion object {
        const val DEEP_LINK_BASE_PATH = "android.settings.APPLICATION_SETTINGS"
    }
}
