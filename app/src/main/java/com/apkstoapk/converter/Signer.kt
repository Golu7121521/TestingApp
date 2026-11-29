package com.apkstoapk.converter

import android.content.Context
import com.android.apksig.ApkSigner
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate

object Signer {
    private const val ALIAS = "apkstoapk"
    private val PASS = "android".toCharArray()

    fun sign(ctx: Context, input: File, output: File) {
        val ks = KeyStore.getInstance("PKCS12")
        ctx.assets.open("testkey.p12").use { ks.load(it, PASS) }
        val key = ks.getKey(ALIAS, PASS) as PrivateKey
        val cert = ks.getCertificate(ALIAS) as X509Certificate
        val cfg = ApkSigner.SignerConfig.Builder("CERT", key, listOf(cert)).build()
        ApkSigner.Builder(listOf(cfg))
            .setInputApk(input)
            .setOutputApk(output)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
