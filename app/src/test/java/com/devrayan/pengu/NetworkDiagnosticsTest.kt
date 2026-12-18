package com.devrayan.pengu

import com.devrayan.pengu.util.NetworkDiagnostics
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkDiagnosticsTest {

    @Test
    fun `errno 7 from yt-dlp is classified as retryable DNS failure`() {
        val raw =
            RuntimeException(
                "ERROR: [youtube] dQw4w9WgXcQ: Unable to download API page: <urlopen error [Errno 7] No address associated with hostname>"
            )
        val classified = NetworkDiagnostics.classifyError(raw)
        assertEquals(NetworkDiagnostics.ErrorCategory.DNS_FAILURE, classified.category)
        assertEquals(
            "DNS resolution failed: Check your internet or DNS settings.",
            classified.userMessage,
        )
        assertTrue(classified.isRetryable)
    }

    @Test
    fun `unknown host exception is classified as DNS failure`() {
        val classified =
            NetworkDiagnostics.classifyError(UnknownHostException("www.youtube.com"))
        assertEquals(NetworkDiagnostics.ErrorCategory.DNS_FAILURE, classified.category)
        assertTrue(classified.isRetryable)
    }

    @Test
    fun `offline network snapshot overrides error as no internet`() {
        val offlineSnapshot =
            NetworkDiagnostics.NetworkSnapshot(
                hasInternet = false,
                isValidated = false,
                isVpn = false,
                isWifi = false,
                isCellular = false,
                isPrivateDnsActive = false,
                privateDnsServer = null,
                hasIpv4Route = false,
                hasIpv6Route = false,
            )
        val classified =
            NetworkDiagnostics.classifyError(
                RuntimeException("[Errno 7] No address associated with hostname"),
                offlineSnapshot,
            )
        assertEquals(NetworkDiagnostics.ErrorCategory.NO_INTERNET, classified.category)
        assertEquals(
            "No internet connection: Reconnect and try again.",
            classified.userMessage,
        )
    }

    @Test
    fun `socket timeout is classified as timeout`() {
        val classified =
            NetworkDiagnostics.classifyError(SocketTimeoutException("connect timed out"))
        assertEquals(NetworkDiagnostics.ErrorCategory.TIMEOUT, classified.category)
        assertEquals("Connection timeout: The server did not respond.", classified.userMessage)
        assertTrue(classified.isRetryable)
    }

    @Test
    fun `youtube 5xx and webpage errors are classified as youtube unavailable`() {
        val classified =
            NetworkDiagnostics.classifyError(
                RuntimeException("ERROR: Unable to download webpage: HTTP Error 503: Service Unavailable")
            )
        assertEquals(NetworkDiagnostics.ErrorCategory.YOUTUBE_UNAVAILABLE, classified.category)
        assertEquals("YouTube temporarily unavailable: Try again later.", classified.userMessage)
        assertTrue(classified.isRetryable)
    }

    @Test
    fun `ssl error is classified as ssl error and not retried`() {
        val classified = NetworkDiagnostics.classifyError(SSLException("CERTIFICATE_VERIFY_FAILED"))
        assertEquals(NetworkDiagnostics.ErrorCategory.SSL_ERROR, classified.category)
        assertEquals(false, classified.isRetryable)
    }

    @Test
    fun `proxy sanitizer accepts valid proxy urls and rejects blank or malformed`() {
        assertEquals(
            "http://127.0.0.1:8080",
            NetworkDiagnostics.sanitizeProxyUrl("  http://127.0.0.1:8080  "),
        )
        assertEquals(
            "socks5://10.0.0.2:1080",
            NetworkDiagnostics.sanitizeProxyUrl("socks5://10.0.0.2:1080"),
        )
        assertNull(NetworkDiagnostics.sanitizeProxyUrl(""))
        assertNull(NetworkDiagnostics.sanitizeProxyUrl("   "))
        assertNull(NetworkDiagnostics.sanitizeProxyUrl("not a url"))
        assertNull(NetworkDiagnostics.sanitizeProxyUrl("ftp://invalid:21"))
    }

    @Test
    fun `exponential backoff with jitter stays bounded`() {
        for (attempt in 0..5) {
            val delay =
                NetworkDiagnostics.computeBackoffDelayMs(
                    attempt = attempt,
                    baseDelayMs = 800L,
                    maxDelayMs = 4500L,
                )
            assertTrue("Delay $delay out of bounds for attempt $attempt", delay in 200L..4500L)
        }
    }

    @Test
    fun `diagnostic summary redacts sensitive tokens`() {
        val classified =
            NetworkDiagnostics.classifyError(
                RuntimeException("ERROR: request failed token=secret_abc123&foo=bar")
            )
        assertTrue(!classified.diagnosticSummary.contains("secret_abc123"))
        assertTrue(classified.diagnosticSummary.contains("[REDACTED]"))
    }

    @Test
    fun `diagnostic summary redacts po_token and auth headers`() {
        val classified =
            NetworkDiagnostics.classifyError(
                RuntimeException("ERROR: po_token=web.gvs+xyz987 Authorization: Bearer abcdef")
            )
        assertTrue(!classified.diagnosticSummary.contains("xyz987"))
        assertTrue(!classified.diagnosticSummary.contains("abcdef"))
        assertTrue(classified.diagnosticSummary.contains("[REDACTED]"))
    }

    @Test
    fun `shared okHttp builder uses system dns and retry`() {
        val client = NetworkDiagnostics.createOkHttpClientBuilder().build()
        assertEquals(Dns.SYSTEM, client.dns)
        assertTrue(client.retryOnConnectionFailure)
    }
}
