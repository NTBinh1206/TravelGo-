package com.travelgo.app.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Xoá tài khoản: chỉ cho xoá khi vừa đăng nhập, câu báo lỗi dễ hiểu. */
class AccountDeletionTest {

    private val minute = 60_000L

    @Test fun googleSignedInJustNow_canDelete() {
        assertNull(ProfileViewModel.deletionBlockedReason(isGuest = false, msSinceSignIn = 2 * minute))
    }

    @Test fun googleSignedInLongAgo_mustSignInAgain() {
        assertEquals(
            ProfileViewModel.SIGN_IN_AGAIN,
            ProfileViewModel.deletionBlockedReason(isGuest = false, msSinceSignIn = 3 * 24 * 60 * minute),
        )
    }

    @Test fun guest_canAlwaysTry() {
        assertNull(ProfileViewModel.deletionBlockedReason(isGuest = true, msSinceSignIn = 10 * 24 * 60 * minute))
    }

    @Test fun notSignedIn_failsWithMessage() {
        assertEquals(ProfileViewModel.FAILED, ProfileViewModel.deletionBlockedReason(isGuest = false, msSinceSignIn = null))
    }

    @Test fun unknownError_saysTryLater() {
        assertEquals(ProfileViewModel.FAILED, ProfileViewModel.deletionErrorText(IllegalStateException("lỗi lạ")))
    }
}
