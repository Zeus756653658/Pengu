package com.devrayan.pengu.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import com.devrayan.pengu.BuildConfig
import com.devrayan.pengu.util.PreferenceUtil.getBoolean
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random
import okhttp3.Dns
import okhttp3.OkHttpClient

/**
 * Centralized Android-compatible network diagnostics, DNS resolution, bounded exponential backoff,
 * and user-friendly error classification for Pengu.
 */
object NetworkDiagnostics {
    private const val TAG = "NetworkDiagnostics"

    enum class ErrorCategory {
        NO_INTERNET,
        DNS_FAILURE,
        TIMEOUT,
        CHALLENGE_SOLVING_FAILED,
        FORMAT_UNAVAILABLE,
        EXTRACTION_ERROR,
        YOUTUBE_UNAVAILABLE,
        PROXY_ERROR,
        SSL_ERROR,
        UNKNOWN,
    }

    data class ClassifiedError(
        val category: ErrorCategory,
        val userMessage: String,
        val isRetryable: Boolean,
        val diagnosticSummary: String,
    )

    class PenguNetworkException(
        val category: ErrorCategory,
        override val message: String,
        cause: Throwable? = null,
    ) : IOException(message, cause)

    data class NetworkSnapshot(
        val hasInternet: Boolean,
        val isValidated: Boolean,
        val isVpn: Boolean,
        val isWifi: Boolean,
        val isCellular: Boolean,
        val isPrivateDnsActive: Boolean,
        val privateDnsServer: String?,
        val hasIpv4Route: Boolean,
        val hasIpv6Route: Boolean,
    )

