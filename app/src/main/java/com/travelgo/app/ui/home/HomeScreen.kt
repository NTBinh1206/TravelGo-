package com.travelgo.app.ui.home

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.travelgo.app.R
import com.travelgo.app.ui.common.EmptyActionButton
import com.travelgo.app.ui.common.LoadStatus
import com.travelgo.app.ui.common.NO_NEARBY_TEXT
import com.travelgo.app.ui.common.OutsideVietnamCard
import com.travelgo.app.ui.common.dataOrNull
import com.travelgo.app.data.place.Place
import com.travelgo.app.ui.food.FoodPlaceSheet
import com.travelgo.app.ui.explore.ExploreRequest
import com.travelgo.app.ui.explore.FOOD_GROUP
import com.travelgo.app.components.PlaceTileCard
import com.travelgo.app.components.SearchBarButton
import com.travelgo.app.components.SectionHeader
import com.travelgo.app.components.softShadow
import com.travelgo.app.ui.theme.Blue
import com.travelgo.app.ui.theme.Muted
import com.travelgo.app.ui.theme.Navy

/**
 * 03 · Trang chủ (Người 2). Màn hình chỉ hiển thị [HomeUiState] lấy từ [HomeViewModel]
 * và báo sự kiện (bấm, thử lại) ngược lên; không tự gọi Repository.
 */
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenNearby: () -> Unit,
    onChangeLocation: () -> Unit,
    onOpenPlace: (String) -> Unit,
    viewModel: HomeViewModel = viewModel { HomeViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val placeName = state.placeName
    val featured = state.featured
    val nearby = state.nearby.dataOrNull.orEmpty()
    val food = state.food.dataOrNull.orEmpty()
    var selectedFood by remember { mutableStateOf<Place?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 20.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Đổi vị trí", onClick = onChangeLocation)) {
                    // Tự chọn tỉnh / thành phố thì ghi "Đang xem" để người dùng biết đây không phải GPS.
                    Text(if (state.manualLocation) "Đang xem" else "Vị trí hiện tại", color = Muted, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = Blue, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(placeName ?: "Chọn vị trí", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = Muted)
                    }
                }
                val bellShape = RoundedCornerShape(16.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .softShadow(bellShape)
                        .background(Color.White, bellShape)
                        .clip(bellShape)
                        .clickable { showNotifications = true },
                ) {
                    // Chưa có thông báo nào nên không hiện chấm xanh "có tin mới".
                    Icon(Icons.Outlined.Notifications, contentDescription = "Thông báo", tint = Navy)
                }
            }
        }
        item {
            SearchBarButton(
                placeholder = "Bạn muốn đi đâu?",
                onClick = onOpenSearch,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
            )
        }
        if (state.outsideVietnam) {
            item {
                OutsideVietnamCard(
                    onChooseProvince = onChangeLocation,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp),
                )
            }
        }
        item {
            Banner(onClick = onOpenExplore, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp))
        }
        item {
            SectionHeader(
                "Điểm đến nổi bật", "Xem tất cả", onOpenExplore,
                Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(featured, key = { it.id }) { place ->
                    PlaceTileCard(
                        place = place,
                        onClick = {
                            // Mục 18: đổi vị trí sang thành phố này; "Gần bạn", "Ăn uống" tự tải lại theo nơi mới.
                            val moved = viewModel.goToCity(place)
                            val text = if (moved) "Đã đổi vị trí sang ${place.name}" else "Bạn đang xem ${place.name}"
                            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        }
        item {
            SectionHeader(
                "Gần bạn", "Xem tất cả", onOpenNearby,
                Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
            )
        }
        item {
            LoadStatus(
                state = state.nearby,
                onRetry = viewModel::retry,
                emptyText = NO_NEARBY_TEXT,
                emptyAction = { EmptyActionButton("Chọn vị trí khác", onChangeLocation) },
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(nearby, key = { it.id }) { place ->
                    PlaceTileCard(place = place, onClick = { onOpenPlace(place.id) })
                }
            }
        }
        item {
            SectionHeader(
                "Ăn uống quanh bạn", "Xem tất cả",
                {
                    ExploreRequest.open(FOOD_GROUP) // mở Khám phá ở sẵn chip "Ăn uống"
                    onOpenExplore()
                },
                Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
            )
        }
        item {
            LoadStatus(
                state = state.food,
                onRetry = viewModel::retry,
                emptyText = "Chưa tìm thấy quán ăn, quán nước nào quanh bạn trên OpenStreetMap.",
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(food, key = { it.id }) { place ->
                    // Chạm vào quán: hiện tấm thông tin (mở Google Maps, báo quán đã đóng cửa).
                    PlaceTileCard(
                        place = place,
                        subtitle = place.tagline,
                        flagged = place.id in state.flaggedFood,
                        onClick = { selectedFood = place },
                    )
                }
            }
        }
    }

    FoodPlaceSheet(
        place = selectedFood,
        distanceKm = selectedFood?.let { p -> state.me?.distanceKmTo(p.location) },
        onDismiss = { selectedFood = null },
    )

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            containerColor = Color.White,
            title = { Text("Thông báo", color = Navy, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Bạn chưa có thông báo nào.\n\nSắp ra mắt: báo cho bạn khi một quán trong danh sách yêu thích " +
                        "bị nhiều người báo đã đóng cửa.",
                    color = Muted,
                    fontSize = 15.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Đóng", color = Blue) }
            },
        )
    }
}

@Composable
private fun Banner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(20.dp))) {
        Image(
            painter = painterResource(R.drawable.img_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.50f), Color.Transparent)),
            ),
        )
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("HÀNH TRÌNH MÙA HÈ", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "Khám phá Việt Nam",
                color = Color.White,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.fillMaxWidth(0.6f),
            )
            Spacer(Modifier.height(2.dp))
            Text("Vẻ đẹp bất tận, ngay trong tầm tay.", color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Khám phá ngay",
                color = Blue,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}
