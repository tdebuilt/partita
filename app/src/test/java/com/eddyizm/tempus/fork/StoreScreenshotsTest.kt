package com.eddyizm.tempus.fork

import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Looper
import android.widget.ToggleButton
import androidx.core.view.drawToBitmap
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSessionService
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.fork.library.LibraryPrefs
import com.eddyizm.tempus.fork.library.LibraryTab
import com.eddyizm.tempus.subsonic.models.AlbumID3
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.ui.fragment.PlayerBottomSheetFragment
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.Preferences
import java.io.File
import java.time.Duration
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowNetworkCapabilities

/**
 * Partita fork: renders the store listing screenshots into fastlane/metadata, with the invented library
 * of [FakeSubsonicServer]. Only on request:
 * ./gradlew testDegoogledDebugUnitTest -Pscreenshots --tests '*StoreScreenshots*'
 * Nothing plays here: the mini player is given the metadata the media session would send it.
 */
@UnstableApi
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class StoreScreenshots(private val locale: String) {
    private var server: FakeSubsonicServer? = null
    private val playing = FakeSubsonicServer.ALBUMS.first { it.name == "Echo Garden" }

    @Before
    fun signIn() {
        assumeTrue(System.getProperty("screenshots") == "on")
        val url = FakeSubsonicServer().also { server = it }.url
        Preferences.setServerId("demo")
        Preferences.setServer(url)
        Preferences.setInUseServerAddress(url)
        Preferences.setUser("demo")
        Preferences.setPassword("demo")
        // No playback service here: the media browser must see its connection refused, not a null service.
        shadowOf(RuntimeEnvironment.getApplication()).apply {
            declareActionUnbindable(MediaSessionService.SERVICE_INTERFACE)
            declareActionUnbindable(MediaLibraryService.SERVICE_INTERFACE)
        }
        goOnline()
        answerOnMainThread()
        App.refreshSubsonicClient()
    }

    /** The app only asks its cache when it sees no network. */
    private fun goOnline() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).apply {
            addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, capabilities)
    }

    /** Retrofit picks its callback thread when its Platform class loads: the main one only on Dalvik. */
    private fun answerOnMainThread() {
        val vm = System.getProperty("java.vm.name")
        System.setProperty("java.vm.name", "Dalvik")
        try {
            Class.forName("retrofit2.Platform")
        } finally {
            System.setProperty("java.vm.name", vm)
        }
    }

    @After
    fun stop() {
        server?.close()
    }

    /** Lets the network threads answer and the animations run. */
    private fun settle() = repeat(30) {
        Thread.sleep(50)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }

    private fun save(rank: Int, destination: Int?, arguments: Bundle? = null) {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle()
        if (destination != null) activity.navController.navigate(destination, arguments)
        settle()
        showMiniPlayer(activity)
        settle()
        // Gradle runs the tests from app/.
        val folder = File("../fastlane/metadata/android/$locale/images/phoneScreenshots").apply { mkdirs() }
        activity.window.decorView.drawToBitmap() // covers start their cross-fade when first drawn
        settle()
        val bitmap = activity.window.decorView.drawToBitmap()
        File(folder, "$rank.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun showMiniPlayer(activity: MainActivity) {
        val extras = Bundle().apply {
            putString("type", Constants.MEDIA_TYPE_MUSIC)
            putString("id", "so-${playing.id}-2")
            putString("title", "Northbound")
            putString("artist", playing.artist)
            putString("albumId", "al-${playing.id}")
            putString("coverArtId", "al-${playing.id}")
        }
        val metadata = MediaMetadata.Builder().setTitle("Northbound").setArtist(playing.artist).setExtras(extras).build()
        val player = activity.supportFragmentManager.findFragmentByTag("PlayerBottomSheet") as PlayerBottomSheetFragment
        PlayerBottomSheetFragment::class.java.getDeclaredMethod("setMetadata", MediaMetadata::class.java)
            .apply { isAccessible = true }.invoke(player, metadata)
        player.requireView().findViewById<ToggleButton>(R.id.player_header_button).isChecked = true
        activity.setBottomSheetInPeek(true)
    }

    private fun library(rank: Int, tab: LibraryTab) {
        LibraryPrefs.tab = tab
        save(rank, R.id.libraryFragment)
    }

    @Test fun albums() = library(1, LibraryTab.ALBUMS)

    @Test fun genres() = library(2, LibraryTab.GENRES)

    @Test fun artists() = library(3, LibraryTab.ARTISTS)

    @Test fun album() = save(
        4, R.id.albumPageFragment,
        Bundle().apply {
            putParcelable(
                Constants.ALBUM_OBJECT,
                AlbumID3(
                    id = "al-${playing.id}", name = playing.name, artist = playing.artist,
                    coverArtId = "al-${playing.id}", year = playing.year,
                ),
            )
        },
    )

    @Test fun home() = save(5, null)
}

@UnstableApi
@Config(sdk = [36], qualifiers = "en-rUS-w400dp-h860dp-night-xxhdpi")
class StoreScreenshotsEnglishTest : StoreScreenshots("en-US")

@UnstableApi
@Config(sdk = [36], qualifiers = "fr-rFR-w400dp-h860dp-night-xxhdpi")
class StoreScreenshotsFrenchTest : StoreScreenshots("fr-FR")
