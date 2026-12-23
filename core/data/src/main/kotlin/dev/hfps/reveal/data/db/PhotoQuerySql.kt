package dev.hfps.reveal.data.db

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import dev.hfps.reveal.data.model.CullingFilter
import dev.hfps.reveal.data.model.DateFilter
import dev.hfps.reveal.data.model.EditFilter
import dev.hfps.reveal.data.model.LibraryScope
import dev.hfps.reveal.data.model.PhotoFilters
import dev.hfps.reveal.data.model.PhotoQuery
import dev.hfps.reveal.data.model.PhotoSort
import dev.hfps.reveal.data.model.SourceFilter
import dev.hfps.reveal.data.model.SyncFilter
import dev.hfps.reveal.data.model.TypeFilter
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * Turns a [PhotoQuery] into the grid's SQL (one statement, bound arguments, never string-concatenated input). The
 * filters compose OR within a group and AND across groups (FIX/L, ADR 0006 "Filters").
 */
object PhotoQuerySql {
    /** How many photos "Recent" shows. */
    const val RECENT_LIMIT = 500

    /**
     * A Server-source photo the library lists (ADR 0018 "Server photos", FIX/V): the server can serve a file of the
     * shot (`photo_cloud.original_on_server`, any file for these photos) or holds its smart preview. A record without
     * either only describes a photo (ratings, edits) and waits, unlisted, until the photo shows up.
     */
    const val SERVER_OPENABLE_SQL = "(COALESCE(c.original_on_server, 0) = 1 OR c.preview_sha IS NOT NULL)"

    /** The photo belongs to the Server source (no file on this device). */
    const val SERVER_SOURCE_SQL = "p.source_id IN (SELECT id FROM sources WHERE kind = 'SERVER')"

    /**
     * "Synced" (the Sync filter): the server holds the original of any file of the shot (the photo's lookup, or a file
     * the lookups or the NAS feed marked, FIX/V), or the photo is a Server photo.
     */
    const val SYNCED_SQL = "($SERVER_SOURCE_SQL OR COALESCE(c.original_on_server, 0) = 1 OR " +
        "EXISTS (SELECT 1 FROM photo_files sf WHERE sf.photo_id = p.id AND sf.on_server = 1))"

    /**
     * An upload this device still owes for the photo (its original or smart preview): the grid's pending badge.
     * `+su.state` keeps SQLite on the `photo_id` index (the `state` one would read every pending upload per row).
     */
    const val UPLOADING_SQL = "EXISTS (SELECT 1 FROM sync_uploads su WHERE su.photo_id = p.id " +
        "AND +su.state = 'pending' AND su.kind IN ('original', 'preview'))"

    /** An upload of the photo was given up (as [UPLOADING_SQL], on the `photo_id` index). */
    private const val UPLOAD_FAILED_SQL = "EXISTS (SELECT 1 FROM sync_uploads su WHERE su.photo_id = p.id " +
        "AND +su.state = 'failed' AND su.kind IN ('original', 'preview'))"

    /**
     * A Server photo whose files the server no longer holds and that Reveal keeps for its edits or records (purged
     * from Hoard's trash, deleted on the NAS, ADR 0018 "R1"): listed, as unavailable.
     */
    const val SERVER_LOST_SQL = "c.lost_at IS NOT NULL"

    /** A Server photo the library lists: it opens (FIX/V), or it lost its files and is shown as unavailable (R1). */
    const val SERVER_LISTED_SQL = "($SERVER_OPENABLE_SQL OR $SERVER_LOST_SQL)"

    /**
     * "In Hoard's trash" (Hoard ADR 0023, ADR 0018 "R1"): a Server photo with a file the NAS feed reported trashed and
     * no live file the server serves. Hidden from the library unless the Sync filter's "In Hoard's trash" is on.
     */
    const val IN_TRASH_SQL = "($SERVER_SOURCE_SQL AND EXISTS (SELECT 1 FROM photo_files tf WHERE " +
        "tf.photo_id = p.id AND tf.trashed_at IS NOT NULL) AND NOT EXISTS (SELECT 1 FROM photo_files lf WHERE " +
        "lf.photo_id = p.id AND lf.trashed_at IS NULL AND lf.on_server = 1))"

