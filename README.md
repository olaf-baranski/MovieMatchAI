# MovieMatch AI

**MovieMatch AI** to aplikacja webowa w Kotlinie, która pomaga dwóm osobom wybrać film pasujący do preferencji obu użytkowników. Projekt łączy dane filmowe z **TMDB API**, regułowy silnik filtrująco-scoringowy oraz model **Google Gemini**, który pełni rolę warstwy agentowej: wybiera finalne rekomendacje z przygotowanych kandydatów i generuje naturalne uzasadnienia wyboru.

---

## Funkcje

| Moduł                     | Opis                                                                                                                                         |
| ------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| Formularz preferencji     | Dwie osoby osobno podają imiona, ulubione gatunki, nastrój wieczoru, maksymalną długość filmu i minimalną ocenę.                             |
| TMDB API                  | Aplikacja pobiera rzeczywiste dane o filmach: tytuły, opisy, oceny, popularność, daty premier, plakaty i gatunki.                            |
| Filtry jakości            | System pomija filmy z przyszłości, bez opisu, bez plakatu, z małą liczbą ocen lub niespełniające podstawowych kryteriów jakości.             |
| Silnik scoringowy         | Kandydaci są oceniani pod kątem zgodności ze wspólnymi i indywidualnymi preferencjami obu osób.                                              |
| Gemini reranking          | Model Gemini wybiera finalne 3 filmy z najlepszych kandydatów i generuje naturalne uzasadnienie po polsku.                                   |
| Dostępność streamingowa   | Dla finalnych rekomendacji aplikacja pokazuje informacje o dostępności filmu w Polsce, np. streaming, wypożyczenie lub zakup.                |
| Lokalna lista obejrzanych | Użytkownik może oznaczyć film jako obejrzany; informacja zapisuje się lokalnie w pliku JSON i film jest pomijany w kolejnych rekomendacjach. |

---

## Architektura

```text
┌───────────────────────┐
│      Przeglądarka      │
│  HTML + CSS formularze │
└───────────┬───────────┘
            │
            ▼
┌──────────────────────────────┐
│        Ktor Server            │
│  Routing.kt / server-side HTML│
└───────────┬──────────────────┘
            │
            ▼
┌──────────────────────────────┐
│ MovieRecommendationService    │
│ - dobór gatunków              │
│ - scoring kandydatów          │
│ - pomijanie obejrzanych       │
│ - fallback bez LLM            │
└───────┬───────────────┬──────┘
        │               │
        ▼               ▼
┌───────────────┐   ┌──────────────────────┐
│  TmdbService   │   │ GeminiRecommendation │
│ TMDB API       │   │ Service              │
│ filmy + VOD    │   │ reranking + reason   │
└───────────────┘   └──────────────────────┘
        │
        ▼
┌──────────────────────────────┐
│ local-data/watched-movies.json│
│ lokalna lista obejrzanych     │
└──────────────────────────────┘
```

---

## Główne komponenty

| Plik                             | Rola                                                                                                                              |
| -------------------------------- | --------------------------------------------------------------------------------------------------------------------------------- |
| `Routing.kt`                     | Definiuje strony i endpointy aplikacji: strona główna, formularz preferencji, rekomendacje oraz oznaczanie filmów jako obejrzane. |
| `TmdbService.kt`                 | Odpowiada za komunikację z TMDB API, pobieranie filmów i danych o dostępności streamingowej.                                      |
| `MovieRecommendationService.kt`  | Tworzy ranking kandydatów, filtruje obejrzane filmy i łączy scoring z warstwą Gemini.                                             |
| `GeminiRecommendationService.kt` | Wysyła najlepszych kandydatów do Gemini, odbiera JSON z wyborem 3 filmów i uzasadnieniami.                                        |
| `WatchedMovieStore.kt`           | Zapisuje lokalną listę obejrzanych filmów w pliku JSON.                                                                           |
| `style.css`                      | Odpowiada za wygląd aplikacji: layout, karty filmów, formularze, przyciski i sekcje dostępności.                                  |

---

## Jak działa rekomendacja

1. Użytkownicy wypełniają formularz preferencji dla dwóch osób.
2. System identyfikuje wspólne gatunki lub, jeśli ich nie ma, szuka kompromisu między gatunkami obu osób.
3. `TmdbService` pobiera kandydatów z TMDB API.
4. Aplikacja odrzuca słabe jakościowo wyniki, np. filmy bez opisu, bez plakatu, z przyszłą datą premiery lub z małą liczbą głosów.
5. `MovieRecommendationService` liczy wynik dopasowania dla każdego kandydata.
6. Najlepsi kandydaci trafiają do Gemini, które wybiera 3 finalne filmy:

    * bezpieczny wybór,
    * najlepszy kompromis,
    * coś odważniejszego.
7. Dla każdego filmu aplikacja pobiera dostępność streamingową w Polsce.
8. Użytkownik może oznaczyć film jako obejrzany, a aplikacja zapisuje go w lokalnym pliku JSON i pomija w kolejnych rekomendacjach.

---

## Technologie

