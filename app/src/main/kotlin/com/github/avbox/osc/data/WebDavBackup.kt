package com.github.avbox.osc.data

import com.github.avbox.osc.util.KV
import com.github.avbox.osc.util.KVKeys
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

object WebDavBackup {

    private const val FOLDER = "Vplay"
    private const val FILE_NAME = "Vplay-backup.zip"

    data class Account(val url: String, val user: String, val password: String)

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    fun savedAccount(): Account = Account(
        KV.get(KVKeys.WEBDAV_URL, ""),
        KV.get(KVKeys.WEBDAV_USER, ""),
        KV.get(KVKeys.WEBDAV_PASSWORD, ""),
    )

    fun saveAccount(account: Account) {
        KV.put(KVKeys.WEBDAV_URL, account.url)
        KV.put(KVKeys.WEBDAV_USER, account.user)
        KV.put(KVKeys.WEBDAV_PASSWORD, account.password)
    }

    fun upload(account: Account, file: File) {
        val folder = folderUrl(account)
        client.newCall(request(account, folder).method("MKCOL", null).build()).execute().use {
            if (!it.isSuccessful && it.code != 405) throw IOException("HTTP ${it.code}")
        }
        val body = file.asRequestBody("application/zip".toMediaType())
        client.newCall(request(account, fileUrl(folder)).put(body).build()).execute().use {
            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
        }
    }

    fun download(account: Account, target: File) {
        client.newCall(request(account, fileUrl(folderUrl(account))).get().build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            target.outputStream().use { response.body.byteStream().copyTo(it) }
        }
    }

    private fun folderUrl(account: Account): HttpUrl {
        val base = account.url.toHttpUrlOrNull()
        if (base == null || !base.isHttps) throw IOException("https://")
        return base.newBuilder().apply {
            if (base.pathSegments.last().isEmpty()) removePathSegment(base.pathSize - 1)
        }.addPathSegment(FOLDER).addPathSegment("").build()
    }

    private fun fileUrl(folder: HttpUrl): HttpUrl =
        folder.newBuilder().removePathSegment(folder.pathSize - 1).addPathSegment(FILE_NAME).build()

    private fun request(account: Account, url: HttpUrl): Request.Builder =
        Request.Builder().url(url).header("Authorization", Credentials.basic(account.user, account.password, Charsets.UTF_8))
}
