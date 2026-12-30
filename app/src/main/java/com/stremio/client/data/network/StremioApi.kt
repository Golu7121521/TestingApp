package com.stremio.client.data.network

import com.stremio.client.data.model.AddonManifest
import com.stremio.client.data.model.CatalogResponse
import com.stremio.client.data.model.MetaResponse
import com.stremio.client.data.model.StreamResponse
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

interface StremioApi {
    @GET
    suspend fun getManifest(@Url url: String): AddonManifest

    @GET
    suspend fun getRawText(@Url url: String): ResponseBody

    @GET
    suspend fun getCatalog(@Url url: String): CatalogResponse

    @GET
    suspend fun getMeta(@Url url: String): MetaResponse

    @GET
    suspend fun getStreams(@Url url: String): StreamResponse
}
