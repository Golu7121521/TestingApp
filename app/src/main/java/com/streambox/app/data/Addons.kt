package com.streambox.app.data

import com.streambox.app.core.AddonUrls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Request
import java.io.IOException

@Serializable
data class Manifest(
    val id: String = "",
    val name: String = "",
    val version: String = "",
    val description: String = "",
    val resources: List<JsonElement> = emptyList(),
    val types: List<String> = emptyList(),
    val idPrefixes: List<String>? = null
)

@Serializable
data class Addon(val url: String, val manifest: Manifest, val enabled: Boolean = true)

@Serializable
data class Subtitle(val url: String = "", val lang: String = "")

@Serializable
data class StreamDto(
    val url: String? = null,
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val subtitles: List<Subtitle> = emptyList()
)

@Serializable
data class StreamResponse(val streams: List<StreamDto> = emptyList())

data class StreamSource(
    val addonName: String,
    val label: String,
    val details: String,
    val url: String,
    val subtitles: List<Subtitle>
)

data class StreamResult(val sources: List<StreamSource>, val problems: List<String>)

/** The "stream" resource of an addon, as declared in its manifest. */
private data class StreamSupport(val types: List<String>, val idPrefixes: List<String>?)

private fun JsonElement?.stringList(): List<String>? =
    (this as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

private fun Manifest.streamSupport(): StreamSupport? {
    for (resource in resources) {
        if (resource is JsonPrimitive && resource.contentOrNull == "stream") {
            return StreamSupport(types, idPrefixes)
        }
        if (resource is JsonObject && (resource["name"] as? JsonPrimitive)?.contentOrNull == "stream") {
            return StreamSupport(resource["types"].stringList() ?: types, resource["idPrefixes"].stringList() ?: idPrefixes)
        }
    }
    return null
}

class AddonClient {

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        Network.plainClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Server returned HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            val source = body.source()
            if (source.request(MAX_BYTES + 1)) throw IOException("Response is too large")
            source.buffer.readUtf8()
        }
    }

    suspend fun fetchManifest(input: String): Addon {
        val url = AddonUrls.normalizeManifestUrl(input)
            ?: throw IllegalArgumentException("Enter an https:// address that ends in /manifest.json")
        val manifest = try {
            Network.json.decodeFromString(Manifest.serializer(), get(url))
        } catch (e: kotlinx.serialization.SerializationException) {
            throw IOException("That address did not return a valid addon manifest")
        }
        if (manifest.id.isBlank() || manifest.name.isBlank()) throw IOException("The manifest is missing an id or name")
        if (manifest.streamSupport() == null) throw IOException("This addon does not provide streams")
        return Addon(url, manifest)
    }

    /** Asks every enabled addon for streams. [ids] are tried in order, e.g. IMDb first, then TMDB. */
    suspend fun streams(addons: List<Addon>, type: String, ids: List<String>): StreamResult = coroutineScope {
        val answers = addons.filter { it.enabled }.map { addon ->
            async { query(addon, type, ids) }
        }.awaitAll()
        StreamResult(answers.flatMap { it.sources }.distinctBy { it.url }, answers.flatMap { it.problems })
    }

    private suspend fun query(addon: Addon, type: String, ids: List<String>): StreamResult {
        val name = addon.manifest.name
        val support = addon.manifest.streamSupport() ?: return StreamResult(emptyList(), emptyList())
        if (support.types.isNotEmpty() && type !in support.types) return StreamResult(emptyList(), emptyList())
        val id = ids.firstOrNull { candidate ->
            support.idPrefixes.isNullOrEmpty() || support.idPrefixes.any { candidate.startsWith(it) }
        } ?: return StreamResult(emptyList(), emptyList())

        return try {
            val text = get(AddonUrls.streamUrl(addon.url, type, id))
            val all = Network.json.decodeFromString(StreamResponse.serializer(), text).streams
            val playable = all.filter { it.url != null && AddonUrls.isPlayableUrl(it.url) }
            val skipped = all.size - playable.size
            StreamResult(
                sources = playable.map { dto ->
                    StreamSource(
                        addonName = name,
                        label = dto.name ?: dto.title ?: "Stream",
                        details = dto.description ?: dto.title.orEmpty(),
                        url = dto.url.orEmpty(),
                        subtitles = dto.subtitles.filter { AddonUrls.isPlayableUrl(it.url) }
                    )
                },
                problems = if (skipped > 0) listOf("$name: $skipped unsupported link(s) hidden") else emptyList()
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            StreamResult(emptyList(), listOf("$name: ${e.message ?: "request failed"}"))
        }
    }

    private companion object {
        const val MAX_BYTES = 2L * 1024 * 1024
    }
}
