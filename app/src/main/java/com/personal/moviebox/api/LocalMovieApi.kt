package com.personal.moviebox.api

import com.personal.moviebox.model.Movie

/**
 * In-App Local Movie API.
 * Works completely without any external API key or paid server.
 * Includes free, legal, open-source movies with direct MP4 download URLs.
 */
object LocalMovieApi {

    private val movies = listOf(
        Movie(
            id = "mov_001",
            title = "Big Buck Bunny",
            year = "2008",
            genre = "Animation, Comedy",
            rating = "8.2",
            duration = "10 min",
            description = "A giant, lovable rabbit named Big Buck Bunny decides to get even with three mischievous rodents who bully the forest creatures.",
            posterUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c5/Big_buck_bunny_poster_big.jpg/440px-Big_buck_bunny_poster_big.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
        ),
        Movie(
            id = "mov_002",
            title = "Sintel",
            year = "2010",
            genre = "Animation, Fantasy",
            rating = "8.5",
            duration = "15 min",
            description = "A lonely young woman named Sintel searches the world for a baby dragon she once rescued and befriended.",
            posterUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/8f/Sintel_poster.jpg/440px-Sintel_poster.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4"
        ),
        Movie(
            id = "mov_003",
            title = "Tears of Steel",
            year = "2012",
            genre = "Sci-Fi, Action",
            rating = "7.8",
            duration = "12 min",
            description = "In a dystopian future Amsterdam, a group of warriors and scientists gather to stage a crucial event from the past to save the world from destructive robots.",
            posterUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/7/70/Tears_of_Steel_poster.jpg/440px-Tears_of_Steel_poster.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4"
        ),
        Movie(
            id = "mov_004",
            title = "Elephants Dream",
            year = "2006",
            genre = "Animation, Sci-Fi",
            rating = "7.4",
            duration = "11 min",
            description = "Two strange characters, Proog and Emo, explore a surreal, infinite mechanical world where nothing is quite what it seems.",
            posterUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e8/Elephants_Dream_s5_both.jpg/440px-Elephants_Dream_s5_both.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
        ),
        Movie(
            id = "mov_005",
            title = "For Bigger Blazes",
            year = "2014",
            genre = "Action, Short",
            rating = "7.1",
            duration = "1 min",
            description = "An action-packed high-definition showcase clip demonstrating crisp visuals and fast-paced cinematography.",
            posterUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
        ),
        Movie(
            id = "mov_006",
            title = "Subaru Outback Adventure",
            year = "2015",
            genre = "Adventure, Documentary",
            rating = "7.3",
            duration = "10 min",
            description = "A scenic road-trip documentary exploring rugged terrains and open highways.",
            posterUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/SubaruOutbackOnStreetAndDirt.jpg",
            downloadUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4"
        )
    )

    fun getAllMovies(): List<Movie> = movies

    fun getMovieById(id: String): Movie? = movies.find { it.id == id }

    fun searchMovies(query: String): List<Movie> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return movies
        return movies.filter {
            it.title.lowercase().contains(clean) ||
            it.genre.lowercase().contains(clean) ||
            it.year.contains(clean)
        }
    }
}
