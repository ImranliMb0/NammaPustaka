package com.nammapustaka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.nammapustaka.data.entities.UserRole
import com.nammapustaka.ui.BottomNavItem
import com.nammapustaka.ui.Routes
import com.nammapustaka.ui.screens.*
import com.nammapustaka.ui.theme.NammaPustakaTheme
import com.nammapustaka.viewmodel.AuthState
import com.nammapustaka.viewmodel.AuthViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent { NammaPustakaTheme { NammaPustakaNavHost() } }
    }
}

@Composable
fun NammaPustakaNavHost(authViewModel: AuthViewModel = hiltViewModel()) {
    val navController = rememberNavController()
    val currentUser   by authViewModel.currentUser.collectAsState()
    val authState     by authViewModel.authState.collectAsState()
    val navBackStack  by navController.currentBackStackEntryAsState()
    val currentRoute  = navBackStack?.destination?.route

    val authRoutes    = setOf(Routes.LOGIN, Routes.SIGN_UP)
    val isLibrarian   = currentUser?.role == UserRole.LIBRARIAN
    val navItems      = if (isLibrarian) BottomNavItem.librarianItems else BottomNavItem.studentItems
    val showBottomBar = currentUser != null && currentRoute !in authRoutes
            && currentRoute != Routes.LIBRARIAN_DASH

    // Keep navigation driven by the single activity-scoped AuthViewModel below.
    // Passing this same instance into Login/Profile/etc. is important; otherwise
    // hiltViewModel() inside a NavHost destination creates a destination-scoped
    // AuthViewModel that the NavHost cannot observe, so login appears to do nothing.
    LaunchedEffect(currentUser, authState, currentRoute) {
        when {
            currentUser != null && currentRoute in authRoutes && authState !is AuthState.Loading -> {
                navController.navigate(
                    if (currentUser?.role == UserRole.LIBRARIAN) Routes.LIBRARIAN_DASH else Routes.CATALOG
                ) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            currentUser == null && currentRoute !in authRoutes && authState !is AuthState.Loading -> {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val dest = navBackStack?.destination
                    navItems.forEach { item ->
                        NavigationBarItem(
                            icon    = { Icon(item.icon, item.labelRes) },
                            label   = { Text(item.labelRes) },
                            selected = dest?.hierarchy?.any { it.route == item.route } == true,
                            onClick  = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState    = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController    = navController,
            startDestination = Routes.LOGIN,
            modifier         = Modifier.padding(innerPadding)
        ) {
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoginSuccess     = { /* handled by NavHost LaunchedEffect */ },
                    onNavigateToSignUp = { navController.navigate(Routes.SIGN_UP) },
                    vm                 = authViewModel
                )
            }

            composable(Routes.SIGN_UP) {
                SignUpScreen(
                    onSignUpSuccess = { /* handled by NavHost LaunchedEffect */ },
                    onNavigateBack  = { navController.popBackStack() },
                    vm              = authViewModel
                )
            }

            composable(Routes.CATALOG) {
                val user = currentUser ?: return@composable
                CatalogScreen(
                    role                 = user.role,
                    userName             = user.name,
                    onBookClick          = { bookId -> navController.navigate(Routes.bookDetail(bookId)) },
                    onAddBookClick       = { navController.navigate(Routes.ADD_BOOK) },
                    onLibrarianDashClick = { navController.navigate(Routes.LIBRARIAN_DASH) }
                )
            }

            composable("book_detail/{bookId}") { backStack ->
                val bookId = backStack.arguments?.getString("bookId")!!.toLong()
                BookDetailScreen(
                    bookId = bookId,
                    authVm = authViewModel,   // ← add this
                    onReviewClick = { navController.navigate("review/$bookId") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.BORROW) {
                QrBorrowScreen(authVm = authViewModel)
            }

            composable(Routes.LEADERBOARD) { LeaderboardScreen() }

            composable(Routes.CHATBOT) { ChatbotScreen() }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    authVm   = authViewModel,
                    onSignOut = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }

                    }

                )
            }

            composable(Routes.LIBRARIAN_DASH) {
                LibrarianDashboardScreen(
                    authVm = authViewModel,
                    onSignOut = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onAddBook = {
                        navController.navigate(Routes.ADD_BOOK)
                    }
                )
            }

            composable(Routes.ADD_BOOK) {
                AddBookScreen(onBookAdded = { navController.popBackStack() })
            }

            composable(Routes.REVIEW) { back ->
                val bookId = back.arguments?.getString("bookId")?.toLongOrNull() ?: return@composable
                ReviewScreen(
                    bookId            = bookId,
                    onReviewSubmitted = { navController.popBackStack() }
                )
            }
        }
    }
}
