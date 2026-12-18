package com.devrayan.pengu.util

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabase.OPEN_READONLY
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import androidx.annotation.CheckResult
import com.devrayan.pengu.App
import com.devrayan.pengu.App.Companion.audioDownloadDir
import com.devrayan.pengu.App.Companion.context
import com.devrayan.pengu.App.Companion.videoDownloadDir
import com.devrayan.pengu.Downloader
import com.devrayan.pengu.Downloader.onProcessEnded
import com.devrayan.pengu.Downloader.onProcessStarted
import com.devrayan.pengu.Downloader.onTaskEnded
import com.devrayan.pengu.Downloader.onTaskError
import com.devrayan.pengu.Downloader.onTaskStarted
import com.devrayan.pengu.Downloader.toNotificationId
import com.devrayan.pengu.R
import com.devrayan.pengu.database.objects.CommandTemplate
import com.devrayan.pengu.database.objects.DownloadedVideoInfo
import com.devrayan.pengu.ui.page.settings.network.Cookie
import com.devrayan.pengu.util.FileUtil.getArchiveFile
import com.devrayan.pengu.util.FileUtil.getConfigFile
import com.devrayan.pengu.util.FileUtil.getCookiesFile
import com.devrayan.pengu.util.FileUtil.getExternalTempDir
import com.devrayan.pengu.util.FileUtil.getFileName
import com.devrayan.pengu.util.FileUtil.getSdcardTempDir
import com.devrayan.pengu.util.FileUtil.moveFilesToSdcard
import com.devrayan.pengu.util.PreferenceUtil.COOKIE_HEADER
import com.devrayan.pengu.util.PreferenceUtil.getBoolean
import com.devrayan.pengu.util.PreferenceUtil.getInt
import com.devrayan.pengu.util.PreferenceUtil.getString
import com.devrayan.pengu.util.PreferenceUtil.updateBoolean
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

object DownloadUtil {

    object CookieScheme {
        const val NAME = "name"
        const val VALUE = "value"
        const val SECURE = "is_secure"
        const val EXPIRY = "expires_utc"
        const val HOST = "host_key"
        const val PATH = "path"
    }

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    private const val TAG = "DownloadUtil"

    const val BASENAME = "%(title).200B"

    const val EXTENSION = ".%(ext)s"

    private const val ID = "[%(id)s]"

    private const val CLIP_TIMESTAMP = "%(section_start)d-%(section_end)d"

    const val OUTPUT_TEMPLATE_DEFAULT = BASENAME + EXTENSION

    const val OUTPUT_TEMPLATE_ID = "$BASENAME $ID$EXTENSION"

    private const val OUTPUT_TEMPLATE_CLIPS = "$BASENAME [$CLIP_TIMESTAMP]$EXTENSION"

    private const val OUTPUT_TEMPLATE_CHAPTERS =
        "chapter:$BASENAME/%(section_number)d - %(section_title).200B$EXTENSION"

    private const val OUTPUT_TEMPLATE_SPLIT = "$BASENAME/$OUTPUT_TEMPLATE_DEFAULT"

    private const val PLAYLIST_TITLE_SUBDIRECTORY_PREFIX = "%(playlist)s/"

    private const val CROP_ARTWORK_COMMAND =
        """--ppa "ffmpeg: -c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\"""""

    @CheckResult
    fun getPlaylistOrVideoInfo(
        playlistURL: String,
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ): Result<YoutubeDLInfo> =
        NetworkDiagnostics.executeWithNetworkRetry(
            context = context,
            targetUrl = playlistURL,
            initialForceIpv4 = downloadPreferences.forceIpv4,
        ) { forceIpv4Fallback ->
            YoutubeDL.runCatching {
                ToastUtil.makeToastSuspend(context.getString(R.string.fetching_playlist_info))
                val request = CommandSecurityUtil.safeYoutubeDLRequest(playlistURL)
                with(request) {
                    addOption("--flat-playlist")
                    addOption("--dump-single-json")
                    addOption("-o", BASENAME)
                    addOption("-R", "3")
                    addOption("--socket-timeout", "15")
                    downloadPreferences.run {
                        if (extractAudio) {
                            addOption("-x")
                        }
                        applyFormatSorter(this, toFormatSorter())
                        applyNetworkOptions(this, forceIpv4Fallback)
                        if (cookies) {
                            enableCookies(userAgentString)
                        }
                        if (restrictFilenames) {
                            addOption("--restrict-filenames")
                        }
                    }
                }
                execute(request, playlistURL).out.run {
                    val playlistInfo = jsonFormat.decodeFromString<PlaylistResult>(this)
                    if (playlistInfo.type != "playlist") {
                        jsonFormat.decodeFromString<VideoInfo>(this)
                    } else playlistInfo
                }
            }
        }

    private fun YoutubeDLRequest.applyYoutubeExtractorAndRuntime(
        url: String,
        playerClientProfile: String?,
        skipTranslatedSubs: Boolean,
        jsRuntime: YoutubeExtractorHelper.JsRuntimeInfo?,
        poTokenConfig: YoutubeExtractorHelper.PoTokenConfig = YoutubeExtractorHelper.PoTokenConfig(),
    ): YoutubeDLRequest =
        apply {
            addOption("--no-cache-dir")
            if (jsRuntime != null) {
                addOption("--js-runtimes", "${jsRuntime.name}:${jsRuntime.executablePath}")
            }
            if (YoutubeExtractorHelper.isYouTubeUrl(url)) {
                YoutubeExtractorHelper.buildYoutubeExtractorArgs(
                    playerClients = playerClientProfile,
                    skipTranslatedSubs = skipTranslatedSubs,
                    poTokenConfig = poTokenConfig,
                )?.let { addOption("--extractor-args", it) }
            } else if (skipTranslatedSubs) {
                addOption("--extractor-args", "youtube:skip=translated_subs")
            }
        }

