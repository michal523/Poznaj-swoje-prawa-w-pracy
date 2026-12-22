package com.example.data.model

import android.content.Context
import com.example.data.local.QuestionEntity
import org.json.JSONArray
import org.json.JSONObject

data class LessonSection(
    val title: String,
    val body: String,
    val bullets: List<String> = emptyList()
)

data class LessonNumber(
    val label: String,
    val value: String
)

data class LessonComparisonTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class LessonExample(
    val scenario: String,
    val solution: String
)

data class LessonSource(
    val label: String,
    val url: String
)

data class ExtraQuestionSpec(
    val id: Int,
    val categoryId: Int,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val correctIndex: Int,
    val legalBasis: String,
    val explanation: String,
    val tip: String,
    val updateNote: String? = null
) {
    fun toQuestionEntity(lessonId: Int): QuestionEntity = QuestionEntity(
        id = id,
        categoryId = categoryId,
        questionText = questionText,
        optionA = optionA,
        optionB = optionB,
        optionC = optionC,
        correctIndex = correctIndex,
        source = QuestionEntity.SOURCE_EXTENDED,
        explanation = explanation,
        legalBasis = legalBasis,
        lessonId = lessonId,
        tip = tip,
        updateNote = updateNote,
        createdAt = 1700000000000L
    )
}

data class LessonModel(
    val id: Int,
    val categoryId: Int,
    val order: Int,
    val isExtended: Boolean,
    val title: String,
    val subtitle: String,
    val readingMinutes: Int,
    val legalBasis: String,
    val overview: String,
    val sections: List<LessonSection>,
    val numbers: List<LessonNumber>,
    val comparisonTable: LessonComparisonTable?,
    val exceptions: List<String>,
    val example: LessonExample?,
    val updateNote: String?,
    val sources: List<LessonSource>,
    val questionIds: List<Int>,
    val extraQuestions: List<ExtraQuestionSpec>
) {
    val totalQuestionCount: Int
        get() = questionIds.size + extraQuestions.size

    fun extraQuestionEntities(): List<QuestionEntity> =
        extraQuestions.map { it.toQuestionEntity(id) }
}

object LessonsLoader {
    fun loadFromAssets(context: Context): List<LessonModel> {
        val jsonText = context.assets.open("lessons_seed.json").bufferedReader().use { it.readText() }
        return parseJson(jsonText)
    }

    fun parseJson(jsonText: String): List<LessonModel> {
        val arr = JSONArray(jsonText)
        val result = ArrayList<LessonModel>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(parseLesson(obj))
        }
        return result.sortedBy { it.order }
    }

    private fun parseLesson(obj: JSONObject): LessonModel {
        val sections = obj.optJSONArray("sections")?.let { arr ->
            (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val bullets = s.optJSONArray("bullets")?.let { bArr ->
                    (0 until bArr.length()).map { b -> bArr.getString(b) }
                }.orEmpty()
                LessonSection(
                    title = s.optString("title"),
                    body = s.optString("body"),
                    bullets = bullets
                )
            }
        }.orEmpty()

        val numbers = obj.optJSONArray("numbers")?.let { arr ->
            (0 until arr.length()).map { i ->
                val n = arr.getJSONObject(i)
                LessonNumber(label = n.optString("label"), value = n.optString("value"))
            }
        }.orEmpty()

        val table = obj.optJSONObject("comparisonTable")?.let { t ->
            val headers = t.optJSONArray("headers")?.let { hArr ->
                (0 until hArr.length()).map { hArr.getString(it) }
            }.orEmpty()
            val rows = t.optJSONArray("rows")?.let { rArr ->
                (0 until rArr.length()).map { r ->
                    val rowArr = rArr.getJSONArray(r)
                    (0 until rowArr.length()).map { c -> rowArr.getString(c) }
                }
            }.orEmpty()
            if (headers.isNotEmpty()) {
                LessonComparisonTable(
                    title = t.optString("title"),
                    headers = headers,
                    rows = rows
                )
            } else {
                null
            }
        }

        val exceptions = obj.optJSONArray("exceptions")?.let { arr ->
            (0 until arr.length()).map { arr.getString(it) }
        }.orEmpty()

        val example = obj.optJSONObject("example")?.let { ex ->
            val scenario = ex.optString("scenario").trim()
            val solution = ex.optString("solution").trim()
            if (scenario.isNotEmpty() || solution.isNotEmpty()) {
                LessonExample(scenario = scenario, solution = solution)
            } else {
                null
            }
        }

        val sources = obj.optJSONArray("sources")?.let { arr ->
            (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                LessonSource(label = s.optString("label"), url = s.optString("url"))
            }
        }.orEmpty()

        val questionIds = obj.optJSONArray("questionIds")?.let { arr ->
            (0 until arr.length()).map { arr.getInt(it) }
        }.orEmpty()

        val extraQuestions = obj.optJSONArray("extraQuestions")?.let { arr ->
            (0 until arr.length()).map { i ->
                val q = arr.getJSONObject(i)
                val upd = q.optString("updateNote", "").trim().ifEmpty { null }
                ExtraQuestionSpec(
                    id = q.getInt("id"),
                    categoryId = q.optInt("cat", 17),
                    questionText = q.getString("q"),
                    optionA = q.getString("a"),
                    optionB = q.getString("b"),
                    optionC = q.getString("c"),
                    correctIndex = q.getInt("ans"),
                    legalBasis = q.optString("legalBasis"),
                    explanation = q.optString("explanation"),
                    tip = q.optString("tip"),
                    updateNote = upd
                )
            }
        }.orEmpty()

        val updateNote = if (obj.isNull("updateNote")) {
            null
        } else {
            obj.optString("updateNote", "").trim().ifEmpty { null }
        }

        return LessonModel(
            id = obj.getInt("id"),
            categoryId = obj.getInt("categoryId"),
            order = obj.optInt("order", obj.getInt("id")),
            isExtended = obj.optBoolean("isExtended", false),
            title = obj.getString("title"),
            subtitle = obj.optString("subtitle"),
            readingMinutes = obj.optInt("readingMinutes", 5),
            legalBasis = obj.optString("legalBasis"),
            overview = obj.optString("overview"),
            sections = sections,
            numbers = numbers,
            comparisonTable = table,
            exceptions = exceptions,
            example = example,
            updateNote = updateNote,
            sources = sources,
            questionIds = questionIds,
            extraQuestions = extraQuestions
        )
    }
}
