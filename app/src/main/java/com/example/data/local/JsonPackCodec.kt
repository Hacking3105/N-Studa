package com.example.data.local

import android.util.Log
import com.example.domain.ConceptDefinition
import com.example.domain.DailyStudyGoal
import com.example.domain.DuolingoQuizPack
import com.example.domain.ExamPack
import com.example.domain.ExamQuestion
import com.example.domain.FillBlankQuestion
import com.example.domain.MatchPair
import com.example.domain.MindMapBranch
import com.example.domain.MindMapData
import com.example.domain.MindMapSubtopic
import com.example.domain.StructuredSummary
import com.example.domain.TopicSynthesis
import com.example.domain.YoutubeRecommendation
import org.json.JSONArray
import org.json.JSONObject

object JsonPackCodec {
    private const val TAG = "JsonPackCodec"

    fun encodeSummary(summary: StructuredSummary): String {
        return JSONObject().apply {
            put("title", summary.title)
            put("overview", summary.overview)
            put("keyPoints", JSONArray(summary.keyPoints))
            put("essentialConcepts", JSONArray().apply {
                summary.essentialConcepts.forEach { c ->
                    put(JSONObject().apply {
                        put("term", c.term)
                        put("explanation", c.explanation)
                    })
                }
            })
            put("formulasOrDefinitions", JSONArray(summary.formulasOrDefinitions))
            put("topicSyntheses", JSONArray().apply {
                summary.topicSyntheses.forEach { t ->
                    put(JSONObject().apply {
                        put("topic", t.topic)
                        put("synthesis", t.synthesis)
                    })
                }
            })
        }.toString()
    }

