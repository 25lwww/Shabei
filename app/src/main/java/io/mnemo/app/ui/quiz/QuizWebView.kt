package io.mnemo.app.ui.quiz

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.mnemo.app.data.QuizType
import io.mnemo.app.ui.formula.FormulaWebView
import org.json.JSONArray
import org.json.JSONObject

/**
 * 题干 / 选项 / 解析的渲染器。三者必须在同一张文档里——选项要能点，
 * 解析要跟着题干一起排版；答案仍然不在这里，它是纯文本。
 */
@Composable
fun QuizWebView(
    stem: String,
    options: List<String>,
    type: QuizType,
    selected: Int,
    answerIndex: Int,
    submitted: Boolean,
    enabled: Boolean,
    dark: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    explanation: String = "",
) {
    FormulaWebView(
        asset = "quiz.html",
        dark = dark,
        minHeight = 60.dp,
        maxHeight = 520.dp,
        modifier = modifier,
        onSelect = onSelect,
        jsBuilder = {
            val payload = JSONObject().apply {
                put("stem", stem)
                put("options", JSONArray(options))
                put("type", type.name)
                put("selected", selected)
                put("answerIndex", answerIndex)
                put("submitted", submitted)
                put("enabled", enabled)
                put("explanation", if (submitted) explanation else "")
            }
            "renderQuiz($payload, $dark);"
        },
    )
}
