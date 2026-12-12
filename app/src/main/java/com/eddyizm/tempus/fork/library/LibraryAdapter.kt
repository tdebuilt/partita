// Partita fork: one adapter for the four Library tabs, as a grid of tiles or as a list of rows.
package com.eddyizm.tempus.fork.library

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.eddyizm.tempus.R
import com.eddyizm.tempus.glide.CustomGlideRequest
import com.eddyizm.tempus.interfaces.ClickCallback
import com.eddyizm.tempus.subsonic.models.AlbumID3
import com.eddyizm.tempus.subsonic.models.ArtistID3
import com.eddyizm.tempus.subsonic.models.Playlist
import com.eddyizm.tempus.util.Constants
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.util.Locale

class LibraryAdapter(private val click: ClickCallback) : RecyclerView.Adapter<LibraryAdapter.Holder>() {

    private var items: List<Any> = emptyList()
    private var listMode = false

    /** First letter of each item's name, for the side index; [AlphabetIndex.NONE] where it never lands. */
    var letters: List<Char> = emptyList()
        private set

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newItems: List<Any>, asList: Boolean) {
        items = newItems
        listMode = asList
        letters = newItems.map { letterFor(it) }
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    /** Everything of the Genres tab but its tiles spans the whole row of the grid. */
    fun isFullSpan(position: Int): Boolean = items.getOrNull(position).let { it is GenreHeader || it is GenreChips }

    override fun getItemViewType(position: Int): Int = when (items[position]) {
        is GenreTile -> TYPE_GENRE
        is GenreHeader -> TYPE_HEADER
        is GenreChips -> TYPE_CHIPS
        else -> if (listMode) TYPE_ROW else TYPE_TILE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val layout = when (viewType) {
            TYPE_GENRE -> R.layout.fork_item_library_genre
            TYPE_HEADER -> R.layout.fork_item_library_header
            TYPE_CHIPS -> R.layout.fork_item_library_chips
            TYPE_ROW -> R.layout.fork_item_library_row
            else -> R.layout.fork_item_library_tile
        }
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        return Holder(view, tappable = viewType in setOf(TYPE_GENRE, TYPE_ROW, TYPE_TILE), heading = viewType == TYPE_HEADER)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val context = holder.itemView.context
        val res = context.resources

        when (item) {
            is GenreHeader -> {
                holder.title?.text = res.getString(headerLabel(item.kind)).uppercase(Locale.getDefault())
                val first = item.kind == GenreHeader.Kind.FAMILIES || item.kind == GenreHeader.Kind.TOP
                holder.itemView.setPadding(holder.itemView.paddingLeft, dp(holder, if (first) 4 else 14), holder.itemView.paddingRight, holder.itemView.paddingBottom)
                return
            }
            is GenreChips -> {
                holder.title?.apply {
                    text = item.title
                    visibility = if (item.title == null) View.GONE else View.VISIBLE
                    ViewCompat.setAccessibilityHeading(this, item.title != null)
                }
                bindChips(holder.chips ?: return, item)
                return
            }
            is GenreTile -> {
                val entry = item.entry
                holder.genreBody?.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, GenreColors.tile(entry.name))
                holder.title?.text = entry.name
                holder.subtitle?.text = genreCounts(context, entry)
                holder.itemView.contentDescription = genreDescription(context, entry)
                return
            }
        }

        holder.title?.text = nameOf(item)
        holder.subtitle?.text = when (item) {
            is AlbumID3 -> if (listMode && item.year > 0) "${item.artist ?: ""} · ${item.year}" else item.artist ?: ""
            is ArtistID3 -> res.getQuantityString(R.plurals.fork_album_count, item.albumCount, item.albumCount)
            is Playlist -> res.getQuantityString(R.plurals.fork_track_count, item.songCount, item.songCount)
            else -> ""
        }

        val cover = holder.cover ?: return
        val (coverId, type) = when (item) {
            is AlbumID3 -> item.coverArtId to CustomGlideRequest.ResourceType.Album
            is ArtistID3 -> item.coverArtId to CustomGlideRequest.ResourceType.Artist
            is Playlist -> item.coverArtId to CustomGlideRequest.ResourceType.Playlist
            else -> null to CustomGlideRequest.ResourceType.Unknown
        }
        CustomGlideRequest.Builder.from(context, coverId, type).build().into(cover)
    }

    private fun headerLabel(kind: GenreHeader.Kind): Int = when (kind) {
        GenreHeader.Kind.FAMILIES -> R.string.fork_genres_families
        GenreHeader.Kind.SUBGENRES -> R.string.fork_genres_subgenres
        GenreHeader.Kind.OTHERS -> R.string.fork_genres_others
        GenreHeader.Kind.TOP -> R.string.fork_genres_top
    }

    private fun bindChips(group: ChipGroup, block: GenreChips) {
        val context = group.context
        val inflater = LayoutInflater.from(context)
        group.removeAllViews()
        for (entry in block.entries) {
            val chip = inflater.inflate(R.layout.fork_genre_chip, group, false) as Chip
            chip.text = SpannableStringBuilder(entry.name).apply {
                append("  ")
                val start = length
                append(entry.songCount.toString())
                if (entry.variants.size > 1) append("  ×${entry.variants.size}")
                setSpan(RelativeSizeSpan(0.8f), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            chip.contentDescription = genreDescription(context, entry)
            chip.setOnClickListener { click.onGenreClick(bundleFor(entry)) }
            group.addView(chip)
        }
    }

    private fun genreCounts(context: Context, entry: GenreEntry): String {
        val res = context.resources
        val tracks = res.getQuantityString(R.plurals.fork_track_count, entry.songCount, entry.songCount)
        if (entry.variants.size == 1) return tracks
        return "$tracks · " + res.getQuantityString(R.plurals.fork_genre_variants, entry.variants.size, entry.variants.size)
    }

    private fun genreDescription(context: Context, entry: GenreEntry): String =
        context.getString(R.string.fork_genre_chip_description, entry.name, genreCounts(context, entry))

    private fun dp(holder: Holder, value: Int): Int = (value * holder.itemView.resources.displayMetrics.density).toInt()

    private fun bundleFor(item: Any): Bundle = Bundle().apply {
        when (item) {
            is AlbumID3 -> putParcelable(Constants.ALBUM_OBJECT, item.strippedForNav())
            is ArtistID3 -> putParcelable(Constants.ARTIST_OBJECT, item)
            is Playlist -> putParcelable(Constants.PLAYLIST_OBJECT, item)
            is GenreEntry -> if (item.variants.size == 1) {
                putString(Constants.MEDIA_BY_GENRE, Constants.MEDIA_BY_GENRE)
                putParcelable(Constants.GENRE_OBJECT, item.head)
            } else {
                // Every spelling of the genre, under the name of the fullest one.
                putString(Constants.MEDIA_BY_GENRES, Constants.MEDIA_BY_GENRES)
                putStringArrayList("filters_list", ArrayList(item.variants))
                putStringArrayList("filter_name_list", arrayListOf(item.name))
            }
        }
    }

    inner class Holder(view: View, tappable: Boolean, heading: Boolean) : RecyclerView.ViewHolder(view) {
        val cover: ImageView? = view.findViewById(R.id.fork_library_cover)
        val title: TextView? = view.findViewById(R.id.fork_library_title)
        val subtitle: TextView? = view.findViewById(R.id.fork_library_subtitle)
        val genreBody: View? = view.findViewById(R.id.fork_library_genre_body)
        val chips: ChipGroup? = view.findViewById(R.id.fork_library_chips)

        init {
            // A section title is a heading for TalkBack; titles and chip blocks take no tap themselves.
            if (heading) ViewCompat.setAccessibilityHeading(view, true)
            if (tappable) listen(view)
        }

        private fun listen(view: View) {
            view.setOnClickListener {
                val item = current() ?: return@setOnClickListener
                when (item) {
                    is AlbumID3 -> click.onAlbumClick(bundleFor(item))
                    is ArtistID3 -> click.onArtistClick(bundleFor(item))
                    is Playlist -> click.onPlaylistClick(bundleFor(item))
                    is GenreTile -> click.onGenreClick(bundleFor(item.entry))
                }
            }
            view.setOnLongClickListener {
                val item = current() ?: return@setOnLongClickListener false
                val bundle = bundleFor(item)
                when (item) {
                    is AlbumID3 -> click.onAlbumLongClick(bundle)
                    is ArtistID3 -> click.onArtistLongClick(bundle)
                    is Playlist -> click.onPlaylistLongClick(bundle)
                    else -> return@setOnLongClickListener false
                }
                true
            }
        }

        private fun current(): Any? = bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION }?.let { items[it] }
    }

    companion object {
        private const val TYPE_TILE = 0
        private const val TYPE_ROW = 1
        private const val TYPE_GENRE = 2
        private const val TYPE_HEADER = 3
        private const val TYPE_CHIPS = 4

        @JvmStatic
        fun nameOf(item: Any): String? = when (item) {
            is AlbumID3 -> item.name
            is ArtistID3 -> item.name
            is Playlist -> item.name
            is GenreTile -> item.entry.name
            else -> null
        }

        /** The Genres tab has no index: none of its items is a landing point. */
        private fun letterFor(item: Any): Char = when (item) {
            is GenreTile, is GenreHeader, is GenreChips -> AlphabetIndex.NONE
            else -> AlphabetIndex.letterOf(nameOf(item))
        }
    }
}
