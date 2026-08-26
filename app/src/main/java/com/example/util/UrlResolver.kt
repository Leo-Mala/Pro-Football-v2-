package com.example.util

import androidx.collection.LruCache
import java.net.URLDecoder

object UrlResolver {
    private val logoCache = LruCache<String, String>(256)

    fun resolveLogoUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null

        logoCache.get(url)?.let { return it }

        val resolved = try {
            val decoded = URLDecoder.decode(url, "UTF-8")
            if (decoded.startsWith("https://upload.wikimedia.org/wikipedia/") && decoded.endsWith(".svg")) {
                val lastSlash = decoded.lastIndexOf('/')
                if (lastSlash != -1) {
                    val fileName = decoded.substring(lastSlash + 1)
                    val basePath = decoded.substring(0, lastSlash)
                    val thumbPath = basePath
                        .replace("/wikipedia/commons", "/wikipedia/commons/thumb")
                        .replace("/wikipedia/en", "/wikipedia/en/thumb")
                    "$thumbPath/$fileName/240px-$fileName.png"
                } else decoded
            } else {
                decoded
            }
        } catch (e: Exception) {
            url
        }

        logoCache.put(url, resolved)
        return resolved
    }
}
