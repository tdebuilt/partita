// Partita fork: Library screen logic, kept free of Android types so it can be unit tested.
package com.eddyizm.tempus.fork.library

import com.eddyizm.tempus.fork.TintMath
import com.eddyizm.tempus.subsonic.models.AlbumID3
import com.eddyizm.tempus.subsonic.models.Genre
import java.text.Normalizer
import java.util.Date
import java.util.Random
import kotlin.math.abs

enum class LibraryTab { ALBUMS, ARTISTS, GENRES, PLAYLISTS }

/** Tile size as stored in the `tile_size` preference: 2 (XL) to 6 (SX), or LIST. */
object TileColumns {
    const val LIST = 0
    const val DEFAULT = 3

    /** Every grid has one column per unit of tile size: XL 2, L 3, M 4, S 5, SX 6. */
    @JvmStatic
    fun columns(tileSize: Int): Int = tileSize.coerceIn(2, 6)

    /** Genre cards hold a name, so they stay wide: 2 columns up to L, 3 above. */
    @JvmStatic
    fun genreColumns(tileSize: Int): Int = if (columns(tileSize) <= 3) 2 else 3
}

/**
 * The seven sort chips of the Albums tab. [defaultDescending] is the direction a first tap gives:
 * newest, most played and latest year first, names from A to Z.
 */
enum class AlbumSort(val defaultDescending: Boolean) {
    NAME(false),
    ADDED(true),
    PLAYED(true),
    MOST_PLAYED(true),
    YEAR(true),
    ARTIST(false),
    RANDOM(false);

    companion object {
        @JvmStatic
        fun fromKey(key: String?): AlbumSort = entries.firstOrNull { it.name == key } ?: NAME
    }
}

object AlbumSorter {
    private val byName: Comparator<String> = Comparator { a, b -> foldForSort(a).compareTo(foldForSort(b)) }

    /**
     * Sorts a copy of [albums]. An album with no value for the key (no year, no date added, never
     * played) goes to the end in both directions, so reversing never puts the gaps on top.
     */
    @JvmStatic
    fun sort(albums: List<AlbumID3>, sort: AlbumSort, descending: Boolean, seed: Long): List<AlbumID3> {
        if (sort == AlbumSort.RANDOM) {
            return albums.toMutableList().also { it.shuffle(Random(seed)) }
        }

        val (present, missing) = albums.partition { hasKey(it, sort) }
        val comparator = comparatorFor(sort)
        val sorted = present.sortedWith(if (descending) comparator.reversed() else comparator)
        return sorted + missing.sortedWith(Comparator { a, b -> byName.compare(a.name ?: "", b.name ?: "") })
    }

    private fun hasKey(album: AlbumID3, sort: AlbumSort): Boolean = when (sort) {
        AlbumSort.ADDED -> isSet(album.created)
        AlbumSort.PLAYED -> isSet(album.played)
        AlbumSort.MOST_PLAYED -> (album.playCount ?: 0L) > 0L
        AlbumSort.YEAR -> album.year > 0
        AlbumSort.ARTIST -> !album.artist.isNullOrBlank()
        AlbumSort.NAME, AlbumSort.RANDOM -> true
    }

    // The server reports "never" as the epoch on some fields.
    private fun isSet(date: Date?): Boolean = date != null && date.time > 0L

    private fun comparatorFor(sort: AlbumSort): Comparator<AlbumID3> {
        val name = Comparator<AlbumID3> { a, b -> byName.compare(a.name ?: "", b.name ?: "") }
        return when (sort) {
            AlbumSort.ADDED -> compareBy<AlbumID3> { it.created!!.time }.then(name)
            AlbumSort.PLAYED -> compareBy<AlbumID3> { it.played!!.time }.then(name)
            AlbumSort.MOST_PLAYED -> compareBy<AlbumID3> { it.playCount ?: 0L }.then(name)
            AlbumSort.YEAR -> compareBy<AlbumID3> { it.year }.then(name)
            // An artist's albums stay in release order whichever way the artists run.
            AlbumSort.ARTIST -> Comparator { a, b ->
                val byArtist = byName.compare(a.artist ?: "", b.artist ?: "")
                if (byArtist != 0) byArtist else a.year.compareTo(b.year)
            }
            AlbumSort.NAME, AlbumSort.RANDOM -> name
        }
    }

