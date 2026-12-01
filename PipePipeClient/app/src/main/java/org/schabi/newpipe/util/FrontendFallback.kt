package org.schabi.newpipe.util

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.preference.PreferenceManager
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.App
import org.schabi.newpipe.R
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.AccountTerminatedException
import org.schabi.newpipe.extractor.exceptions.ContentNotSupportedException
import org.schabi.newpipe.extractor.exceptions.LiveNotStartException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.VideoNotReleaseException
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeStreamLinkHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Description
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException
import java.net.URLEncoder

/**
 * Last resort for a YouTube video the app cannot open itself (bot check on a VPN address, age
 * gate, blocked address...): ask a public Piped or Invidious server for the streams instead.
 *
 * Those servers fetch the video with their own address and pass it through, so this can work
 * where the phone's address is refused. It cannot work when the server's address is refused too,
 * and the video id is sent to the server, which is why it only runs after the normal way failed
 * and can be switched off in the settings.
 */
object FrontendFallback {
    private const val TAG = "FrontendFallback"
    private const val MAX_TRIES_PER_KIND = 3
    private const val BUDGET_MS = 40_000L
    private const val LIST_TTL_MS = 6 * 60 * 60 * 1000L

    private val DEFAULT_PIPED = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee",
    )
    private val DEFAULT_INVIDIOUS = listOf(
        "https://inv.nadeko.net",
        "https://yewtu.be",
        "https://invidious.nerdvpn.de",
    )

    @Volatile private var pipedList: Pair<Long, List<String>>? = null
    @Volatile private var invidiousList: Pair<Long, List<String>>? = null

    /** Returns stream info built from a Piped/Invidious server, or null when nothing worked. */
    @JvmStatic
    fun tryStreamInfo(serviceId: Int, url: String, cause: Exception): StreamInfo? {
        if (serviceId != ServiceList.YouTube.serviceId || !isEnabled() || !isEligible(cause)) {
            return null
        }
        val id = try {
            YoutubeStreamLinkHandlerFactory.getInstance().getId(url)
        } catch (e: Exception) {
            return null
        }
        val start = System.currentTimeMillis()
        for (server in custom() + pipedServers().take(MAX_TRIES_PER_KIND)) {
            if (System.currentTimeMillis() - start > BUDGET_MS) return null
            val info = attempt(server) { fromPiped(server, id, url) } ?: continue
            announce(server)
            return info
        }
        for (server in invidiousServers().take(MAX_TRIES_PER_KIND)) {
            if (System.currentTimeMillis() - start > BUDGET_MS) return null
            val info = attempt(server) { fromInvidious(server, id, url) } ?: continue
            announce(server)
            return info
        }
        return null
    }

    private fun isEnabled(): Boolean {
        val app = App.getApp() ?: return false
        return PreferenceManager.getDefaultSharedPreferences(app)
            .getBoolean(app.getString(R.string.fallback_enabled_key), true)
    }

    /** Servers the user added in the settings, one address per line; tried as Piped first. */
    private fun custom(): List<String> {
        val app = App.getApp() ?: return emptyList()
        return PreferenceManager.getDefaultSharedPreferences(app)
            .getString(app.getString(R.string.fallback_servers_key), "")
            .orEmpty()
            .lines()
            .map { it.trim().trimEnd('/') }
            .filter { it.startsWith("https://") }
    }

    /** Gone, private or unplayable for everyone: another server cannot change that. */
    private fun isEligible(e: Exception) = e !is PrivateContentException &&
        e !is AccountTerminatedException && e !is PaidContentException &&
        e !is VideoNotReleaseException && e !is LiveNotStartException &&
        e !is ContentNotSupportedException

    private fun attempt(server: String, block: () -> StreamInfo): StreamInfo? = try {
        block().takeIf { it.videoStreams.isNotEmpty() || it.videoOnlyStreams.isNotEmpty() ||
            it.audioStreams.isNotEmpty() || !it.hlsUrl.isNullOrEmpty() }
    } catch (e: Exception) {
        Log.w(TAG, "$server failed: ${e.message}")
        null
    }

    private fun announce(server: String) {
        val app = App.getApp() ?: return
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(
                app,
                app.getString(R.string.fallback_used, server.removePrefix("https://")),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ---- server lists ------------------------------------------------------------------------

    private fun pipedServers(): List<String> {
        val cached = pipedList
        val fresh = if (cached != null && System.currentTimeMillis() - cached.first < LIST_TTL_MS) {
            cached.second
        } else {
            val loaded = try {
                val arr = JSONArray(get("https://piped-instances.kavin.rocks/"))
                (0 until arr.length()).mapNotNull {
                    arr.getJSONObject(it).optString("api_url").trimEnd('/')
                        .takeIf { u -> u.startsWith("https://") }
                }
            } catch (e: Exception) {
                emptyList()
            }
            pipedList = System.currentTimeMillis() to loaded
            loaded
        }
        return (DEFAULT_PIPED + fresh).distinct()
    }

    private fun invidiousServers(): List<String> {
        val cached = invidiousList
        val fresh = if (cached != null && System.currentTimeMillis() - cached.first < LIST_TTL_MS) {
            cached.second
        } else {
            val loaded = try {
                val arr = JSONArray(get("https://api.invidious.io/instances.json?sort_by=health"))
                (0 until arr.length()).mapNotNull {
                    val entry = arr.getJSONArray(it).getJSONObject(1)
                    entry.optString("uri").trimEnd('/')
                        .takeIf { u -> u.startsWith("https://") && entry.optBoolean("api", false) }
                }
            } catch (e: Exception) {
                emptyList()
            }
            invidiousList = System.currentTimeMillis() to loaded
            loaded
        }
        return (DEFAULT_INVIDIOUS + fresh).distinct()
    }

    private fun get(url: String): String {
        val response = NewPipe.getDownloader().get(url)
        if (response.responseCode() !in 200..299) {
            throw IOException("HTTP ${response.responseCode()} from $url")
        }
        return response.responseBody()
    }

    // ---- Piped -------------------------------------------------------------------------------

    private fun fromPiped(server: String, id: String, url: String): StreamInfo {
        val json = JSONObject(get("$server/streams/${URLEncoder.encode(id, "UTF-8")}"))
        val live = json.optBoolean("livestream", false)
        val info = StreamInfo(
            ServiceList.YouTube.serviceId, url, url,
            if (live) StreamType.LIVE_STREAM else StreamType.VIDEO_STREAM,
            id, json.optString("title"), 0
        )
        info.thumbnailUrl = json.optString("thumbnailUrl")
        info.uploaderName = json.optString("uploader")
        info.uploaderUrl = "https://www.youtube.com" + json.optString("uploaderUrl")
        info.duration = json.optLong("duration", 0)
        info.viewCount = json.optLong("views", -1)
        info.likeCount = json.optLong("likes", -1)
        info.textualUploadDate = json.optString("uploadDate")
        info.description = Description(stripHtml(json.optString("description")), Description.PLAIN_TEXT)
        if (live) {
            info.hlsUrl = json.optString("hls")
        }

        val muxed = ArrayList<VideoStream>()
        val videoOnly = ArrayList<VideoStream>()
        val videos = json.optJSONArray("videoStreams") ?: JSONArray()
        for (i in 0 until videos.length()) {
            val s = videos.getJSONObject(i)
            val link = s.optString("url")
            if (link.isEmpty()) continue
            val only = s.optBoolean("videoOnly", false)
            val stream = videoStream(
                id = "piped-v$i", link = link, mime = s.optString("mimeType"),
                resolution = s.optString("quality"), only = only,
                codec = s.optString("codec"), width = s.optInt("width"),
                height = s.optInt("height"), fps = s.optInt("fps"),
                bitrate = s.optInt("bitrate"),
            ) ?: continue
            (if (only) videoOnly else muxed) += stream
        }
        val audio = ArrayList<AudioStream>()
        val audios = json.optJSONArray("audioStreams") ?: JSONArray()
        for (i in 0 until audios.length()) {
            val s = audios.getJSONObject(i)
            val link = s.optString("url")
            if (link.isEmpty()) continue
            audioStream(
                id = "piped-a$i", link = link, mime = s.optString("mimeType"),
                codec = s.optString("codec"), bitrate = s.optInt("bitrate"),
                quality = s.optString("quality"),
            )?.let { audio += it }
        }
        info.videoStreams = muxed
        info.videoOnlyStreams = videoOnly
        info.audioStreams = audio
        info.relatedItems = emptyList()
        return info
    }

    // ---- Invidious ---------------------------------------------------------------------------

    private fun fromInvidious(server: String, id: String, url: String): StreamInfo {
        // local=true makes the server hand out its own proxied links: the direct ones only work
        // from the server's address, not from this phone
        val json = JSONObject(get("$server/api/v1/videos/${URLEncoder.encode(id, "UTF-8")}?local=true"))
        val live = json.optBoolean("liveNow", false)
        val info = StreamInfo(
            ServiceList.YouTube.serviceId, url, url,
            if (live) StreamType.LIVE_STREAM else StreamType.VIDEO_STREAM,
            id, json.optString("title"), 0
        )
        val thumbs = json.optJSONArray("videoThumbnails")
        if (thumbs != null && thumbs.length() > 0) {
            info.thumbnailUrl = thumbs.getJSONObject(0).optString("url")
        }
        info.uploaderName = json.optString("author")
        info.uploaderUrl = "https://www.youtube.com" + json.optString("authorUrl")
        info.duration = json.optLong("lengthSeconds", 0)
        info.viewCount = json.optLong("viewCount", -1)
        info.likeCount = json.optLong("likeCount", -1)
        info.textualUploadDate = json.optString("publishedText")
        info.description = Description(stripHtml(json.optString("description")), Description.PLAIN_TEXT)
        if (live) {
            info.hlsUrl = json.optString("hlsUrl")
        }

        val muxed = ArrayList<VideoStream>()
        val streams = json.optJSONArray("formatStreams") ?: JSONArray()
        for (i in 0 until streams.length()) {
            val s = streams.getJSONObject(i)
            videoStream(
                id = "inv-m$i", link = s.optString("url"), mime = s.optString("type"),
                resolution = s.optString("resolution").ifEmpty { s.optString("qualityLabel") },
                only = false, codec = "", width = 0, height = 0, fps = 0, bitrate = 0,
            )?.let { muxed += it }
        }
        val videoOnly = ArrayList<VideoStream>()
        val audio = ArrayList<AudioStream>()
        val adaptive = json.optJSONArray("adaptiveFormats") ?: JSONArray()
        for (i in 0 until adaptive.length()) {
            val s = adaptive.getJSONObject(i)
            val type = s.optString("type")
            val link = s.optString("url")
            if (link.isEmpty()) continue
            if (type.startsWith("video/")) {
                videoStream(
                    id = "inv-v$i", link = link, mime = type,
                    resolution = s.optString("resolution").ifEmpty { s.optString("qualityLabel") },
                    only = true, codec = "", width = 0, height = 0,
                    fps = s.optInt("fps"), bitrate = s.optString("bitrate").toIntOrNull() ?: 0,
                )?.let { videoOnly += it }
            } else if (type.startsWith("audio/")) {
                audioStream(
                    id = "inv-a$i", link = link, mime = type, codec = "",
                    bitrate = s.optString("bitrate").toIntOrNull() ?: 0,
                    quality = s.optString("audioQuality"),
                )?.let { audio += it }
            }
        }
        info.videoStreams = muxed
        info.videoOnlyStreams = videoOnly
        info.audioStreams = audio
        info.relatedItems = emptyList()
        return info
    }

    // ---- shared ------------------------------------------------------------------------------

    private fun format(mime: String): MediaFormat? =
        MediaFormat.getFromMimeType(mime.substringBefore(';').trim().lowercase())

    private fun videoStream(
        id: String, link: String, mime: String, resolution: String, only: Boolean,
        codec: String, width: Int, height: Int, fps: Int, bitrate: Int,
    ): VideoStream? {
        if (link.isEmpty()) return null
        val builder = VideoStream.Builder()
            .setId(id)
            .setContent(link, true)
            .setMediaFormat(format(mime))
            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
            .setIsVideoOnly(only)
            .setResolution(resolution)
        if (codec.isNotEmpty()) builder.setCodec(codec)
        if (width > 0) builder.setWidth(width)
        if (height > 0) builder.setHeight(height)
        if (fps > 0) builder.setFps(fps)
        if (bitrate > 0) builder.setBitrate(bitrate)
        return builder.build()
    }

    private fun audioStream(
        id: String, link: String, mime: String, codec: String, bitrate: Int, quality: String,
    ): AudioStream? {
        if (link.isEmpty()) return null
        val builder = AudioStream.Builder()
            .setId(id)
            .setContent(link, true)
            .setMediaFormat(format(mime))
            .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
        if (codec.isNotEmpty()) builder.setCodec(codec)
        if (bitrate > 0) {
            builder.setBitrate(bitrate)
            builder.setAverageBitrate(bitrate / 1000)
        }
        if (quality.isNotEmpty()) builder.setQuality(quality)
        return builder.build()
    }

    /** The servers send the description as HTML; the page shows it as plain, copyable text. */
    private fun stripHtml(html: String): String =
        androidx.core.text.HtmlCompat.fromHtml(
            html.replace("<br>", "\n").replace("<br/>", "\n"),
            androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
        ).toString()
}
