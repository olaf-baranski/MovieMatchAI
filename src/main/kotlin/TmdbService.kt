package com.olaf

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class TmdbDiscoverResponse(
    val page: Int = 1,
    val results: List<TmdbMovie> = emptyList()
)

@Serializable
data class TmdbMovie(
    val id: Int,
    val title: String = "",
    val overview: String = "",
    @SerialName("vote_average")
    val voteAverage: Double = 0.0,
    @SerialName("vote_count")
    val voteCount: Int = 0,
    @SerialName("release_date")
    val releaseDate: String = "",
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("genre_ids")
    val genreIds: List<Int> = emptyList(),
    val popularity: Double = 0.0
) {
    val posterUrl: String?
        get() = posterPath?.let { "https://image.tmdb.org/t/p/w342$it" }
}

class TmdbService(
    private val accessToken: String = System.getenv("TMDB_ACCESS_TOKEN").orEmpty()
) {
    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                }
            )
        }
    }

    suspend fun popularMovies(): List<TmdbMovie> {
        require(accessToken.isNotBlank()) {
            "Brak zmiennej środowiskowej TMDB_ACCESS_TOKEN."
        }

        return fetchDiscoverPages(
            genreIds = emptyList(),
            maxRuntime = 180,
            minRating = 6.0,
            minVoteCount = 500,
            pages = 3
        ).take(6)
    }

    suspend fun discoverMovies(
        genreIds: List<Int>,
        maxRuntime: Int,
        minRating: Double
    ): List<TmdbMovie> {
        require(accessToken.isNotBlank()) {
            "Brak zmiennej środowiskowej TMDB_ACCESS_TOKEN."
        }

        return fetchDiscoverPages(
            genreIds = genreIds,
            maxRuntime = maxRuntime,
            minRating = minRating,
            minVoteCount = 300,
            pages = 4
        ).take(40)
    }

    private suspend fun fetchDiscoverPages(
        genreIds: List<Int>,
        maxRuntime: Int,
        minRating: Double,
        minVoteCount: Int,
        pages: Int
    ): List<TmdbMovie> {
        val today = LocalDate.now()
        val allMovies = mutableListOf<TmdbMovie>()

        for (page in 1..pages) {
            val response: TmdbDiscoverResponse = client
                .get("https://api.themoviedb.org/3/discover/movie") {
                    headers {
                        append(HttpHeaders.Authorization, "Bearer $accessToken")
                        append(HttpHeaders.Accept, "application/json")
                    }

                    parameter("include_adult", "false")
                    parameter("include_video", "false")
                    parameter("language", "pl-PL")
                    parameter("region", "PL")
                    parameter("page", page.toString())

                    parameter("sort_by", "popularity.desc")
                    parameter("vote_count.gte", minVoteCount.toString())
                    parameter("vote_average.gte", minRating.toString())
                    parameter("with_runtime.lte", maxRuntime.toString())

                    parameter("primary_release_date.lte", today.toString())

                    if (genreIds.isNotEmpty()) {
                        parameter("with_genres", genreIds.joinToString("|"))
                    }
                }
                .body()

            allMovies += response.results
        }

        return allMovies
            .distinctBy { it.id }
            .filter { movie -> movie.isQualityCandidate(today) }
            .sortedWith(
                compareByDescending<TmdbMovie> { it.voteAverage }
                    .thenByDescending { it.voteCount }
                    .thenByDescending { it.popularity }
            )
    }

    private fun TmdbMovie.isQualityCandidate(today: LocalDate): Boolean {
        val releaseDateParsed = releaseDate.toLocalDateOrNull()

        return title.isNotBlank() &&
                overview.length >= 80 &&
                posterPath != null &&
                releaseDateParsed != null &&
                !releaseDateParsed.isAfter(today) &&
                voteAverage >= 6.0 &&
                voteCount >= 300
    }

    private fun String.toLocalDateOrNull(): LocalDate? {
        return try {
            if (isBlank()) null else LocalDate.parse(this)
        } catch (exception: Exception) {
            null
        }
    }
}