    @CheckResult
    private fun getVideoInfo(
        request: YoutubeDLRequest,
        taskKey: String? = null,
    ): Result<VideoInfo> =
        request.runCatching {
            App.ensureYtDlpReady(context)
            val response: YoutubeDLResponse =
                YoutubeDL.getInstance().execute(request, taskKey, null)
            jsonFormat.decodeFromString(response.out)
        }

    @CheckResult
    fun fetchVideoInfoFromUrl(
        url: String,
        playlistIndex: Int? = null,
        taskKey: String? = null,
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ): Result<VideoInfo> =
        NetworkDiagnostics.executeWithNetworkRetry(
            context = context,
            targetUrl = url,
            initialForceIpv4 = preferences.forceIpv4,
        ) { forceIpv4Fallback ->
            App.ensureYtDlpReady(context)
            val jsRuntime =
                YoutubeExtractorHelper.detectAvailableJsRuntime(context.applicationInfo.nativeLibraryDir)
            val isYouTube = YoutubeExtractorHelper.isYouTubeUrl(url)
            val poTokenConfig = YoutubeExtractorHelper.PoTokenConfig()
            val clientProfiles: List<String?> =
                if (isYouTube) {
                    YoutubeExtractorHelper.youtubeClientFallbackOrder(jsRuntime != null)
                } else {
                    listOf(null)
                }

            var lastResult: Result<VideoInfo> =
                Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))
            for ((index, clientProfile) in clientProfiles.withIndex()) {
                val attemptNumber = index + 1
                val hasNextClient = index < clientProfiles.lastIndex
                val attemptResult =
                    with(preferences) {
                        val request =
                            CommandSecurityUtil.safeYoutubeDLRequest(url).apply {
                                addOption("-o", BASENAME)
                                if (restrictFilenames) {
                                    addOption("--restrict-filenames")
                                }
                                if (extractAudio) {
                                    addOption("-x")
                                }
                                applyFormatSorter(this@with, toFormatSorter())
                                if (cookies) {
                                    enableCookies(userAgentString)
                                }
                                applyNetworkOptions(this@with, forceIpv4Fallback)
                                if (autoSubtitle) {
                                    addOption("--write-auto-subs")
                                }
                                applyYoutubeExtractorAndRuntime(
                                    url = url,
                                    playerClientProfile = clientProfile,
                                    skipTranslatedSubs = autoSubtitle && !autoTranslatedSubtitles,
                                    jsRuntime = jsRuntime,
                                    poTokenConfig = poTokenConfig,
                                )
                                if (playlistIndex != null) {
                                    addOption("--playlist-items", playlistIndex)
                                    addOption("--dump-json")
                                } else {
                                    addOption("--dump-single-json")
                                }
                                addOption("-R", "3")
                                addOption("--no-playlist")
                                addOption("--socket-timeout", "15")
                            }
                        getVideoInfo(request, taskKey)
                    }
                lastResult = attemptResult
                if (attemptResult.isSuccess) {
                    val info = attemptResult.getOrThrow()
                    val usableFormats = YoutubeExtractorHelper.countUsableMediaFormats(info)
                    if (isYouTube && !info.formats.isNullOrEmpty() && usableFormats == 0 && hasNextClient) {
                        Log.w(
                            TAG,
                            YoutubeExtractorHelper.formatAttemptLog(
                                stage = "extract",
                                attempt = attemptNumber,
                                totalAttempts = clientProfiles.size,
                                playerClient = clientProfile,
                                usableFormatCount = usableFormats,
                                poTokenStatus = poTokenConfig.statusLabel,
                                httpStatus = null,
                                fallbackReason = "sabr_missing_url",
                                result = "retry_next_client",
                            ),
                        )
                        lastResult =
                            Result.failure(
                                YoutubeDLException("No usable download URLs returned for YouTube formats.")
                            )
                        continue
                    }
                    Log.i(
                        TAG,
                        YoutubeExtractorHelper.formatAttemptLog(
                            stage = "extract",
                            attempt = attemptNumber,
                            totalAttempts = clientProfiles.size,
                            playerClient = clientProfile,
                            usableFormatCount = usableFormats,
                            poTokenStatus = poTokenConfig.statusLabel,
                            httpStatus = null,
                            fallbackReason = null,
                            result = "success",
                        ),
                    )
                    return@executeWithNetworkRetry attemptResult
                }
                val err = attemptResult.exceptionOrNull() ?: break
                val fallbackReason =
                    if (isYouTube && err !is YoutubeDL.CanceledException) {
                        YoutubeExtractorHelper.classifyFallbackReason(err)
                    } else {
                        null
                    }
                val httpStatus = YoutubeExtractorHelper.extractHttpStatus(err)
                val shouldRetry = hasNextClient && fallbackReason != null
                Log.w(
                    TAG,
                    YoutubeExtractorHelper.formatAttemptLog(
                        stage = "extract",
                        attempt = attemptNumber,
                        totalAttempts = clientProfiles.size,
                        playerClient = clientProfile,
                        usableFormatCount = null,
                        poTokenStatus = poTokenConfig.statusLabel,
                        httpStatus = httpStatus,
                        fallbackReason = fallbackReason,
                        result = if (shouldRetry) "retry_next_client" else "abort",
                    ) + " detail=" + YoutubeExtractorHelper.redactForLog(err.message),
                )
                if (!shouldRetry) {
                    return@executeWithNetworkRetry attemptResult
                }
            }
            lastResult
        }

    @Serializable
    data class DownloadPreferences(
        val extractAudio: Boolean,
        val createThumbnail: Boolean,
        val downloadPlaylist: Boolean,
        val subdirectoryExtractor: Boolean,
        val subdirectoryPlaylistTitle: Boolean,
        val commandDirectory: String,
        val downloadSubtitle: Boolean,
        val embedSubtitle: Boolean,
        val keepSubtitle: Boolean,
        val subtitleLanguage: String,
        val autoSubtitle: Boolean,
        val autoTranslatedSubtitles: Boolean,
        val convertSubtitle: Int,
        val concurrentFragments: Int,
        val sponsorBlock: Boolean,
        val sponsorBlockCategory: String,
        val cookies: Boolean,
        val aria2c: Boolean,
        val useCustomAudioPreset: Boolean,
        val audioFormat: Int,
        val audioQuality: Int,
        val convertAudio: Boolean,
        val formatSorting: Boolean,
        val sortingFields: String,
        val audioConvertFormat: Int,
        val videoFormat: Int,
        val formatIdString: String,
        val videoResolution: Int,
        val privateMode: Boolean,
        val rateLimit: Boolean,
        val maxDownloadRate: String,
        val privateDirectory: Boolean,
        val cropArtwork: Boolean,
        val sdcard: Boolean,
        val sdcardUri: String,
        val embedThumbnail: Boolean,
        val videoClips: List<VideoClip>,
        val splitByChapter: Boolean,
        val debug: Boolean,
        val proxy: Boolean,
        val proxyUrl: String,
        val newTitle: String,
        val userAgentString: String,
        val outputTemplate: String,
        val useDownloadArchive: Boolean,
        val embedMetadata: Boolean,
        val restrictFilenames: Boolean,
        val supportAv1HardwareDecoding: Boolean,
        val forceIpv4: Boolean,
        val mergeAudioStream: Boolean,
        val mergeToMkv: Boolean,
    ) {
        companion object {
            val EMPTY =
                DownloadPreferences(
                    extractAudio = false,
                    createThumbnail = false,
                    downloadPlaylist = false,
                    subdirectoryExtractor = false,
                    subdirectoryPlaylistTitle = false,
                    commandDirectory = "",
                    downloadSubtitle = false,
                    embedSubtitle = false,
                    keepSubtitle = false,
                    subtitleLanguage = "",
                    autoSubtitle = false,
                    autoTranslatedSubtitles = false,
                    convertSubtitle = 0,
                    concurrentFragments = 0,
                    sponsorBlock = false,
                    sponsorBlockCategory = "",
                    cookies = false,
                    aria2c = false,
                    audioFormat = 0,
                    audioQuality = 0,
                    convertAudio = false,
                    formatSorting = false,
                    sortingFields = "",
                    audioConvertFormat = 0,
                    videoFormat = 0,
                    formatIdString = "",
                    videoResolution = 0,
                    privateMode = false,
                    rateLimit = false,
                    maxDownloadRate = "",
                    privateDirectory = false,
                    cropArtwork = false,
                    sdcard = false,
                    sdcardUri = "",
                    embedThumbnail = false,
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = false,
                    proxy = false,
                    proxyUrl = "",
                    newTitle = "",
                    userAgentString = "",
                    outputTemplate = "",
                    useDownloadArchive = false,
                    embedMetadata = false,
                    restrictFilenames = false,
                    supportAv1HardwareDecoding = false,
                    forceIpv4 = false,
                    mergeAudioStream = false,
                    mergeToMkv = false,
                    useCustomAudioPreset = false,
                )

            fun createFromPreferences(): DownloadPreferences {
                val downloadSubtitle = SUBTITLE.getBoolean()
                val embedSubtitle = EMBED_SUBTITLE.getBoolean()
                return DownloadPreferences(
                    extractAudio = EXTRACT_AUDIO.getBoolean(),
                    createThumbnail = THUMBNAIL.getBoolean(),
                    downloadPlaylist = PLAYLIST.getBoolean(),
                    subdirectoryExtractor = SUBDIRECTORY_EXTRACTOR.getBoolean(),
                    subdirectoryPlaylistTitle = SUBDIRECTORY_PLAYLIST_TITLE.getBoolean(),
                    commandDirectory = COMMAND_DIRECTORY.getString(),
                    downloadSubtitle = downloadSubtitle,
                    embedSubtitle = embedSubtitle,
                    keepSubtitle = KEEP_SUBTITLE_FILES.getBoolean(),
                    subtitleLanguage = SUBTITLE_LANGUAGE.getString(),
                    autoSubtitle = AUTO_SUBTITLE.getBoolean(),
                    autoTranslatedSubtitles = AUTO_TRANSLATED_SUBTITLES.getBoolean(),
                    convertSubtitle = CONVERT_SUBTITLE.getInt(),
                    concurrentFragments = CONCURRENT.getInt(),
                    sponsorBlock = SPONSORBLOCK.getBoolean(),
                    sponsorBlockCategory = PreferenceUtil.getSponsorBlockCategories(),
                    cookies = COOKIES.getBoolean(),
                    aria2c = ARIA2C.getBoolean(),
                    useCustomAudioPreset = USE_CUSTOM_AUDIO_PRESET.getBoolean(),
                    audioFormat = AUDIO_FORMAT.getInt(),
                    audioQuality = AUDIO_QUALITY.getInt(),
                    convertAudio = AUDIO_CONVERT.getBoolean(),
                    formatSorting = FORMAT_SORTING.getBoolean(),
                    sortingFields = SORTING_FIELDS.getString(),
                    audioConvertFormat = PreferenceUtil.getAudioConvertFormat(),
                    videoFormat = PreferenceUtil.getVideoFormat(),
                    formatIdString = "",
                    videoResolution = PreferenceUtil.getVideoResolution(),
                    privateMode = PRIVATE_MODE.getBoolean(),
                    rateLimit = RATE_LIMIT.getBoolean(),
                    maxDownloadRate = PreferenceUtil.getMaxDownloadRate(),
                    privateDirectory = PRIVATE_DIRECTORY.getBoolean(),
                    cropArtwork = CROP_ARTWORK.getBoolean(),
                    sdcard = SDCARD_DOWNLOAD.getBoolean(),
                    sdcardUri = SDCARD_URI.getString(),
                    embedThumbnail = EMBED_THUMBNAIL.getBoolean(),
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = DEBUG.getBoolean(),
                    proxy = PROXY.getBoolean(),
                    proxyUrl = PROXY_URL.getString(),
                    newTitle = "",
                    userAgentString =
                        USER_AGENT_STRING.run { if (USER_AGENT.getBoolean()) getString() else "" },
                    outputTemplate = OUTPUT_TEMPLATE.getString(),
                    useDownloadArchive = DOWNLOAD_ARCHIVE.getBoolean(),
                    embedMetadata = EMBED_METADATA.getBoolean(),
                    restrictFilenames = RESTRICT_FILENAMES.getBoolean(),
                    supportAv1HardwareDecoding = checkIfAv1HardwareAccelerated(),
                    forceIpv4 = FORCE_IPV4.getBoolean(),
                    mergeAudioStream = false,
                    mergeToMkv =
                        (downloadSubtitle && embedSubtitle) || MERGE_OUTPUT_MKV.getBoolean(),
                )
            }
        }
    }

    private fun YoutubeDLRequest.enableCookies(userAgentString: String): YoutubeDLRequest =
        this.addOption("--cookies", context.getCookiesFile().absolutePath).apply {
            if (userAgentString.isNotEmpty()) {
                addOption("--add-header", "User-Agent:$userAgentString")
            }
        }

    private fun YoutubeDLRequest.enableProxy(proxyUrl: String): YoutubeDLRequest =
        this.addOption("--proxy", proxyUrl)

    private fun YoutubeDLRequest.applyNetworkOptions(
        preferences: DownloadPreferences,
        forceIpv4Fallback: Boolean,
    ): YoutubeDLRequest =
        apply {
            if (preferences.proxy) {
                NetworkDiagnostics.sanitizeProxyUrl(preferences.proxyUrl)?.let { validProxy ->
                    enableProxy(validProxy)
                }
            }
            if (preferences.forceIpv4 || forceIpv4Fallback) {
                addOption("-4")
            }
        }

    private fun YoutubeDLRequest.useDownloadArchive(): YoutubeDLRequest =
        this.addOption("--download-archive", context.getArchiveFile().absolutePath)

    @CheckResult
    fun getCookieListFromDatabase(): Result<List<Cookie>> = runCatching {
        CookieManager.getInstance().run {
            if (!hasCookies()) throw Exception("There is no cookies in the database!")
            flush()
        }
        SQLiteDatabase.openDatabase(
                context.dataDir.resolve("app_webview/Default/Cookies").absolutePath,
                null,
                OPEN_READONLY,
            )
            .run {
                val projection =
                    arrayOf(
                        CookieScheme.HOST,
                        CookieScheme.EXPIRY,
                        CookieScheme.PATH,
                        CookieScheme.NAME,
                        CookieScheme.VALUE,
                        CookieScheme.SECURE,
                    )
                val cookieList = mutableListOf<Cookie>()
                query("cookies", projection, null, null, null, null, null).run {
                    while (moveToNext()) {
                        val expiry = getLong(getColumnIndexOrThrow(CookieScheme.EXPIRY))
                        val name = getString(getColumnIndexOrThrow(CookieScheme.NAME))
                        val value = getString(getColumnIndexOrThrow(CookieScheme.VALUE))
                        val path = getString(getColumnIndexOrThrow(CookieScheme.PATH))
                        val secure = getLong(getColumnIndexOrThrow(CookieScheme.SECURE)) == 1L
                        val hostKey = getString(getColumnIndexOrThrow(CookieScheme.HOST))

                        val host = if (hostKey.isNotEmpty() && hostKey[0] != '.') ".$hostKey" else hostKey
                        cookieList.add(
                            Cookie(
                                domain = host,
                                name = name,
                                value = value,
                                path = path,
                                secure = secure,
                                expiry = expiry,
                            )
                        )
                    }
                    close()
                }
                close()
                cookieList
            }
    }

    fun List<Cookie>.toCookiesFileContent(): String =
        this.fold(StringBuilder(COOKIE_HEADER)) { acc, cookie ->
                acc.append(cookie.toNetscapeCookieString()).append("\n")
            }
            .toString()

    fun getCookiesContentFromDatabase(): Result<String> =
        getCookieListFromDatabase().mapCatching { it.toCookiesFileContent() }

    private fun YoutubeDLRequest.enableAria2c(): YoutubeDLRequest =
        this.addOption("--downloader", "libaria2c.so")

    private fun YoutubeDLRequest.addOptionsForVideoDownloads(
        downloadPreferences: DownloadPreferences,
        useFallbackFormatSelector: Boolean = false,
    ): YoutubeDLRequest =
        this.apply {
            downloadPreferences.run {
                addOption("--add-metadata")
                addOption("--no-embed-info-json")
                if (formatIdString.isNotEmpty()) {
                    val formatSelector =
                        if (useFallbackFormatSelector) {
                            YoutubeExtractorHelper.buildVideoFormatSelector(formatIdString)
                        } else {
                            formatIdString
                        }
                    addOption("-f", formatSelector)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else {
                    applyFormatSorter(this, toFormatSorter())
                }
                if (downloadSubtitle) {
                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    if (embedSubtitle) {
                        addOption("--embed-subs")
                        if (keepSubtitle) {
                            addOption("--write-subs")
                        }
                    } else {
                        addOption("--write-subs")
                    }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (mergeToMkv) {
                    addOption("--remux-video", "mkv")
                    addOption("--merge-output-format", "mkv")
                }
                if (embedThumbnail) {
                    addOption("--embed-thumbnail")
                }
                if (videoClips.isEmpty()) addOption("--embed-chapters")
            }
        }

    @CheckResult
    private fun DownloadPreferences.toAudioFormatSorter(): String =
        this.run {
            if (!useCustomAudioPreset) return@run ""
            val format =
                when (audioFormat) {
                    M4A -> "acodec:aac"
                    OPUS -> "acodec:opus"
                    else -> ""
                }
            val quality =
                when (audioQuality) {
                    HIGH -> "abr~192"
                    MEDIUM -> "abr~128"
                    LOW -> "abr~64"
                    else -> ""
                }
            return@run connectWithDelimiter(format, quality, delimiter = ",")
        }

    @CheckResult
    private fun DownloadPreferences.toVideoFormatSorter(): String =
        this.run {
            val format =
                when (videoFormat) {
                    FORMAT_COMPATIBILITY -> "proto,vcodec:h264,ext"
                    FORMAT_QUALITY ->
                        if (supportAv1HardwareDecoding) {
                            "vcodec:av01"
                        } else {
                            "vcodec:vp9.2"
                        }

                    else -> ""
                }
            val res =
                when (videoResolution) {
                    1 -> "res:2160"
                    2 -> "res:1440"
                    3 -> "res:1080"
                    4 -> "res:720"
                    5 -> "res:480"
                    6 -> "res:360"
                    7 -> "+res"
                    else -> ""
                }
            val sorter = if (videoFormat == FORMAT_COMPATIBILITY) {
                connectWithDelimiter(format, res, delimiter = ",")
            } else {
                connectWithDelimiter(res, format, delimiter = ",")
            }
            return@run sorter
        }

    private fun YoutubeDLRequest.applyFormatSorter(
        preferences: DownloadPreferences,
        sorter: String,
    ) =
        preferences.run {
            if (formatSorting && sortingFields.isNotEmpty()) addOption("-S", sortingFields)
            else if (sorter.isNotEmpty()) addOption("-S", sorter) else {}
        }

    @CheckResult
    fun DownloadPreferences.toFormatSorter(): String =
        connectWithDelimiter(
            this.toVideoFormatSorter(),
            this.toAudioFormatSorter(),
            delimiter = ",",
        )

    private fun YoutubeDLRequest.addOptionsForAudioDownloads(
        id: String,
        preferences: DownloadPreferences,
        playlistUrl: String,
    ): YoutubeDLRequest =
        this.apply {
            with(preferences) {
                addOption("-x")
                if (downloadSubtitle) {
                    addOption("--write-subs")

                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                addOption("-f", YoutubeExtractorHelper.buildAudioFormatSelector(formatIdString))
                if (formatIdString.isNotEmpty() && mergeAudioStream) {
                    addOption("--audio-multistreams")
                }
                if (convertAudio) {
                    when (audioConvertFormat) {
                        CONVERT_MP3 -> {
                            addOption("--audio-format", "mp3")
                        }

                        CONVERT_M4A -> {
                            addOption("--audio-format", "m4a")
                        }
                    }
                } else {
                    applyFormatSorter(preferences, toAudioFormatSorter())
                }

                if (embedMetadata) {
                    addOption("--embed-metadata")
                    addOption("--embed-thumbnail")
                    addOption("--convert-thumbnails", "jpg")

                    if (cropArtwork) {
                        val configFile = context.getConfigFile(id)
                        FileUtil.writeContentToFile(CROP_ARTWORK_COMMAND, configFile)
                        addOption("--config", configFile.absolutePath)
                    }
                }
                addOption("--parse-metadata", "%(release_year,upload_date)s:%(meta_date)s")

                if (playlistUrl.isNotEmpty()) {
                    addOption("--parse-metadata", "%(album,playlist,title)s:%(meta_album)s")
                    addOption("--parse-metadata", "%(track_number,playlist_index)d:%(meta_track)s")
                } else {
                    addOption("--parse-metadata", "%(album,title)s:%(meta_album)s")
                }
            }
        }

    private fun insertInfoIntoDownloadHistory(
        videoInfo: VideoInfo,
        filePaths: List<String>,
    ): List<String> =
        filePaths.onEach {
            DatabaseUtil.insertInfo(videoInfo.toDownloadedVideoInfo(videoPath = it))
        }

    private fun VideoInfo.toDownloadedVideoInfo(
        id: Int = 0,
        videoPath: String,
    ): DownloadedVideoInfo =
        this.run {
            val cleanTitle = if (CLEAN_FILENAMES.getBoolean()) cleanMediaTitle(title) else title
            DownloadedVideoInfo(
                id = id,
                videoTitle = cleanTitle,
                videoAuthor = uploader ?: channel ?: uploaderId.toString(),
                videoUrl = webpageUrl ?: originalUrl.toString(),
                thumbnailUrl = thumbnail.toHttpsUrl(),
                videoPath = videoPath,
                extractor = extractorKey,
            )
        }

    private fun insertSplitChapterIntoHistory(videoInfo: VideoInfo, filePaths: List<String>) =
        filePaths.onEach {
            DatabaseUtil.insertInfo(
                videoInfo.toDownloadedVideoInfo(videoPath = it).copy(videoTitle = it.getFileName())
            )
        }

    @CheckResult
    fun downloadVideo(
        videoInfo: VideoInfo? = null,
        playlistUrl: String = "",
        playlistItem: Int = 0,
        taskId: String,
        downloadPreferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<List<String>> {
        if (videoInfo == null)
            return Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))

        App.ensureYtDlpReady(context)
        val jsRuntime =
            YoutubeExtractorHelper.detectAvailableJsRuntime(context.applicationInfo.nativeLibraryDir)
        with(downloadPreferences) {
            val url =
                playlistUrl.ifEmpty {
                    videoInfo.originalUrl
                        ?: videoInfo.webpageUrl
                        ?: return Result.failure(
                            Throwable(context.getString(R.string.fetch_info_error_msg))
                        )
                }
            val isYouTube = YoutubeExtractorHelper.isYouTubeUrl(url)
            val poTokenConfig = YoutubeExtractorHelper.PoTokenConfig()
            val clientProfiles: List<String?> =
                if (isYouTube) {
                    YoutubeExtractorHelper.youtubeClientFallbackOrder(jsRuntime != null)
                } else {
                    listOf(null)
                }

            var currentVideoInfo: VideoInfo = videoInfo
            var lastFailure: Throwable? = null
            for ((index, clientProfile) in clientProfiles.withIndex()) {
                val attemptNumber = index + 1
                val hasNextClient = index < clientProfiles.lastIndex
                val isRecoveryAttempt = index > 0
                val request = CommandSecurityUtil.safeYoutubeDLRequest(url)
                val pathBuilder = StringBuilder()
                val outputBuilder = StringBuilder()

                request.apply {
                    addOption("--no-mtime")
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption("--socket-timeout", "15")
                    addOption("-R", "3")
                    applyNetworkOptions(this@with, forceIpv4Fallback = false)
                    applyYoutubeExtractorAndRuntime(
                        url = url,
                        playerClientProfile = clientProfile,
                        skipTranslatedSubs = downloadSubtitle && autoSubtitle && !autoTranslatedSubtitles,
                        jsRuntime = jsRuntime,
                        poTokenConfig = poTokenConfig,
                    )
                    if (debug) {
                        addOption("-v")
                    }
                    if (useDownloadArchive) {
                        val archiveFile = context.getArchiveFile()
                        val archiveFileContent = archiveFile.readText()
                        if (archiveFileContent.contains("${currentVideoInfo.extractor} ${currentVideoInfo.id}")) {
                            return Result.failure(
                                YoutubeDLException(
                                    context.getString(R.string.download_archive_error)
                                )
                            )
                        } else {
                            useDownloadArchive()
                        }
                    }

                    if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) {
                        addOption("-r", "${maxDownloadRate}K")
                    }

                    if (playlistItem != 0 && downloadPlaylist) {
                        addOption("--playlist-items", playlistItem)
                        if (subdirectoryPlaylistTitle && !currentVideoInfo.playlist.isNullOrEmpty()) {
                            outputBuilder.append(PLAYLIST_TITLE_SUBDIRECTORY_PREFIX)
                        }
                        //                    addOption("--compat-options",
                        // "no-youtube-unavailable-videos")
                    } else {
                        addOption("--no-playlist")
                    }

                    if (aria2c) {
                        enableAria2c()
                    } else if (concurrentFragments > 1) {
                        addOption("--concurrent-fragments", concurrentFragments)
                    }

                    if (extractAudio || (currentVideoInfo.vcodec == "none")) {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(audioDownloadDir)
                        addOptionsForAudioDownloads(
                            id = currentVideoInfo.id,
                            preferences = downloadPreferences,
                            playlistUrl = playlistUrl,
                        )
                    } else {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(videoDownloadDir)
                        addOptionsForVideoDownloads(
                            downloadPreferences = downloadPreferences,
                            useFallbackFormatSelector = isRecoveryAttempt,
                        )
                    }
                    if (sponsorBlock) {
                        addOption("--sponsorblock-remove", sponsorBlockCategory)
                    }

                    if (createThumbnail) {
                        addOption("--write-thumbnail")
                        addOption("--convert-thumbnails", "png")
                    }
                    if (subdirectoryExtractor) {
                        pathBuilder.append("/${currentVideoInfo.extractorKey}")
                    }

                    if (sdcard) {
                        addOption("-P", context.getSdcardTempDir(currentVideoInfo.id).absolutePath)
                    } else {
                        addOption("-P", pathBuilder.toString())
                    }

                    videoClips.forEach {
                        addOption(
                            "--download-sections",
                            "*%d-%d".format(locale = Locale.US, it.start, it.end),
                        )
                    }
                    if (newTitle.isNotEmpty()) {
                        addCommands(listOf("--replace-in-metadata", "title", ".+", newTitle))
                    }
                    if (Build.VERSION.SDK_INT > 23 && !sdcard)
                        addOption("-P", "temp:" + getExternalTempDir())

                    if (splitByChapter) {
                        addOption("-o", OUTPUT_TEMPLATE_CHAPTERS)
                        addOption("--split-chapters")
                    }

                    val output =
                        if (splitByChapter) {
                            OUTPUT_TEMPLATE_SPLIT
                        } else if (videoClips.isEmpty()) {
                            outputTemplate
                        } else {
                            OUTPUT_TEMPLATE_CLIPS
                        }

                    addOption("-o", outputBuilder.append(output).toString())

                    Log.d(
                        TAG,
                        "downloadVideo: " +
                            YoutubeExtractorHelper.summarizeCommandForLog(request.buildCommand()),
                    )
                }
                val execResult =
                    request.runCatching {
                        YoutubeDL.getInstance()
                            .execute(request = this, processId = taskId, callback = progressCallback)
                    }
                if (execResult.isSuccess) {
                    Log.i(
                        TAG,
                        YoutubeExtractorHelper.formatAttemptLog(
                            stage = "download",
                            attempt = attemptNumber,
                            totalAttempts = clientProfiles.size,
                            playerClient = clientProfile,
                            usableFormatCount = YoutubeExtractorHelper.countUsableMediaFormats(currentVideoInfo),
                            poTokenStatus = poTokenConfig.statusLabel,
                            httpStatus = 200,
                            fallbackReason = null,
                            result = "success",
                        ),
                    )
                    return onFinishDownloading(
                        preferences = this,
                        videoInfo = currentVideoInfo,
                        downloadPath = pathBuilder.toString(),
                        sdcardUri = sdcardUri,
                    )
                }
                val th = execResult.exceptionOrNull()!!
                if (
                    sponsorBlock &&
                        th.message?.contains("Unable to communicate with SponsorBlock API") == true
                ) {
                    th.printStackTrace()
                    return onFinishDownloading(
                        preferences = this,
                        videoInfo = currentVideoInfo,
                        downloadPath = pathBuilder.toString(),
                        sdcardUri = sdcardUri,
                    )
                }
                lastFailure = th
                val fallbackReason =
                    if (isYouTube && th !is YoutubeDL.CanceledException) {
                        YoutubeExtractorHelper.classifyFallbackReason(th)
                    } else {
                        null
                    }
                val httpStatus = YoutubeExtractorHelper.extractHttpStatus(th)
                val shouldRetry = hasNextClient && fallbackReason != null
                Log.w(
                    TAG,
                    YoutubeExtractorHelper.formatAttemptLog(
                        stage = "download",
                        attempt = attemptNumber,
                        totalAttempts = clientProfiles.size,
                        playerClient = clientProfile,
                        usableFormatCount = YoutubeExtractorHelper.countUsableMediaFormats(currentVideoInfo),
                        poTokenStatus = poTokenConfig.statusLabel,
                        httpStatus = httpStatus,
                        fallbackReason = fallbackReason,
                        result = if (shouldRetry) "retry_next_client" else "abort",
                    ) + " detail=" + YoutubeExtractorHelper.redactForLog(th.message),
                )
                if (!shouldRetry) {
                    return Result.failure(th)
                }
                if (isYouTube && (fallbackReason == "http_403" || fallbackReason == "sabr_missing_url")) {
                    val nextClient = clientProfiles[index + 1]
                    val refreshRequest =
                        CommandSecurityUtil.safeYoutubeDLRequest(url).apply {
                            if (cookies) enableCookies(userAgentString)
                            applyNetworkOptions(this@with, forceIpv4Fallback = false)
                            applyYoutubeExtractorAndRuntime(
                                url = url,
                                playerClientProfile = nextClient,
                                skipTranslatedSubs = downloadSubtitle && autoSubtitle && !autoTranslatedSubtitles,
                                jsRuntime = jsRuntime,
                                poTokenConfig = poTokenConfig,
                            )
                            addOption("--dump-single-json")
                            addOption("--no-playlist")
                            addOption("-R", "3")
                            addOption("--socket-timeout", "15")
                        }
                    val refreshResult = getVideoInfo(refreshRequest, taskId)
                    refreshResult.onSuccess { refreshed ->
                        val refreshedCount = YoutubeExtractorHelper.countUsableMediaFormats(refreshed)
                        if (refreshedCount > 0) {
                            currentVideoInfo = refreshed
                        }
                        Log.i(
                            TAG,
                            YoutubeExtractorHelper.formatAttemptLog(
                                stage = "refresh_metadata",
                                attempt = attemptNumber + 1,
                                totalAttempts = clientProfiles.size,
                                playerClient = nextClient,
                                usableFormatCount = refreshedCount,
                                poTokenStatus = poTokenConfig.statusLabel,
                                httpStatus = null,
                                fallbackReason = fallbackReason,
                                result = if (refreshedCount > 0) "refreshed" else "no_usable_formats",
                            ),
                        )
                    }.onFailure { refreshErr ->
                        if (refreshErr is YoutubeDL.CanceledException) {
                            return Result.failure(refreshErr)
                        }
                        Log.w(
                            TAG,
                            YoutubeExtractorHelper.formatAttemptLog(
                                stage = "refresh_metadata",
                                attempt = attemptNumber + 1,
                                totalAttempts = clientProfiles.size,
                                playerClient = nextClient,
                                usableFormatCount = null,
                                poTokenStatus = poTokenConfig.statusLabel,
                                httpStatus = YoutubeExtractorHelper.extractHttpStatus(refreshErr),
                                fallbackReason = fallbackReason,
                                result = "refresh_failed",
                            ) + " detail=" + YoutubeExtractorHelper.redactForLog(refreshErr.message),
                        )
                    }
                }
            }
            return Result.failure(
                lastFailure ?: Throwable(context.getString(R.string.fetch_info_error_msg))
            )
        }
    }

    private fun onFinishDownloading(
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        downloadPath: String,
        sdcardUri: String,
    ): Result<List<String>> =
        preferences.run {
            val fileName =
                preferences.newTitle.ifEmpty {
                    videoInfo.filename
                        ?: videoInfo.requestedDownloads?.firstOrNull()?.filename
                        ?: videoInfo.title
                }

            Log.d(TAG, "onFinishDownloading: $fileName")
            if (sdcard) {
                moveFilesToSdcard(
                        sdcardUri = sdcardUri,
                        tempPath = context.getSdcardTempDir(videoInfo.id),
                    )
                    .onSuccess { rawPaths ->
                        val validPaths = YoutubeExtractorHelper.filterValidMediaPaths(rawPaths)
                        if (privateMode) {
                            return Result.success(emptyList())
                        }
                        if (validPaths.isEmpty()) {
                            return Result.failure(
                                YoutubeDLException("No valid audio/video file was produced.")
                            )
                        }
                        if (splitByChapter) {
                            insertSplitChapterIntoHistory(videoInfo, validPaths)
                        } else {
                            insertInfoIntoDownloadHistory(videoInfo, validPaths)
                        }
                        return Result.success(validPaths)
                    }
            } else {
                FileUtil.scanFileToMediaLibraryPostDownload(
                        title = fileName,
                        downloadDir = downloadPath,
                    )
                    .run {
                        val validPaths = YoutubeExtractorHelper.filterValidMediaPaths(this)
                        if (privateMode) Result.success(emptyList())
                        else if (validPaths.isEmpty()) {
                            Result.failure(
                                YoutubeDLException("No valid audio/video file was produced.")
                            )
                        } else {
                            Result.success(
                                if (splitByChapter) {
                                    insertSplitChapterIntoHistory(videoInfo, validPaths)
                                } else {
                                    insertInfoIntoDownloadHistory(videoInfo, validPaths)
                                }
                            )
                        }
                    }
            }
        }

    @CheckResult
    fun executeCustomCommandTask(
        urlString: String,
        taskId: String,
        template: CommandTemplate,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit),
    ): Result<YoutubeDLResponse> {
        val urlList = CommandSecurityUtil.sanitizeMediaUrlList(urlString)
        if (urlList.isEmpty()) {
            return Result.failure(SecurityException("No valid HTTP(S) URLs provided"))
        }

        val request =
            with(preferences) {
                CommandSecurityUtil.safeYoutubeDLRequest(urlList).apply {
                    commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                    addOption("--newline")
                    if (aria2c) {
                        enableAria2c()
                    }
                    if (useDownloadArchive) {
                        useDownloadArchive()
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption(
                        "--config-locations",
                        FileUtil.writeContentToFile(template.template, context.getConfigFile())
                            .absolutePath,
                    )
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                }
            }

        return runCatching {
            YoutubeDL.getInstance()
                .execute(request = request, processId = taskId, callback = progressCallback)
        }
    }

    suspend fun executeCommandInBackground(
        url: String,
        template: CommandTemplate = PreferenceUtil.getTemplate(),
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ) {
        downloadPreferences.run {
            val taskId = Downloader.makeKey(url = url, templateName = template.name)
            val notificationId = taskId.toNotificationId()
            val urlList = CommandSecurityUtil.sanitizeMediaUrlList(url)
            if (urlList.isEmpty()) return

            ToastUtil.makeToastSuspend(context.getString(R.string.start_execute))
            val request =
                CommandSecurityUtil.safeYoutubeDLRequest(urlList).apply {
                    commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                    addOption("--newline")
                    if (aria2c) {
                        enableAria2c()
                    }
                    if (useDownloadArchive) {
                        useDownloadArchive()
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption(
                        "--config-locations",
                        FileUtil.writeContentToFile(template.template, context.getConfigFile())
                            .absolutePath,
                    )
                    if (cookies) {
                        enableCookies(userAgentString)
                    }
                }

            onProcessStarted()
            withContext(Dispatchers.Main) { onTaskStarted(template, url) }
            runCatching {
                    val response =
                        YoutubeDL.getInstance().execute(request = request, processId = taskId) {
                            progress,
                            _,
                            text ->
                            NotificationUtil.makeNotificationForCustomCommand(
                                notificationId = notificationId,
                                taskId = taskId,
                                progress = progress.toInt(),
                                templateName = template.name,
                                taskUrl = url,
                                text = text,
                            )
                            Downloader.updateTaskOutput(
                                template = template,
                                url = url,
                                line = text,
                                progress = progress,
                            )
                        }
                    onTaskEnded(template, url, response.out + "\n" + response.err)
                }
                .onFailure {
                    it.printStackTrace()
                    if (it is YoutubeDL.CanceledException) return@onFailure
                    it.message.run {
                        if (isNullOrEmpty()) onTaskEnded(template, url)
                        else onTaskError(this, template, url)
                    }
                }
            onProcessEnded()
        }
    }

    private fun checkIfAv1HardwareAccelerated(): Boolean {
        if (PreferenceUtil.containsKey(AV1_HARDWARE_ACCELERATED)) {
            return AV1_HARDWARE_ACCELERATED.getBoolean()
        } else {
            val res =
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    false
                } else {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                        info.supportedTypes.any { it.equals("video/av01", ignoreCase = true) } &&
                            info.isHardwareAccelerated
                    }
                }
            AV1_HARDWARE_ACCELERATED.updateBoolean(res)
            return res
        }
    }
}