    fun captureNetworkSnapshot(context: Context): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkSnapshot(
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

        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val isPrivateDnsActive =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                linkProps?.isPrivateDnsActive == true
            } else {
                false
            }
        val privateDnsServer =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                linkProps?.privateDnsServerName
            } else {
                null
            }

        val linkAddresses = linkProps?.linkAddresses.orEmpty()
        val hasIpv4 = linkAddresses.any { it.address is Inet4Address }
        val hasIpv6 = linkAddresses.any { it.address !is Inet4Address }

        return NetworkSnapshot(
            hasInternet = hasInternet,
            isValidated = isValidated,
            isVpn = isVpn,
            isWifi = isWifi,
            isCellular = isCellular,
            isPrivateDnsActive = isPrivateDnsActive,
            privateDnsServer = privateDnsServer,
            hasIpv4Route = hasIpv4,
            hasIpv6Route = hasIpv6,
        )
    }

    /**
     * Pre-resolves [host] using Android's system DNS resolver (respecting Private DNS and VPN).
     * Never hardcodes external DNS servers.
     */
    fun canResolveHost(host: String): Boolean =
        try {
            InetAddress.getAllByName(host).isNotEmpty()
        } catch (_: Throwable) {
            false
        }

    fun sanitizeProxyUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if (scheme in setOf("http", "https", "socks4", "socks5", "socks5h") && !uri.host.isNullOrBlank()) {
                trimmed
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun extractHostFromUrl(url: String): String? =
        try {
            URI(url.trim()).host?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }

    fun isDebugLoggingEnabled(): Boolean =
        BuildConfig.DEBUG || runCatching { DEBUG.getBoolean() }.getOrDefault(false)

    fun logDiagnostic(message: String, throwable: Throwable? = null) {
        if (!isDebugLoggingEnabled()) return
        if (throwable != null) {
            Log.d(TAG, message, throwable)
        } else {
            Log.d(TAG, message)
        }
    }

    /**
     * Classifies raw yt-dlp, Python, OkHttp, and Android networking exceptions into clean,
     * user-friendly messages without exposing internal stack traces to normal users.
     */
    fun classifyError(throwable: Throwable, snapshot: NetworkSnapshot? = null): ClassifiedError {
        if (throwable is PenguNetworkException) {
            return ClassifiedError(
                category = throwable.category,
                userMessage = throwable.message,
                isRetryable = throwable.category != ErrorCategory.NO_INTERNET,
                diagnosticSummary = "${throwable.category}: ${throwable.cause?.message ?: throwable.message}",
            )
        }

        val raw = buildString {
            var cur: Throwable? = throwable
            var depth = 0
            while (cur != null && depth < 5) {
                cur.message?.let { append(it).append('\n') }
                cur = cur.cause
                depth++
            }
        }
        val lower = raw.lowercase()

        if (snapshot != null && !snapshot.hasInternet) {
            return ClassifiedError(
                category = ErrorCategory.NO_INTERNET,
                userMessage = "No internet connection: Reconnect and try again.",
                isRetryable = true,
                diagnosticSummary = "Offline (hasInternet=false)",
            )
        }

        if (
            throwable is UnknownHostException ||
                lower.contains("errno 7") ||
                lower.contains("no address associated with hostname") ||
                lower.contains("temporary failure in name resolution") ||
                lower.contains("name or service not known") ||
                lower.contains("failed to resolve") ||
                lower.contains("nodename nor servname provided") ||
                lower.contains("getaddrinfo failed") ||
                lower.contains("unable to resolve host")
        ) {
            return ClassifiedError(
                category = ErrorCategory.DNS_FAILURE,
                userMessage = "DNS resolution failed: Check your internet or DNS settings.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            lower.contains("network is unreachable") ||
                lower.contains("no route to host") ||
                lower.contains("enetunreach") ||
                lower.contains("ehostunreach") ||
                lower.contains("software caused connection abort") ||
                lower.contains("connection reset by peer")
        ) {
            return ClassifiedError(
                category = ErrorCategory.NO_INTERNET,
                userMessage = "No internet connection: Reconnect and try again.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            throwable is SocketTimeoutException ||
                lower.contains("timed out") ||
                lower.contains("timeout") ||
                lower.contains("read operation timed out")
        ) {
            return ClassifiedError(
                category = ErrorCategory.TIMEOUT,
                userMessage = "Connection timeout: The server did not respond.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            YoutubeExtractorHelper.isPermanentVideoError(throwable)
        ) {
            return ClassifiedError(
                category = ErrorCategory.YOUTUBE_UNAVAILABLE,
                userMessage = "This video is private, restricted, or unavailable.",
                isRetryable = false,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            YoutubeExtractorHelper.isHttp403Failure(throwable) ||
                YoutubeExtractorHelper.requiresPoToken(throwable) ||
                YoutubeExtractorHelper.isSabrMissingUrl(throwable)
        ) {
            val message =
                when {
                    YoutubeExtractorHelper.requiresPoToken(throwable) ->
                        "YouTube required a PO Token for this client. Retrying with another client or updating yt-dlp may help."
                    YoutubeExtractorHelper.isSabrMissingUrl(throwable) ->
                        "YouTube did not provide a usable download URL for this client (SABR). Retrying or updating yt-dlp may help."
                    else ->
                        "YouTube denied access to the media stream (HTTP 403). Please retry or update yt-dlp."
                }
            return ClassifiedError(
                category = ErrorCategory.FORMAT_UNAVAILABLE,
                userMessage = message,
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            lower.contains("signature solving failed") ||
                lower.contains("n challenge solving failed") ||
                lower.contains("js runtime") ||
                lower.contains("ejs")
        ) {
            return ClassifiedError(
                category = ErrorCategory.CHALLENGE_SOLVING_FAILED,
                userMessage = "YouTube challenge solving failed. Please retry or update yt-dlp.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            lower.contains("only images are available") ||
                lower.contains("requested format is not available") ||
                lower.contains("missing urls") ||
                lower.contains("web_embedded") ||
                lower.contains("no valid audio file")
        ) {
            return ClassifiedError(
                category = ErrorCategory.FORMAT_UNAVAILABLE,
                userMessage = "Requested audio/video format is unavailable for this link. Try another quality or retry.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (lower.contains("proxy") || lower.contains("socks")) {
            return ClassifiedError(
                category = ErrorCategory.PROXY_ERROR,
                userMessage = "Proxy connection failed: Check your proxy settings.",
                isRetryable = false,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            throwable is SSLException ||
                lower.contains("ssl") ||
                lower.contains("certificate_verify_failed") ||
                lower.contains("tls")
        ) {
            return ClassifiedError(
                category = ErrorCategory.SSL_ERROR,
                userMessage = "Secure connection failed: Check your network or device time.",
                isRetryable = false,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        if (
            lower.contains("http error 5") ||
                lower.contains("http error 429") ||
                lower.contains("too many requests") ||
                lower.contains("service unavailable") ||
                lower.contains("unable to download api page") ||
                lower.contains("unable to download webpage")
        ) {
            return ClassifiedError(
                category = ErrorCategory.YOUTUBE_UNAVAILABLE,
                userMessage = "YouTube temporarily unavailable: Try again later.",
                isRetryable = true,
                diagnosticSummary = sanitizeDiagnosticLine(raw),
            )
        }

        val cleanFallback = sanitizeDiagnosticLine(raw).ifBlank { "Something went wrong. Please try again." }
        return ClassifiedError(
            category = ErrorCategory.UNKNOWN,
            userMessage = cleanFallback,
            isRetryable = false,
            diagnosticSummary = cleanFallback,
        )
    }

    private fun sanitizeDiagnosticLine(raw: String): String {
        val lines =
            raw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .filterNot { it.startsWith("Traceback ") || it.startsWith("File \"") }
                .toList()
        val errorLine = lines.lastOrNull { it.startsWith("ERROR:") } ?: lines.lastOrNull().orEmpty()
        return errorLine
            .removePrefix("ERROR:")
            .trim()
            .replace(
                Regex("(cookies?|authorization|access_token|id_token|refresh_token|po_token|pot_token|token|sig|signature)=[^\\s&;]+", RegexOption.IGNORE_CASE),
                "$1=[REDACTED]",
            )
            .replace(
                Regex("(cookie|authorization|x-goog-visitor-id)\\s*:\\s*[^\\r\\n]+", RegexOption.IGNORE_CASE),
                "$1: [REDACTED]",
            )
            .take(220)
    }

    /**
     * Bounded exponential backoff with jitter for transient DNS and network failures.
     */
    fun computeBackoffDelayMs(
        attempt: Int,
        baseDelayMs: Long = 800L,
        maxDelayMs: Long = 4500L,
        jitterRatio: Double = 0.25,
    ): Long {
        val exp = min(maxDelayMs.toDouble(), baseDelayMs * 2.0.pow(attempt.toDouble()))
        val jitterRange = exp * jitterRatio
        val jitter = Random.nextDouble(-jitterRange, jitterRange)
        return (exp + jitter).toLong().coerceIn(200L, maxDelayMs)
    }

    /**
     * Executes [block] with pre-flight connectivity validation, bounded exponential backoff with
     * jitter for transient DNS/network errors, and automatic IPv4 fallback (`forceIpv4Fallback = true`)
     * when DNS resolution fails on dual-stack/IPv6 networks.
     */
    fun <T> executeWithNetworkRetry(
        context: Context,
        targetUrl: String,
        initialForceIpv4: Boolean,
        maxAttempts: Int = 3,
        block: (forceIpv4Fallback: Boolean) -> Result<T>,
    ): Result<T> {
        val snapshot = captureNetworkSnapshot(context)
        if (!snapshot.hasInternet) {
            logDiagnostic("Blocked request offline: url=$targetUrl snapshot=$snapshot")
            return Result.failure(
                PenguNetworkException(
                    category = ErrorCategory.NO_INTERNET,
                    message = "No internet connection: Reconnect and try again.",
                )
            )
        }

        val host = extractHostFromUrl(targetUrl)
        if (host != null && !canResolveHost(host)) {
            logDiagnostic("Pre-flight DNS check failed for host=$host (privateDns=${snapshot.isPrivateDnsActive})")
        }

        var useIpv4Fallback = initialForceIpv4
        var lastFailure: Throwable? = null

        for (attempt in 0 until maxAttempts) {
            val result = block(useIpv4Fallback)
            if (result.isSuccess) {
                return result
            }

            val failure = result.exceptionOrNull() ?: break
            if (failure is CancellationException || failure.javaClass.name.contains("CanceledException")) {
                return Result.failure(failure)
            }

            lastFailure = failure
            val latestSnapshot = captureNetworkSnapshot(context)
            val classified = classifyError(failure, latestSnapshot)
            logDiagnostic(
                "Attempt ${attempt + 1}/$maxAttempts failed: category=${classified.category}, " +
                    "ipv4=$useIpv4Fallback, wifi=${latestSnapshot.isWifi}, cell=${latestSnapshot.isCellular}, " +
                    "vpn=${latestSnapshot.isVpn}, privateDns=${latestSnapshot.isPrivateDnsActive}",
                failure,
            )

            if (!classified.isRetryable || attempt == maxAttempts - 1) {
                return Result.failure(failure)
            }

            if (classified.category == ErrorCategory.DNS_FAILURE && !useIpv4Fallback) {
                useIpv4Fallback = true
                logDiagnostic("Enabling IPv4 (-4) fallback for next retry after DNS failure")
            }

            val delayMs = computeBackoffDelayMs(attempt)
            try {
                Thread.sleep(delayMs)
            } catch (ie: InterruptedException) {
                Thread.currentThread().interrupt()
                return Result.failure(failure)
            }
        }

        return Result.failure(
            lastFailure ?: PenguNetworkException(ErrorCategory.UNKNOWN, "Request failed")
        )
    }

    /**
     * Creates a standard Android-compatible [OkHttpClient.Builder] using [Dns.SYSTEM] and
     * connection retry enabled.
     */
    fun createOkHttpClientBuilder(
        connectTimeoutSeconds: Long = 15,
        readTimeoutSeconds: Long = 60,
    ): OkHttpClient.Builder =
        OkHttpClient.Builder()
            .dns(Dns.SYSTEM)
            .retryOnConnectionFailure(true)
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
}
