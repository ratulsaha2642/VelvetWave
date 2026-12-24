package com.example.domain

import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight, debounced ContentObserver watching MediaStore Audio changes so
 * newly downloaded or transferred music appears automatically without manual scans.
 */
class MediaStoreLibraryObserver(
    private val context: Context,
    private val scope: CoroutineScope,
    private val debounceMs: Long = 1_500L,
    private val onLibraryChanged: () -> Unit
) {
    private var debounceJob: Job? = null
    private var registered = false

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleDeltaTrigger()
        }
    }

    fun start() {
        if (registered || !DeviceMusicScanner.hasAudioPermission(context)) return
        val contentUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        runCatching {
            context.contentResolver.registerContentObserver(contentUri, true, observer)
            registered = true
        }
    }

    fun stop() {
        debounceJob?.cancel()
        debounceJob = null
        if (!registered) return
        runCatching {
            context.contentResolver.unregisterContentObserver(observer)
        }
        registered = false
    }

    internal fun scheduleDeltaTrigger() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(debounceMs)
            onLibraryChanged()
        }
    }
}