    /**
     * A folder photo whose files the last walk no longer listed, waiting for the server to say whether Hoard freed it
     * (ADR 0018 "R1", freed-adopt): never listed. Only a photo that lost all its files keeps such rows.
     */
    const val VANISHED_SQL =
        "EXISTS (SELECT 1 FROM photo_files vf WHERE vf.photo_id = p.id AND vf.vanished_at IS NOT NULL)"

    /**
     * "Unavailable", defined once (`PhotoAvailability` is its Kotlin mirror): a file of one of this device's photos is
     * unreadable AND the sync server has no original AND no smart preview, or a Server photo lost its files (R1:
     * [SERVER_LOST_SQL], with no preview either; other Server photos are listed only when they open, FIX/V). The local
     * preview is a file, not a row: the repository removes the photos that have one after the query.
     */
    const val UNAVAILABLE_SQL =
        "((EXISTS (SELECT 1 FROM photo_files uf WHERE uf.photo_id = p.id AND uf.unreadable_at IS NOT NULL) " +
            "AND COALESCE(c.original_on_server, 0) = 0 AND c.preview_sha IS NULL " +
            "AND NOT $SERVER_SOURCE_SQL) OR ($SERVER_LOST_SQL AND COALESCE(c.original_on_server, 0) = 0 " +
            "AND c.preview_sha IS NULL AND $SERVER_SOURCE_SQL))"

    /**
     * Every listed photo of the home: not hidden, a Server photo only when it opens (FIX/V) or lost its files (R1), not
     * in Hoard's trash and not vanished from its folder (R1). The filter counts and the camera and lens lists count
     * over it.
     */
    const val LISTED_SQL = "p.hidden = 0 AND (NOT $SERVER_SOURCE_SQL OR $SERVER_LISTED_SQL) AND NOT $VANISHED_SQL " +
        "AND NOT $IN_TRASH_SQL"

    /**
     * The grid's date (W3/D): `sort_time`, the capture time on the camera's clock stored as UTC millis, else the file's
     * time. At or below this a photo has no date (a Server photo whose header has none): the "No date" group.
     */
    const val NO_DATE_AT_OR_BELOW = 0L

    /** The row's version has an edit (a non-default recipe); `r` is the left-joined non-default recipe. */
    const val EDITED_SQL = "r.version_id IS NOT NULL"

    /**
     * The FROM clause of one row per version (a grid cell, docs/adr/0025): the counts use it too, so a virtual copy
     * counts like the cell it is.
     */
    const val CELLS_FROM = "FROM photos p JOIN versions v ON v.photo_id = p.id " +
        "LEFT JOIN recipes r ON r.version_id = v.id AND r.is_default = 0 " +
        "LEFT JOIN photo_cloud c ON c.photo_id = p.id"

    /**
     * One row per version: the first version of every photo, then its other versions (virtual copies, docs/adr/0025;
     * sync conflict copies, ADR 0018) right after it. `remote` = the photo lives only on the sync server.
     */
    private const val SELECT =
        "SELECT p.id, p.source_id, p.name, p.format, p.sort_time, p.capture_time, p.rating, p.label, p.flag, " +
            "p.has_edit, v.id AS version_id, r.updated_at AS edit_time, p.handoff_at, p.handoff_title, " +
            "v.position AS version_position, v.copy_of IS NOT NULL AS conflict, v.copy_device, " +
            "v.name AS version_name, " +
            "COALESCE(c.original_on_server, 0) AS cloud_original, c.preview_sha IS NOT NULL AS cloud_preview, " +
            "$SERVER_SOURCE_SQL AS remote, ($UPLOADING_SQL) AS uploading, " +
            "($UPLOAD_FAILED_SQL) AS upload_failed, " +
            "EXISTS (SELECT 1 FROM photo_files uf WHERE uf.photo_id = p.id AND uf.unreadable_at IS NOT NULL) " +
            "AS unreadable, ($UNAVAILABLE_SQL) AS unavailable, (SELECT uf.fingerprint FROM photo_files uf WHERE " +
            "uf.photo_id = p.id AND uf.unreadable_at IS NOT NULL LIMIT 1) AS unreadable_fingerprint, " +
            "$IN_TRASH_SQL AS in_trash " + CELLS_FROM

