package io.mnemo.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.TypeConverters
import io.mnemo.app.data.dao.CardStateDao
import io.mnemo.app.data.dao.CheckInDao
import io.mnemo.app.data.dao.CoinDao
import io.mnemo.app.data.dao.NoteDao
import io.mnemo.app.data.dao.QuizDao
import io.mnemo.app.data.dao.ReviewLogDao
import io.mnemo.app.data.dao.SettingDao
import io.mnemo.app.data.entity.CardState
import io.mnemo.app.data.entity.CheckIn
import io.mnemo.app.data.entity.CoinLedger
import io.mnemo.app.data.entity.Note
import io.mnemo.app.data.entity.Quiz
import io.mnemo.app.data.entity.ReviewLog
import io.mnemo.app.data.entity.SettingEntry

@Database(
    entities = [
        Note::class, Quiz::class, CardState::class, ReviewLog::class,
        CheckIn::class, CoinLedger::class, SettingEntry::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun quizDao(): QuizDao
    abstract fun cardStateDao(): CardStateDao
    abstract fun reviewLogDao(): ReviewLogDao
    abstract fun checkInDao(): CheckInDao
    abstract fun coinDao(): CoinDao
    abstract fun settingDao(): SettingDao

    companion object {
        const val NAME = "mnemo.db"

        /** v2：补两个查询索引（到期扫描、按知识点取题）。不删任何数据。 */
        /** v3：大纲要的「标记」字段。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN marked INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_quizzes_noteId_disabled ON quizzes(noteId, disabled)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_card_states_dueAt ON card_states(dueAt)")
            }
        }
    }
}