    /** Case and accent insensitive key: "Écho" sorts with "echo". */
    @JvmStatic
    fun foldForSort(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .trim()
}

/** Letters of the side index: '#' for anything that does not start with a letter, then A to Z. */
object AlphabetIndex {
    @JvmField
    val LETTERS: List<Char> = listOf('#') + ('A'..'Z').toList()

    @JvmStatic
    fun letterOf(name: String?): Char {
        val first = AlbumSorter.foldForSort(name ?: "").firstOrNull() ?: return '#'
        val upper = first.uppercaseChar()
        return if (upper in 'A'..'Z') upper else '#'
    }

    /**
     * Position to jump to for [letter] in a list whose items start with [letters], sorted A to Z
     * or Z to A. A letter with no item lands on the next one in reading order, and past the end on
     * the last item.
     */
    @JvmStatic
    fun positionFor(letter: Char, letters: List<Char>, descending: Boolean): Int {
        if (letters.isEmpty()) return 0
        val target = LETTERS.indexOf(letter)
        var last = letters.size - 1
        for ((position, itemLetter) in letters.withIndex()) {
            val rank = LETTERS.indexOf(itemLetter)
            if (rank < 0) continue // [NONE]: a title or tile the index does not point at
            last = position
            if (if (descending) rank <= target else rank >= target) return position
        }
        return last
    }

    /** Letter of an item the index never lands on (the Genres tab's titles, tiles and chips). */
    const val NONE: Char = '\u0000'
}

/**
 * A genre as the Genres tab shows it. Spelling variants of one name ("Synth-Pop", "Synth Pop",
 * "Synthpop") are merged: [head] is the variant with the most tracks, [songCount] the sum, and
 * [variants] every name to ask the server for.
 */
data class GenreEntry(val head: Genre, val songCount: Int, val variants: List<String>) {
    val name: String get() = head.genre ?: ""
}

/**
 * Section title of the Genres tab: Melodia's families, its sub-genres, the genres it does not know, or,
 * in a library without its families, the fullest genres.
 */
data class GenreHeader(val kind: Kind) {
    enum class Kind { FAMILIES, SUBGENRES, OTHERS, TOP }
}

/** A coloured genre tile. */
data class GenreTile(val entry: GenreEntry)

/** A full-width block of genre chips, under a small [title] when it has one. */
data class GenreChips(val entries: List<GenreEntry>, val title: String? = null)

/** A group of Melodia's sub-genres and the families they belong to. */
data class SubgenreGroup(val families: List<String>, val subgenres: List<String>)

/**
 * Melodia's genres (its `app/genres.py`): the 11 families its playlists follow, then its 22 sub-genres
 * grouped by family. The electronic sub-genres belong to two families, so a group can name two.
 * Navidrome's genre list is flat: this table is the only place the hierarchy comes from.
 */
object MelodiaGenres {
    @JvmField
    val FAMILIES: List<String> = listOf(
        "Électro & House", "Dance 90's", "Pop", "Rock", "Hip-hop & R&B", "Reggae", "Latino & tropical",
        "Classique", "Lounge & chill", "Chanson & fête", "Soul & jazz",
    )

    @JvmField
    val SUBGENRES: List<SubgenreGroup> = listOf(
        SubgenreGroup(
            listOf("Électro & House", "Dance 90's"),
            listOf("House", "Deep House", "Progressive House", "Electro House", "EDM", "Techno", "Trance", "Eurodance", "Big Beat & breaks"),
        ),
        SubgenreGroup(listOf("Pop"), listOf("Pop indé", "Folk & country", "Synthpop & new wave", "Dance-pop")),
        SubgenreGroup(listOf("Rock"), listOf("Rock alternatif", "Rock classique", "Pop rock", "Métal", "Punk")),
        SubgenreGroup(listOf("Hip-hop & R&B"), listOf("Rap", "R&B")),
        SubgenreGroup(listOf("Soul & jazz"), listOf("Soul & funk", "Jazz")),
    )
}

object GenreMerger {
    private val separators = Regex("[\\s.\\-]+")

    /** Same key for names that differ only by case, accents, spaces, hyphens or dots. */
    @JvmStatic
    fun spellingKey(name: String): String = AlbumSorter.foldForSort(name).replace(separators, "")

