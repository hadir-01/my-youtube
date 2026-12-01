package org.schabi.newpipe.reactions

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.tabs.TabLayout
import org.schabi.newpipe.R
import org.schabi.newpipe.util.NavigationHelper
import org.schabi.newpipe.util.PicassoHelper
import org.schabi.newpipe.util.ThemeHelper

/** The videos the user liked and disliked, two tabs. */
class ReactionsActivity : AppCompatActivity() {

    private lateinit var store: ReactionStore
    private lateinit var listView: RecyclerView
    private lateinit var emptyView: TextView
    private val adapter = Adapter()
    private var kind = ReactionStore.LIKE

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(ThemeHelper.getSettingsThemeStyle(this))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reactions)
        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        setTitle(R.string.reactions_title)

        store = ReactionStore.get(this)
        listView = findViewById(R.id.reactions_list)
        emptyView = findViewById(R.id.reactions_empty)
        listView.layoutManager = LinearLayoutManager(this)
        listView.adapter = adapter

        val tabs = findViewById<TabLayout>(R.id.reactions_tabs)
        tabs.addTab(tabs.newTab().setText(R.string.reactions_liked))
        tabs.addTab(tabs.newTab().setText(R.string.reactions_disliked))
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                kind = if (tab.position == 0) ReactionStore.LIKE else ReactionStore.DISLIKE
                reload()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
        reload()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun reload() {
        val asked = kind
        store.list(asked) { items ->
            if (asked != kind || isFinishing) {
                return@list
            }
            adapter.items = items
            adapter.notifyDataSetChanged()
            emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            emptyView.setText(
                if (asked == ReactionStore.LIKE) R.string.reactions_empty_liked
                else R.string.reactions_empty_disliked
            )
        }
    }

    private fun open(item: Reaction) {
        try {
            startActivity(NavigationHelper.getIntentByLink(this, item.url))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.reactions_open_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmRemove(item: Reaction) {
        AlertDialog.Builder(this)
            .setMessage(R.string.reactions_remove_question)
            .setPositiveButton(R.string.reactions_remove) { _, _ ->
                store.remove(item.url) { reload() }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {
        var items: List<Reaction> = emptyList()

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val thumb: ImageView = view.findViewById(R.id.reaction_thumb)
            val title: TextView = view.findViewById(R.id.reaction_title)
            val uploader: TextView = view.findViewById(R.id.reaction_uploader)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(
                LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_reaction, parent, false)
            )

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = items[position]
            holder.title.text = item.title
            holder.uploader.text = item.uploader
            PicassoHelper.loadThumbnail(item.thumbnailUrl).into(holder.thumb)
            holder.itemView.setOnClickListener { open(item) }
            holder.itemView.setOnLongClickListener {
                confirmRemove(item)
                true
            }
        }
    }
}
