// Partita fork: Library screen. Replaces upstream's LibraryFragment in the navigation graph; the
// upstream class stays in the tree, unused, so upstream merges keep applying cleanly.
package com.eddyizm.tempus.fork.library

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import androidx.navigation.Navigation
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.eddyizm.tempus.BuildConfig
import com.eddyizm.tempus.R
import com.eddyizm.tempus.fork.CoverTint
import com.eddyizm.tempus.fork.TintMath
import com.eddyizm.tempus.helper.recyclerview.GridItemDecoration
import com.eddyizm.tempus.interfaces.ClickCallback
import com.eddyizm.tempus.repository.GenreRepository
import com.eddyizm.tempus.repository.PlaylistRepository
import com.eddyizm.tempus.subsonic.models.AlbumID3
import com.eddyizm.tempus.subsonic.models.ArtistID3
import com.eddyizm.tempus.subsonic.models.Genre
import com.eddyizm.tempus.subsonic.models.MusicFolder
import com.eddyizm.tempus.subsonic.models.Playlist
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.ui.dialog.PlaylistEditorDialog
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.TileSizeManager
import com.eddyizm.tempus.viewmodel.AlbumCatalogueViewModel
import com.eddyizm.tempus.viewmodel.ArtistCatalogueViewModel
import com.eddyizm.tempus.viewmodel.LibraryViewModel
import com.eddyizm.tempus.viewmodel.MainViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class ForkLibraryFragment : Fragment(), ClickCallback {

    private lateinit var activity: MainActivity
    private lateinit var albumViewModel: AlbumCatalogueViewModel
    private lateinit var artistViewModel: ArtistCatalogueViewModel
    private lateinit var libraryViewModel: LibraryViewModel
    private lateinit var mainViewModel: MainViewModel

    private var grid: RecyclerView? = null
    private var index: AlphabetIndexView? = null
    private var progress: ProgressBar? = null
    private var empty: TextView? = null
    private var refresh: SwipeRefreshLayout? = null
    private var sortScroll: View? = null
    private var sortGroup: ChipGroup? = null
    private var decoration: RecyclerView.ItemDecoration? = null
    private lateinit var adapter: LibraryAdapter

    private var tab = LibraryTab.ALBUMS
    private var albums: List<AlbumID3> = emptyList()
    private var artists: List<ArtistID3> = emptyList()
    private var genres: List<Genre> = emptyList()
    private var playlists: List<Playlist> = emptyList()
    private var musicFolders: List<MusicFolder> = emptyList()
    private var albumsLoading = false

    /** Tabs whose data has been asked for, and tabs whose data has come back at least once. */
    private val requested = mutableSetOf<LibraryTab>()
    private val arrived = mutableSetOf<LibraryTab>()
    private var genreData: LiveData<List<Genre>>? = null
    private var playlistData: LiveData<List<Playlist>>? = null
    private var shownFolderId: String? = null

    /** Tabs whose saved scroll position is still to be applied once their items arrive. */
    private val pendingRestore = mutableSetOf<LibraryTab>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        setHasOptionsMenu(true)
        albumViewModel = ViewModelProvider(requireActivity())[AlbumCatalogueViewModel::class.java]
        artistViewModel = ViewModelProvider(requireActivity())[ArtistCatalogueViewModel::class.java]
        libraryViewModel = ViewModelProvider(requireActivity())[LibraryViewModel::class.java]
        mainViewModel = ViewModelProvider(requireActivity())[MainViewModel::class.java]
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        activity = requireActivity() as MainActivity
        return inflater.inflate(R.layout.fork_fragment_library, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        grid = view.findViewById(R.id.fork_library_grid)
        index = view.findViewById(R.id.fork_library_index)
        progress = view.findViewById(R.id.fork_library_progress)
        empty = view.findViewById(R.id.fork_library_empty)
        refresh = view.findViewById(R.id.fork_library_refresh)
        sortScroll = view.findViewById(R.id.fork_library_sort_scroll)
        sortGroup = view.findViewById(R.id.fork_library_sorts)

        tab = LibraryPrefs.tab
        pendingRestore.addAll(LibraryTab.entries)

        initAppBar(view)
        initTabs(view.findViewById(R.id.fork_library_tabs))
        initSorts()
        initGrid()
        initData()

        initTint(view)

        refresh?.setOnRefreshListener {
            reload()
            refresh?.isRefreshing = false
        }
        render()
    }

    override fun onStart() {
        super.onStart()
        activity.toggleBottomNavigationBarVisibilityOnOrientationChange()
    }

    override fun onPause() {
        super.onPause()
        savePosition()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        grid = null
        index = null
        progress = null
        empty = null
        refresh = null
        sortScroll = null
        sortGroup = null
        decoration = null
    }

    // region App bar and menu

    private fun initAppBar(view: View) {
        val toolbar = view.findViewById<MaterialToolbar>(R.id.toolbar)
        activity.setSupportActionBar(toolbar)
        activity.navigationController.setHamburgerMenuForLandscape(activity, toolbar)
        toolbar.overflowIcon?.setTint(ContextCompat.getColor(requireContext(), R.color.titleTextColor))
    }

    @Deprecated("Fragment menus, as in the rest of the app")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.fork_library_menu, menu)
    }

    @Deprecated("Fragment menus, as in the rest of the app")
    override fun onPrepareOptionsMenu(menu: Menu) {
        // Settings lives in the overflow here; the toolbar fragment adds its own icon.
        menu.findItem(R.id.action_settings)?.isVisible = false
        menu.findItem(R.id.fork_action_tile_size)?.setIcon(
            if (LibraryPrefs.tileSize == TileColumns.LIST) R.drawable.fork_ic_view_list else R.drawable.fork_ic_grid_view
        )
    }

    @Deprecated("Fragment menus, as in the rest of the app")
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.fork_action_tile_size -> showTileSizeSheet()
            R.id.fork_action_folders -> openFolders()
            R.id.fork_action_settings -> activity.navController.navigate(R.id.settingsFragment)
            R.id.fork_action_about -> showAbout()
            else -> return false
        }
        return true
    }

    private fun showTileSizeSheet() {
        val context = requireContext()
        val dialog = BottomSheetDialog(context)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        column.addView(TextView(context).apply {
            setTextAppearance(R.style.TitleLarge)
            text = getString(R.string.fork_tile_size_title)
            setPadding(dp(8), 0, 0, dp(8))
        })

        val current = LibraryPrefs.tileSize
        val choices = listOf(2 to "XL", 3 to "L", 4 to "M", 5 to "S", 6 to "SX", TileColumns.LIST to getString(R.string.fork_tile_list))
        for ((size, label) in choices) {
            val summary = if (size == TileColumns.LIST) getString(R.string.fork_tile_list_summary)
            else resources.getQuantityString(R.plurals.fork_tile_columns, TileColumns.columns(size), TileColumns.columns(size))
            column.addView(RadioButton(context).apply {
                text = "$label  ·  $summary"
                isChecked = size == current
                minHeight = dp(48)
                setOnClickListener {
                    savePosition()
                    LibraryPrefs.tileSize = size
                    TileSizeManager.getInstance().calculateTileSize(context)
                    pendingRestore.add(tab)
                    render()
                    activity.invalidateOptionsMenu()
                    dialog.dismiss()
                }
            })
        }
        dialog.setContentView(column)
        dialog.show()
    }

    private fun openFolders() {
        val folders = musicFolders.filter { it.id != null }
        when {
            folders.isEmpty() -> Toast.makeText(requireContext(), R.string.fork_no_folders, Toast.LENGTH_SHORT).show()
            folders.size == 1 -> onMusicFolderClick(folderBundle(folders[0]))
            else -> MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.fork_menu_folders)
                .setItems(folders.map { it.name ?: it.id }.toTypedArray()) { _, which ->
                    onMusicFolderClick(folderBundle(folders[which]))
                }
                .show()
        }
    }

    private fun folderBundle(folder: MusicFolder) = Bundle().apply { putParcelable(Constants.MUSIC_FOLDER_OBJECT, folder) }

    private fun showAbout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.fork_menu_about)
            .setMessage(getString(R.string.fork_about_message, getString(R.string.fork_app_name), BuildConfig.VERSION_NAME, BuildConfig.FORK_UPSTREAM_VERSION))
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // endregion

    // region Background tint

    /** "Marked" gradient from the playing cover; neutral surface when there is none or it is dull. */
    private fun initTint(view: View) {
        val root = view.findViewById<View>(R.id.fork_library_root)
        // The toolbar sits on the gradient instead of its own surface colour.
        view.findViewById<View>(R.id.appbar)?.let {
            it.setBackgroundColor(Color.TRANSPARENT)
            it.elevation = 0f
        }
        view.findViewById<View>(R.id.toolbar)?.setBackgroundColor(Color.TRANSPARENT)

        val surface = MaterialColors.getColor(root, com.google.android.material.R.attr.colorSurface)
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        CoverTint.color.observe(viewLifecycleOwner) { cover ->
            root.background = if (cover == null) {
                ColorDrawable(surface)
            } else {
                val top = TintMath.gradientTop(cover, dark)
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(top, TintMath.blend(top, surface, 0.45f), surface),
                )
            }
        }
    }

    // endregion

    // region Tabs and sorts

    private fun initTabs(group: ChipGroup) {
        val labels = mapOf(
            LibraryTab.ALBUMS to R.string.library_title_album,
            LibraryTab.ARTISTS to R.string.library_title_artist,
            LibraryTab.GENRES to R.string.library_title_genre,
            LibraryTab.PLAYLISTS to R.string.library_title_playlist,
        )
        for ((libraryTab, label) in labels) {
            val chip = newChip(group, getString(label))
            chip.isChecked = libraryTab == tab
            chip.setOnClickListener {
                if (libraryTab == tab) {
                    grid?.smoothScrollToPosition(0)
                    return@setOnClickListener
                }
                savePosition()
                tab = libraryTab
                LibraryPrefs.tab = libraryTab
                pendingRestore.add(libraryTab)
                ensureLoaded()
                render()
            }
        }
    }

    private val sortLabels = linkedMapOf(
        AlbumSort.NAME to R.string.fork_sort_name,
        AlbumSort.ADDED to R.string.fork_sort_added,
        AlbumSort.PLAYED to R.string.fork_sort_played,
        AlbumSort.MOST_PLAYED to R.string.fork_sort_most_played,
        AlbumSort.YEAR to R.string.fork_sort_year,
        AlbumSort.ARTIST to R.string.fork_sort_artist,
        AlbumSort.RANDOM to R.string.fork_sort_random,
    )

    private fun initSorts() {
        val group = sortGroup ?: return
        for (sort in sortLabels.keys) {
            val chip = newChip(group, "")
            chip.tag = sort
            chip.setOnClickListener { onSortTapped(sort) }
        }
        updateSortChips()
    }

    /** A first tap picks the sort in its default direction; a second reverses it, or reshuffles. */
    private fun onSortTapped(sort: AlbumSort) {
        if (sort == LibraryPrefs.albumSort) {
            if (sort == AlbumSort.RANDOM) LibraryPrefs.randomSeed = System.nanoTime()
            else LibraryPrefs.albumDescending = !LibraryPrefs.albumDescending
        } else {
            LibraryPrefs.albumSort = sort
            LibraryPrefs.albumDescending = sort.defaultDescending
            if (sort == AlbumSort.RANDOM) LibraryPrefs.randomSeed = System.nanoTime()
        }
        updateSortChips()
        render()
        grid?.scrollToPosition(0)
    }

    private fun updateSortChips() {
        val group = sortGroup ?: return
        val active = LibraryPrefs.albumSort
        val descending = LibraryPrefs.albumDescending
        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as Chip
            val sort = chip.tag as AlbumSort
            val label = getString(sortLabels.getValue(sort))
            chip.isChecked = sort == active
            chip.text = when {
                sort != active -> label
                sort == AlbumSort.RANDOM -> "$label ⟳"
                descending -> "$label ↓"
                else -> "$label ↑"
            }
            chip.contentDescription = when {
                sort != active -> label
                sort == AlbumSort.RANDOM -> getString(R.string.fork_sort_reshuffle, label)
                descending -> getString(R.string.fork_sort_descending, label)
                else -> getString(R.string.fork_sort_ascending, label)
            }
        }
    }

    private fun newChip(group: ChipGroup, text: String): Chip {
        val chip = layoutInflater.inflate(R.layout.fork_chip, group, false) as Chip
        chip.text = text
        group.addView(chip)
        return chip
    }

    // endregion

    // region Grid

    private fun initGrid() {
        adapter = LibraryAdapter(this)
        grid?.layoutManager = GridLayoutManager(requireContext(), TileColumns.DEFAULT)
        grid?.adapter = adapter
        index?.listener = AlphabetIndexView.OnLetterListener { letter ->
            val descending = indexDescending()
            val position = AlphabetIndex.positionFor(letter, adapter.letters, descending)
            (grid?.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(position, 0)
        }
    }

    private fun render() {
        val recycler = grid ?: return
        val tileSize = LibraryPrefs.tileSize
        val asList = tileSize == TileColumns.LIST && tab != LibraryTab.GENRES
        val columns = when {
            tab == LibraryTab.GENRES -> TileColumns.genreColumns(LibraryPrefs.gridTileSize)
            asList -> 1
            else -> TileColumns.columns(tileSize)
        }

        (recycler.layoutManager as GridLayoutManager).apply {
            spanCount = columns
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = if (adapter.isFullSpan(position)) columns else 1
            }
        }
        decoration?.let { recycler.removeItemDecoration(it) }
        decoration = if (asList || tab == LibraryTab.GENRES) null else GridItemDecoration(columns, spacingFor(columns), false)
        decoration?.let { recycler.addItemDecoration(it) }

        val items: List<Any> = when (tab) {
            LibraryTab.ALBUMS -> AlbumSorter.sort(albums, LibraryPrefs.albumSort, LibraryPrefs.albumDescending, LibraryPrefs.randomSeed)
            LibraryTab.ARTISTS -> artists.sortedBy { AlbumSorter.foldForSort(it.name ?: "") }
            LibraryTab.GENRES -> GenreLayout.build(genres, columns)
            LibraryTab.PLAYLISTS -> playlists.sortedBy { AlbumSorter.foldForSort(it.name ?: "") }
        }
        adapter.submit(items, asList)

        sortScroll?.visibility = if (tab == LibraryTab.ALBUMS) View.VISIBLE else View.GONE

        val showIndex = items.size > 1 && when (tab) {
            LibraryTab.ARTISTS -> true
            LibraryTab.ALBUMS -> LibraryPrefs.albumSort == AlbumSort.NAME
            // Genres: 33 of them in three sections, nothing an index would help find.
            LibraryTab.GENRES, LibraryTab.PLAYLISTS -> false
        }
        index?.visibility = if (showIndex) View.VISIBLE else View.GONE
        if (showIndex) index?.setLetters(adapter.letters, indexDescending())
        // Genre items carry a 5 dp margin on each side (the gap between columns): the list edge stays at 16 dp.
        val side = if (tab == LibraryTab.GENRES) 11 else 16
        recycler.setPaddingRelative(dp(side), recycler.paddingTop, dp(if (showIndex) 28 else side), recycler.paddingBottom)

        val waiting = items.isEmpty() && tab in requested && tab !in arrived
        progress?.visibility = if (waiting) View.VISIBLE else View.GONE
        empty?.visibility = if (items.isEmpty() && tab in arrived) View.VISIBLE else View.GONE

        if (tab in pendingRestore && items.isNotEmpty()) {
            val position = LibraryPrefs.position(tab)
            if (position < items.size || !(tab == LibraryTab.ALBUMS && albumsLoading)) {
                pendingRestore.remove(tab)
                (recycler.layoutManager as GridLayoutManager)
                    .scrollToPositionWithOffset(position.coerceAtMost(items.size - 1), LibraryPrefs.offset(tab))
            }
        }
    }

    private fun indexDescending(): Boolean = tab == LibraryTab.ALBUMS && LibraryPrefs.albumDescending

    private fun spacingFor(columns: Int): Int = dp(
        when (columns) {
            2 -> 16
            3 -> 12
            4 -> 10
            5 -> 8
            else -> 6
        }
    )

    private fun savePosition() {
        val manager = grid?.layoutManager as? GridLayoutManager ?: return
        if (tab in pendingRestore) return
        val position = manager.findFirstVisibleItemPosition()
        if (position == RecyclerView.NO_POSITION) return
        val offset = manager.findViewByPosition(position)?.let { it.top - (grid?.paddingTop ?: 0) } ?: 0
        LibraryPrefs.savePosition(tab, position, offset)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    // endregion

    // region Data

    private fun initData() {
        val owner = viewLifecycleOwner

        albumViewModel.albumList.observe(owner) { list ->
            albums = list?.toList() ?: emptyList()
            if (albums.isNotEmpty()) arrived.add(LibraryTab.ALBUMS)
            if (tab == LibraryTab.ALBUMS) render()
        }
        albumViewModel.loadingStatus.observe(owner) { loading ->
            // The view model starts out "loading" before anything was asked: only trust it after a request.
            albumsLoading = loading == true && LibraryTab.ALBUMS in requested
            if (LibraryTab.ALBUMS in requested && !albumsLoading) arrived.add(LibraryTab.ALBUMS)
            if (tab == LibraryTab.ALBUMS) render()
        }
        artistViewModel.artistList.observe(owner) { list ->
            artists = list ?: emptyList()
            if (artists.isNotEmpty()) arrived.add(LibraryTab.ARTISTS)
            if (tab == LibraryTab.ARTISTS) render()
        }
        libraryViewModel.getMusicFolders(owner).observe(owner) { folders ->
            musicFolders = folders ?: emptyList()
        }

        shownFolderId = mainViewModel.activeMusicFolderId.value
        mainViewModel.activeMusicFolderId.observe(owner) { folderId ->
            if (folderId != shownFolderId) {
                shownFolderId = folderId
                reload()
            }
        }

        // As in upstream's LibraryFragment (#1429). A deletion made while another screen covers this one is
        // kept by the fragment manager and delivered when the view comes back.
        activity.supportFragmentManager.setFragmentResultListener(PlaylistEditorDialog.DELETED_REQUEST_KEY, owner) { _, result ->
            val deleted = result.getString(PlaylistEditorDialog.KEY_DELETED_PLAYLIST_ID)
            playlists = playlists.filterNot { it.id == deleted }
            if (tab == LibraryTab.PLAYLISTS) render()
        }

        ensureLoaded()
    }

    /** Fetches the current tab's items once per screen instance; later visits reuse them. */
    private fun ensureLoaded() {
        if (tab in requested) return
        load(tab)
    }

    private fun load(libraryTab: LibraryTab) {
        requested.add(libraryTab)
        when (libraryTab) {
            LibraryTab.ALBUMS -> albumViewModel.loadAlbums()
            LibraryTab.ARTISTS -> artistViewModel.loadArtists()
            LibraryTab.GENRES -> loadGenres()
            LibraryTab.PLAYLISTS -> loadPlaylists()
        }
    }

    /** Pull to refresh and a change of music folder: refetch what was already fetched. */
    private fun reload() {
        val tabs = requested + tab
        arrived.removeAll(tabs)
        tabs.forEach { load(it) }
    }

    private fun loadGenres() {
        genreData?.removeObservers(viewLifecycleOwner)
        genreData = GenreRepository().getGenres(false, -1).also { data ->
            data.observe(viewLifecycleOwner) { list ->
                genres = list ?: emptyList()
                arrived.add(LibraryTab.GENRES)
                if (tab == LibraryTab.GENRES) render()
            }
        }
    }

    private fun loadPlaylists() {
        playlistData?.removeObservers(viewLifecycleOwner)
        playlistData = PlaylistRepository().getPlaylists(false, -1).also { data ->
            data.observe(viewLifecycleOwner) { list ->
                playlists = list ?: emptyList()
                arrived.add(LibraryTab.PLAYLISTS)
                if (tab == LibraryTab.PLAYLISTS) render()
            }
        }
    }

    // endregion

    // region Navigation

    override fun onAlbumClick(bundle: Bundle) = navigate(R.id.albumPageFragment, bundle)
    override fun onAlbumLongClick(bundle: Bundle) = navigate(R.id.albumBottomSheetDialog, bundle)
    override fun onArtistClick(bundle: Bundle) = navigate(R.id.artistPageFragment, bundle)
    override fun onArtistLongClick(bundle: Bundle) = navigate(R.id.artistBottomSheetDialog, bundle)
    override fun onGenreClick(bundle: Bundle) = navigate(R.id.songListPageFragment, bundle)
    override fun onPlaylistClick(bundle: Bundle) = navigate(R.id.playlistPageFragment, bundle)
    override fun onPlaylistLongClick(bundle: Bundle) = navigate(R.id.playlistRowBottomSheetDialog, bundle)
    override fun onMusicFolderClick(bundle: Bundle) = navigate(R.id.indexFragment, bundle)

    private fun navigate(destination: Int, bundle: Bundle) {
        Navigation.findNavController(requireView()).navigate(destination, bundle)
    }

    // endregion
}