    /**
     * The statement text and its arguments, in order (exposed for tests). [today] is the device's date: the Date
     * presets are relative to it.
     */
    fun build(query: PhotoQuery, today: LocalDate = LocalDate.now()): Pair<String, List<Any>> {
        val clauses = buildList {
            add(Clause("p.hidden = 0"))
            if (!query.withUnopenable) add(Clause("(NOT $SERVER_SOURCE_SQL OR $SERVER_LISTED_SQL)"))
            add(Clause("NOT $VANISHED_SQL"))
            // Hoard's trash shows only when its filter is on (alone, or OR'ed with the other Sync choices).
            if (SyncFilter.IN_TRASH !in query.filters.sync) add(Clause("NOT $IN_TRASH_SQL"))
            scopeClause(query.scope)?.let(::add)
            addAll(filterClauses(query.filters, today))
            if (query.unavailableOnly) add(Clause("($UNAVAILABLE_SQL)"))
            query.search.trim().takeIf { it.isNotEmpty() }?.let {
                add(Clause("p.name LIKE ? ESCAPE '\\'", listOf("%" + escapeLike(it) + "%")))
            }
        }
        val sql = buildString {
            append(SELECT)
            append(" WHERE ").append(clauses.joinToString(" AND ") { it.sql })
            append(" ORDER BY ").append(order(query))
            if (query.scope == LibraryScope.Recent) append(" LIMIT ").append(RECENT_LIMIT)
        }
        return sql to clauses.flatMap { it.args }
    }

    private class Clause(val sql: String, val args: List<Any> = emptyList())

    /**
     * Every view lists this device's photos and the Server photos that open (FIX/V): one row per photo, since a Server
     * photo whose file shows up here is merged into this device's photo (ADR 0018 "Identity", FIX/V).
     */
    private fun scopeClause(scope: LibraryScope): Clause? = when (scope) {
        LibraryScope.All -> null
        LibraryScope.Recent -> Clause("p.last_opened_at IS NOT NULL")
    }

    /** One clause per group that has choices: its choices joined by OR. */
    private fun filterClauses(filters: PhotoFilters, today: LocalDate): List<Clause> = listOfNotNull(
        group(sourceChoices(filters.sources)),
        group(
            filters.culling.sorted().map {
                when (it) {
                    CullingFilter.PICKED -> Clause("p.flag = 'PICK'")
                    CullingFilter.STARRED -> Clause("p.rating >= 1")
                    CullingFilter.REJECTED -> Clause("p.flag = 'REJECT'")
                }
            },
        ),
        group(
            filters.edits.sorted().map {
                when (it) {
                    // Per grid cell (docs/adr/0025): a virtual copy is edited or not on its own.
                    EditFilter.EDITED -> Clause(EDITED_SQL)

                    EditFilter.NOT_EDITED -> Clause("NOT $EDITED_SQL")
                }
            },
        ),
        group(
            filters.types.sorted().map {
                when (it) {
                    TypeFilter.RAW -> Clause("p.has_raw = 1")
                    TypeFilter.JPEG -> Clause("p.has_raw = 0")
                }
            },
        ),
        group(
            filters.sync.sorted().map {
                when (it) {
                    SyncFilter.SYNCED -> Clause(SYNCED_SQL)
                    SyncFilter.NOT_SYNCED -> Clause("NOT $SYNCED_SQL")
                    SyncFilter.IN_TRASH -> Clause(IN_TRASH_SQL)
                }
            },
        ),
        group(filters.dates.sortedBy { dateOrder(it) }.map { dateClause(it, today) }),
        group(
            filters.cameras.sortedWith(compareBy({ it.make }, { it.model })).map {
                Clause("(p.camera_make = ? AND p.camera_model = ?)", listOf(it.make, it.model))
            },
        ),
        group(filters.lenses.sortedBy { it.name }.map { Clause("p.lens = ?", listOf(it.name)) }),
    )

    /** A stable order of the Date group's choices (the statement text does not depend on set order). */
    private fun dateOrder(filter: DateFilter): String = when (filter) {
        DateFilter.ThisMonth -> "0"
        DateFilter.Last30Days -> "1"
        DateFilter.ThisYear -> "2"
        DateFilter.OnThisDay -> "3"
        is DateFilter.Range -> "4${filter.from}${filter.to}"
    }

    /** UTC millis of [day]'s start: the grid's dates are wall-clock times stored as UTC (`photos.sort_time`). */
    fun dayStart(day: LocalDate): Long = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** The half-open `sort_time` range of a preset or a range, or null for "On this day" (not a range). */
    fun dateRange(filter: DateFilter, today: LocalDate): LongRange? = when (filter) {
        DateFilter.ThisMonth -> today.withDayOfMonth(1).let { dayStart(it) until dayStart(it.plusMonths(1)) }
        DateFilter.Last30Days -> dayStart(today.minusDays(LAST_DAYS - 1)) until dayStart(today.plusDays(1))
        DateFilter.ThisYear -> today.withDayOfYear(1).let { dayStart(it) until dayStart(it.plusYears(1)) }
        DateFilter.OnThisDay -> null
        is DateFilter.Range -> dayStart(filter.from) until dayStart(filter.to.plusDays(1))
    }

