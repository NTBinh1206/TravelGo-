package com.travelgo.app.data.place

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Chưa đăng nhập thì không lưu được yêu thích. */
class NotSignedInException : Exception("Chưa đăng nhập")

/**
 * Địa điểm yêu thích của tài khoản đang đăng nhập (Người 2).
 * Bản thật: [FirestoreFavorites]; chạy không cần Firebase (test, xem trước): [InMemoryFavorites].
 */
interface FavoriteRepository {
    /**
     * Id các điểm đã thả tim, điểm mới thả tim đứng đầu (màn Yêu thích hiện theo thứ tự này).
     * Đổi tài khoản thì tự đổi theo, đăng xuất thì rỗng.
     */
    val favoriteIds: StateFlow<Set<String>>

    /**
     * Thả tim ([liked] = true) hoặc bỏ tim. [favoriteIds] đổi ngay, không chờ mạng;
     * ghi lên máy chủ thất bại (bị luật chặn, chưa đăng nhập…) thì gọi [onError] và trạng thái quay lại như cũ.
     */
    fun setFavorite(place: Place, liked: Boolean, onError: (Throwable) -> Unit = {})

    /** Xoá cả danh sách của tài khoản đang đăng nhập (dùng khi xoá tài khoản). Lỗi thì ném ra. */
    suspend fun clearAll() {}
}

/** Bản lưu trong bộ nhớ, mất khi tắt app. */
class InMemoryFavorites : FavoriteRepository {
    private val ids = MutableStateFlow<Set<String>>(emptySet())
    override val favoriteIds: StateFlow<Set<String>> = ids.asStateFlow()

    override fun setFavorite(place: Place, liked: Boolean, onError: (Throwable) -> Unit) {
        // Điểm mới thả tim đứng đầu, giống bản Firestore.
        ids.update { if (liked) linkedSetOf(place.id) + it else it - place.id }
    }

    override suspend fun clearAll() {
        ids.value = emptySet()
    }
}
