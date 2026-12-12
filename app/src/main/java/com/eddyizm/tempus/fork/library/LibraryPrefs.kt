// Partita fork: what the Library screen remembers between visits and app launches.
package com.eddyizm.tempus.fork.library

import com.eddyizm.tempus.App

object LibraryPrefs {
    // Shared with the Settings screen, which offers the same sizes (without the list).
    private const val TILE_SIZE = "tile_size"
    private const val VIEW_LIST = "fork_library_view_list"
    private const val TAB = "fork_library_tab"
    private const val ALBUM_SORT = "fork_library_album_sort"
    private const val ALBUM_DESCENDING = "fork_library_album_descending"
    private const val RANDOM_SEED = "fork_library_random_seed"
    private const val POSITION = "fork_library_position_"
    private const val OFFSET = "fork_library_offset_"

    private val prefs get() = App.getInstance().preferences

    /** 2 (XL) to 6 (SX), or [TileColumns.LIST]. */
    @JvmStatic
    var tileSize: Int
        get() {
            if (prefs.getBoolean(VIEW_LIST, false)) return TileColumns.LIST
            val stored = prefs.getString(TILE_SIZE, null)?.toIntOrNull() ?: TileColumns.DEFAULT
            return stored.coerceIn(2, 6)
        }
        set(value) {
            val editor = prefs.edit().putBoolean(VIEW_LIST, value == TileColumns.LIST)
            if (value != TileColumns.LIST) editor.putString(TILE_SIZE, value.coerceIn(2, 6).toString())
            editor.apply()
        }

    /** The grid size behind the list: genres keep a grid whatever the view. */
    @JvmStatic
    val gridTileSize: Int
        get() = (prefs.getString(TILE_SIZE, null)?.toIntOrNull() ?: TileColumns.DEFAULT).coerceIn(2, 6)

    @JvmStatic
    var tab: LibraryTab
        get() = LibraryTab.entries.firstOrNull { it.name == prefs.getString(TAB, null) } ?: LibraryTab.ALBUMS
        set(value) = prefs.edit().putString(TAB, value.name).apply()

    @JvmStatic
    var albumSort: AlbumSort
        get() = AlbumSort.fromKey(prefs.getString(ALBUM_SORT, null))
        set(value) = prefs.edit().putString(ALBUM_SORT, value.name).apply()

    @JvmStatic
    var albumDescending: Boolean
        get() = prefs.getBoolean(ALBUM_DESCENDING, albumSort.defaultDescending)
        set(value) = prefs.edit().putBoolean(ALBUM_DESCENDING, value).apply()

    @JvmStatic
    var randomSeed: Long
        get() = prefs.getLong(RANDOM_SEED, 1L)
        set(value) = prefs.edit().putLong(RANDOM_SEED, value).apply()

    @JvmStatic
    fun position(tab: LibraryTab): Int = prefs.getInt(POSITION + tab.name, 0)

    @JvmStatic
    fun offset(tab: LibraryTab): Int = prefs.getInt(OFFSET + tab.name, 0)

    @JvmStatic
    fun savePosition(tab: LibraryTab, position: Int, offset: Int) {
        prefs.edit().putInt(POSITION + tab.name, position).putInt(OFFSET + tab.name, offset).apply()
    }
}
