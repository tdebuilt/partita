package com.eddyizm.tempus.fork.library

import android.os.Looper
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSessionService
import androidx.recyclerview.widget.RecyclerView
import com.eddyizm.tempus.R
import com.eddyizm.tempus.subsonic.models.Playlist
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.ui.dialog.PlaylistEditorDialog
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A playlist deleted from its sheet or its page leaves the Library screen without a refresh. */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h860dp")
class DeletedPlaylistTest {

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

    @Test
    fun deletedPlaylistLeavesTheScreen() {
        // No playback service here: the media browser must see its connection refused, not a null service.
        shadowOf(RuntimeEnvironment.getApplication()).apply {
            declareActionUnbindable(MediaSessionService.SERVICE_INTERFACE)
            declareActionUnbindable(MediaLibraryService.SERVICE_INTERFACE)
        }
        LibraryPrefs.tab = LibraryTab.PLAYLISTS
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        activity.navController.navigate(R.id.libraryFragment)
        idle()
        val host = activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment)!!
        val library = host.childFragmentManager.fragments.filterIsInstance<ForkLibraryFragment>().single()
        // No server either: the list is given as if it had come back.
        ForkLibraryFragment::class.java.getDeclaredField("playlists").apply { isAccessible = true }
            .set(library, listOf(Playlist(id = "1", name = "Morning"), Playlist(id = "2", name = "Evening")))
        ForkLibraryFragment::class.java.getDeclaredMethod("render").apply { isAccessible = true }.invoke(library)
        val grid = library.requireView().findViewById<RecyclerView>(R.id.fork_library_grid)
        idle()
        assertEquals(2, grid.adapter!!.itemCount)

        PlaylistEditorDialog.sendDeletedResult(activity.supportFragmentManager, "1")
        idle()

        assertEquals(1, grid.adapter!!.itemCount)
    }
}
