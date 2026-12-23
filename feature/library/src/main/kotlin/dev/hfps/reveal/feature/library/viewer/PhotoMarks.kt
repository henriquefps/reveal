package dev.hfps.reveal.feature.library.viewer

import dev.hfps.reveal.data.db.PhotoEntity
import dev.hfps.reveal.data.model.PickFlag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The viewer's stars and flags, shown at the tap and written in the order of the taps. A mark lies over the database's
 * row only until its own write has ended: from then on the row is read again and rules, also when a sync changes it.
 * [scope] outlives the screen, so leaving it loses no write.
 */
internal class PhotoMarks(
    private val scope: CoroutineScope,
    private val setRating: suspend (photoId: Long, rating: Int) -> Unit,
    private val setFlag: suspend (photoId: Long, flag: PickFlag) -> Unit,
) {
    /** [value] asked for by the write number [write]. */
    private class Asked<T>(val value: T, val write: Long)

    private val ratings = MutableStateFlow<Map<Long, Asked<Int>>>(emptyMap())
    private val flags = MutableStateFlow<Map<Long, Asked<PickFlag>>>(emptyMap())
    private val writes = Mutex()
    private var last = 0L

    /** The last write that ended; they end in order. */
    private val ended = MutableStateFlow(0L)

    fun rate(photoId: Long, rating: Int) {
        val write = ++last
        ratings.update { it + (photoId to Asked(rating, write)) }
        run(write) { setRating(photoId, rating) }
    }

    fun flag(photoId: Long, flag: PickFlag) {
        val write = ++last
        flags.update { it + (photoId to Asked(flag, write)) }
        run(write) { setFlag(photoId, flag) }
    }

    private fun run(write: Long, block: suspend () -> Unit) {
        scope.launch {
            writes.withLock {
                try {
                    block()
                } finally {
                    ended.value = write
                }
            }
        }
    }

    /** [row]'s photo with what the database does not have yet. Every row is read after the writes it stands for. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun over(photoId: Long, row: () -> Flow<PhotoEntity?>): Flow<PhotoEntity?> = combine(
        ended.flatMapLatest { done -> row().map { it to done } },
        ratings,
        flags,
    ) { (photo, done), ratings, flags ->
        photo?.copy(
            rating = ratings[photoId]?.takeIf { it.write > done }?.value ?: photo.rating,
            flag = flags[photoId]?.takeIf { it.write > done }?.value ?: photo.flag,
        )
    }
}
