package dev.hfps.reveal.feature.settings

import com.google.common.truth.Truth.assertThat
import dev.hfps.reveal.feature.settings.appearance.LanguageChoice
import org.junit.Test

class SettingsRouteTest {
    @Test
    fun `doors from outside Settings land on their pages`() {
        assertThat(SettingsLink.SYNC_STATUS.route).isEqualTo(SettingsRoute("SERVER"))
        assertThat(SettingsLink.PAIR.route).isEqualTo(SettingsRoute("SERVER"))
        assertThat(SettingsLink.ABOUT.route).isEqualTo(SettingsRoute("ABOUT"))
        assertThat(SettingsLink.AUTHOR.route).isEqualTo(SettingsRoute("EDITING"))
    }
}

class LanguageChoiceTest {
    @Test
    fun `language tags map to Reveal's translations`() {
        assertThat(LanguageChoice.of(null)).isEqualTo(LanguageChoice.SYSTEM)
        assertThat(LanguageChoice.of("")).isEqualTo(LanguageChoice.SYSTEM)
        assertThat(LanguageChoice.of("pt-BR")).isEqualTo(LanguageChoice.PORTUGUESE_BRAZIL)
        assertThat(LanguageChoice.of("pt")).isEqualTo(LanguageChoice.PORTUGUESE_BRAZIL)
        assertThat(LanguageChoice.of("pt-PT")).isEqualTo(LanguageChoice.PORTUGUESE_BRAZIL)
        assertThat(LanguageChoice.of("en")).isEqualTo(LanguageChoice.ENGLISH)
        assertThat(LanguageChoice.of("en-GB")).isEqualTo(LanguageChoice.ENGLISH)
        assertThat(LanguageChoice.of("pt-BR,en")).isEqualTo(LanguageChoice.PORTUGUESE_BRAZIL)
        // A language Reveal has no translation for (set in the system's App languages) shows as the system's.
        assertThat(LanguageChoice.of("fr-FR")).isEqualTo(LanguageChoice.SYSTEM)
    }

    @Test
    fun `every choice round-trips through its tag`() {
        for (choice in LanguageChoice.entries) assertThat(LanguageChoice.of(choice.tag)).isEqualTo(choice)
    }
}
