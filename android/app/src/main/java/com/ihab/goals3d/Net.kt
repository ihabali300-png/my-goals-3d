package com.ihab.goals3d

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val API_DEFAULT = "https://script.google.com/macros/s/AKfycbwe_hqKxAbH_MB7Cy8s8ajBOYU-FsXZM8eoFB6etJth0bsUb--BcocJzWnaPxjjF1_bog/exec"
const val TOKEN = "goals3d-ihab"
const val REPO = "ihabali300-png/my-goals-3d"

class SheetException(msg: String) : Exception(msg)

data class Release(val run: Int, val name: String, val notes: String, val apkUrl: String, val pageUrl: String)

object Net {
    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000
        readTimeout = 30000
        instanceFollowRedirects = true
    }

    /** POST to the Apps Script web app. It answers with a 302 to googleusercontent, which we GET. */
    suspend fun sheet(api: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        body.put("token", TOKEN)
        val c = open(api)
        c.instanceFollowRedirects = false
        c.readTimeout = 60000
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        var code = c.responseCode
        var conn = c
        var hops = 0
        while (code in 300..399 && hops < 5) {
            val loc = conn.getHeaderField("Location") ?: break
            conn.disconnect()
            conn = open(loc)
            conn.instanceFollowRedirects = false
            conn.readTimeout = 60000
            code = conn.responseCode
            hops++
        }
        val text = try {
            (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        } finally { conn.disconnect() }
        val j = try { JSONObject(text) } catch (e: Exception) {
            throw SheetException(if (text.contains("<html", true)) "الشيت محتاج يتنشر لـ Anyone (كود $code)" else "رد غريب من الشيت (كود $code)")
        }
        if (!j.optBoolean("ok")) {
            val err = j.optString("error", "خطأ")
            if (err.contains("unknown action")) throw SheetException("كود الشيت لسه قديم — حدّثه وانشره إصدار جديد")
            if (err == "token") throw SheetException("الرمز السري مش مطابق")
            throw SheetException(err)
        }
        j
    }

    suspend fun latestRelease(): Release? = withContext(Dispatchers.IO) {
        try {
            val c = open("https://api.github.com/repos/$REPO/releases/latest")
            c.setRequestProperty("Accept", "application/vnd.github+json")
            if (c.responseCode != 200) return@withContext null
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            c.disconnect()
            val run = j.optString("tag_name").removePrefix("v").toIntOrNull() ?: return@withContext null
            val assets = j.optJSONArray("assets")
            var apk = ""
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) apk = a.optString("browser_download_url")
            }
            Release(run, j.optString("name"), j.optString("body"), apk, j.optString("html_url"))
        } catch (e: Exception) {
            null
        }
    }
}
