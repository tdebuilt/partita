package com.eddyizm.tempus.fork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * Partita fork: a tiny Subsonic server on the loopback address, with an invented library and drawn
 * covers, for the store screenshots.
 */
class FakeSubsonicServer : AutoCloseable {
    class Album(val id: Int, val name: String, val artist: String, val year: Int, val genre: String)

    private val socket = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
    val url = "http://127.0.0.1:${socket.localPort}"

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { client.use(::answer) } }
            }
        }
    }

    override fun close() = socket.close()

    private fun answer(client: Socket) {
        val input = client.getInputStream().bufferedReader()
        val target = input.readLine()?.split(" ")?.getOrNull(1) ?: return
        while (!input.readLine().isNullOrEmpty()) Unit // headers
        val call = target.substringBefore('?').substringAfterLast('/').removeSuffix(".view")
        val query = target.substringAfter('?', "").split("&").associate { it.substringBefore("=") to it.substringAfter("=", "") }
        val cover = call == "getCoverArt"
        val body = if (cover) cover(query["id"].orEmpty()) else json(call, query).toByteArray()
        client.getOutputStream().apply {
            write("HTTP/1.1 200 OK\r\nContent-Type: ${if (cover) "image/png" else "application/json"}\r\n".toByteArray())
            write("Content-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(body)
            flush()
        }
    }

    private fun json(call: String, query: Map<String, String>): String {
        val offset = query["offset"]?.toIntOrNull() ?: 0
        val id = query["id"].orEmpty()
        val content = when (call) {
            "getAlbumList2" -> """"albumList2":{"album":[${if (offset > 0) "" else order(query["type"]).joinToString { albumJson(it) }}]}"""
            "getAlbum" -> ALBUMS.first { "al-${it.id}" == id }.let { """"album":${albumJson(it, songs(it))}""" }
            "getArtists" -> """"artists":{"ignoredArticles":"","index":[{"name":"A","artist":[${ARTISTS.joinToString { artistJson(it) }}]}]}"""
            "getArtist" -> """"artist":${artistJson(ARTISTS.first { artistId(it) == id })}"""
            "getGenres" -> """"genres":{"genre":[${GENRES.entries.joinToString { """{"value":"${it.key}","songCount":${it.value},"albumCount":${it.value / 11}}""" }}]}"""
            "getMusicFolders" -> """"musicFolders":{"musicFolder":[{"id":"1","name":"Music"},{"id":"2","name":"Vinyl"}]}"""
            "getRandomSongs" -> """"randomSongs":{"song":[${ALBUMS.shuffled(Random(3)).take(12).joinToString { songs(it)[it.id % TRACKS.size] }}]}"""
            "getOpenSubsonicExtensions" -> """"openSubsonicExtensions":[]"""
            else -> ""
        }
        val head = """"status":"ok","version":"1.16.1","type":"demo","serverVersion":"1","openSubsonic":true"""
        return """{"subsonic-response":{$head${if (content.isEmpty()) "" else ",$content"}}}"""
    }

    private fun order(type: String?) = when (type) {
        "alphabeticalByName", null -> ALBUMS.sortedBy { it.name }
        else -> ALBUMS.shuffled(Random(type.hashCode()))
    }

    private fun albumJson(album: Album, songs: List<String>? = null): String =
        """{"id":"al-${album.id}","name":"${album.name}","title":"${album.name}","artist":"${album.artist}",""" +
            """"artistId":"${artistId(album.artist)}","coverArt":"al-${album.id}","songCount":${TRACKS.size},"duration":2520,""" +
            """"created":"2026-0${1 + album.id % 9}-12T10:00:00.000Z","year":${album.year},"genre":"${album.genre}"""" +
            (songs?.let { ""","song":[${it.joinToString()}]""" } ?: "") + "}"

    private fun songs(album: Album): List<String> = TRACKS.mapIndexed { i, title ->
        """{"id":"so-${album.id}-$i","parent":"al-${album.id}","isDir":false,"title":"$title","album":"${album.name}",""" +
            """"artist":"${album.artist}","track":${i + 1},"year":${album.year},"genre":"${album.genre}","coverArt":"al-${album.id}",""" +
            """"duration":${175 + i * 37 % 120},"suffix":"flac","bitRate":920,"contentType":"audio/flac","type":"music",""" +
            """"albumId":"al-${album.id}","artistId":"${artistId(album.artist)}"}"""
    }

    private fun artistId(name: String) = "ar-${ARTISTS.indexOf(name)}"

    private fun artistJson(name: String) =
        """{"id":"${artistId(name)}","name":"$name","coverArt":"${artistId(name)}","albumCount":${ALBUMS.count { it.artist == name }}}"""

    /** An abstract cover, always the same for one id. */
    private fun cover(id: String): ByteArray {
        val random = Random(id.hashCode() * 7919)
        val size = 400f
        val bitmap = Bitmap.createBitmap(size.toInt(), size.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hue = random.nextInt(12) * 30f
        fun tone(shift: Float, lightness: Float) = TintMath.fromHsl((hue + shift) % 360f, 0.62f, lightness)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, size, size, tone(0f, 0.22f), tone(40f, 0.46f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, size, size, paint)
        paint.shader = null
        when (random.nextInt(5)) {
            0 -> { // sun and hills
                paint.color = tone(60f, 0.72f)
                canvas.drawCircle(size * (0.3f + random.nextFloat() * 0.4f), 150f, 70f, paint)
                for (k in 0..2) {
                    paint.color = tone(200f, 0.34f - k * 0.09f)
                    val path = Path().apply {
                        moveTo(0f, 250f + k * 45)
                        cubicTo(120f, 170f + k * 50, 240f, 330f + k * 30, size, 220f + k * 50)
                        lineTo(size, size); lineTo(0f, size); close()
                    }
                    canvas.drawPath(path, paint)
                }
            }
            1 -> for (k in 6 downTo 1) { // rings
                paint.color = tone(k * 22f, 0.25f + k * 0.07f)
                canvas.drawCircle(size / 2, size / 2, k * 28f, paint)
            }
            2 -> for (k in 0..7) { // bars
                paint.color = tone(k * 14f, 0.40f + k % 3 * 0.14f)
                val height = 80f + random.nextFloat() * 240f
                canvas.drawRoundRect(40f + k * 41, (size - height) / 2, 66f + k * 41, (size + height) / 2, 13f, 13f, paint)
            }
            3 -> for (x in 0..3) for (y in 0..3) { // quarter circles
                paint.color = tone(random.nextInt(4) * 35f, 0.35f + random.nextFloat() * 0.35f)
                canvas.save()
                canvas.clipRect(x * 100f, y * 100f, x * 100f + 100, y * 100f + 100)
                canvas.drawCircle(x * 100f + 100 * random.nextInt(2), y * 100f + 100 * random.nextInt(2), 100f, paint)
                canvas.restore()
            }
            else -> { // overlapping discs
                paint.color = tone(150f, 0.60f); paint.alpha = 200
                canvas.drawCircle(150f, 170f, 105f, paint)
                paint.color = tone(30f, 0.66f); paint.alpha = 200
                canvas.drawCircle(250f, 235f, 105f, paint)
            }
        }
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    companion object {
        private val TRACKS = listOf(
            "First Light", "Glass Houses", "Northbound", "Slow Orbit", "Paper Boats", "Undertow",
            "Copper Sky", "Half Remembered", "The Long Way Round", "Last Train Home",
        )

        val ALBUMS = listOf(
            "Afterglow Station|Velvet Meridian|2021|Synthpop", "Amber Rooms|Nina Aldervane|2018|Jazz",
            "Atlas of Small Things|The Tin Orchards|2015|Folk", "Blue Hour Radio|Kilo Parade|2023|House",
            "Borrowed Weather|Marlow Finch Trio|2012|Jazz", "Cartography|Oslo Arcade|2019|Techno",
            "City Without Maps|Harbour Lanterns|2009|Rock", "Cold Coffee Blues|Dusty Verrall|2004|Blues",
            "Daylight Savings|Kilo Parade|2020|House", "Driftwood Letters|The Tin Orchards|2017|Folk",
            "Echo Garden|Velvet Meridian|2024|Synthpop", "Electric Orchard|Oslo Arcade|2022|Techno",
            "Far From the Coast|Harbour Lanterns|2013|Rock", "Feather and Iron|Saint Corvid|2016|Metal",
            "Golden Static|Juno Belfry|2022|Pop", "Green Line|Marlow Finch Trio|2019|Jazz",
            "Hollow Moon|Saint Corvid|2020|Metal", "Indigo Motel|Juno Belfry|2024|Pop",
            "Kites Over Concrete|Rue Tamarin|2018|Rap", "Lighthouse Keeping|Harbour Lanterns|2017|Rock",
            "Midnight Ferry|Nina Aldervane|2021|Jazz", "Neon Tide|Velvet Meridian|2018|Synthpop",
            "Open Windows|Juno Belfry|2019|Pop", "Parallel Summers|Kilo Parade|2025|House",
            "Quiet Machines|Oslo Arcade|2016|Techno", "Red Clay Road|Dusty Verrall|2011|Blues",
            "Salt and Cinder|Saint Corvid|2023|Metal", "Second Sunrise|Rue Tamarin|2022|Rap",
            "Tall Grass|The Tin Orchards|2021|Folk", "Winter Gardens|Nina Aldervane|2015|Jazz",
        ).mapIndexed { i, line -> line.split("|").let { Album(i + 1, it[0], it[1], it[2].toInt(), it[3]) } }

        val ARTISTS = ALBUMS.map { it.artist }.distinct().sorted()

        /** Names of the genre families the Library screen knows, so it shows them grouped. */
        private val GENRES = linkedMapOf(
            "Rock" to 1840, "Pop" to 1525, "Reggae" to 410, "Dance 90's" to 388, "House" to 640, "Deep House" to 310,
            "Techno" to 455, "Trance" to 190, "EDM" to 140, "Synthpop & new wave" to 372, "Dance-pop" to 205,
            "Punk" to 260, "Pop rock" to 335, "Rap" to 520, "R&B" to 285, "Soul & funk" to 430, "Jazz" to 615,
            "Blues" to 240, "Ambient" to 175, "Soundtrack" to 320, "Folk" to 265,
        )
    }
}
