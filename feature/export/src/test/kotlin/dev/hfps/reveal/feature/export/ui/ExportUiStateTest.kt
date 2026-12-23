package dev.hfps.reveal.feature.export.ui

import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.feature.export.encode.EncoderSupport
import dev.hfps.reveal.feature.export.model.ExportFormat
import dev.hfps.reveal.feature.export.model.ExportOptions
import org.junit.Test

class ExportUiStateTest {
    private val first = ExportRequest.Versions(listOf(1, 2))
    private val second = ExportRequest.Versions(listOf(3))

    @Test
    fun `a run that finished while the sheet was closed is not the next export's result`() {
        val running = ExportUiState().openedFor(first).copy(run = ExportRun("job", 2, first))
        // Still running: the sheet follows it, whatever it is opened for.
        val reopened = running.openedFor(second)
        assertThat(reopened.run).isEqualTo(running.run)
        val finished = reopened.copy(run = reopened.run?.copy(finished = true))
        assertThat(finished.openedFor(second).run).isNull()
        // The same photos again: that is their result.
        assertThat(finished.openedFor(first).run?.finished).isTrue()
    }

    @Test
    fun `a format picked before the encoders are known is said to be missing`() {
        val state = ExportUiState(options = ExportOptions(format = ExportFormat.AVIF))
            .detected(EncoderSupport(heif = true, heicCodec = false, hevcMain10 = false))
        assertThat(state.options.format).isEqualTo(ExportFormat.JPEG)
        assertThat(state.lostFormat).isEqualTo(ExportFormat.AVIF)
    }
}
