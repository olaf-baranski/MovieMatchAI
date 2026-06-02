package com.olaf

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

data class LlmMovieChoice(
    val movie: TmdbMovie,
    val category: String,
    val reason: String
)

@Serializable
private data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    @SerialName("generationConfig")
    val generationConfig: GeminiGenerationConfig = GeminiGenerationConfig()
)

@Serializable
private data class GeminiGenerationConfig(
    val temperature: Double = 0.25,
    val responseMimeType: String = "application/json"
)

@Serializable
private data class GeminiContent(
    val parts: List<GeminiPart> = emptyList()
)

@Serializable
private data class GeminiPart(
    val text: String = ""
)

@Serializable
private data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList()
)

@Serializable
private data class GeminiCandidate(
    val content: GeminiContent? = null
)

@Serializable
private data class GeminiRecommendationResponse(
    val recommendations: List<GeminiRecommendationItem> = emptyList()
)

@Serializable
private data class GeminiRecommendationItem(
    val movieId: Int,
    val reason: String = ""
)

class GeminiRecommendationService(
    private val apiKey: String = System.getenv("GEMINI_API_KEY").orEmpty(),
    private val model: String = System.getenv("GEMINI_MODEL").orEmpty().ifBlank { "gemini-3.5-flash" }
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = false
    }

    private val client = HttpClient(CIO) {
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 60_000
        }

        install(ContentNegotiation) {
            json(json)
        }
    }

    fun isConfigured(): Boolean = apiKey.isNotBlank()

    suspend fun chooseRecommendations(
        preferences: CoupleMoviePreferences,
        candidates: List<TmdbMovie>,
        categories: List<String>
    ): List<LlmMovieChoice> {
        if (!isConfigured()) {
            println("Gemini recommendation skipped: GEMINI_API_KEY is missing.")
            return emptyList()
        }

        if (candidates.isEmpty()) {
            println("Gemini recommendation skipped: candidate list is empty.")
            return emptyList()
        }

        return try {
            val prompt = buildPrompt(preferences, candidates)

            val request = GeminiGenerateRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(
                            GeminiPart(text = prompt)
                        )
                    )
                )
            )

            val response: GeminiGenerateResponse = client
                .post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") {
                    header("x-goog-api-key", apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(request)
                }
                .body()

            val responseText = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text
                .orEmpty()

            val cleanedJson = extractJsonObject(responseText)

            val parsed = json.decodeFromString<GeminiRecommendationResponse>(cleanedJson)

            val candidateById = candidates.associateBy { it.id }

            parsed.recommendations
                .mapNotNull { item ->
                    val movie = candidateById[item.movieId] ?: return@mapNotNull null
                    movie to item.reason.trim()
                }
                .distinctBy { it.first.id }
                .take(3)
                .mapIndexed { index, pair ->
                    val movie = pair.first
                    val reasonFromGemini = pair.second

                    LlmMovieChoice(
                        movie = movie,
                        category = categories.getOrElse(index) { "Propozycja" },
                        reason = reasonFromGemini.ifBlank {
                            "Gemini wybrał ten film jako dobry kompromis na podstawie preferencji obu osób."
                        }
                    )
                }
        } catch (exception: Exception) {
            println("Gemini recommendation failed: ${exception::class.simpleName} - ${exception.message}")
            emptyList()
        }
    }

    private fun buildPrompt(
        preferences: CoupleMoviePreferences,
        candidates: List<TmdbMovie>
    ): String {
        val candidatesText = candidates.take(10).joinToString("\n") { movie ->
            """
            ID: ${movie.id}
            Title: ${movie.title}
            Release date: ${movie.releaseDate}
            Rating: ${movie.voteAverage}
            Vote count: ${movie.voteCount}
            Popularity: ${movie.popularity}
            Genre IDs: ${movie.genreIds.joinToString(", ")}
            Overview: ${movie.overview.take(700)}
            """.trimIndent()
        }

        return """
            You are MovieMatch AI, a movie recommendation agent for couples.

            Your task:
            Choose exactly 3 movies from the candidate list.
            You must choose only movies from the provided candidate list.
            Do not invent movies.
            Use movieId values exactly as provided.
            Respect both users' preferences.
            The selected movies should represent:
            1. Safe choice
            2. Best compromise
            3. More adventurous choice

            User A genres:
            ${preferences.genresA.joinToString(", ").ifBlank { "none" }}

            User B genres:
            ${preferences.genresB.joinToString(", ").ifBlank { "none" }}

            Shared mood:
            ${preferences.mood}

            Maximum runtime:
            ${preferences.maxRuntime} minutes

            Minimum rating:
            ${preferences.minRating}

            Candidate movies:
            $candidatesText

            Return only valid JSON in this exact structure:
            {
              "recommendations": [
                {
                  "movieId": 123,
                  "reason": "Short natural explanation in Polish why this movie is a good safe choice for both people."
                },
                {
                  "movieId": 456,
                  "reason": "Short natural explanation in Polish why this movie is the best compromise."
                },
                {
                  "movieId": 789,
                  "reason": "Short natural explanation in Polish why this movie is a more adventurous but still reasonable choice."
                }
              ]
            }

            The reasons must be in Polish.
            The reasons should sound natural, not technical.
            Mention both users' preferences when useful.
        """.trimIndent()
    }

    private fun extractJsonObject(text: String): String {
        var cleaned = text.trim()

        if (cleaned.startsWith("```")) {
            cleaned = cleaned
                .removePrefix("```json")
                .removePrefix("```")
                .trim()

            if (cleaned.endsWith("```")) {
                cleaned = cleaned.dropLast(3).trim()
            }
        }

        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')

        return if (start >= 0 && end >= start) {
            cleaned.substring(start, end + 1)
        } else {
            cleaned
        }
    }
}