package io.mnemo.app.util

import androidx.room.withTransaction
import io.mnemo.app.AppContainer
import io.mnemo.app.data.QuizType

data class CheckReport(
    val orphanCards: Int = 0,
    val emptyQuizzes: Int = 0,
    val duplicateQuizzes: Int = 0,
    val notesWithoutQuiz: Int = 0,
) {
    val total: Int get() = orphanCards + emptyQuizzes + duplicateQuizzes
    val clean: Boolean get() = total == 0 && notesWithoutQuiz == 0
}

/**
 * 数据体检与修复。
 *
 * 只动三类确定无用的东西：指向不存在知识点的调度行、题干或答案为空的题、同一条下重复的题。
 * 「有知识点但没题」不自动处理——那要花 token，交给用户决定。
 */
object DataCheck {

    suspend fun inspect(container: AppContainer): CheckReport = CheckReport(
        orphanCards = container.cardStateDao.countOrphans(),
        emptyQuizzes = container.quizDao.countEmpty(),
        duplicateQuizzes = container.quizDao.countDuplicates(),
        notesWithoutQuiz = container.noteDao.countWithoutActiveQuiz(),
    )

    suspend fun repair(container: AppContainer): CheckReport = container.database.withTransaction {
        container.cardStateDao.deleteOrphans()
        container.quizDao.deleteEmpty()
        container.quizDao.deleteDuplicates()
        scrubLatexAnswers(container)
        inspect(container)
    }

    /**
     * 老数据里的填空答案可能还是 `$\frac12$` 这种——用户敲不出来。
     * 选项同样降级（不改顺序，answerIndex 不受影响）。
     */
    private suspend fun scrubLatexAnswers(container: AppContainer) {
        container.quizDao.allOnce().forEach { q ->
            val stem = Latex.repairEatenCommands(q.stem)
            val explanation = Latex.repairEatenCommands(q.explanation)
            var changed = false
            var next = q
            if (stem != q.stem) { next = next.copy(stem = stem); changed = true }
            if (explanation != q.explanation) { next = next.copy(explanation = explanation); changed = true }
            // 只有填空答案降级；选择题选项保留 LaTeX，由渲染层排版
            if (q.type == QuizType.FILL) {
                val answer = Latex.toPlain(q.answerText)
                if (answer != q.answerText) { next = next.copy(answerText = answer); changed = true }
            }
            if (changed) container.quizDao.update(next)
        }
    }
}
