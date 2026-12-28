package com.premiumott.app.addons.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class AddonManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val logo: String? = null,
    val background: String? = null,
    val types: List<String> = emptyList(),
    val catalogs: List<AddonCatalogDefinition> = emptyList(),
    val resources: List<AddonResourceDefinition> = emptyList(),
    val idPrefixes: List<String>? = null
) {
    fun supportsResource(
        resourceName: String,
        type: String? = null,
        itemId: String? = null
    ): Boolean {
        val matching = resources.filter { it.name.equals(resourceName, ignoreCase = true) }
        if (matching.isEmpty()) return false
        return matching.any { res ->
            val typeOk = type == null ||
                res.types.isNullOrEmpty() && (types.isEmpty() || types.any { it.equals(type, ignoreCase = true) }) ||
                res.types?.any { it.equals(type, ignoreCase = true) } == true

            val prefixes = res.idPrefixes ?: idPrefixes
            val idOk = itemId == null ||
                prefixes.isNullOrEmpty() ||
                prefixes.any { prefix -> itemId.startsWith(prefix) }

            typeOk && idOk
        }
    }

    fun resourceNames(): List<String> = resources.map { it.name }.distinct()
}

@Serializable(with = AddonResourceSerializer::class)
data class AddonResourceDefinition(
    val name: String,
    val types: List<String>? = null,
    val idPrefixes: List<String>? = null
)

object AddonResourceSerializer : KSerializer<AddonResourceDefinition> {
    override val descriptor: SerialDescriptor =
        buildClassSerialDescriptor("AddonResourceDefinition")

    override fun deserialize(decoder: Decoder): AddonResourceDefinition {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return AddonResourceDefinition(name = decoder.decodeString())
        val element = jsonDecoder.decodeJsonElement()
        return when (element) {
            is JsonPrimitive -> AddonResourceDefinition(name = element.content)
            is JsonObject -> {
                val name = element["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val types = element["types"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }
                val idPrefixes = element["idPrefixes"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }
                AddonResourceDefinition(name = name, types = types, idPrefixes = idPrefixes)
            }
            else -> AddonResourceDefinition(name = "")
        }
    }

    override fun serialize(encoder: Encoder, value: AddonResourceDefinition) {
        encoder.encodeString(value.name)
    }
}

@Serializable
data class AddonCatalogDefinition(
    val type: String,
    val id: String,
    val name: String? = null,
    val extra: List<CatalogExtraDefinition> = emptyList(),
    val genres: List<String>? = null
) {
    fun supportsSearch(): Boolean = extra.any { it.name.equals("search", ignoreCase = true) }
    fun supportsGenre(): Boolean =
        !genres.isNullOrEmpty() || extra.any { it.name.equals("genre", ignoreCase = true) }
    fun supportsSkip(): Boolean = extra.any { it.name.equals("skip", ignoreCase = true) }

    fun availableGenres(): List<String> {
        val fromExtra = extra.firstOrNull { it.name.equals("genre", ignoreCase = true) }?.options.orEmpty()
        return (fromExtra + genres.orEmpty()).distinct()
    }
}

@Serializable
data class CatalogExtraDefinition(
    val name: String,
    val isRequired: Boolean = false,
    val options: List<String>? = null,
    val optionsLimit: Int? = null
)

object StringOrListSerializer : KSerializer<List<String>> {
    private val delegate = ListSerializer(String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun deserialize(decoder: Decoder): List<String> {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return listOf(decoder.decodeString())
        val element = jsonDecoder.decodeJsonElement()
        return when (element) {
            is JsonArray -> element.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf { s -> s.isNotBlank() } }
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
            else -> emptyList()
        }
    }

    override fun serialize(encoder: Encoder, value: List<String>) {
        delegate.serialize(encoder, value)
    }
}
