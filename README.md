# NammaPustaka2 — Project Context

## Overview

**NammaPustaka** (ನಮ್ಮ ಪುಸ್ತಕ, "Our Library" in Kannada) is an Android library management app built for schools. It supports two user roles — **Students** and **Librarians** — and covers the full lifecycle of book lending: catalog browsing, QR-based borrowing, direct in-app borrowing from the catalog, return tracking, reviews, a leaderboard, and an AI-powered chatbot.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM (ViewModel + StateFlow) |
| DI | Hilt (Dagger) |
| Local DB | Room (SQLite) |
| Auth | Firebase Authentication (email/password for students, PIN for librarian) |
| Storage | Firebase Storage (book cover images, profile photos) |
| AI Chatbot | Google Gemini (`gemini-3-flash-preview` via `generativeai` SDK) |
| Barcode/QR | ML Kit Barcode Scanning + CameraX |
| Image Loading | Coil |
| Navigation | Jetpack Navigation Compose |
| Permissions | Accompanist Permissions |
| Build | Gradle 8.7, AGP 8.4.0, Kotlin 2.0.21 |

---

## Project Structure

```
app/src/main/java/com/nammapustaka/
├── NammaPustakaApp.kt             # @HiltAndroidApp application class
├── MainActivity.kt                # Single activity; hosts NavHost + BottomNav
├── data/
│   ├── db/
│   │   └── NammaPustakaDatabase.kt   # Room database (version 1)
│   ├── entities/
│   │   └── Entities.kt               # Room entity data classes
│   ├── dao/
│   │   └── Daos.kt                   # DAO interfaces
│   └── repository/
│       └── Repositories.kt           # Repository layer (business logic)
├── di/
│   └── AppModule.kt                  # Hilt singleton module
├── ui/
│   ├── Navigation.kt                 # Routes + BottomNavItem sealed class
│   ├── theme/                        # Color, Type, Theme
│   └── screens/
│       ├── Screens.kt                # All Composable screens (monolithic file)
│       └── CatalogScreen.kt          # Catalog screen (split out)
└── viewmodel/
    └── ViewModels.kt                 # All ViewModels (monolithic file)
```

---

## Data Model

### Entities (Room)

**User**
- `userId` (PK, auto), `name`, `role` (STUDENT | LIBRARIAN), `pin`, `firebaseUid`, `totalBooksBorrowed`, `totalPagesRead`, `monthYear`, `phone`, `grade`, `profileImageUrl`

**Book**
- `bookId` (PK, auto), `title`, `author`, `category` (STORY | SCIENCE | HISTORY), `totalPages`, `coverImagePath`, `coverImageUrl`, `isAvailable`, `averageRating`, `ratingCount`, `qrValue`

**BookTransaction**
- `transactionId` (PK, auto), `bookId` (FK → Book), `studentId` (FK → User), `issueDate`, `dueDate`, `returnDate?`, `isOverdue`
- Borrow period: 14 days

**Review**
- `reviewId` (PK, auto), `bookId` (FK → Book), `studentId` (FK → User), `starRating`, `reviewText`, `reviewDate`

---

## Repositories

| Repository | Responsibility |
|---|---|
| `BookRepository` | CRUD for books; Firebase Storage upload for covers |
| `TransactionRepository` | Issue / return books; overdue tracking; QR-scan registration |
| `ReviewRepository` | Submit reviews; recalculate average rating on Book |
| `UserRepository` | CRUD for users; seed default librarian; leaderboard queries |

---

## ViewModels

All ViewModels are in `ViewModels.kt` and use `@HiltViewModel`.

| ViewModel | Screens used by |
|---|---|
| `AuthViewModel` | Login, SignUp, Profile, BookDetailScreen (shared activity-scoped instance) |
| `BookViewModel` | CatalogScreen, BookDetailScreen, AddBookScreen |
| `TransactionViewModel` | QrBorrowScreen, BookDetailScreen |
| `LeaderboardViewModel` | LeaderboardScreen |
| `LibrarianViewModel` | LibrarianDashboardScreen |
| `ChatViewModel` | ChatbotScreen |
| `ProfileViewModel` | ProfileScreen |
| `ReviewViewModel` | ReviewScreen |

**`AuthViewModel`** is the most important: it is created at the NavHost level and passed down explicitly to auth-related screens. Using `hiltViewModel()` inside a `NavHost` destination would create a destination-scoped instance that cannot be observed globally — a known bug this project explicitly guards against.

**`BookDetailScreen`** also requires `authVm` to be passed explicitly (activity-scoped) so it can read `currentUser` to determine the student's identity for borrowing. `TransactionViewModel` is destination-scoped via `hiltViewModel()` inside the composable and does not need to be passed.

---

## Navigation

**Routes (object)**

| Route constant | Screen |
|---|---|
| `login` | LoginScreen |
| `sign_up` | SignUpScreen |
| `catalog` | CatalogScreen |
| `borrow` | QrBorrowScreen |
| `leaderboard` | LeaderboardScreen |
| `chatbot` | ChatbotScreen |
| `book_detail/{bookId}` | BookDetailScreen |
| `add_book` | AddBookScreen |
| `review/{bookId}` | ReviewScreen |
| `profile` | ProfileScreen |
| `librarian_dashboard` | LibrarianDashboardScreen |

**Bottom Nav**
- Students: Catalog, Borrow, Leaders, Chatbot, Profile
- Librarians: Catalog, Borrow, Leaders, Chatbot (no Profile tab)
- Bottom bar is hidden on auth screens and the librarian dashboard

