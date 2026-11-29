package com.travelgo.app.ui.favorites

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.travelgo.app.components.CenterHeader
import com.travelgo.app.components.PlaceRowCard
import com.travelgo.app.components.PrimaryButton
import com.travelgo.app.data.place.FoodPlaces
import com.travelgo.app.data.place.Place
import com.travelgo.app.ui.common.LoadStatus
import com.travelgo.app.ui.common.dataOrNull
import com.travelgo.app.ui.food.FoodPlaceSheet
import com.travelgo.app.ui.theme.Blue
import com.travelgo.app.ui.theme.Muted
import com.travelgo.app.ui.theme.Navy

/**
 * Màn Địa điểm yêu thích (mở từ tab Cá nhân): các điểm đã thả tim, mới nhất ở trên.
 * Bấm thẻ để xem chi tiết (quán ăn thì mở bảng quán), bấm tim để bỏ khỏi danh sách.
 */
@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenPlace: (String) -> Unit,
    onExplore: () -> Unit,
    viewModel: FavoritesListViewModel = viewModel { FavoritesListViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val places = state.places.dataOrNull.orEmpty()
    val context = LocalContext.current
    var selectedFood by remember { mutableStateOf<Place?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        CenterHeader(title = "Địa điểm yêu thích", onBack = onBack, modifier = Modifier.padding(top = 8.dp))

        val noFavorites = state.places.dataOrNull?.isEmpty() == true && state.missing == 0
        if (noFavorites) {
            EmptyFavorites(onExplore)
        } else LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    if (places.isNotEmpty()) {
                        Text("${places.size} địa điểm đã lưu", color = Muted, fontSize = 15.sp)
                    }
                    LoadStatus(
                        state = state.places,
                        onRetry = viewModel::retry,
                        emptyText = "Chưa tải được các địa điểm đã lưu.",
                    )
                }
            }
            items(places, key = { it.id }) { place ->
                val isFood = FoodPlaces.isFood(place.category)
                PlaceRowCard(
                    place = place,
                    subtitle = if (isFood) place.tagline else place.address,
                    distanceKm = state.me?.distanceKmTo(place.location),
                    onClick = { if (isFood) selectedFood = place else onOpenPlace(place.id) },
                    trailing = {
                        IconButton(
                            onClick = {
                                viewModel.remove(place) { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                            },
                        ) {
                            Icon(Icons.Filled.Favorite, contentDescription = "Bỏ yêu thích ${place.name}", tint = Blue)
                        }
                    },
                )
            }
            if (state.missing > 0 && places.isNotEmpty()) {
                item {
                    Text(
                        "Còn ${state.missing} địa điểm chưa tải được thông tin. Kiểm tra mạng rồi mở lại màn này.",
                        color = Muted, fontSize = 13.sp,
                        modifier = Modifier.clickable(onClick = viewModel::retry).padding(vertical = 4.dp),
                    )
                }
            }
        }
    }

    FoodPlaceSheet(
        place = selectedFood,
        distanceKm = selectedFood?.let { food -> state.me?.distanceKmTo(food.location) },
        onDismiss = { selectedFood = null },
    )
}

/** Chưa thả tim điểm nào: hướng dẫn cách lưu và nút sang Khám phá. */
@Composable
private fun EmptyFavorites(onExplore: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = Blue, modifier = Modifier.size(48.dp))
        Text("Chưa có địa điểm yêu thích", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            "Bấm biểu tượng trái tim ở màn Khám phá, Tìm kiếm hoặc Chi tiết địa điểm để lưu lại nơi bạn muốn đến.",
            color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        PrimaryButton(text = "Khám phá địa điểm", onClick = onExplore, modifier = Modifier.padding(top = 8.dp))
    }
}
