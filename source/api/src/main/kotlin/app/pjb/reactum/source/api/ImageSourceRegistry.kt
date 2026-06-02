// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.source.api

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ImageSourceRegistry {
    private val _sources = MutableStateFlow<List<ImageSource>>(emptyList())
    val sources: StateFlow<List<ImageSource>> = _sources.asStateFlow()

    fun register(source: ImageSource) {
        val updated = _sources.value.toMutableList()
        updated.add(source)
        _sources.value = updated
    }

    fun get(id: String): ImageSource? = _sources.value.find { it.id == id }

    companion object {
        @Volatile
        private var instance: ImageSourceRegistry? = null

        fun get(): ImageSourceRegistry = instance ?: throw IllegalStateException(
            "ImageSourceRegistry not initialized. Call ReactumApplication.init() first."
        )

        fun set(registry: ImageSourceRegistry) {
            instance = registry
        }
    }
}

fun Context.imageSourceRegistry(): ImageSourceRegistry = ImageSourceRegistry.get()
