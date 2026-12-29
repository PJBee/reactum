package app.pjb.reactum.di

import androidx.room.Room
import app.pjb.reactum.data.ImageStorage
import app.pjb.reactum.data.LibraryRepository
import app.pjb.reactum.data.LibraryStartup
import app.pjb.reactum.data.backup.BackupArchive
import app.pjb.reactum.data.backup.LibraryExporter
import app.pjb.reactum.data.db.LibraryDatabase
import app.pjb.reactum.data.db.MIGRATION_1_2
import app.pjb.reactum.data.db.MIGRATION_2_3
import app.pjb.reactum.data.db.MIGRATION_3_4
import app.pjb.reactum.data.db.MIGRATION_4_5
import app.pjb.reactum.data.import.ImageImporter
import app.pjb.reactum.data.prefs.SettingsRepository
import app.pjb.reactum.data.prefs.settingsDataStore
import app.pjb.reactum.data.source.LocalLibrarySource
import org.koin.dsl.module

val dbModule =
    module {
        single {
            Room
                .databaseBuilder(get(), LibraryDatabase::class.java, "reactum.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
        }
        single { get<LibraryDatabase>().imageDao() }
        single { get<LibraryDatabase>().tagDao() }
        single { get<LibraryDatabase>().smartTagDao() }
    }

val repoModule =
    module {
        single { ImageStorage(get()) }
        single { LibraryRepository(get(), get(), get(), get(), get(), get()) }
        single { LibraryStartup(get(), get(), get()) }
        single { LocalLibrarySource(get()) }
        single { SettingsRepository(get<android.content.Context>().settingsDataStore) }
        single { ImageImporter(get()) }
        single { BackupArchive() }
        single { LibraryExporter(get(), get(), get(), get(), get()) }
    }

val vmModule =
    module {
        // koin-android 4.2.2 ships no viewModel DSL; ViewModels are constructed in screens via remember + get().
    }
