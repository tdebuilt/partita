package com.eddyizm.tempus.fork.library

import com.eddyizm.tempus.fork.TintMath
import com.eddyizm.tempus.subsonic.models.Genre
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GenreLayoutTest {

    private fun genre(name: String, tracks: Int) = Genre(genre = name, songCount = tracks, albumCount = 1)
    private fun tileNames(items: List<Any>) = items.filterIsInstance<GenreTile>().map { it.entry.name }
    private fun chipNames(block: Any) = (block as GenreChips).entries.map { it.name }

    /** A Melodia library: a few families and sub-genres, one genre it does not know. */
    private val melodia = listOf(
        genre("Électro & House", 636), genre("Rock", 246), genre("Dance 90's", 229), genre("Reggae", 32),
        genre("House", 202), genre("Eurodance", 108), genre("Trance", 60),
        genre("Rock alternatif", 109), genre("Punk", 13), genre("Rap", 79), genre("À classer", 4),
    )

    @Test
    fun melodiaTableHasItsElevenFamiliesAndTwentyTwoSubgenres() {
        assertEquals(11, MelodiaGenres.FAMILIES.size)
        val subgenres = MelodiaGenres.SUBGENRES.flatMap { it.subgenres }
        assertEquals(22, subgenres.size)
        assertEquals(22, subgenres.toSet().size)
        assertTrue(MelodiaGenres.SUBGENRES.flatMap { it.families }.all { it in MelodiaGenres.FAMILIES })
    }

    @Test
    fun familiesAreTilesThenSubgenresInGroupsThenTheOthers() {
        val items = GenreLayout.build(melodia, 2)

        assertEquals(GenreHeader(GenreHeader.Kind.FAMILIES), items[0])
        assertEquals(listOf("Électro & House", "Rock", "Dance 90's", "Reggae"), tileNames(items))
        assertEquals(GenreHeader(GenreHeader.Kind.SUBGENRES), items[5])
        val groups = items.subList(6, 9).map { it as GenreChips }
        assertEquals(listOf("Électro & House · Dance 90's", "Rock", "Hip-hop & R&B"), groups.map { it.title })
        assertEquals(listOf("House", "Eurodance", "Trance"), chipNames(groups[0]))
        assertEquals(listOf("Rock alternatif", "Punk"), chipNames(groups[1]))
        assertEquals(GenreHeader(GenreHeader.Kind.OTHERS), items[9])
        assertEquals(listOf("À classer"), chipNames(items[10]))
        assertEquals(11, items.size)
    }

    @Test
    fun aGroupWithoutAnyOfItsSubgenresAndAnEmptySectionAreLeftOut() {
        val items = GenreLayout.build(listOf(genre("Pop", 10), genre("Reggae", 5), genre("Rap", 3)), 2)
        assertEquals(listOf("Hip-hop & R&B"), items.filterIsInstance<GenreChips>().map { it.title })
        assertTrue(GenreHeader(GenreHeader.Kind.OTHERS) !in items)

        val familiesOnly = GenreLayout.build(listOf(genre("Pop", 10), genre("Reggae", 5)), 2)
        assertEquals(GenreHeader(GenreHeader.Kind.FAMILIES), familiesOnly[0])
        assertEquals(listOf("Pop", "Reggae"), tileNames(familiesOnly))
        assertEquals(3, familiesOnly.size)
    }

    @Test
    fun namesMatchTheTableWhateverTheirCase() {
        // Navidrome keeps the spelling of the first file it saw ("Edm", "Rock Alternatif").
        val items = GenreLayout.build(listOf(genre("rock", 9), genre("Edm", 49), genre("Rock Alternatif", 3)), 2)
        assertEquals(listOf("rock"), tileNames(items))
        assertEquals(listOf("Électro & House · Dance 90's", "Rock"), items.filterIsInstance<GenreChips>().map { it.title })
        assertTrue(GenreHeader(GenreHeader.Kind.OTHERS) !in items)
    }

    @Test
    fun othersRunAtoZInBlocksSoTheListRecycles() {
        val others = (1..100).map { genre("Genre %03d".format(it), it) }
        val blocks = GenreLayout.build(others + genre("Pop", 1), 2).filterIsInstance<GenreChips>()
        assertEquals(listOf(40, 40, 20), blocks.map { it.entries.size })
        assertEquals("Genre 001", blocks.first().entries.first().name)
        assertTrue(blocks.all { it.title == null })
    }

    @Test
    fun withoutAnyFamilyTheFullestGenresAreTilesAndTheRestChips() {
        val few = GenreLayout.build(listOf(genre("Jazz", 3), genre("Blues", 30), genre("Swing", 30)), 2)
        assertEquals(listOf("Blues", "Swing", "Jazz"), tileNames(few))
        assertEquals(3, few.size)

        val many = (1..12).map { genre("G%02d".format(it), it) } + genre("ambient", 2)
        val items = GenreLayout.build(many, 2)
        assertEquals(GenreHeader(GenreHeader.Kind.TOP), items[0])
        assertEquals(listOf("G12", "G11", "G10", "G09", "G08", "G07", "G06", "G05"), tileNames(items))
        assertEquals(GenreHeader(GenreHeader.Kind.OTHERS), items[9])
        assertEquals(listOf("ambient", "G01", "G02", "G03", "G04"), chipNames(items[10]))

        assertEquals(12, tileNames(GenreLayout.build((1..20).map { genre("G$it", it) }, 3)).size)
    }

    @Test
    fun spellingVariantsMergeUnderTheFullestName() {
        val entries = GenreMerger.merge(
            listOf(genre("Synth-Pop", 16), genre("Synth Pop", 1), genre("Synthpop", 1), genre("Électro & House", 624), genre("Electro House", 48), genre("Top 40", 5), genre("Top40", 1), genre("", 3))
        )
        val synth = entries.single { it.name == "Synth-Pop" }
        assertEquals(18, synth.songCount)
        assertEquals(listOf("Synth-Pop", "Synth Pop", "Synthpop"), synth.variants)
        // "&" keeps its meaning: a broad category is not a sub-genre.
        assertEquals(listOf("Électro & House"), entries.single { it.name == "Électro & House" }.variants)
        assertEquals(listOf("Electro House"), entries.single { it.name == "Electro House" }.variants)
        assertEquals(6, entries.single { it.name == "Top 40" }.songCount)
        assertEquals(4, entries.size)
    }

    @Test
    fun tileColoursAreStableAndReadableForEveryHue() {
        assertArrayEquals(GenreColors.tile("Rock"), GenreColors.tile("Rock"))
        val white = 0xFFFFFFFF.toInt()
        // One name per hue step, found by search, so all 12 hues are checked.
        val names = (0 until 12).map { step -> generateSequence(0) { it + 1 }.map { "genre$it" }.first { GenreColors.hue(it) == step * 30f + 8f } }
        for (name in names) {
            val (start, end) = GenreColors.tile(name).let { it[0] to it[1] }
            assertTrue("$name start", TintMath.contrast(TintMath.blend(white, start, GenreColors.SUBTITLE_ALPHA), start) >= 4.5)
            assertTrue("$name title", TintMath.contrast(white, start) >= 4.5)
            assertTrue("$name end", TintMath.contrast(TintMath.blend(white, end, GenreColors.SUBTITLE_ALPHA), end) >= 4.5)
        }
    }
}
