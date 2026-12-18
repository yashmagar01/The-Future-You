package com.yash.futureyou

import android.app.Application
import com.yash.futureyou.data.repository.RecordingSyncRepository
import com.yash.futureyou.data.sharedcontent.SharedContentCatalog
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FutureYouApplication : Application() {

    @Inject
    lateinit var recordingSyncRepository: RecordingSyncRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        SharedContentCatalog.initialize(this)
        applicationScope.launch {
            runCatching {
                recordingSyncRepository.retryPendingRecordings()
            }
        }
    }
}
