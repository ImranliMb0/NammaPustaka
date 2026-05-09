package com.nammapustaka.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val LOGIN          = "login"
    const val SIGN_UP        = "sign_up"
    const val CATALOG        = "catalog"
    const val BORROW         = "borrow"
    const val LEADERBOARD    = "leaderboard"
    const val CHATBOT        = "chatbot"
    const val BOOK_DETAIL    = "book_detail/{bookId}"
    const val ADD_BOOK       = "add_book"
    const val REVIEW         = "review/{bookId}"
    const val PROFILE        = "profile"
    const val LIBRARIAN_DASH = "librarian_dashboard"

    fun bookDetail(bookId: Long) = "book_detail/$bookId"
    fun review(bookId: Long)     = "review/$bookId"
}

sealed class BottomNavItem(val route: String, val labelRes: String, val icon: ImageVector) {
    object Catalog     : BottomNavItem(Routes.CATALOG,     "Catalog",   Icons.Default.MenuBook)
    object Borrow      : BottomNavItem(Routes.BORROW,      "Borrow",    Icons.Default.QrCodeScanner)
    object Leaders     : BottomNavItem(Routes.LEADERBOARD, "Leaders",   Icons.Default.Leaderboard)
    object Chatbot     : BottomNavItem(Routes.CHATBOT,     "Chatbot",   Icons.Default.Chat)
    object Profile     : BottomNavItem(Routes.PROFILE,     "Profile",   Icons.Default.Person)

    companion object {
        val studentItems   = listOf(Catalog, Borrow, Leaders, Chatbot, Profile)
        val librarianItems = listOf(Catalog, Borrow, Leaders, Chatbot)
    }
}