    fun decodeSummary(rawJson: String): StructuredSummary? = try {
        if (rawJson.isBlank()) null else {
            val obj = JSONObject(rawJson)
            StructuredSummary(
                title = obj.optString("title", "Resumo do Manual"),
                overview = obj.optString("overview", ""),
                keyPoints = obj.optJSONArray("keyPoints").toStringList(),
                essentialConcepts = obj.optJSONArray("essentialConcepts").toObjectList { item ->
                    ConceptDefinition(
                        term = item.optString("term"),
                        explanation = item.optString("explanation")
                    )
                },
                formulasOrDefinitions = obj.optJSONArray("formulasOrDefinitions").toStringList(),
                topicSyntheses = obj.optJSONArray("topicSyntheses").toObjectList { item ->
                    TopicSynthesis(
                        topic = item.optString("topic"),
                        synthesis = item.optString("synthesis")
                    )
                }
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode StructuredSummary", e)
        null
    }

    fun encodeMindMap(mindMap: MindMapData): String {
        return JSONObject().apply {
            put("centralTopic", mindMap.centralTopic)
            put("branches", JSONArray().apply {
                mindMap.branches.forEach { b ->
                    put(JSONObject().apply {
                        put("title", b.title)
                        put("summary", b.summary)
                        put("subtopics", JSONArray().apply {
                            b.subtopics.forEach { s ->
                                put(JSONObject().apply {
                                    put("title", s.title)
                                    put("note", s.note)
                                })
                            }
                        })
                    })
                }
            })
        }.toString()
    }

    fun decodeMindMap(rawJson: String): MindMapData? = try {
        if (rawJson.isBlank()) null else {
            val obj = JSONObject(rawJson)
            MindMapData(
                centralTopic = obj.optString("centralTopic", "Tema Central"),
                branches = obj.optJSONArray("branches").toObjectList { b ->
                    MindMapBranch(
                        title = b.optString("title"),
                        summary = b.optString("summary"),
                        subtopics = b.optJSONArray("subtopics").toObjectList { s ->
                            MindMapSubtopic(
                                title = s.optString("title"),
                                note = s.optString("note")
                            )
                        }
                    )
                }
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode MindMapData", e)
        null
    }

    fun encodeQuiz(quiz: DuolingoQuizPack): String {
        return JSONObject().apply {
            put("fillBlanks", JSONArray().apply {
                quiz.fillBlanks.forEach { q ->
                    put(JSONObject().apply {
                        put("sentenceWithBlank", q.sentenceWithBlank)
                        put("correctWord", q.correctWord)
                        put("wordBank", JSONArray(q.wordBank))
                        put("explanation", q.explanation)
                    })
                }
            })
            put("matchPairs", JSONArray().apply {
                quiz.matchPairs.forEach { p ->
                    put(JSONObject().apply {
                        put("term", p.term)
                        put("definition", p.definition)
                    })
                }
            })
        }.toString()
    }

    fun decodeQuiz(rawJson: String): DuolingoQuizPack? = try {
        if (rawJson.isBlank()) null else {
            val obj = JSONObject(rawJson)
            DuolingoQuizPack(
                fillBlanks = obj.optJSONArray("fillBlanks").toObjectList { q ->
                    FillBlankQuestion(
                        sentenceWithBlank = q.optString("sentenceWithBlank"),
                        correctWord = q.optString("correctWord"),
                        wordBank = q.optJSONArray("wordBank").toStringList(),
                        explanation = q.optString("explanation")
                    )
                },
                matchPairs = obj.optJSONArray("matchPairs").toObjectList { p ->
                    MatchPair(
                        term = p.optString("term"),
                        definition = p.optString("definition")
                    )
                }
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode DuolingoQuizPack", e)
        null
    }

    fun encodeExam(exam: ExamPack): String {
        return JSONObject().apply {
            put("durationMinutes", exam.durationMinutes)
            put("questions", JSONArray().apply {
                exam.questions.forEach { q ->
                    put(JSONObject().apply {
                        put("prompt", q.prompt)
                        put("isEssay", q.isEssay)
                        put("options", JSONArray(q.options))
                        put("correctIndex", q.correctIndex)
                        put("expectedKeyPoints", q.expectedKeyPoints)
                        put("explanation", q.explanation)
                    })
                }
            })
        }.toString()
    }

    fun decodeExam(rawJson: String): ExamPack? = try {
        if (rawJson.isBlank()) null else {
            val obj = JSONObject(rawJson)
            ExamPack(
                durationMinutes = obj.optInt("durationMinutes", 15),
                questions = obj.optJSONArray("questions").toObjectList { q ->
                    ExamQuestion(
                        prompt = q.optString("prompt"),
                        isEssay = q.optBoolean("isEssay", false),
                        options = q.optJSONArray("options").toStringList(),
                        correctIndex = q.optInt("correctIndex", 0),
                        expectedKeyPoints = q.optString("expectedKeyPoints"),
                        explanation = q.optString("explanation")
                    )
                }
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode ExamPack", e)
        null
    }

    fun encodeYoutube(items: List<YoutubeRecommendation>): String {
        return JSONArray().apply {
            items.forEach { y ->
                put(JSONObject().apply {
                    put("topic", y.topic)
                    put("searchQuery", y.searchQuery)
                    put("suggestedChannel", y.suggestedChannel)
                    put("reason", y.reason)
                })
            }
        }.toString()
    }

    fun decodeYoutube(rawJson: String): List<YoutubeRecommendation> = try {
        if (rawJson.isBlank()) emptyList() else {
            JSONArray(rawJson).toObjectList { y ->
                YoutubeRecommendation(
                    topic = y.optString("topic"),
                    searchQuery = y.optString("searchQuery"),
                    suggestedChannel = y.optString("suggestedChannel"),
                    reason = y.optString("reason")
                )
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode YoutubeRecommendation list", e)
        emptyList()
    }

    fun decodeDailyGoals(rawJson: String): List<DailyStudyGoal> = try {
        val obj = JSONObject(rawJson)
        obj.optJSONArray("goals").toObjectList { g ->
            DailyStudyGoal(
                title = g.optString("title"),
                subject = g.optString("subject"),
                durationMinutes = g.optInt("durationMinutes", 20),
                reason = g.optString("reason")
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode DailyStudyGoal list", e)
        emptyList()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx ->
            optString(idx).takeIf { it.isNotBlank() }
        }
    }

    private inline fun <T> JSONArray?.toObjectList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until length()) {
            optJSONObject(i)?.let { result.add(mapper(it)) }
        }
        return result
    }
}