    @JvmStatic
    fun merge(genres: List<Genre>): List<GenreEntry> =
        genres.filter { !it.genre.isNullOrBlank() }
            .groupBy { spellingKey(it.genre!!) }
            .values
            .map { group ->
                val head = group.sortedWith(compareByDescending<Genre> { it.songCount }.thenBy { AlbumSorter.foldForSort(it.genre!!) }).first()
                GenreEntry(head, group.sumOf { it.songCount }, group.map { it.genre!! })
            }
}

/**
 * Genres tab, for Melodia's 33 genres: its families as coloured tiles, then its sub-genres as chips in
 * groups titled by their families, then any genre it does not know, A to Z. Tiles and chips run from
 * the fullest. A library without any of the families gets its fullest genres as tiles (four rows) and
 * the rest as chips; one that fits in the tiles gets the tiles alone.
 */
object GenreLayout {
    /** Chips per block, so a long list still recycles. */
    private const val RUN = 40

    private val fullestFirst = compareByDescending<GenreEntry> { it.songCount }.thenBy { AlbumSorter.foldForSort(it.name) }
    private val familyKeys = MelodiaGenres.FAMILIES.map { GenreMerger.spellingKey(it) }.toSet()

    @JvmStatic
    fun topCount(columns: Int): Int = columns * 4

    @JvmStatic
    fun build(genres: List<Genre>, columns: Int): List<Any> {
        val entries = GenreMerger.merge(genres).sortedWith(fullestFirst)
        val families = entries.filter { GenreMerger.spellingKey(it.name) in familyKeys }
        if (families.isEmpty()) return fullest(entries, columns)

        val byKey = entries.associateBy { GenreMerger.spellingKey(it.name) }
        val placed = families.toMutableSet()
        val groups = MelodiaGenres.SUBGENRES.mapNotNull { group ->
            val found = group.subgenres.mapNotNull { byKey[GenreMerger.spellingKey(it)] }.sortedWith(fullestFirst)
            placed += found
            if (found.isEmpty()) null else GenreChips(found, group.families.joinToString(" · "))
        }
        val others = entries.filter { it !in placed }

        val items = mutableListOf<Any>(GenreHeader(GenreHeader.Kind.FAMILIES))
        families.mapTo(items) { GenreTile(it) }
        if (groups.isNotEmpty()) {
            items.add(GenreHeader(GenreHeader.Kind.SUBGENRES))
            items.addAll(groups)
        }
        if (others.isNotEmpty()) {
            items.add(GenreHeader(GenreHeader.Kind.OTHERS))
            items.addAll(runs(others))
        }
        return items
    }

    private fun fullest(entries: List<GenreEntry>, columns: Int): List<Any> {
        val top = topCount(columns)
        if (entries.size <= top) return entries.map { GenreTile(it) }
        return listOf(GenreHeader(GenreHeader.Kind.TOP)) + entries.take(top).map { GenreTile(it) } +
            GenreHeader(GenreHeader.Kind.OTHERS) + runs(entries.drop(top))
    }

    /** A to Z, in blocks of [RUN]. */
    private fun runs(entries: List<GenreEntry>): List<GenreChips> =
        entries.sortedBy { AlbumSorter.foldForSort(it.name) }.chunked(RUN).map { GenreChips(it) }
}

/** Colours of a genre tile: a hue taken from the name, the same on every device and every day. */
object GenreColors {
    private const val WHITE = 0xFFFFFFFF.toInt()

    /** Text of the tile subtitle is white at this opacity. */
    const val SUBTITLE_ALPHA = 0.85f

    /** One of 12 hues, 30 degrees apart (same formula as the mockup). */
    @JvmStatic
    fun hue(name: String): Float = abs(name.hashCode() % 12) * 30f + 8f

    /**
     * Start (top left) and end (bottom right) of the tile gradient. The start is the lightest
     * point; it is darkened until the subtitle keeps 4.5:1, which yellow hues need.
     */
    @JvmStatic
    fun tile(name: String): IntArray {
        val h = hue(name)
        var lightness = 0.42f
        var start = TintMath.fromHsl(h, 0.55f, lightness)
        while (TintMath.contrast(TintMath.blend(WHITE, start, SUBTITLE_ALPHA), start) < 4.5 && lightness > 0.1f) {
            lightness -= 0.02f
            start = TintMath.fromHsl(h, 0.55f, lightness)
        }
        return intArrayOf(start, TintMath.fromHsl((h + 35f) % 360f, 0.60f, 0.20f))
    }
}
