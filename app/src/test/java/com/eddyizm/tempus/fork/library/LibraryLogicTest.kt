package com.eddyizm.tempus.fork.library

import com.eddyizm.tempus.subsonic.models.AlbumID3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Date

class LibraryLogicTest {

    private fun album(
        name: String,
        artist: String? = "Artist",
        year: Int = 0,
        created: Date? = null,
        played: Date? = Date(0),
        playCount: Long? = 0,
    ) = AlbumID3(name = name, artist = artist, year = year, created = created, played = played, playCount = playCount)

    private fun names(albums: List<AlbumID3>) = albums.map { it.name }

    @Test
    fun columnsFollowTileSize() {
        assertEquals(listOf(2, 3, 4, 5, 6), (2..6).map { TileColumns.columns(it) })
        assertEquals(2, TileColumns.columns(1))
        assertEquals(6, TileColumns.columns(9))
    }

    @Test
    fun genreColumnsAreTwoUpToLargeThenThree() {
        assertEquals(listOf(2, 2, 3, 3, 3), (2..6).map { TileColumns.genreColumns(it) })
    }

    @Test
    fun firstTapDirections() {
        assertEquals(false, AlbumSort.NAME.defaultDescending)
        assertEquals(false, AlbumSort.ARTIST.defaultDescending)
        assertEquals(true, AlbumSort.ADDED.defaultDescending)
        assertEquals(true, AlbumSort.PLAYED.defaultDescending)
        assertEquals(true, AlbumSort.MOST_PLAYED.defaultDescending)
        assertEquals(true, AlbumSort.YEAR.defaultDescending)
    }

    @Test
    fun unknownSortKeyFallsBackToName() {
        assertEquals(AlbumSort.NAME, AlbumSort.fromKey("ALBUM_ORDER_BY_NAME"))
        assertEquals(AlbumSort.NAME, AlbumSort.fromKey(null))
        assertEquals(AlbumSort.YEAR, AlbumSort.fromKey("YEAR"))
    }

    @Test
    fun nameSortIgnoresCaseAndAccents() {
        val albums = listOf(album("zinc"), album("Écho"), album("delta"), album("Fable"))
        assertEquals(listOf("delta", "Écho", "Fable", "zinc"), names(AlbumSorter.sort(albums, AlbumSort.NAME, false, 0)))
        assertEquals(listOf("zinc", "Fable", "Écho", "delta"), names(AlbumSorter.sort(albums, AlbumSort.NAME, true, 0)))
    }

    @Test
    fun yearSortKeepsUnknownYearsLastBothWays() {
        val albums = listOf(album("a", year = 2001), album("b"), album("c", year = 2019), album("d", year = 1990))
        assertEquals(listOf("c", "a", "d", "b"), names(AlbumSorter.sort(albums, AlbumSort.YEAR, true, 0)))
        assertEquals(listOf("d", "a", "c", "b"), names(AlbumSorter.sort(albums, AlbumSort.YEAR, false, 0)))
    }

    @Test
    fun addedSortKeepsMissingDatesLast() {
        val albums = listOf(album("old", created = Date(1000)), album("none"), album("new", created = Date(5000)))
        assertEquals(listOf("new", "old", "none"), names(AlbumSorter.sort(albums, AlbumSort.ADDED, true, 0)))
        assertEquals(listOf("old", "new", "none"), names(AlbumSorter.sort(albums, AlbumSort.ADDED, false, 0)))
    }

    @Test
    fun playedSortTreatsEpochAsNeverPlayed() {
        val albums = listOf(album("never"), album("nullDate", played = null), album("late", played = Date(9000)), album("early", played = Date(10)))
        assertEquals(listOf("late", "early", "never", "nullDate"), names(AlbumSorter.sort(albums, AlbumSort.PLAYED, true, 0)))
        assertEquals(listOf("early", "late", "never", "nullDate"), names(AlbumSorter.sort(albums, AlbumSort.PLAYED, false, 0)))
    }

