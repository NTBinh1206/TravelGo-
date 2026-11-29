package com.travelgo.app.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.travelgo.app.data.auth.AppUser
import com.travelgo.app.data.auth.AuthRepository
import com.travelgo.app.data.place.FavoriteRepository
import com.travelgo.app.di.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val user: AppUser? = null,
    /** Đang đăng xuất hoặc đang xoá tài khoản (khoá các nút). */
    val busy: Boolean = false,
    /** Đã đăng xuất / xoá tài khoản xong: màn hình quay về màn Đăng nhập. */
    val signedOut: Boolean = false,
    /** Câu báo lỗi khi xoá tài khoản chưa được; màn hình hiện xong thì gọi [ProfileViewModel.messageShown]. */
    val message: String? = null,
)

/** ViewModel màn 05 · Cá nhân (Người 1): thông tin tài khoản, đăng xuất, xoá tài khoản. */
class ProfileViewModel(
    private val auth: AuthRepository = AppContainer.authRepository,
    private val favorites: FavoriteRepository = AppContainer.favorites,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState(user = auth.currentUser))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    /** Số địa điểm đã thả tim, hiện cạnh dòng "Địa điểm yêu thích". */
    val favoriteCount: StateFlow<Int> =
        favorites.favoriteIds.map { it.size }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Tài khoản Khách: đăng xuất là mất tài khoản, nên màn hình hỏi lại trước. */
    val isGuest: Boolean get() = auth.isGuest

    /**
     * Đăng xuất ở cả Firebase và Google. [context] chỉ dùng trong lúc gọi, không giữ lại.
     * Tài khoản Khách không đăng nhập lại được, nên xoá luôn (kèm danh sách yêu thích) cho khỏi để rác trên máy chủ.
     */
    fun signOut(context: Context) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            if (auth.isGuest) {
                runCatching { favorites.clearAll() }
                runCatching { auth.deleteAccount(context) }
            }
            auth.signOut(context)
            _uiState.update { it.copy(busy = false, signedOut = true) }
        }
    }

    /**
     * Xoá tài khoản: xoá danh sách yêu thích trên Firestore, rồi xoá tài khoản Firebase.
     * Firebase chỉ cho xoá khi vừa đăng nhập gần đây, nên kiểm tra trước để không xoá dở dang.
     */
    fun deleteAccount(context: Context) {
        if (_uiState.value.busy) return
        deletionBlockedReason(auth.isGuest, auth.msSinceSignIn())?.let { reason ->
            _uiState.update { it.copy(message = reason) }
            return
        }
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                favorites.clearAll()
                auth.deleteAccount(context)
                auth.signOut(context)
                _uiState.update { it.copy(busy = false, signedOut = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(busy = false, message = deletionErrorText(e)) }
            }
        }
    }

    fun messageShown() {
        _uiState.update { it.copy(message = null) }
    }

    companion object {
        /** Firebase đòi đăng nhập lại nếu lần đăng nhập gần nhất đã lâu (khoảng 5 phút). */
        const val RECENT_SIGN_IN_MS = 5 * 60_000L

        const val SIGN_IN_AGAIN =
            "Vì bảo mật, bạn cần đăng xuất rồi đăng nhập lại, sau đó xoá tài khoản trong vòng 5 phút."
        const val NO_NETWORK = "Không có kết nối mạng. Bật mạng rồi thử xoá lại."
        const val FAILED = "Chưa xoá được tài khoản, thử lại sau."

        /**
         * Lý do chưa xoá được ngay; null là xoá được. Tài khoản Google đăng nhập đã lâu phải đăng nhập lại trước
         * (tài khoản Khách thì không đăng nhập lại được nên vẫn cho thử).
         */
        fun deletionBlockedReason(isGuest: Boolean, msSinceSignIn: Long?): String? = when {
            msSinceSignIn == null -> FAILED
            !isGuest && msSinceSignIn > RECENT_SIGN_IN_MS -> SIGN_IN_AGAIN
            else -> null
        }

        fun deletionErrorText(e: Throwable): String = when (e) {
            is FirebaseAuthRecentLoginRequiredException -> SIGN_IN_AGAIN
            is FirebaseNetworkException -> NO_NETWORK
            is FirebaseFirestoreException ->
                if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) NO_NETWORK else FAILED
            else -> FAILED
        }
    }
}