    /**
     * A range is `sort_time >= ? AND sort_time < ?` (the `sort_time` index); "On this day" compares the month and day
     * of every dated photo before this year (no index can serve it; measured in `LibraryMeasurementsTest`).
     */
    private fun dateClause(filter: DateFilter, today: LocalDate): Clause {
        val range = dateRange(filter, today)
        return if (range != null) {
            Clause("(p.sort_time >= ? AND p.sort_time < ?)", listOf(range.first, range.last + 1))
        } else {
            Clause(
                "(p.sort_time > $NO_DATE_AT_OR_BELOW AND p.sort_time < ? AND " +
                    "strftime('%m-%d', p.sort_time / 1000, 'unixepoch') = ?)",
                listOf(
                    dayStart(today.withDayOfYear(1)),
                    String.format(Locale.ROOT, "%02d-%02d", today.monthValue, today.dayOfMonth),
                ),
            )
        }
    }

    /**
     * How many listed cells each Date preset holds today (the filter sheet's counts): one statement, bound arguments,
     * read by `PhotoDao.observeDateCounts`.
     */
    fun dateCounts(today: LocalDate = LocalDate.now()): SupportSQLiteQuery {
        val presets = listOf(DateFilter.ThisMonth, DateFilter.Last30Days, DateFilter.ThisYear, DateFilter.OnThisDay)
        val names = listOf("this_month", "last_30_days", "this_year", "on_this_day")
        val clauses = presets.map { dateClause(it, today) }
        val sql = "SELECT " + clauses.zip(names).joinToString(", ") { (clause, name) ->
            "COALESCE(SUM(${clause.sql}), 0) AS $name"
        } + " $CELLS_FROM WHERE $LISTED_SQL"
        return SimpleSQLiteQuery(sql, clauses.flatMap { it.args }.toTypedArray())
    }

    private const val LAST_DAYS = 30L

    private fun sourceChoices(sources: Set<SourceFilter>): List<Clause> {
        val folders = sources.filterIsInstance<SourceFilter.Folder>().map { it.sourceId }.sorted()
        return listOfNotNull(
            folders.takeIf { it.isNotEmpty() }?.let { ids ->
                Clause("p.source_id IN (" + ids.joinToString(", ") { "?" } + ")", ids)
            },
            // Every photo another app handed over: hand-off photos, and folder photos a hand-off opened or merged
            // into (ADR 0011 "One photo across sources").
            // A Server photo with a hand-off time is a hand-off the Server source adopted (ADR 0018 "W3/C").
            Clause("p.handoff_at IS NOT NULL").takeIf { SourceFilter.FromApps in sources },
            Clause(SERVER_SOURCE_SQL).takeIf { SourceFilter.ServerOnly in sources },
        )
    }

    private fun group(choices: List<Clause>): Clause? = when (choices.size) {
        0 -> null
        1 -> choices.single()
        else -> Clause(choices.joinToString(" OR ", "(", ")") { it.sql }, choices.flatMap { it.args })
    }

    private fun order(query: PhotoQuery): String = when {
        query.scope == LibraryScope.Recent -> "p.last_opened_at DESC, p.id DESC"
        query.filters.onlyFromApps -> "p.handoff_at DESC, p.name COLLATE NOCASE ASC, p.id ASC"
        query.sort == PhotoSort.CAPTURE_NEWEST -> "p.sort_time DESC, p.name DESC, p.id DESC"
        query.sort == PhotoSort.CAPTURE_OLDEST -> "p.sort_time ASC, p.name ASC, p.id ASC"
        else -> "p.name COLLATE NOCASE ASC, p.id ASC"
    } + ", v.position ASC"

    fun toQuery(query: PhotoQuery): SupportSQLiteQuery {
        val (sql, args) = build(query)
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    /** `%`, `_` and the escape character itself match literally. */
    fun escapeLike(text: String): String = buildString {
        for (c in text) {
            if (c == '%' || c == '_' || c == '\\') append('\\')
            append(c)
        }
    }
}
