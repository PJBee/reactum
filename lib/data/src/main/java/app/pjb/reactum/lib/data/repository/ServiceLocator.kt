package app.pjb.reactum.lib.data.repository

import android.app.Application
import android.content.Context
import app.pjb.reactum.lib.data.store.ImageFileStore
import app.pjb.reactum.ReactumApplication

val Context.application: ReactumApplication
    get() = applicationContext as ReactumApplication

fun Context.imageRepository(): ImageRepository = application.imageRepository

fun Context.imageFileStore(): ImageFileStore = application.imageFileStore
