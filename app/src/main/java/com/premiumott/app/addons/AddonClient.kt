package com.premiumott.app.addons

import com.premiumott.app.addons.model.AddonManifest
import com.premiumott.app.addons.model.CatalogResponseDto
import com.premiumott.app.addons.model.MetaDetailResponseDto
import com.premiumott.app.addons.model.StreamResponseDto
import com.premiumott.app.core.Constants
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

class AddonClient {

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val httpClient: HttpClient = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(Constants.CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                readTimeout(Constants.NETWORK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                writeTimeout(Constants.NETWORK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                followRedirects(true)
                followSslRedirects(true)
            }
        }
        install(ContentNegotiation) {
            json(json)
        }
        install(HttpTimeout) {
            requestTimeoutMillis = Constants.NETWORK_TIMEOUT_MS
            connectTimeoutMillis = Constants.CONNECT_TIMEOUT_MS
            socketTimeoutMillis = Constants.NETWORK_TIMEOUT_MS
        }
    }

    suspend fun fetchManifest(manifestUrl: String): AddonManifest {
        val response = httpClient.get(manifestUrl) {
            header(HttpHeaders.Accept, "application/json")
        }
        if (!response.status.isSuccess()) {
            throw IllegalStateException("HTTP ${response.status.value} while loading manifest")
        }
        val rawText = response.bodyAsText()
        val manifest = json.decodeFromString(AddonManifest.serializer(), rawText)
        require(manifest.id.isNotBlank() && manifest.name.isNotBlank()) {
            "Invalid addon manifest: missing id or name"
        }
        return manifest
    }

    suspend fun fetchCatalog(
        baseUrl: String,
        type: String,
        catalogId: String,
        search: String? = null,
        genre: String? = null,
        skip: Int? = null
    ): CatalogResponseDto {
        val extras = buildList {
            if (!search.isNullOrBlank()) add("search=${AddonUrlValidator.encodePathSegment(search)}")
            if (!genre.isNullOrBlank()) add("genre=${AddonUrlValidator.encodePathSegment(genre)}")
            if (skip != null && skip > 0) add("skip=$skip")
        }
        val encodedType = AddonUrlValidator.encodePathSegment(type)
        val encodedCatalogId = AddonUrlValidator.encodePathSegment(catalogId)
        val url = if (extras.isEmpty()) {
            "$baseUrl/catalog/$encodedType/$encodedCatalogId.json"
        } else {
            "$baseUrl/catalog/$encodedType/$encodedCatalogId/${extras.joinToString("&")}.json"
        }
        val response = httpClient.get(url) {
            header(HttpHeaders.Accept, "application/json")
        }
        if (!response.status.isSuccess()) {
            return CatalogResponseDto()
        }
        return json.decodeFromString(CatalogResponseDto.serializer(), response.bodyAsText())
    }

    suspend fun fetchMeta(
        baseUrl: String,
        type: String,
        id: String
    ): MetaDetailResponseDto {
        val encodedType = AddonUrlValidator.encodePathSegment(type)
        val encodedId = AddonUrlValidator.encodePathSegment(id)
        val url = "$baseUrl/meta/$encodedType/$encodedId.json"
        val response = httpClient.get(url) {
            header(HttpHeaders.Accept, "application/json")
        }
        if (!response.status.isSuccess()) {
            return MetaDetailResponseDto(meta = null)
        }
        return json.decodeFromString(MetaDetailResponseDto.serializer(), response.bodyAsText())
    }

    suspend fun fetchStreams(
        baseUrl: String,
        type: String,
        id: String
    ): StreamResponseDto {
        val encodedType = AddonUrlValidator.encodePathSegment(type)
        val encodedId = AddonUrlValidator.encodePathSegment(id)
        val url = "$baseUrl/stream/$encodedType/$encodedId.json"
        val response = httpClient.get(url) {
            header(HttpHeaders.Accept, "application/json")
        }
        if (!response.status.isSuccess()) {
            return StreamResponseDto()
        }
        return json.decodeFromString(StreamResponseDto.serializer(), response.bodyAsText())
    }
}
