package com.ember.reader.core.repository

import com.ember.reader.core.database.entity.BookReaderPreferencesEntity
import com.ember.reader.core.model.ReaderPreferences
import com.ember.reader.core.model.ReaderTheme
import com.ember.reader.core.model.TapZoneBehavior
import com.ember.reader.core.testutil.FakeBookReaderPreferencesDao
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** App-wide settings are the same in every book, whatever a book's own settings hold. */
class BookReaderPreferencesThemeTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val global = ReaderPreferences(
        theme = ReaderTheme.CUSTOM_NIGHT,
        fontSize = 16f,
        leftTapZone = TapZoneBehavior.NEXT_PAGE,
    )
    private val dao = FakeBookReaderPreferencesDao()
    private val repository = BookReaderPreferencesRepository(
        dao = dao,
        globalRepo = mockk { every { preferencesFlow } returns flowOf(global) },
    )

    @Test
    fun `a book with its own settings shows the global app-wide settings`() = runTest {
        dao.seed(
            BookReaderPreferencesEntity(
                bookId = "b1",
                preferencesJson = json.encodeToString(
                    ReaderPreferences(theme = ReaderTheme.SEPIA, fontSize = 22f, lineHeight = 2f),
                ),
                updatedAt = Instant.EPOCH,
            )
        )

        val effective = repository.observeEffective("b1").first()

        assertEquals(ReaderTheme.CUSTOM_NIGHT, effective.theme)
        assertEquals(16f, effective.fontSize)
        assertEquals(TapZoneBehavior.NEXT_PAGE, effective.leftTapZone)
        assertEquals(2f, effective.lineHeight)
    }

    @Test
    fun `a book without its own settings shows the global ones`() = runTest {
        assertEquals(global, repository.observeEffective("b2").first())
    }
}