| Technologia           | Zastosowanie                                                           |
| --------------------- | ---------------------------------------------------------------------- |
| Kotlin                | Główny język aplikacji.                                                |
| Ktor                  | Backend webowy i server-side HTML.                                     |
| Gradle Kotlin DSL     | Budowanie projektu i zarządzanie zależnościami.                        |
| kotlinx.html          | Generowanie HTML-a po stronie serwera.                                 |
| kotlinx.serialization | Obsługa JSON-a.                                                        |
| Ktor Client           | Komunikacja z TMDB API i Gemini API.                                   |
| TMDB API              | Źródło danych filmowych i dostępności streamingowej.                   |
| Google Gemini API     | Warstwa LLM do wyboru finalnych rekomendacji i generowania uzasadnień. |
| JSON file store       | Lokalny zapis obejrzanych filmów bez bazy danych.                      |

---

## Wymagania

* JDK 17 lub nowszy
* IDE obsługujące Kotlin/Gradle
* Konto i token TMDB API
* Klucz Google Gemini API
* Dostęp do internetu podczas działania aplikacji

---

## Zmienne środowiskowe

Aplikacja wymaga ustawienia zmiennych środowiskowych w konfiguracji uruchamiania IntelliJ albo w systemie.

| Zmienna             | Opis                                                               |
| ------------------- | ------------------------------------------------------------------ |
| `TMDB_ACCESS_TOKEN` | Token Read Access Token z TMDB API.                                |
| `GEMINI_API_KEY`    | Klucz API do Google Gemini.                                        |
| `GEMINI_MODEL`      | Model Gemini używany do rekomendacji, np. `gemini-2.5-flash-lite`. |

Przykład:

```text
TMDB_ACCESS_TOKEN=your_tmdb_read_access_token
GEMINI_API_KEY=your_gemini_api_key
GEMINI_MODEL=gemini-2.5-flash-lite
```


---

## Szybki start

### 1. Klonowanie repozytorium

```bash
git clone https://github.com/TWOJ_LOGIN/MovieMatchAI.git
cd MovieMatchAI
```

### 2. Konfiguracja zmiennych środowiskowych

W IntelliJ:

```text
Run → Edit Configurations → MainKt.main() → Environment variables
```

Dodaj:

```text
TMDB_ACCESS_TOKEN=your_tmdb_read_access_token
GEMINI_API_KEY=your_gemini_api_key
GEMINI_MODEL=gemini-2.5-flash-lite
```

### 3. Uruchomienie aplikacji

Najprościej uruchomić projekt z IntelliJ przez konfigurację `MainKt.main()`.

Alternatywnie z terminala:

```bash
./gradlew run
```

Na Windowsie:

```bash
gradlew.bat run
```

### 4. Otwarcie aplikacji

Po uruchomieniu wejdź w przeglądarce na:

```text
http://localhost:8080
```

---

## Lokalna lista obejrzanych filmów

Aplikacja zapisuje filmy oznaczone jako obejrzane w lokalnym pliku:

```text
local-data/watched-movies.json
```

Przykład danych:

```json
[
  {
    "movieId": 9502,
    "title": "Kung Fu Panda",
    "markedAt": "2026-06-05T14:20:00Z"
  }
]
```

Folder `local-data/` jest dodany do `.gitignore`, ponieważ zawiera lokalne dane użytkownika i nie powinien trafiać do repozytorium.

---

## Struktura projektu

```text
src/main/kotlin/
├── Application.kt
├── main.kt
├── Routing.kt
├── TmdbService.kt
├── MovieRecommendationService.kt
├── GeminiRecommendationService.kt
├── WatchedMovieStore.kt
├── Serialization.kt
├── StatusPages.kt
└── HtmlDsl.kt

src/main/resources/
├── static/
│   ├── index.html
│   └── style.css
└── logback.xml

local-data/
└── watched-movies.json   # lokalnie, ignorowane przez Git
```

---

## Fallback bez Gemini

Aplikacja jest odporna na brak odpowiedzi z Gemini. Jeśli model nie odpowie, przekroczy limit czasu albo nie zostanie skonfigurowany klucz API, system nadal działa dzięki regułowemu scoringowi i fallbackowym uzasadnieniom.

Dzięki temu aplikacja może być stabilnie zaprezentowana nawet wtedy, gdy zewnętrzny model LLM chwilowo nie odpowiada.

---

## Ograniczenia

* Aplikacja nie posiada logowania użytkowników.
* Lista obejrzanych filmów jest lokalna i wspólna dla jednej instancji aplikacji.
* Informacje o dostępności streamingowej pochodzą z TMDB.
* Gemini wybiera finalne rekomendacje tylko z kandydatów wcześniej pobranych i przefiltrowanych przez aplikację.
* Projekt jest demonstracyjny i edukacyjny.

---

## Autor

Olaf Barański

---

## Podsumowanie

MovieMatch AI to hybrydowy agent rekomendacyjny dla par. System łączy dane z TMDB, deterministyczne filtry jakości, scoring dopasowania, lokalną pamięć obejrzanych filmów oraz model Gemini, który wybiera finalne rekomendacje i tworzy naturalne uzasadnienia. Dzięki temu projekt nie jest zwykłą wyszukiwarką filmów, tylko aplikacją agentową wykorzystującą zewnętrzne API, logikę rekomendacyjną i LLM.
