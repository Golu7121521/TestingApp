package com.personal.moviebox.model

import java.io.Serializable

data class StreamSource(
    val name: String,
    val title: String,
    val url: String,
    val addonName: String,
    val headers: HashMap<String, String> = hashMapOf()
) : Serializable
