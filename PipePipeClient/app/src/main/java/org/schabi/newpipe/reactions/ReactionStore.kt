package org.schabi.newpipe.reactions

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.Executors

/** One video the user liked or disliked. [kind] is [LIKE] or [DISLIKE]. */
data class Reaction(
    val url: String,
    val serviceId: Int,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String?,
    val kind: Int,
    val time: Long,
)

/**
 * Likes and dislikes the user gives to videos. They only live on this device (YouTube is never
 * told) and sit in their own small database so the main one stays untouched.
 */
class ReactionStore private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "reactions.db", null, 1) {

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE reactions (" +
                "url TEXT PRIMARY KEY NOT NULL, service_id INTEGER NOT NULL, " +
                "title TEXT NOT NULL, uploader TEXT NOT NULL, thumbnail_url TEXT, " +
                "kind INTEGER NOT NULL, time INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Reports 1 (liked), -1 (disliked) or 0 (nothing) for [url] on the main thread. */
    fun stateOf(url: String, done: (Int) -> Unit) {
        io.execute {
            val state = readState(url)
            main.post { done(state) }
        }
    }

    /** Sets [kind] for the video, or clears it if it already is [kind]; reports the new state. */
    fun toggle(info: StreamInfo, kind: Int, done: (Int) -> Unit) {
        val url = info.url
        val title = info.name ?: ""
        val uploader = info.uploaderName ?: ""
        val thumb = info.thumbnailUrl
        val serviceId = info.serviceId
        io.execute {
            val db = writableDatabase
            val newState = if (readState(url) == kind) 0 else kind
            if (newState == 0) {
                db.delete("reactions", "url = ?", arrayOf(url))
            } else {
                val values = ContentValues().apply {
                    put("url", url)
                    put("service_id", serviceId)
                    put("title", title)
                    put("uploader", uploader)
                    put("thumbnail_url", thumb)
                    put("kind", newState)
                    put("time", System.currentTimeMillis())
                }
                db.insertWithOnConflict("reactions", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            main.post { done(newState) }
        }
    }

    fun remove(url: String, done: () -> Unit) {
        io.execute {
            writableDatabase.delete("reactions", "url = ?", arrayOf(url))
            main.post { done() }
        }
    }

    /** All videos with [kind], newest first, delivered on the main thread. */
    fun list(kind: Int, done: (List<Reaction>) -> Unit) {
        io.execute {
            val out = ArrayList<Reaction>()
            readableDatabase.rawQuery(
                "SELECT url, service_id, title, uploader, thumbnail_url, kind, time " +
                    "FROM reactions WHERE kind = ? ORDER BY time DESC",
                arrayOf(kind.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    out += Reaction(
                        c.getString(0), c.getInt(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getInt(5), c.getLong(6)
                    )
                }
            }
            main.post { done(out) }
        }
    }

    private fun readState(url: String): Int =
        readableDatabase.rawQuery(
            "SELECT kind FROM reactions WHERE url = ?", arrayOf(url)
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    companion object {
        const val LIKE = 1
        const val DISLIKE = -1

        @Volatile
        private var instance: ReactionStore? = null

        fun get(context: Context): ReactionStore =
            instance ?: synchronized(this) {
                instance ?: ReactionStore(context).also { instance = it }
            }
    }
}
