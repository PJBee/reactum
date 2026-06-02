// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

package app.pjb.reactum.di

import app.pjb.reactum.lib.data.db.AppDatabase
import app.pjb.reactum.lib.data.prefs.AppPrefs
import app.pjb.reactum.lib.data.prefs.settingsDataStore
import app.pjb.reactum.lib.data.repository.ImageRepository
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.source.api.ImageSourceRegistry
import app.pjb.reactum.source.local.LocalLibrarySource
import app.pjb.reactum.ui.import.ImportViewModel
import app.pjb.reactum.ui.library.LibraryViewModel
import app.pjb.reactum.ui.tags.TagViewModel
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { AppDatabase.build(androidApplication()) }
    single { ImageRepository(androidApplication(), db = get()) }
    single { ImageFileStore(androidApplication()) }
    single { AppPrefs(androidContext().settingsDataStore) }
    single { ImageSourceRegistry() }
    single { LocalLibrarySource(get(), get()) }

    viewModel { LibraryViewModel(get(), get()) }
    viewModel { TagViewModel(get()) }
    viewModel { (uris: List<String>) ->
        ImportViewModel(androidApplication(), get(), get(), get(), uris)
    }
}
