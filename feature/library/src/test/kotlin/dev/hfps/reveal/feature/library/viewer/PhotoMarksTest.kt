package dev.hfps.reveal.feature.library.viewer

import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.data.db.PhotoEntity
import dev.hfps.reveal.data.model.PhotoFormat
import dev.hfps.reveal.data.model.PickFlag
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** The viewer's stars and flags over a database that answers late, and a sync that changes the photo too. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhotoMarksTest {
    private val row = MutableStateFlow(
        PhotoEntity(
            id = 1,
            sourceId = 1,
            folder = "",
            folderDocumentId = "",
            stemKey = "",
            name = "a.jpg",
            format = PhotoFormat.JPEG,
            hasRaw = false,
            sortTime = 0,
            addedAt = 0,
        ),
    )

    @Test
    fun `a mark shows at the tap, the last tap stays, and a later pull rules`() = runTest(UnconfinedTestDispatcher()) {
        val slow = ArrayDeque(List(3) { CompletableDeferred<Unit>() })
        val written = mutableListOf<Any>()
        val gates = slow.toList()
        val marks = PhotoMarks(
            backgroundScope,
            setRating = { _, stars ->
                slow.removeFirst().await()
                written += stars
                row.update { it.copy(rating = stars) }
            },
            setFlag = { _, flag ->
                slow.removeFirst().await()
                written += flag
                row.update { it.copy(flag = flag) }
            },
        )
        val shown = mutableListOf<Pair<Int, PickFlag>>()
        backgroundScope.launch { marks.over(1) { row }.collect { it?.let { p -> shown += p.rating to p.flag } } }

        marks.rate(1, 3)
        marks.rate(1, 5)
        marks.flag(1, PickFlag.PICK)
        assertThat(shown.last()).isEqualTo(5 to PickFlag.PICK)
        val tapped = shown.size
        gates.forEach { it.complete(Unit) }
        assertThat(written).containsExactly(3, 5, PickFlag.PICK).inOrder()
        // The first write's row (3 stars) never shows over the second tap.
        assertThat(shown.drop(tapped).map { it.first }.toSet()).containsNoneIn(setOf(0, 3))

        // Another device's change arrives after the writes: it is what shows.
        row.update { it.copy(rating = 1, flag = PickFlag.REJECT) }
        assertThat(shown.last()).isEqualTo(1 to PickFlag.REJECT)
    }
}