    @Test
    fun mostPlayedKeepsUnplayedLast() {
        val albums = listOf(album("zero"), album("ten", playCount = 10), album("two", playCount = 2), album("nullCount", playCount = null))
        assertEquals(listOf("ten", "two", "nullCount", "zero"), names(AlbumSorter.sort(albums, AlbumSort.MOST_PLAYED, true, 0)))
        assertEquals(listOf("two", "ten", "nullCount", "zero"), names(AlbumSorter.sort(albums, AlbumSort.MOST_PLAYED, false, 0)))
    }

    @Test
    fun artistSortKeepsReleaseOrderWithinArtist() {
        val albums = listOf(
            album("b2", artist = "Beta", year = 2010),
            album("a1", artist = "alpha", year = 2005),
            album("b1", artist = "Beta", year = 2001),
            album("x", artist = null),
        )
        assertEquals(listOf("a1", "b1", "b2", "x"), names(AlbumSorter.sort(albums, AlbumSort.ARTIST, false, 0)))
        assertEquals(listOf("b2", "b1", "a1", "x"), names(AlbumSorter.sort(albums, AlbumSort.ARTIST, true, 0)))
    }

    @Test
    fun randomIsStableForASeedAndChangesWithIt() {
        val albums = (1..30).map { album("a$it") }
        val first = names(AlbumSorter.sort(albums, AlbumSort.RANDOM, false, 7))
        assertEquals(first, names(AlbumSorter.sort(albums, AlbumSort.RANDOM, false, 7)))
        assertNotEquals(first, names(AlbumSorter.sort(albums, AlbumSort.RANDOM, false, 8)))
        assertEquals(albums.size, first.toSet().size)
    }

    @Test
    fun sortDoesNotTouchTheInput() {
        val albums = listOf(album("b"), album("a"))
        AlbumSorter.sort(albums, AlbumSort.NAME, false, 0)
        assertEquals(listOf("b", "a"), names(albums))
    }

    @Test
    fun letterOfFoldsAccentsAndDigits() {
        assertEquals('E', AlphabetIndex.letterOf("Écho"))
        assertEquals('E', AlphabetIndex.letterOf("echo"))
        assertEquals('#', AlphabetIndex.letterOf("1999"))
        assertEquals('#', AlphabetIndex.letterOf("(Untitled)"))
        assertEquals('#', AlphabetIndex.letterOf(null))
        assertEquals('#', AlphabetIndex.letterOf(""))
        assertEquals('C', AlphabetIndex.letterOf("  Ça"))
    }

    @Test
    fun positionForAscending() {
        val letters = listOf('#', 'A', 'A', 'C', 'F')
        assertEquals(0, AlphabetIndex.positionFor('#', letters, false))
        assertEquals(1, AlphabetIndex.positionFor('A', letters, false))
        assertEquals(3, AlphabetIndex.positionFor('B', letters, false))
        assertEquals(4, AlphabetIndex.positionFor('D', letters, false))
        assertEquals(4, AlphabetIndex.positionFor('Z', letters, false))
    }

    @Test
    fun positionForDescending() {
        val letters = listOf('F', 'C', 'A', 'A', '#')
        assertEquals(0, AlphabetIndex.positionFor('Z', letters, true))
        assertEquals(1, AlphabetIndex.positionFor('D', letters, true))
        assertEquals(2, AlphabetIndex.positionFor('A', letters, true))
        assertEquals(4, AlphabetIndex.positionFor('#', letters, true))
        assertEquals(0, AlphabetIndex.positionFor('A', emptyList(), true))
    }

    @Test
    fun positionForSkipsItemsTheIndexDoesNotPointAt() {
        val none = AlphabetIndex.NONE
        // Items the index does not point at first, then one per letter.
        val letters = listOf(none, none, none, '#', 'A', 'C')
        assertEquals(3, AlphabetIndex.positionFor('#', letters, false))
        assertEquals(5, AlphabetIndex.positionFor('B', letters, false))
        assertEquals(5, AlphabetIndex.positionFor('Z', letters, false))
        val reversed = listOf(none, none, 'C', 'A', '#')
        assertEquals(2, AlphabetIndex.positionFor('Z', reversed, true))
        assertEquals(4, AlphabetIndex.positionFor('#', reversed, true))
    }
}
