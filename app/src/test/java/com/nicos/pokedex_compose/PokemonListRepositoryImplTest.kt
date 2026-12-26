package com.nicos.pokedex_compose

import android.text.TextUtils
import com.nicos.pokedex_compose.data.network.PokemonService
import com.nicos.pokedex_compose.data.network.dto.PokemonDto
import com.nicos.pokedex_compose.data.network.pokemon_response_model.PokemonResponse
import com.nicos.pokedex_compose.data.repository_impl.PokemonListRepositoryImpl
import com.nicos.pokedex_compose.data.room_database.entities.PokemonEntity
import com.nicos.pokedex_compose.data.room_database.entities.daos.PokemonDao
import com.nicos.pokedex_compose.data.room_database.init_database.MyRoomDatabase
import com.nicos.pokedex_compose.utils.generic_classes.HandlingError
import com.nicos.pokedex_compose.utils.generic_classes.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class PokemonListRepositoryImplTest {

    private val saved = mutableListOf<PokemonEntity>()
    private val pokemonDao = mockk<PokemonDao> {
        coEvery { insertOrReplaceObject(any()) } answers { saved.add(firstArg()) }
        coEvery { getAllPokemon() } answers { saved.toMutableList() }
    }
    private val database = mockk<MyRoomDatabase> { every { pokemonDao() } returns pokemonDao }
    private val service = mockk<PokemonService>()
    private val handlingError = mockk<HandlingError> {
        every { handleErrorMessage(any()) } returns "error message"
    }
    private val repository = PokemonListRepositoryImpl(database, service, handlingError)

    @Before
    fun setUp() {
        // isDigitsOnly() delegates to TextUtils, which is only a stub in local unit tests.
        mockkStatic(TextUtils::class)
        every { TextUtils.isDigitsOnly(any()) } answers {
            firstArg<CharSequence>().all { it.isDigit() }
        }
    }

    @After
    fun tearDown() = unmockkStatic(TextUtils::class)

    @Test
    fun fetch_savesPokemonWithImageUrlAndOrder() = runTest {
        coEvery { service.getPokemon() } returns
                response("next", dto("bulbasaur", "https://pokeapi.co/api/v2/pokemon/1/"))

        val result = repository.fetchPokemonList(url = null).single()

        assertTrue(result is Resource.Success)
        assertEquals("next", result.nextUrl)
        val pokemon = result.data!!.single()
        assertEquals("bulbasaur", pokemon.name)
        assertEquals(1, pokemon.order)
        assertEquals(
            "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/home/1.png",
            pokemon.imageUrl
        )
    }

    @Test
    fun fetch_withUrl_requestsThatPage() = runTest {
        coEvery { service.getPokemon("page2") } returns response(null)

        repository.fetchPokemonList(url = "page2").single()

        coVerify(exactly = 1) { service.getPokemon("page2") }
        coVerify(exactly = 0) { service.getPokemon() }
    }

    @Test
    fun fetch_skipsPokemonWithoutNumericId() = runTest {
        coEvery { service.getPokemon() } returns
                response(null, dto("missingno", "https://pokeapi.co/api/v2/pokemon/unknown/"))

        val result = repository.fetchPokemonList(url = null).single()

        assertEquals(0, result.data!!.size)
    }

    @Test
    fun fetch_whenServiceFails_emitsErrorWithMessage() = runTest {
        coEvery { service.getPokemon() } throws IOException()

        val result = repository.fetchPokemonList(url = null).single()

        assertTrue(result is Resource.Error)
        assertEquals("error message", result.message)
    }

    @Test
    fun offline_returnsCachedPokemonWithoutTheNetwork() = runTest {
        saved += PokemonEntity("pikachu", "url", "image", 25)

        val result = repository.offline().single()

        assertEquals("pikachu", result.data!!.single().name)
        coVerify(exactly = 0) { service.getPokemon() }
    }

    private fun dto(name: String, url: String) =
        PokemonDto(name = name, url = url, imageUrl = null, order = null)

    private fun response(next: String?, vararg pokemon: PokemonDto) =
        PokemonResponse(nextUrl = next, results = mutableListOf(*pokemon))
}