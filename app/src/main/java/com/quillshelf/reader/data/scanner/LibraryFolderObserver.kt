package com.quillshelf.reader.data.scanner

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.quillshelf.reader.data.saf.SafLibraryManager
import com.quillshelf.reader.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryFolderObserver @Inject constructor(
    @ApplicationContext private val context: Context,
    private val safLibraryManager: SafLibraryManager,
    private val scanScheduler: LibraryScanScheduler,
    @ApplicationScope private val applicationScope: CoroutineScope
) {

    private var activeObserver: ContentObserver? = null
    private var debounceJob: Job? = null
    private var observedRootUri: String? = null

    @Synchronized
    fun startObserving(treeUriString: String) {
        if (observedRootUri == treeUriString && activeObserver != null) {
            return
        }
        stopObserving()

        val childrenUri = safLibraryManager.buildChildrenUri(treeUriString) ?: return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                debounceJob?.cancel()
                debounceJob = applicationScope.launch {
                    delay(DEBOUNCE_MS)
                    scanScheduler.enqueueImmediateScan()
                }
            }
        }

        runCatching {
            context.contentResolver.registerContentObserver(childrenUri, true, observer)
            activeObserver = observer
            observedRootUri = treeUriString
        }
    }

    @Synchronized
    fun stopObserving() {
        debounceJob?.cancel()
        debounceJob = null
        activeObserver?.let { observer ->
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
        activeObserver = null
        observedRootUri = null
    }

    private companion object {
        const val DEBOUNCE_MS = 1500L
    }
}
