package io.mnemo.app

import android.app.Application
import io.mnemo.app.worker.RefreshScheduler
import io.mnemo.app.worker.ReminderScheduler
import kotlinx.coroutines.launch

class MnemoApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 每次冷启动重建一次闹钟：系统升级、清后台、改时间都可能把它弄丢
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            ReminderScheduler.scheduleNext(this@MnemoApp)
        }
    }
}
