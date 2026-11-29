package com.travelgo.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.travelgo.app.ui.theme.Blue
import com.travelgo.app.ui.theme.BlueLight
import com.travelgo.app.ui.theme.Muted
import com.travelgo.app.ui.theme.Navy

/**
 * Thẻ nhắc khi vị trí đang ở nước ngoài (thường gặp trên máy ảo, mặc định đặt ở California):
 * bộ dữ liệu của TravelGo chỉ có địa điểm ở Việt Nam nên các danh sách sẽ trống.
 */
@Composable
fun OutsideVietnamCard(onChooseProvince: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(BlueLight, shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.TravelExplore, contentDescription = null, tint = Blue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Text("Bạn đang ở ngoài Việt Nam", color = Navy, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "TravelGo hiện chỉ có dữ liệu địa điểm và quán ăn ở Việt Nam. Chọn một tỉnh thành để xem gợi ý.",
            color = Muted,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
        )
        Button(
            onClick = onChooseProvince,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
        ) {
            Text("Chọn tỉnh thành", fontWeight = FontWeight.SemiBold)
        }
    }
}
