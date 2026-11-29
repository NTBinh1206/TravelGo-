package com.travelgo.app.ui.favorites

import com.travelgo.app.data.location.InMemoryLocationProvider
import com.travelgo.app.data.model.GeoPoint
import com.travelgo.app.data.place.FakePlaceRepository
import com.travelgo.app.data.place.InMemoryFavorites
import com.travelgo.app.data.place.Place
import com.travelgo.app.data.place.PlaceRepository
import com.travelgo.app.ui.common.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Màn Địa điểm yêu thích: danh sách theo thứ tự mới thả tim, bỏ tim, điểm không tải được. */
@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesListViewModelTest {

    private val repo = FakePlaceRepository()
    private val location = InMemoryLocationProvider().apply { updateLocation(GeoPoint(16.0544, 108.2022), "Đà Nẵng") }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun place(id: String): Place = repo.getPlacesByIds(listOf(id)).single()

    private fun names(vm: FavoritesListViewModel) =
        (vm.uiState.value.places as LoadState.Ready).data.map { it.name }

    @Test fun noFavorites_readyAndEmpty() = runTest {
        val vm = FavoritesListViewModel(InMemoryFavorites(), repo, location)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(names(vm).isEmpty())
        assertEquals(0, vm.uiState.value.missing)
    }

    @Test fun newestFavoriteFirst_andRemoveUpdatesList() = runTest {
        val favorites = InMemoryFavorites()
        val vm = FavoritesListViewModel(favorites, repo, location)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        favorites.setFavorite(place("p2"), liked = true) // Mỹ Khê thả tim trước
        favorites.setFavorite(place("p1"), liked = true) // Cầu Rồng thả tim sau
        advanceUntilIdle()
        assertEquals(listOf("Cầu Rồng", "Bãi biển Mỹ Khê"), names(vm))

        vm.remove(place("p1")) {}
        advanceUntilIdle()
        assertEquals(listOf("Bãi biển Mỹ Khê"), names(vm))
    }

    @Test fun placeNotFound_countedAsMissing() = runTest {
        val favorites = InMemoryFavorites()
        val vm = FavoritesListViewModel(favorites, repo, location)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        favorites.setFavorite(place("p1"), liked = true)
        favorites.setFavorite(Place("n999", "Điểm đã bị xoá", "nui", "", 0.0, 0.0, 0.0, 0), liked = true)
        advanceUntilIdle()

        assertEquals(listOf("Cầu Rồng"), names(vm))
        assertEquals(1, vm.uiState.value.missing)
    }

    @Test fun repositoryFails_showsError_thenRetryWorks() = runTest {
        var fail = true
        val flaky = object : PlaceRepository by repo {
            override suspend fun getPlacesByIds(ids: List<String>): List<Place> =
                if (fail) error("mất mạng") else repo.getPlacesByIds(ids)
        }
        val favorites = InMemoryFavorites().apply { setFavorite(place("p3"), liked = true) }
        val vm = FavoritesListViewModel(favorites, flaky, location)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(LoadState.Error, vm.uiState.value.places)

        fail = false
        vm.retry()
        advanceUntilIdle()
        assertEquals(listOf("Ngũ Hành Sơn"), names(vm))
    }
}
