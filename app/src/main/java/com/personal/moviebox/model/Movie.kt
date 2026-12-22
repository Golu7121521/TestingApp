package com.personal.moviebox.model

import java.io.Serializable

data class Movie(
    val id: String,
    val title: String,
    val year: String,
    val genre: String,
    val rating: String,
    val duration: String,
    val description: String,
    val posterUrl: String,
    val downloadUrl: String
) : Serializable
