package com.olaf

data class CoupleMoviePreferences(
    val personAName: String,
    val personBName: String,
    val genresA: List<String>,
    val genresB: List<String>,
    val mood: String,
    val maxRuntime: Int,
    val minRating: Double
)

data class MovieRecommendation(
    val category: String,
    val movie: TmdbMovie,
    val reason: String,
    val availability: MovieWatchAvailability
)

class MovieRecommendationService(
    private val tmdbService: TmdbService,
    private val geminiRecommendationService: GeminiRecommendationService = GeminiRecommendationService(),
    private val watchedMovieStore: WatchedMovieStore = WatchedMovieStore()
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

    private val categories = listOf(
        "Bezpieczny wybór",
        "Najlepszy kompromis",
        "Coś odważniejszego"
    )

    suspend fun recommend(preferences: CoupleMoviePreferences): List<MovieRecommendation> {
        val commonGenres = preferences.genresA.intersect(preferences.genresB.toSet()).toList()

        val searchGenres = if (commonGenres.isNotEmpty()) {
            commonGenres
        } else {
            (preferences.genresA + preferences.genresB).distinct()
        }

        val commonGenreIds = genreIdsFor(commonGenres)
        val personAGenreIds = genreIdsFor(preferences.genresA)
        val personBGenreIds = genreIdsFor(preferences.genresB)
        val searchGenreIds = genreIdsFor(searchGenres)
        val moodGenreIds = moodGenreIds(preferences.mood)

        val moviesFromTmdb = tmdbService.discoverMovies(
            genreIds = searchGenreIds,
            maxRuntime = preferences.maxRuntime,
            minRating = preferences.minRating
        )

        val candidates = when {
            moviesFromTmdb.isNotEmpty() -> moviesFromTmdb
            else -> tmdbService.popularMovies()
        }

        val watchedMovieIds = watchedMovieStore.watchedMovieIds()

        val rankedCandidates = candidates
            .filterNot { movie -> movie.id in watchedMovieIds }
            .distinctBy { it.id }
            .sortedByDescending { movie ->
                scoreMovie(
                    movie = movie,
                    commonGenreIds = commonGenreIds,
                    personAGenreIds = personAGenreIds,
                    personBGenreIds = personBGenreIds,
                    moodGenreIds = moodGenreIds
                )
            }
            .take(10)

        val llmChoices = geminiRecommendationService.chooseRecommendations(
            preferences = preferences,
            candidates = rankedCandidates,
            categories = categories
        )

        val finalChoices = if (llmChoices.size == 3) {
            llmChoices
        } else {
            buildFallbackChoices(
                movies = rankedCandidates.take(3),
                commonGenres = commonGenres,
                searchGenres = searchGenres,
                mood = preferences.mood
            )
        }

        return finalChoices.map { choice ->
            val availability = try {
                tmdbService.watchProvidersForMovie(choice.movie.id, region = "PL")
            } catch (exception: Exception) {
                MovieWatchAvailability(region = "PL")
            }

            MovieRecommendation(
                category = choice.category,
                movie = choice.movie,
                reason = choice.reason,
                availability = availability
            )
        }
    }

    private fun buildFallbackChoices(
        movies: List<TmdbMovie>,
        commonGenres: List<String>,
        searchGenres: List<String>,
        mood: String
    ): List<LlmMovieChoice> {
        return movies.mapIndexed { index, movie ->
            val category = categories.getOrElse(index) { "Propozycja" }

            LlmMovieChoice(
                movie = movie,
                category = category,
                reason = buildRuleBasedReason(
                    category = category,
                    commonGenres = commonGenres,
                    searchGenres = searchGenres,
                    mood = mood,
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
            "Lekki" -> listOf(35, 10749, 10402)
            "Emocjonalny" -> listOf(18, 10749)
            "Dynamiczny" -> listOf(28, 53, 878, 37)
            "Nieoczywisty" -> listOf(878, 53, 37)
            else -> emptyList()
        }
    }

    private fun scoreMovie(
        movie: TmdbMovie,
        commonGenreIds: List<Int>,
        personAGenreIds: List<Int>,
        personBGenreIds: List<Int>,
        moodGenreIds: List<Int>
    ): Double {
        val ratingScore = movie.voteAverage * 1.6

        val voteCountScore = when {
            movie.voteCount >= 10_000 -> 5.0
            movie.voteCount >= 5_000 -> 4.0
            movie.voteCount >= 2_000 -> 3.0
            movie.voteCount >= 800 -> 2.0
            else -> 1.0
        }

        val popularityScore = (movie.popularity / 80.0).coerceAtMost(3.0)

        val commonGenreScore = movie.genreIds.count { it in commonGenreIds } * 6.0
        val personAGenreScore = movie.genreIds.count { it in personAGenreIds } * 2.0
        val personBGenreScore = movie.genreIds.count { it in personBGenreIds } * 2.0
        val moodScore = movie.genreIds.count { it in moodGenreIds } * 1.5

        val matchesPersonA = movie.genreIds.any { it in personAGenreIds }
        val matchesPersonB = movie.genreIds.any { it in personBGenreIds }
        val balanceScore = if (matchesPersonA && matchesPersonB) 4.0 else 0.0

        return ratingScore +
                voteCountScore +
                popularityScore +
                commonGenreScore +
                personAGenreScore +
                personBGenreScore +
                moodScore +
                balanceScore
    }

    private fun buildRuleBasedReason(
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

        return "$genreExplanation Wybrano go jako \"$category\", ponieważ ma ocenę ${movie.voteAverage}, $year rok produkcji, odpowiednią liczbę głosów i pasuje do nastroju: $mood."
    }
}