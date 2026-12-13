package com.vanta.live.streaming

/**
 * A parsed RTMP/RTMPS endpoint.
 */
data class RtmpEndpoint(
    val protocol: StreamingProtocol,
    val host: String,
    val port: Int,
    val app: String,
    val streamKey: String,
) {
    /** `rtmp(s)://host[:port]/app` — the `tcUrl` sent in the connect command. */
    fun tcUrl(): String {
        val scheme = if (protocol == StreamingProtocol.RTMPS) "rtmps" else "rtmp"
        val defaultPort = if (protocol == StreamingProtocol.RTMPS) 443 else 1935
        val portPart = if (port == defaultPort) "" else ":$port"
        return "$scheme://$host$portPart/$app"
    }
}

/**
 * Parses the subset of URLs used for RTMP ingest.
 *
 * The stream key is treated as opaque bytes: platforms are allowed to include
 * `?`, `&` and `=` in a key, so we never split on `URI.query`. Only the first
 * path segment is the application name; everything after it (including an
 * original query string) is the key.
 */
object RtmpUrlParser {

    fun parse(url: String): RtmpEndpoint? {
        val trimmed = url.trim()
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = trimmed.substring(0, schemeEnd).lowercase()
        val protocol = when (scheme) {
            "rtmp" -> StreamingProtocol.RTMP
            "rtmps" -> StreamingProtocol.RTMPS
            else -> return null
        }

        val rest = trimmed.substring(schemeEnd + 3)
        if (rest.isEmpty()) return null
        val pathStart = rest.indexOf('/')
        val authority = if (pathStart < 0) rest else rest.substring(0, pathStart)
        val pathAndQuery = if (pathStart < 0) "" else rest.substring(pathStart + 1)
        if (authority.isBlank()) return null

        var host = authority
        var port = if (protocol == StreamingProtocol.RTMPS) 443 else 1935
        if (authority.startsWith("[")) {
            // IPv6 literal: [::1]:1935
            val close = authority.indexOf(']')
            if (close < 0) return null
            host = authority.substring(1, close)
            val remainder = authority.substring(close + 1)
            if (remainder.startsWith(":")) {
                port = remainder.substring(1).toIntOrNull() ?: return null
            } else if (remainder.isNotEmpty()) {
                return null
            }
        } else {
            val colon = authority.lastIndexOf(':')
            if (colon > 0) {
                val candidate = authority.substring(colon + 1)
                val parsedPort = candidate.toIntOrNull()
                if (parsedPort != null) {
                    host = authority.substring(0, colon)
                    port = parsedPort
                }
            }
        }
        if (host.isBlank() || port !in 1..65535) return null

        // Split on the first '/' only: the rest of the path is the stream key.
        val slash = pathAndQuery.indexOf('/')
        val app: String
        val keyPart: String
        if (slash < 0) {
            app = pathAndQuery
            keyPart = ""
        } else {
            app = pathAndQuery.substring(0, slash)
            keyPart = pathAndQuery.substring(slash + 1)
        }
        if (app.isBlank() || keyPart.isBlank()) return null

        return RtmpEndpoint(
            protocol = protocol,
            host = host,
            port = port,
            app = app,
            streamKey = keyPart,
        )
    }
}
