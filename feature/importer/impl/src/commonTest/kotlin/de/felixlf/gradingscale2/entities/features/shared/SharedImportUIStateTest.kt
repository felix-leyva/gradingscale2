package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedImportUIStateTest {
    private val rubrics = SharedImportUIState(
        query = "oral",
        list = SharedListState.Results(persistentListOf(SharedTestData.entry(1, "Oral"))),
        preview = SharedPreviewState.Loading(SharedTestData.id(1)),
        search = SharedSearch(SharedType.Rubrics, "DE", attempt = 3),
    )

    @Test
    fun forTheSamePartAndCountry_itIsShownAsItIs() {
        assertEquals(rubrics, rubrics.shownFor(SharedType.Rubrics, "DE"))
    }

    @Test
    fun forAnotherPartOrCountry_nothingOfItShows_butTheTypedText() {
        val waiting = rubrics.copy(list = SharedListState.Loading, preview = SharedPreviewState.None)

        assertEquals(waiting, rubrics.shownFor(SharedType.GradeScales, "DE"))
        assertEquals(waiting, rubrics.shownFor(SharedType.Rubrics, "AT"))
        assertEquals(waiting, rubrics.shownFor(SharedType.Rubrics, null))
    }

    /** Before the first answer, "Choose a country" would be wrong. */
    @Test
    fun beforeTheModelWasAsked_itIsLoading() {
        assertEquals(SharedListState.Loading, SharedImportUIState().shownFor(SharedType.Rubrics, null).list)
    }
}
