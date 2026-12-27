package com.nicos.pokedex_compose

import com.nicos.pokedex_compose.data.mappers.StatsUi
import com.nicos.pokedex_compose.data.network.PokemonService
import com.nicos.pokedex_compose.data.network.dto.PokemonDetailsDto
import com.nicos.pokedex_compose.data.network.dto.StatDto
import com.nicos.pokedex_compose.data.network.dto.StatsDto
import com.nicos.pokedex_compose.data.repository_impl.PokemonDetailsRepositoryImpl
import com.nicos.pokedex_compose.data.room_database.entities.PokemonDetailsEntity
import com.nicos.pokedex_compose.data.room_database.entities.PokemonDetailsWithStatsEntity
import com.nicos.pokedex_compose.data.room_database.entities.StatsEntity
import com.nicos.pokedex_compose.data.room_database.entities.daos.PokemonDetailsDao
import com.nicos.pokedex_compose.data.room_database.entities.daos.StatsDao
import com.nicos.pokedex_compose.data.room_database.init_database.MyRoomDatabase
import com.nicos.pokedex_compose.utils.generic_classes.HandlingError
import com.nicos.pokedex_compose.utils.generic_classes.Resource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PokemonDetailsRepositoryImplTest {

    private val cached = PokemonDetailsWithStatsEntity(
        PokemonDetailsEntity("pikachu", 60),
        listOf(StatsEntity(1, 90, "speed", "pikachu"))
    )
    private val detailsDao = mockk<PokemonDetailsDao>(relaxUnitFun = true) {
        coEvery { getPokemonDetailsWithStatsAndStatsByName(any()) } returns null
        coEvery { getPokemonDetailsWithStatsAndStatsByName("pikachu") } returns cached
    }
    private val statsDao = mockk<StatsDao>(relaxUnitFun = true)
    private val database = mockk<MyRoomDatabase> {
        every { pokemonDetailDao() } returns detailsDao
        every { statsDao() } returns statsDao
    }
    private val service = mockk<PokemonService>()
    private val handlingError = mockk<HandlingError> {
        every { handleErrorMessage(any()) } returns "error message"
    }
    private val repository = PokemonDetailsRepositoryImpl(database, service, handlingError)

    @Test
    fun fetch_replacesOldStatsAndReturnsDetails() = runTest {
        coEvery { service.getPokemonDetails("url") } returns PokemonDetailsDto(
            name = "pikachu",
            statsEntity = mutableListOf(StatsDto(90, StatDto("speed"), null)),
            weight = 60
        )

        val result = repository.fetchPokemonDetails(url = "url", name = "pikachu").single()

        assertTrue(result is Resource.Success)
        assertEquals(60, result.data!!.weight)
        assertEquals(listOf(StatsUi(90, "speed", "pikachu")), result.data!!.stats)
        coVerifyOrder {
            statsDao.deleteByPokemonName("pikachu")
            detailsDao.insertOrReplaceObject(PokemonDetailsEntity("pikachu", 60))
            statsDao.insertOrReplaceObject(
                StatsEntity(baseStat = 90, statName = "speed", pokemonName = "pikachu")
            )
        }
    }

    @Test
    fun fetch_ignoresStatsWithoutStat() = runTest {
        coEvery { service.getPokemonDetails("url") } returns
                PokemonDetailsDto("pikachu", mutableListOf(StatsDto(90, null, null)), 60)

        repository.fetchPokemonDetails(url = "url", name = "pikachu").single()

        coVerify(exactly = 0) { statsDao.insertOrReplaceObject(any()) }
    }

    @Test
    fun fetch_whenServiceFails_emitsErrorWithMessage() = runTest {
        coEvery { service.getPokemonDetails(any()) } throws IOException()

        val result = repository.fetchPokemonDetails(url = "url", name = "pikachu").single()

        assertTrue(result is Resource.Error)
        assertEquals("error message", result.message)
    }

    @Test
    fun offline_returnsCachedDetails() = runTest {
        assertEquals("pikachu", repository.offline("pikachu").single().data!!.name)
    }

    @Test
    fun offline_withoutCache_returnsNoData() = runTest {
        val result = repository.offline("mew").single()

        assertTrue(result is Resource.Success)
        assertNull(result.data)
    }
}