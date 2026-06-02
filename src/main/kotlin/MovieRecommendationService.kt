package com.olaf

data class CoupleMoviePreferences(
    val genresA: List<String>,
    val genresB: List<String>,
    val mood: String,
    val maxRuntime: Int,
    val minRating: Double
)

data class MovieRecommendation(
    val category: String,
    val movie: TmdbMovie,
    val reason: String
)

class MovieRecommendationService(
    private val tmdbService: TmdbService
) {
    private val genreIdMap = mapOf(
        "Akcja" to 28,
        "Komedia" to 35,
        "Dramat" to 18,
        "Romans" to 10749,
        "Sci-Fi" to 878,
        "Thriller" to 53,
        "Western" to 37,
        "Musical" to 10402
    )

    suspend fun recommend(preferences: CoupleMoviePreferences): List<MovieRecommendation> {
        val commonGenres = preferences.genresA.intersect(preferences.genresB.toSet()).toList()

        val searchGenres = if (commonGenres.isNotEmpty()) {
            commonGenres
        } else {
            (preferences.genresA + preferences.genresB).distinct()
        }

        val preferredGenreIds = genreIdsFor(searchGenres)

        val moviesFromTmdb = tmdbService.discoverMovies(
            genreIds = preferredGenreIds,
            maxRuntime = preferences.maxRuntime,
            minRating = preferences.minRating
        )

        val candidates = when {
            moviesFromTmdb.isNotEmpty() -> moviesFromTmdb
            else -> tmdbService.popularMovies()
        }

        val moodGenreIds = moodGenreIds(preferences.mood)

        val sortedMovies = candidates
            .distinctBy { it.id }
            .sortedByDescending { movie ->
                scoreMovie(
                    movie = movie,
                    preferredGenreIds = preferredGenreIds,
                    moodGenreIds = moodGenreIds
                )
            }
            .take(3)

        val categories = listOf(
            "Bezpieczny wybór",
            "Najlepszy kompromis",
            "Coś odważniejszego"
        )

        return sortedMovies.mapIndexed { index, movie ->
            MovieRecommendation(
                category = categories.getOrElse(index) { "Propozycja" },
                movie = movie,
                reason = buildReason(
                    category = categories.getOrElse(index) { "Propozycja" },
                    commonGenres = commonGenres,
                    searchGenres = searchGenres,
                    mood = preferences.mood,
                    movie = movie
                )
            )
        }
    }

    private fun genreIdsFor(genres: List<String>): List<Int> {
        return genres.mapNotNull { genreIdMap[it] }.distinct()
    }

    private fun moodGenreIds(mood: String): List<Int> {
        return when (mood) {
            "Lekki" -> listOf(35, 10749)
            "Emocjonalny" -> listOf(18, 10749)
            "Dynamiczny" -> listOf(28, 53, 878)
            "Nieoczywisty" -> listOf(878, 53)
            else -> emptyList()
        }
    }

    private fun scoreMovie(
        movie: TmdbMovie,
        preferredGenreIds: List<Int>,
        moodGenreIds: List<Int>
    ): Double {
        val ratingScore = movie.voteAverage * 2.0
        val voteCountScore = (movie.voteCount / 800.0).coerceAtMost(3.0)
        val popularityScore = (movie.popularity / 100.0).coerceAtMost(2.0)
        val genreScore = movie.genreIds.count { it in preferredGenreIds } * 2.5
        val moodScore = movie.genreIds.count { it in moodGenreIds } * 1.5

        return ratingScore + voteCountScore + popularityScore + genreScore + moodScore
    }

    private fun buildReason(
        category: String,
        commonGenres: List<String>,
        searchGenres: List<String>,
        mood: String,
        movie: TmdbMovie
    ): String {
        val genreExplanation = if (commonGenres.isNotEmpty()) {
            "Film pasuje do wspólnych gatunków: ${commonGenres.joinToString(", ")}."
        } else if (searchGenres.isNotEmpty()) {
            "Nie było pełnego wspólnego gatunku, więc agent szukał kompromisu między: ${searchGenres.joinToString(", ")}."
        } else {
            "Nie wybrano gatunków, więc agent bazował głównie na popularności, ocenie i nastroju."
        }

        val year = movie.releaseDate.take(4).ifBlank { "brak daty" }

        return "$genreExplanation Wybrano go jako \"$category\", ponieważ ma ocenę ${movie.voteAverage}, rok produkcji $year i pasuje do nastroju: $mood."
    }
}