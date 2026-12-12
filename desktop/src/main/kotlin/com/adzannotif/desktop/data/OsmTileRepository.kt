package com.adzannotif.desktop.data

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

sealed interface TileLoadResult {
    data class Loaded(val bitmap: ImageBitmap, val fromCache: Boolean) : TileLoadResult
    data class Offline(val reason: String) : TileLoadResult
    data class Failed(val reason: String) : TileLoadResult
}

interface BinaryHttpFetcher {
    @Throws(IOException::class)
    fun getBytes(url: String, headers: Map<String, String>): Pair<Int, ByteArray>
}

class JdkBinaryHttpFetcher(
    connectTimeoutMillis: Long = 5_000L,
    private val readTimeoutMillis: Long = 6_000L,
) : BinaryHttpFetcher {
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(connectTimeoutMillis))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    override fun getBytes(url: String, headers: Map<String, String>): Pair<Int, ByteArray> {
        val builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofMillis(readTimeoutMillis))
            .GET()
        headers.forEach { (k, v) -> builder.header(k, v) }
        val resp = try {
            client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray())
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Tile download interrupted", ex)
        }
        return resp.statusCode() to (resp.body() ?: ByteArray(0))
    }
}

class OsmTileRepository(
    private val cacheRoot: Path = DesktopPreferencesStore.defaultDataDir().resolve("tile-cache"),
    private val binaryFetcher: BinaryHttpFetcher = JdkBinaryHttpFetcher(),
) {
    private val memoryLock = Any()
    private val memoryCache = object : LinkedHashMap<String, ImageBitmap>(192, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>): Boolean = size > 180
    }
    private val negativeMemory = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())
    private val downloadSemaphore = Semaphore(4)

    fun getCachedInMemory(z: Int, x: Int, y: Int): ImageBitmap? {
        val key = tileKey(z, x, y)
        return synchronized(memoryLock) { memoryCache[key] }
    }

    suspend fun loadTile(z: Int, x: Int, y: Int): TileLoadResult {
        val key = tileKey(z, x, y)
        synchronized(memoryLock) { memoryCache[key] }?.let {
            return TileLoadResult.Loaded(it, fromCache = true)
        }

        val diskPath = cacheRoot.resolve("osm").resolve("${z}_${x}_${y}.png")
        val diskBytes = withContext(Dispatchers.IO) {
            runCatching {
                if (Files.isRegularFile(diskPath) && Files.size(diskPath) > 64L) {
                    Files.readAllBytes(diskPath)
                } else {
                    null
                }
            }.getOrNull()
        }
        if (diskBytes != null) {
            val bmp = decodePng(diskBytes)
            if (bmp != null) {
                synchronized(memoryLock) { memoryCache[key] = bmp }
                return TileLoadResult.Loaded(bmp, fromCache = true)
            }
        }

        if (negativeMemory.contains(key)) {
            return TileLoadResult.Failed("Tile temporarily unavailable")
        }

        return downloadSemaphore.withPermit {
            withContext(Dispatchers.IO) {
                val headers = mapOf(
                    "User-Agent" to NominatimGeocoder.USER_AGENT,
                    "Accept" to "image/png,image/*;q=0.9",
                )
                val url = "https://tile.openstreetmap.org/$z/$x/$y.png"

                var lastError = "Unable to load map tile"
                var anyNetworkException = false
                try {
                    val (status, bytes) = binaryFetcher.getBytes(url, headers)
                    if (status in 200..299 && bytes.size > 64) {
                        val bmp = decodePng(bytes)
                        if (bmp != null) {
                            saveDiskCached(diskPath, bytes)
                            synchronized(memoryLock) { memoryCache[key] = bmp }
                            return@withContext TileLoadResult.Loaded(bmp, fromCache = false)
                        }
                    } else {
                        lastError = "Tile HTTP $status"
                    }
                } catch (ex: IOException) {
                    anyNetworkException = true
                    lastError = ex.message ?: "Offline"
                }
                if (!anyNetworkException) {
                    negativeMemory.add(key)
                    TileLoadResult.Failed(lastError)
                } else {
                    TileLoadResult.Offline(lastError)
                }
            }
        }
    }

    private fun saveDiskCached(path: Path, bytes: ByteArray) {
        runCatching {
            Files.createDirectories(path.parent)
            Files.write(path, bytes)
            pruneIfOversized(path.parent)
        }
    }

    private fun pruneIfOversized(dir: Path) {
        runCatching {
            Files.list(dir).use { stream ->
                val files = stream.filter { Files.isRegularFile(it) }.toList()
                if (files.size > 700) {
                    files.sortedBy { Files.getLastModifiedTime(it).toMillis() }
                        .take(files.size - 550)
                        .forEach { Files.deleteIfExists(it) }
                }
            }
        }
    }

    private fun decodePng(bytes: ByteArray): ImageBitmap? = runCatching {
        val img = ImageIO.read(ByteArrayInputStream(bytes)) ?: return@runCatching null
        img.toComposeImageBitmap()
    }.getOrNull()

    private fun tileKey(z: Int, x: Int, y: Int): String = "$z:$x:$y"
}