**Auth redirect logic (in `MainActivity`)**
- If `currentUser != null` and on an auth route → navigate to `catalog` (student) or `librarian_dashboard`
- If `currentUser == null` and not on an auth route → navigate to `login`

**`BookDetailScreen` call site (in nav graph)** must pass the activity-scoped `authViewModel`:
```kotlin
composable("book_detail/{bookId}") { backStack ->
    val bookId = backStack.arguments?.getString("bookId")!!.toLong()
    BookDetailScreen(
        bookId = bookId,
        authVm = authViewModel,
        onReviewClick = { navController.navigate("review/$bookId") },
        onBack = { navController.popBackStack() }
    )
}
```

---

## Authentication

**Students:** Firebase email/password sign-up & login. A local `User` row is created in Room after Firebase registration. On app restart, the Firebase session is restored and the local user is looked up by `firebaseUid`.

**Librarian:** A single librarian account is seeded into Room on first launch (via `userRepo.seedLibrarianIfNeeded()`). Login uses a local PIN check — no Firebase involved.

---

## Key Features

### QR / Barcode Borrowing (`QrBorrowScreen`)
- Uses CameraX + ML Kit to scan a book's QR code
- If the book exists in the DB → issues it to the logged-in student
- If the book is new → registers it as a skeleton record, then issues it
- 14-day borrow window; overdue detection

### Direct Catalog Borrowing (`BookDetailScreen`)
- Students can borrow a book directly from its detail page without scanning a QR code
- "Borrow this Book" button is shown only when: the book `isAvailable`, the logged-in user is a `STUDENT`, and no borrow attempt has been made yet in the current session
- On tap, calls `TransactionViewModel.issueBook(bookId, userId)` which goes through the same `TransactionRepository.issueBook()` path as QR borrowing — sets `isAvailable = false`, creates a `BookTransaction`, increments `totalBooksBorrowed`
- A green/red feedback banner appears after the attempt; the button is hidden after the first tap to prevent duplicate borrows
- The availability badge refreshes immediately by re-fetching the book from Room after a successful borrow
- Librarians see neither the borrow button nor the feedback banner (role-gated via `UserRole.STUDENT` check)
- The librarian dashboard's Books tab reflects the updated `isAvailable = false` state in real time via Room's Flow

### Librarian Dashboard (`LibrarianDashboardScreen`)
- Overview of all transactions, overdue books, and student list across 4 tabs: Students, Borrows, Overdue, Books
- **Books tab** shows every book with cover thumbnail, title, author, category tag, page count, available/borrowed status badge, due date + overdue warning when borrowed, and star rating if reviewed
- "Add Book" pill button in the top bar navigates to `AddBookScreen` from anywhere on the dashboard
- Empty state in the Books tab has a direct "Add First Book" CTA
- `LibrarianViewModel` exposes `allBooks` as a `StateFlow` (sourced from `BookRepository.allBooks`) so the tab reacts live to new books added and to availability changes triggered by student borrows
- `LibrarianDashboardScreen` signature: `onAddBook: () -> Unit = {}` (default `{}` means zero breaking changes to existing call sites that don't pass it)
- Separate from the bottom-nav flow; accessed only after PIN login

### AI Chatbot (`ChatbotScreen`)
- Powered by Google Gemini (`gemini-3-flash-preview`)
- `ChatViewModel` holds a conversation history list of `Content` objects and sends them with each new message for multi-turn context

### Leaderboard (`LeaderboardScreen`)
- Ranks students by `totalBooksBorrowed` for the current month (`monthYear` field)
- Top 3 are highlighted with gold / silver / bronze styling

### Book Reviews (`ReviewScreen`)
- Students submit a star rating + text after returning a book
- `ReviewRepository` recalculates and updates `Book.averageRating` and `ratingCount` on submission

---

## Permissions

Declared in `AndroidManifest.xml`:
- `CAMERA` — for QR scanning
- `INTERNET` — Firebase, Gemini API
- `READ_EXTERNAL_STORAGE` (maxSdkVersion 32) / `READ_MEDIA_IMAGES` — for picking cover/profile images

---

## Build Configuration

- `minSdk`: configured in `app/build.gradle.kts`
- `buildConfigField` used for `GEMINI_API_KEY` (set via local properties / CI secret)
- Kapt is used for Room and Hilt annotation processing
- Compose compiler plugin: `org.jetbrains.kotlin.plugin.compose` (Kotlin 2.0+)

---

## Known Design Notes

- **Monolithic files**: `Screens.kt` (~2,180 lines) and `ViewModels.kt` contain all screens and ViewModels respectively. Future refactoring should split these into per-feature packages.
- **No multi-module setup**: the entire app is a single `:app` module.
- **Room migration**: `fallbackToDestructiveMigration()` is enabled — schema changes wipe local data. Proper migrations should be added before production.
- **Librarian seeding**: the default librarian PIN is hardcoded in `UserRepository.seedLibrarianIfNeeded()`.
- **Date format**: dates are stored as `yyyy-MM-dd` strings; month-year for leaderboard grouping is `MM-yyyy`.
- **`BookDetailScreen` requires explicit `authVm`**: unlike most screens that use `hiltViewModel()` for auth, `BookDetailScreen` must receive the activity-scoped `AuthViewModel` as a parameter so it can read the current student's identity for borrowing. Forgetting this will cause borrowing to silently fail (userId = 0).
