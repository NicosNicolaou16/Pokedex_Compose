package com.nicos.pokedex_compose


import com.nicos.pokedex_compose.data.mappers.PokemonDetailsUI
import com.nicos.pokedex_compose.data.mappers.StatsUi
import com.nicos.pokedex_compose.domain.repositories.PokemonDetailsRepository
import com.nicos.pokedex_compose.presentation.pokemon_details_screen.PokemonDetailsViewModel
import com.nicos.pokedex_compose.presentation.pokemon_details_screen.models.PokemonDetailsViewTypes
import com.nicos.pokedex_compose.utils.MainDispatcherRule
import com.nicos.pokedex_compose.utils.generic_classes.Resource
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PokemonDetailsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val details = PokemonDetailsUI(
        name = "pikachu",
        stats = mutableListOf(
            StatsUi(35, "hp", "pikachu"),
            StatsUi(90, "speed", "pikachu"),
        ),
        weight = 60
    )
    private val repository = mockk<PokemonDetailsRepository>()
    private val viewModel = PokemonDetailsViewModel(repository)

    @Test
    fun startsLoadingWithoutItems() {
        val state = viewModel.pokemonDetailsState.value

        assertTrue(state.isLoading)
        assertTrue(state.pokemonDetailsDataModelList.isEmpty())
    }

    @Test
    fun fetchSuccess_buildsHeaderFollowedByStats() = runTest {
        coEvery { repository.fetchPokemonDetails("url", "pikachu") } returns
                flowOf(Resource.Success(details))

        viewModel.requestToFetchPokemonDetails("url", "image", "pikachu").join()

        val state = viewModel.pokemonDetailsState.value
        assertFalse(state.isLoading)
        assertNull(state.error)

        val header = state.pokemonDetailsDataModelList.first()
        assertEquals(PokemonDetailsViewTypes.IMAGE_AND_NAME_VIEW_TYPE, header.pokemonDetailsViewTypes)
        assertEquals("pikachu", header.name)
        assertEquals("image", header.imageUrl)
        assertEquals(60, header.weight)

        val stats = state.pokemonDetailsDataModelList.drop(1)
        assertEquals(listOf("hp", "speed"), stats.map { it.statsUi?.statName })
        assertTrue(stats.all { it.pokemonDetailsViewTypes == PokemonDetailsViewTypes.STAT_VIEW_TYPE })
        assertTrue("bars are scaled to the highest stat", stats.all { it.maxValue == 90 })
    }

    @Test
    fun fetchError_showsTheMessage() = runTest {
        coEvery { repository.fetchPokemonDetails(any(), any()) } returns
                flowOf(Resource.Error(message = "no internet"))

        viewModel.requestToFetchPokemonDetails("url", "image", "pikachu").join()

        val state = viewModel.pokemonDetailsState.value
        assertFalse(state.isLoading)
        assertEquals("no internet", state.error)
    }

    @Test
    fun offlineSuccess_showsCachedDetails() = runTest {
        coEvery { repository.offline("pikachu") } returns flowOf(Resource.Success(details))

        viewModel.offline("image", "pikachu").join()

        assertEquals(3, viewModel.pokemonDetailsState.value.pokemonDetailsDataModelList.size)
    }

    @Test
    fun offlineWithoutCache_keepsLoadingWithoutItems() = runTest {
        coEvery { repository.offline("pikachu") } returns flowOf(Resource.Success(null))

        viewModel.offline("image", "pikachu").join()

        val state = viewModel.pokemonDetailsState.value
        assertTrue(state.isLoading)
        assertTrue(state.pokemonDetailsDataModelList.isEmpty())
    }
}