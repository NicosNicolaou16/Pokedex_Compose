package com.nicos.pokedex_compose

import com.nicos.pokedex_compose.data.mappers.PokemonUi
import com.nicos.pokedex_compose.domain.repositories.PokemonListRepository
import com.nicos.pokedex_compose.presentation.pokemon_list_screen.PokemonListViewModel
import com.nicos.pokedex_compose.utils.MainDispatcherRule
import com.nicos.pokedex_compose.utils.generic_classes.Resource
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PokemonListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val bulbasaur = PokemonUi("bulbasaur", "url1", "image1", 1)
    private val ivysaur = PokemonUi("ivysaur", "url2", "image2", 2)

    // By default nothing is emitted, so each test only sees the source it sets up.
    private val repository = mockk<PokemonListRepository> {
        coEvery { fetchPokemonList(any()) } returns emptyFlow()
        coEvery { offline() } returns emptyFlow()
    }

    @Test
    fun startsLoading() {
        val state = PokemonListViewModel(repository).pokemonListState.value

        assertTrue(state.isLoading)
        assertNull(state.pokemonMutableList)
        assertNull(state.error)
    }

    @Test
    fun fetchSuccess_showsPokemonAndNextPage() = runTest {
        coEvery { repository.fetchPokemonList(null) } returns
                flowOf(Resource.Success(mutableListOf(bulbasaur), nextUrl = "page2"))

        val state = PokemonListViewModel(repository).pokemonListState.first { !it.isLoading }

        assertEquals(listOf(bulbasaur), state.pokemonMutableList)
        assertEquals("page2", state.nextPage)
        assertNull(state.error)
    }

    @Test
    fun fetchNextPage_replacesListAndNextPage() = runTest {
        coEvery { repository.fetchPokemonList("page2") } returns
                flowOf(Resource.Success(mutableListOf(bulbasaur, ivysaur), nextUrl = null))
        val viewModel = PokemonListViewModel(repository)

        viewModel.requestToFetchPokemon("page2").join()

        val state = viewModel.pokemonListState.value
        assertEquals(listOf(bulbasaur, ivysaur), state.pokemonMutableList)
        assertNull(state.nextPage)
    }

    @Test
    fun fetchError_showsTheMessage() = runTest {
        coEvery { repository.fetchPokemonList(null) } returns
                flowOf(Resource.Error(message = "no internet"))

        val state = PokemonListViewModel(repository).pokemonListState.first { !it.isLoading }

        assertEquals("no internet", state.error)
    }

    @Test
    fun offlineSuccess_showsCachedPokemon() = runTest {
        coEvery { repository.offline() } returns flowOf(Resource.Success(mutableListOf(bulbasaur)))

        val state = PokemonListViewModel(repository).pokemonListState.first { !it.isLoading }

        assertEquals(listOf(bulbasaur), state.pokemonMutableList)
        assertFalse(state.isLoading)
    }
}