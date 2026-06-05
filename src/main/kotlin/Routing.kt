package com.olaf

import io.ktor.server.application.Application
import io.ktor.server.html.respondHtml
import io.ktor.server.http.content.staticResources
import io.ktor.server.request.receiveParameters
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.html.*

fun Application.configureRouting() {
    val tmdbService = TmdbService()
    val watchedMovieStore = WatchedMovieStore()

    val recommendationService = MovieRecommendationService(
        tmdbService = tmdbService,
        watchedMovieStore = watchedMovieStore
    )

    routing {
        staticResources("/static", "static")

        get("/") {
            call.respondHtml {
                head {
                    title { +"MovieMatch AI" }
                    link(rel = "stylesheet", href = "/static/style.css")
                }
                body {
                    main(classes = "page") {
                        section(classes = "hero-card") {
                            h1 { +"MovieMatch AI" }
                            p(classes = "subtitle") {
                                +"Agent, który pomaga parom wybrać film pasujący do gustu obu osób."
                            }

                            div(classes = "actions") {
                                a(classes = "primary-button", href = "/preferences") {
                                    +"Zacznij wybór filmu"
                                }
                            }
                        }

                        section(classes = "info-grid") {
                            div(classes = "info-card") {
                                h2 { +"1. Preferencje dwóch osób" }
                                p {
                                    +"Każda osoba podaje swoje gatunki, nastrój, ograniczenia i oczekiwania wobec filmu."
                                }
                            }

                            div(classes = "info-card") {
                                h2 { +"2. Analiza kompromisu" }
                                p {
                                    +"Agent porównuje preferencje obu osób i szuka najlepszego wspólnego wyboru."
                                }
                            }

                            div(classes = "info-card") {
                                h2 { +"3. Rekomendacja z TMDB" }
                                p {
                                    +"Aplikacja pobiera prawdziwe dane filmowe z TMDB i pokazuje rekomendacje z uzasadnieniem."
                                }
                            }
                        }
                    }
                }
            }
        }

        get("/preferences") {
            call.respondHtml {
                head {
                    title { +"Preferencje - MovieMatch AI" }
                    link(rel = "stylesheet", href = "/static/style.css")
                }
                body {
                    main(classes = "page") {
                        section(classes = "hero-card") {
                            h1 { +"Preferencje filmu" }
                            p(classes = "subtitle") {
                                +"Wypełnijcie preferencje obu osób. Agent pobierze filmy z TMDB i wybierze najlepsze propozycje."
                            }
                        }

                        form(action = "/recommendations", method = FormMethod.post, classes = "preference-form") {
                            div(classes = "form-grid") {
                                fieldSet(classes = "person-card") {
                                    legend { +"Osoba A" }

                                    label(classes = "form-field") {
                                        span { +"Imię / nazwa" }
                                        textInput(name = "personAName") {
                                            placeholder = "np. Jan"
                                        }
                                    }

                                    div(classes = "form-field") {
                                        span { +"Gatunki" }
                                        div(classes = "checkbox-grid") {
                                            genreCheckbox("genresA", "Komedia")
                                            genreCheckbox("genresA", "Romans")
                                            genreCheckbox("genresA", "Akcja")
                                            genreCheckbox("genresA", "Dramat")
                                            genreCheckbox("genresA", "Sci-Fi")
                                            genreCheckbox("genresA", "Thriller")
                                            genreCheckbox("genresA", "Western")
                                            genreCheckbox("genresA", "Musical")
                                        }
                                    }
                                }

                                fieldSet(classes = "person-card") {
                                    legend { +"Osoba B" }

                                    label(classes = "form-field") {
                                        span { +"Imię / nazwa" }
                                        textInput(name = "personBName") {
                                            placeholder = "np. Ola"
                                        }
                                    }

                                    div(classes = "form-field") {
                                        span { +"Gatunki" }
                                        div(classes = "checkbox-grid") {
                                            genreCheckbox("genresB", "Komedia")
                                            genreCheckbox("genresB", "Romans")
                                            genreCheckbox("genresB", "Akcja")
                                            genreCheckbox("genresB", "Dramat")
                                            genreCheckbox("genresB", "Sci-Fi")
                                            genreCheckbox("genresB", "Thriller")
                                            genreCheckbox("genresB", "Western")
                                            genreCheckbox("genresB", "Musical")
                                        }
                                    }
                                }
                            }

                            section(classes = "shared-card") {
                                h2 { +"Wspólne ustawienia" }

                                div(classes = "shared-grid") {
                                    label(classes = "form-field") {
                                        span { +"Nastrój wieczoru" }
                                        select {
                                            name = "mood"

                                            option {
                                                value = "Lekki"
                                                +"Lekki i przyjemny"
                                            }
                                            option {
                                                value = "Emocjonalny"
                                                +"Emocjonalny"
                                            }
                                            option {
                                                value = "Dynamiczny"
                                                +"Dynamiczny"
                                            }
                                            option {
                                                value = "Nieoczywisty"
                                                +"Nieoczywisty"
                                            }
                                        }
                                    }

                                    label(classes = "form-field") {
                                        span { +"Maksymalna długość filmu" }
                                        numberInput(name = "maxRuntime") {
                                            value = "130"
                                            attributes["min"] = "60"
                                            attributes["max"] = "240"
                                        }
                                    }

                                    label(classes = "form-field") {
                                        span { +"Minimalna ocena" }
                                        select {
                                            name = "minRating"

                                            option {
                                                value = "6.0"
                                                +"6.0+"
                                            }
                                            option {
                                                value = "7.0"
                                                +"7.0+"
                                            }
                                            option {
                                                value = "8.0"
                                                +"8.0+"
                                            }
                                        }
                                    }
                                }
                            }

                            div(classes = "actions") {
                                submitInput(classes = "primary-button") {
                                    value = "Pokaż rekomendacje"
                                }
                                a(classes = "secondary-button", href = "/") {
                                    +"Wróć"
                                }
                            }
                        }
                    }
                }
            }
        }

        post("/watched") {
            val params = call.receiveParameters()

            val movieId = params["movieId"]?.toIntOrNull()
            val title = params["title"].orEmpty().ifBlank { "Nieznany film" }

            val personAName = params["personAName"].orEmpty().ifBlank { "Osoba A" }
            val personBName = params["personBName"].orEmpty().ifBlank { "Osoba B" }
            val genresA = params.getAll("genresA").orEmpty()
            val genresB = params.getAll("genresB").orEmpty()
            val mood = params["mood"].orEmpty().ifBlank { "Lekki" }
            val maxRuntime = params["maxRuntime"].orEmpty().ifBlank { "130" }
            val minRating = params["minRating"].orEmpty().ifBlank { "6.0" }

            if (movieId != null) {
                watchedMovieStore.markAsWatched(
                    movieId = movieId,
                    title = title
                )
            }

            call.respondHtml {
                head {
                    title { +"Odświeżanie rekomendacji - MovieMatch AI" }
                    link(rel = "stylesheet", href = "/static/style.css")

                    script {
                        unsafe {
                            +"""
                                window.addEventListener("load", function () {
                                    const form = document.getElementById("reloadRecommendationsForm");
                                    if (form) {
                                        form.submit();
                                    }
                                });
                            """.trimIndent()
                        }
                    }
                }
                body {
                    main(classes = "page") {
                        section(classes = "hero-card") {
                            h1 { +"Szukam nowych rekomendacji..." }

                            p(classes = "subtitle") {
                                if (movieId != null) {
                                    +"Film „$title” został oznaczony jako obejrzany. Za chwilę pokażemy nowe propozycje z pominięciem tego filmu."
                                } else {
                                    +"Nie udało się odczytać filmu, ale spróbujemy ponownie wygenerować rekomendacje."
                                }
                            }

                            form(
                                action = "/recommendations",
                                method = FormMethod.post
                            ) {
                                id = "reloadRecommendationsForm"

                                input(type = InputType.hidden, name = "personAName") {
                                    value = personAName
                                }

                                input(type = InputType.hidden, name = "personBName") {
                                    value = personBName
                                }

                                genresA.forEach { genre ->
                                    input(type = InputType.hidden, name = "genresA") {
                                        value = genre
                                    }
                                }

                                genresB.forEach { genre ->
                                    input(type = InputType.hidden, name = "genresB") {
                                        value = genre
                                    }
                                }

                                input(type = InputType.hidden, name = "mood") {
                                    value = mood
                                }

                                input(type = InputType.hidden, name = "maxRuntime") {
                                    value = maxRuntime
                                }

                                input(type = InputType.hidden, name = "minRating") {
                                    value = minRating
                                }

                                div(classes = "actions") {
                                    submitInput(classes = "primary-button") {
                                        value = "Pokaż nowe rekomendacje"
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        post("/recommendations") {
            val params = call.receiveParameters()

            val personAName = params["personAName"].orEmpty().ifBlank { "Osoba A" }
            val personBName = params["personBName"].orEmpty().ifBlank { "Osoba B" }

            val genresA = params.getAll("genresA").orEmpty()
            val genresB = params.getAll("genresB").orEmpty()

            val mood = params["mood"].orEmpty().ifBlank { "Lekki" }
            val maxRuntime = params["maxRuntime"]?.toIntOrNull() ?: 130
            val minRating = params["minRating"]?.toDoubleOrNull() ?: 6.0

            val commonGenres = genresA.intersect(genresB.toSet()).toList()

            val preferences = CoupleMoviePreferences(
                personAName = personAName,
                personBName = personBName,
                genresA = genresA,
                genresB = genresB,
                mood = mood,
                maxRuntime = maxRuntime,
                minRating = minRating
            )

            var errorMessage: String? = null

            val recommendations = try {
                recommendationService.recommend(preferences)
            } catch (exception: Exception) {
                errorMessage = exception.message ?: "Nieznany błąd podczas pobierania rekomendacji."
                emptyList()
            }

            call.respondHtml {
                head {
                    title { +"Rekomendacje - MovieMatch AI" }
                    link(rel = "stylesheet", href = "/static/style.css")
                }
                body {
                    main(classes = "page") {
                        section(classes = "hero-card") {
                            h1 { +"Wasze rekomendacje" }

                            p(classes = "subtitle") {
                                if (errorMessage == null) {
                                    +"Agent przeanalizował preferencje obu osób i pobrał realne propozycje filmów z TMDB."
                                } else {
                                    +"Nie udało się pobrać rekomendacji z TMDB."
                                }
                            }

                            div(classes = "summary-box") {
                                p {
                                    strong { +"$personAName: " }
                                    +(if (genresA.isEmpty()) "brak wybranych gatunków" else genresA.joinToString(", "))
                                }
                                p {
                                    strong { +"$personBName: " }
                                    +(if (genresB.isEmpty()) "brak wybranych gatunków" else genresB.joinToString(", "))
                                }
                                p {
                                    strong { +"Wspólne gatunki: " }
                                    +(if (commonGenres.isEmpty()) "brak idealnego wspólnego gatunku — agent szuka kompromisu" else commonGenres.joinToString(", "))
                                }
                                p {
                                    strong { +"Nastrój: " }
                                    +"$mood, maks. $maxRuntime min, ocena min. $minRating"
                                }
                                errorMessage?.let { message ->
                                    p {
                                        strong { +"Błąd: " }
                                        +message
                                    }
                                }
                            }
                        }

                        section(classes = "recommendation-grid") {
                            if (recommendations.isEmpty()) {
                                div(classes = "movie-card") {
                                    h2 { +"Brak rekomendacji" }
                                    p(classes = "movie-description") {
                                        +"Spróbuj wybrać więcej gatunków, obniżyć minimalną ocenę albo zwiększyć maksymalną długość filmu."
                                    }
                                }
                            } else {
                                recommendations.forEach { recommendation ->
                                    val movie = recommendation.movie

                                    div(classes = "movie-card") {
                                        movie.posterUrl?.let { posterUrl ->
                                            img(
                                                src = posterUrl,
                                                alt = "Plakat filmu ${movie.title}",
                                                classes = "movie-poster"
                                            )
                                        }

                                        div(classes = "movie-category") {
                                            +recommendation.category
                                        }

                                        h2 { +movie.title }

                                        p(classes = "movie-meta") {
                                            val year = movie.releaseDate.take(4).ifBlank { "brak daty" }
                                            +"⭐ ${movie.voteAverage} • $year"
                                        }

                                        p(classes = "movie-description") {
                                            +(movie.overview.ifBlank { "Brak opisu w TMDB." })
                                        }

                                        div(classes = "reason-box") {
                                            strong { +"Dlaczego pasuje: " }
                                            +recommendation.reason
                                        }

                                        watchAvailabilityBox(recommendation.availability)

                                        form(
                                            action = "/watched",
                                            method = FormMethod.post,
                                            classes = "watched-form"
                                        ) {
                                            input(type = InputType.hidden, name = "movieId") {
                                                value = movie.id.toString()
                                            }

                                            input(type = InputType.hidden, name = "title") {
                                                value = movie.title
                                            }

                                            input(type = InputType.hidden, name = "personAName") {
                                                value = personAName
                                            }

                                            input(type = InputType.hidden, name = "personBName") {
                                                value = personBName
                                            }

                                            genresA.forEach { genre ->
                                                input(type = InputType.hidden, name = "genresA") {
                                                    value = genre
                                                }
                                            }

                                            genresB.forEach { genre ->
                                                input(type = InputType.hidden, name = "genresB") {
                                                    value = genre
                                                }
                                            }

                                            input(type = InputType.hidden, name = "mood") {
                                                value = mood
                                            }

                                            input(type = InputType.hidden, name = "maxRuntime") {
                                                value = maxRuntime.toString()
                                            }

                                            input(type = InputType.hidden, name = "minRating") {
                                                value = minRating.toString()
                                            }

                                            submitInput(classes = "watched-button") {
                                                value = "Już widziałem - pomijaj następnym razem"
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        div(classes = "actions") {
                            a(classes = "primary-button", href = "/preferences") {
                                +"Zmień preferencje"
                            }
                            a(classes = "secondary-button", href = "/") {
                                +"Strona główna"
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DIV.genreCheckbox(name: String, value: String) {
    label(classes = "checkbox-item") {
        checkBoxInput(name = name) {
            this.value = value
        }
        +value
    }
}

private fun DIV.watchAvailabilityBox(availability: MovieWatchAvailability) {
    div(classes = "availability-box") {
        h3 { +"Dostępność w Polsce" }

        if (!availability.hasAnyAvailability) {
            p(classes = "availability-empty") {
                +"Brak informacji o dostępności streamingowej w Polsce."
            }
        } else {
            providerLine("Streaming", availability.streaming)
            providerLine("Wypożyczenie", availability.rent)
            providerLine("Kupno", availability.buy)
            providerLine("Za darmo", availability.free)
            providerLine("Z reklamami", availability.ads)
        }

        availability.link?.let { link ->
            a(classes = "provider-link", href = link) {
                attributes["target"] = "_blank"
                attributes["rel"] = "noopener noreferrer"
                +"Zobacz szczegóły dostępności"
            }
        }
    }
}

private fun DIV.providerLine(label: String, providers: List<String>) {
    if (providers.isNotEmpty()) {
        p(classes = "provider-line") {
            strong { +"$label: " }
            +providers.joinToString(", ")
        }
    }
}