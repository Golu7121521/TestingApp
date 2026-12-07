package com.localhost.server

import org.json.JSONArray
import org.json.JSONObject

class HttpResponse(val status: Int, val contentType: String, val body: ByteArray)

fun jsonResponse(status: Int, body: Any): HttpResponse =
    HttpResponse(status, "application/json; charset=utf-8", body.toString().toByteArray(Charsets.UTF_8))

fun jsonArray(items: List<Any>): JSONArray {
    val arr = JSONArray()
    items.forEach { arr.put(it) }
    return arr
}

fun orNull(value: Any?): Any = value ?: JSONObject.NULL
