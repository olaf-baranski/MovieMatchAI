package com.olaf

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.Instant

@Serializable
data class WatchedMovieRecord(
    val movieId: Int,
    val title: String,
    val markedAt: String
)

class WatchedMovieStore(
    private val filePath: Path = Paths.get(
        System.getProperty("user.dir"),
        "local-data",
        "watched-movies.json"
    )
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    @Synchronized
    fun readAll(): List<WatchedMovieRecord> {
        if (!Files.exists(filePath)) {
            return emptyList()
        }

        val content = Files.readString(filePath)

        if (content.isBlank()) {
            return emptyList()
        }

        return try {
            json.decodeFromString(content)
        } catch (exception: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun watchedMovieIds(): Set<Int> {
        return readAll()
            .map { it.movieId }
            .toSet()
    }

    @Synchronized
    fun markAsWatched(movieId: Int, title: String) {
        val currentRecords = readAll()
            .filterNot { it.movieId == movieId }

        val updatedRecords = currentRecords + WatchedMovieRecord(
            movieId = movieId,
            title = title,
            markedAt = Instant.now().toString()
        )

        Files.createDirectories(filePath.parent)
        Files.writeString(filePath, json.encodeToString(updatedRecords))
    }
}