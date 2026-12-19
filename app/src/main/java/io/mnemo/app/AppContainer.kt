package io.mnemo.app

import android.content.Context
import androidx.room.Room
import io.mnemo.app.data.AppDatabase
import io.mnemo.app.data.SettingsStore
import io.mnemo.app.data.UsageStore
import io.mnemo.app.data.llm.ApiConfig
import io.mnemo.app.data.llm.ApiConfigStore
import io.mnemo.app.data.llm.LlmClient
import io.mnemo.app.data.llm.QuizGenerator
import io.mnemo.app.data.repo.CheckInRepository
import io.mnemo.app.data.repo.ReviewRepository
import io.mnemo.app.util.SecureStore

/**
 * 手写容器：这个规模上 Hilt 的编译期开销和样板不值当。
 * 只在 Process 生命周期内活一次，没有静态实例。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** 需要 Context 又不想拿 Activity 的地方（通知、组件刷新）用它。 */
    val context: Context get() = appContext

    // 延迟到第一次真正用到：启动时不必碰 Room
    val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    val secureStore: SecureStore = SecureStore(appContext)

    val settingsStore: SettingsStore = SettingsStore(appContext)

    val reviewRepository: ReviewRepository by lazy { ReviewRepository(this) }

    val checkInRepository: CheckInRepository by lazy { CheckInRepository(this) }

    val apiConfigStore: ApiConfigStore = ApiConfigStore(secureStore, settingsStore, appContext)

    val quizGenerator: QuizGenerator by lazy { QuizGenerator(this) }

    val usageStore: UsageStore = UsageStore(appContext)

    /** 统一的模型客户端工厂：把 token 用量记进 UsageStore。 */
    fun llmClient(config: ApiConfig): LlmClient = LlmClient(config) { i, o -> usageStore.record(i, o) }

    val noteDao get() = database.noteDao()
    val quizDao get() = database.quizDao()
    val cardStateDao get() = database.cardStateDao()
    val reviewLogDao get() = database.reviewLogDao()
    val checkInDao get() = database.checkInDao()
    val coinDao get() = database.coinDao()
    val settingDao get() = database.settingDao()
}
