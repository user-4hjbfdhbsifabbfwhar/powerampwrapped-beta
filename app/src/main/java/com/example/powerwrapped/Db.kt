package com.example.powerwrapped

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

data class Stat(val name: String, val sub: String, val value: Long)
data class Wrapped(
    val totalMs: Long, val plays: Int, val uniqueArtists: Int,
    val artists: List<Stat>, val tracks: List<Stat>, val album: Stat?,
    val peakHour: Int?, val topWeekday: Int?, val streakDays: Int
)

/** One row per "listen". ms = actual time listened (pauses excluded). A listen counts as a play at >= 30 s. */
class Db(ctx: Context) : SQLiteOpenHelper(ctx, "listens.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE listens(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER NOT NULL, " +
            "title TEXT, artist TEXT, album TEXT, ms INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE INDEX idx_ts ON listens(ts)")
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    fun start(title: String, artist: String, album: String, ts: Long): Long =
        writableDatabase.insert("listens", null, ContentValues().apply {
            put("ts", ts); put("title", title); put("artist", artist); put("album", album); put("ms", 0)
        })

    fun setMs(id: Long, ms: Long) {
        writableDatabase.update("listens", ContentValues().apply { put("ms", ms) }, "id=?", arrayOf(id.toString()))
    }

    private fun <T> rows(sql: String, args: List<Long>, f: (Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, args.map { it.toString() }.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(f(c)) }
        }

    fun wrapped(from: Long, to: Long): Wrapped {
        val a = listOf(from, to)
        val total = rows("SELECT COALESCE(SUM(ms),0) FROM listens WHERE ts BETWEEN ? AND ?", a) { it.getLong(0) }.first()
        val plays = rows("SELECT COUNT(*) FROM listens WHERE ts BETWEEN ? AND ? AND ms>=30000", a) { it.getInt(0) }.first()
        val uniq = rows("SELECT COUNT(DISTINCT artist) FROM listens WHERE ts BETWEEN ? AND ? AND ms>=30000", a) { it.getInt(0) }.first()
        val artists = rows(
            "SELECT artist, COUNT(*), SUM(ms) FROM listens WHERE ts BETWEEN ? AND ? AND ms>=30000 " +
                "GROUP BY artist ORDER BY SUM(ms) DESC LIMIT 5", a
        ) { Stat(it.getString(0), "${it.getInt(1)} plays", it.getLong(2)) }
        val tracks = rows(
            "SELECT title, artist, COUNT(*) FROM listens WHERE ts BETWEEN ? AND ? AND ms>=30000 " +
                "GROUP BY title, artist ORDER BY COUNT(*) DESC LIMIT 5", a
        ) { Stat(it.getString(0), it.getString(1), it.getLong(2)) }
        val album = rows(
            "SELECT album, artist, SUM(ms) FROM listens WHERE ts BETWEEN ? AND ? AND ms>=30000 AND album<>'' " +
                "GROUP BY album, artist ORDER BY SUM(ms) DESC LIMIT 1", a
        ) { Stat(it.getString(0), it.getString(1), it.getLong(2)) }.firstOrNull()
        val hour = rows(
            "SELECT CAST(strftime('%H', ts/1000, 'unixepoch', 'localtime') AS INT) h FROM listens " +
                "WHERE ts BETWEEN ? AND ? AND ms>=30000 GROUP BY h ORDER BY SUM(ms) DESC LIMIT 1", a
        ) { it.getInt(0) }.firstOrNull()
        val wd = rows(
            "SELECT CAST(strftime('%w', ts/1000, 'unixepoch', 'localtime') AS INT) d FROM listens " +
                "WHERE ts BETWEEN ? AND ? AND ms>=30000 GROUP BY d ORDER BY SUM(ms) DESC LIMIT 1", a
        ) { it.getInt(0) }.firstOrNull()
        val days = rows(
            "SELECT DISTINCT date(ts/1000, 'unixepoch', 'localtime') FROM listens " +
                "WHERE ts BETWEEN ? AND ? AND ms>=30000 ORDER BY 1", a
        ) { LocalDate.parse(it.getString(0)) }
        var best = 0; var run = 0; var prev: LocalDate? = null
        for (d in days) { run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1; best = maxOf(best, run); prev = d }
        return Wrapped(total, plays, uniq, artists, tracks, album, hour, wd, best)
    }
}
