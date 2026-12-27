package com.example.data.ai

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class HttpTransportResponse(
    val statusCode: Int,
    val body: String
)

/**
 * Minimal HTTPS transport abstraction enabling deterministic unit tests without real network calls.
 */
interface OpenRouterTransport {
    fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String? = null,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 30_000
    ): HttpTransportResponse
}

/**
 * Default HTTPS transport using [HttpURLConnection].
 * Enforces HTTPS scheme, never logs headers or payloads, and cleanly disconnects resources.
 */
class HttpUrlConnectionTransport : OpenRouterTransport {
    override fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: String?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): HttpTransportResponse {
        val parsed = URL(url)
        require(parsed.protocol.equals("https", ignoreCase = true)) {
            "Only HTTPS endpoints are permitted for OpenRouter requests."
        }
        var connection: HttpURLConnection? = null
        return try {
            connection = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = false
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) {
                    doOutput = true
                }
            }
            if (body != null) {
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()
            HttpTransportResponse(statusCode = status, body = bodyText)
        } finally {
            connection?.disconnect()
        }
    }
}
