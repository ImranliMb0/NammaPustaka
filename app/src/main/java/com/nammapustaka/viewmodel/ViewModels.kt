package com.nammapustaka.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.client.generativeai.GenerativeModel
import com.google.firebase.auth.FirebaseAuth
import com.nammapustaka.data.entities.*
import com.nammapustaka.data.repository.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────
// Auth state
// ─────────────────────────────────────────────────────────────
sealed class AuthState {
    object Idle    : AuthState()
    object Loading : AuthState()
    data class Success(val user: User) : AuthState()
    data class Error(val message: String) : AuthState()
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val userRepo: UserRepository,
    private val firebaseAuth: FirebaseAuth
) : ViewModel() {

    private val _currentUser  = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                // Seed librarian first so PIN login works immediately
                userRepo.seedLibrarianIfNeeded()

                // Restore Firebase session if still valid
                firebaseAuth.currentUser?.let { fbUser ->
                    // First try lookup by Firebase UID
                    var localUser = userRepo.getUserByFirebaseUid(fbUser.uid)
                    if (localUser == null) {
                        // Local DB was wiped — re-create the local row from Firebase profile
                        val month = SimpleDateFormat("MM-yyyy", Locale.US).format(Date())
                        val displayName = fbUser.displayName
                            ?: fbUser.email?.substringBefore("@")
                            ?: "Student"
                        // Guard against duplicate UID constraint violations
                        val existingByUid = userRepo.getUserByFirebaseUid(fbUser.uid)
                        localUser = existingByUid ?: run {
                            val newId = userRepo.addUser(
                                User(
                                    name = displayName,
                                    role = UserRole.STUDENT,
                                    pin = "",
                                    firebaseUid = fbUser.uid,
                                    monthYear = month
                                )
                            )
                            userRepo.getUserById(newId)
                        }
                    }
                    if (localUser != null) {
                        // Set currentUser but NOT authState - let the UI handle navigation
                        _currentUser.value = localUser
                    }
                }
            } catch (e: Exception) {
                // Session restore failed — user will need to log in manually
            }
        }
    }

    // ── Firebase sign-up (students only) ─────────────────────
    fun signUp(name: String, email: String, password: String, confirmPassword: String) {
        when {
            name.isBlank()              -> { _authState.value = AuthState.Error("Name cannot be empty."); return }
            !email.contains("@")        -> { _authState.value = AuthState.Error("Enter a valid email."); return }
            password.length < 6         -> { _authState.value = AuthState.Error("Password must be at least 6 characters."); return }
            password != confirmPassword -> { _authState.value = AuthState.Error("Passwords do not match."); return }
        }
        _authState.value = AuthState.Loading
        viewModelScope.launch {
            try {
                val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
                val fbUser = result.user!!
                val month  = SimpleDateFormat("MM-yyyy", Locale.US).format(Date())
                val newUser = User(
                    name = name.trim(),
                    role = UserRole.STUDENT,
                    pin = "",
                    firebaseUid = fbUser.uid,
                    monthYear = month
                )
                val newId   = userRepo.addUser(newUser)
                val created = userRepo.getUserById(newId)!!
                _authState.value   = AuthState.Success(created)
                _currentUser.value = created
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.message ?: "Sign-up failed.")
            }
        }
    }

    // ── Firebase login (students) ─────────────────────────────
    fun loginWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _authState.value = AuthState.Error("Enter email and password.")
            return
        }
        _currentUser.value = null
        _authState.value = AuthState.Loading

        viewModelScope.launch {
            try {
                val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
                val fbUser = result.user!!

                // Look up local user by Firebase UID
                var localUser = userRepo.getUserByFirebaseUid(fbUser.uid)

                if (localUser == null) {
                    // First login on this device or after local DB reset
                    // Double-check: another coroutine may have inserted the row already
                    localUser = userRepo.getUserByFirebaseUid(fbUser.uid)
                }

                if (localUser == null) {
                    // Still null — create local row
                    val month = SimpleDateFormat("MM-yyyy", Locale.US).format(Date())
                    val displayName = fbUser.displayName
                        ?: email.trim().substringBefore("@")
                    val newId = userRepo.addUser(
                        User(
                            name = displayName,
                            role = UserRole.STUDENT,
                            pin = "",
                            firebaseUid = fbUser.uid,
                            monthYear = month
                        )
                    )
                    localUser = userRepo.getUserById(newId)
                            // Final fallback: look up by UID in case of REPLACE conflict
                        ?: userRepo.getUserByFirebaseUid(fbUser.uid)
                }

                if (localUser != null) {
                    _currentUser.value = localUser
                    _authState.value = AuthState.Success(localUser)
                } else {
                    _authState.value = AuthState.Error("Could not load user profile. Please try again.")
                }
            } catch (e: Exception) {
                // Provide friendlier messages for common Firebase errors
                val msg = when {
                    e.message?.contains("no user record", ignoreCase = true) == true ->
                        "No account found with this email. Please sign up first."
                    e.message?.contains("password is invalid", ignoreCase = true) == true ||
                            e.message?.contains("wrong-password", ignoreCase = true) == true ->
                        "Incorrect password. Please try again."
                    e.message?.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) == true ->
                        "Incorrect email or password. Please try again."
                    e.message?.contains("badly formatted", ignoreCase = true) == true ->
                        "Please enter a valid email address."
                    e.message?.contains("network", ignoreCase = true) == true ||
                            e.message?.contains("timeout", ignoreCase = true) == true ->
                        "Network error. Please check your connection and try again."
                    else -> e.message ?: "Login failed."
                }
                _authState.value = AuthState.Error(msg)
            }
        }
    }

    // ── Librarian PIN login ───────────────────────────────────
    fun loginAsLibrarian(libId: String, pin: String) {
        _currentUser.value = null
        _authState.value = AuthState.Loading
        val trimmedId  = libId.trim()
        val trimmedPin = pin.trim()

        if (trimmedId.isBlank() || trimmedPin.isBlank()) {
            _authState.value = AuthState.Error("Enter both Librarian ID and PIN.")
            return
        }
        if (trimmedId != "lib01") {
            _authState.value = AuthState.Error("Invalid Librarian ID. Use 'lib01'.")
            return
        }

        viewModelScope.launch {
            try {
                // Ensure the librarian seed row exists before querying
                val seededLib = userRepo.seedLibrarianIfNeeded()

                // Try matching the PIN
                val user = userRepo.loginLibrarian(trimmedPin)
                if (user == null) {
                    val allUsers = userRepo.allUsers.first()
                    println("DEBUG USERS: $allUsers")
                }

                if (user != null) {
                    _currentUser.value = user
                    _authState.value = AuthState.Success(user)
                } else {
                    // Show what the actual PIN is in debug; in prod just show generic error
                    _authState.value = AuthState.Error("Incorrect PIN. Default PIN is 1234.")
                }
            } catch (e: Exception) {
                _authState.value = AuthState.Error(e.message ?: "Librarian login failed.")
            }
        }
    }

    fun clearAuthError() {
        val current = _authState.value
        if (current is AuthState.Error || current is AuthState.Idle) {
            _authState.value = AuthState.Idle
        }
    }

    fun resetAuthState() {
        _authState.value = AuthState.Idle
    }

    fun logout() {
        firebaseAuth.signOut()
        _currentUser.value = null
        _authState.value   = AuthState.Idle
    }
}

// ─────────────────────────────────────────────────────────────
// BookViewModel
// ─────────────────────────────────────────────────────────────
@HiltViewModel
class BookViewModel @Inject constructor(
    private val bookRepo: BookRepository,
    private val txRepo: TransactionRepository,
    private val userRepo: UserRepository
) : ViewModel() {

    private val _searchQuery      = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow<BookCategory?>(null)

    val searchQuery: StateFlow<String>             = _searchQuery.asStateFlow()
    val selectedCategory: StateFlow<BookCategory?> = _selectedCategory.asStateFlow()

    val books: StateFlow<List<Book>> = combine(_searchQuery, _selectedCategory) { q, cat ->
        Pair(q, cat)
    }.flatMapLatest { (q, cat) ->
        when {
            q.isNotBlank() -> bookRepo.searchBooks(q)
            cat != null    -> bookRepo.booksByCategory(cat)
            else           -> bookRepo.allBooks
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onSearchQueryChanged(q: String)        { _searchQuery.value = q }
    fun onCategorySelected(cat: BookCategory?) { _selectedCategory.value = cat }

    suspend fun getBookById(id: Long): Book? = bookRepo.getBookById(id)

    /** Look up who currently has a book checked out; returns their name or null */
    suspend fun getBorrowerName(bookId: Long): String? {
        val tx = txRepo.getActiveTransactionForBook(bookId) ?: return null
        // Primary lookup by ID
        val byId = userRepo.getUserById(tx.studentId)
        if (byId != null) return byId.name
        // Fallback: search all users (handles mismatched local IDs after DB reset)
        return userRepo.allUsers.first().find { it.userId == tx.studentId }?.name
    }

    /**
     * Suspending addBook — returns the auto-generated bookId so the caller
     * can immediately chain a cover upload without a race condition.
     */
    suspend fun addBookSuspend(book: Book): Long = bookRepo.addBook(book)

    // Keep the fire-and-forget variant for call sites that don't need the ID
    fun addBook(book: Book) = viewModelScope.launch { bookRepo.addBook(book) }

    /**
     * Save cover image:
     * 1. Copy the content URI to a local app-internal file immediately (works offline).
     * 2. Then attempt to upload to Firebase Storage in the background and update coverImageUrl.
     */
    fun uploadCover(bookId: Long, imageUri: Uri, context: Context) {
        // Read the bytes IMMEDIATELY on the calling thread (still inside the activity-result
        // callback) before launching a coroutine — this prevents SecurityException on devices
        // that revoke the content URI permission once we leave the callback scope.
        val bytes: ByteArray? = try {
            context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
        } catch (_: Exception) { null }

        viewModelScope.launch {
            try {
                if (bytes == null) return@launch

                // Step 1 — write to local app-internal file so image shows even offline
                val localFile = File(context.filesDir, "cover_$bookId.jpg")
                localFile.writeBytes(bytes)
                val localPath = localFile.absolutePath
                bookRepo.getBookById(bookId)?.let {
                    bookRepo.updateBook(it.copy(coverImagePath = localPath))
                }

                // Step 2 — attempt Firebase Storage upload in background
                try {
                    val url = bookRepo.uploadCoverImage(bookId, imageUri)
                    bookRepo.getBookById(bookId)?.let {
                        bookRepo.updateBook(it.copy(coverImageUrl = url, coverImagePath = localPath))
                    }
                } catch (_: Exception) {
                    // Firebase upload failed; local file is already saved — image will still show
                }
            } catch (_: Exception) {}
        }
    }

    /** Persist a local file path as cover (pre-upload fallback) */
    fun updateCoverPath(bookId: Long, path: String) = viewModelScope.launch {
        bookRepo.getBookById(bookId)?.let { bookRepo.updateBook(it.copy(coverImagePath = path)) }
    }
}

// ─────────────────────────────────────────────────────────────
// TransactionViewModel
// ─────────────────────────────────────────────────────────────
@HiltViewModel
class TransactionViewModel @Inject constructor(
    private val txRepo: TransactionRepository
) : ViewModel() {

    val overdueTransactions = txRepo.overdueTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTransactions = txRepo.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun getStudentTransactions(studentId: Long) = txRepo.studentTransactions(studentId)

    suspend fun issueBook(bookId: Long, studentId: Long): Boolean =
        txRepo.issueBook(bookId, studentId)

    suspend fun registerBookFromQr(qrValue: String, studentId: Long): Book =
        txRepo.registerBookFromQr(qrValue, studentId)

    fun returnBook(bookId: Long, studentId: Long) =
        viewModelScope.launch { txRepo.returnBook(bookId, studentId) }

    fun syncOverdue() = viewModelScope.launch { txRepo.syncOverdueStatus() }
}

// ─────────────────────────────────────────────────────────────
// LeaderboardViewModel
// ─────────────────────────────────────────────────────────────
@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val userRepo: UserRepository
) : ViewModel() {
    val leaderboard = userRepo.leaderboard
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

// ─────────────────────────────────────────────────────────────
// ProfileViewModel
// ─────────────────────────────────────────────────────────────
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val userRepo: UserRepository,
    private val txRepo: TransactionRepository,
    private val bookRepo: BookRepository
) : ViewModel() {

    private val _profileUser = MutableStateFlow<User?>(null)
    val profileUser: StateFlow<User?> = _profileUser.asStateFlow()

    private val _borrowedBooks = MutableStateFlow<List<Pair<BookTransaction, Book?>>>(emptyList())
    val borrowedBooks: StateFlow<List<Pair<BookTransaction, Book?>>> = _borrowedBooks.asStateFlow()

    private val _saveSuccess = MutableStateFlow(false)
    val saveSuccess: StateFlow<Boolean> = _saveSuccess.asStateFlow()

    fun loadUser(userId: Long) {
        viewModelScope.launch {
            _profileUser.value = userRepo.getUserById(userId)
            txRepo.studentTransactions(userId).collect { txList ->
                _borrowedBooks.value = txList.map { tx ->
                    Pair(tx, bookRepo.getBookById(tx.bookId))
                }
            }
        }
    }

    fun saveProfile(userId: Long, name: String, phone: String, grade: String) {
        viewModelScope.launch {
            val user = userRepo.getUserById(userId) ?: return@launch
            userRepo.updateUser(user.copy(name = name, phone = phone, grade = grade))
            _profileUser.value = userRepo.getUserById(userId)
            _saveSuccess.value = true
        }
    }

    fun clearSaveSuccess() { _saveSuccess.value = false }
}

// ─────────────────────────────────────────────────────────────
// LibrarianViewModel
// ─────────────────────────────────────────────────────────────
@HiltViewModel
class LibrarianViewModel @Inject constructor(
    private val userRepo: UserRepository,
    private val txRepo: TransactionRepository,
    private val bookRepo: BookRepository
) : ViewModel() {

    val allStudents = userRepo.students()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTransactions = txRepo.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allBooks = bookRepo.allBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _bookMap = MutableStateFlow<Map<Long, Book>>(emptyMap())
    val bookMap: StateFlow<Map<Long, Book>> = _bookMap.asStateFlow()

    private val _userMap = MutableStateFlow<Map<Long, User>>(emptyMap())
    val userMap: StateFlow<Map<Long, User>> = _userMap.asStateFlow()

    init {
        viewModelScope.launch {
            bookRepo.allBooks.collect { books ->
                _bookMap.value = books.associateBy { it.bookId }
            }
        }
        viewModelScope.launch {
            userRepo.allUsers.collect { users ->
                _userMap.value = users.associateBy { it.userId }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// ChatViewModel
// ─────────────────────────────────────────────────────────────
data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val generativeModel: GenerativeModel,
    private val bookRepo: BookRepository
) : ViewModel() {

    private val _messages  = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _useKannada = MutableStateFlow(false)
    val useKannada: StateFlow<Boolean> = _useKannada.asStateFlow()

    fun toggleLanguage() { _useKannada.value = !_useKannada.value }

    fun sendMessage(userText: String) {
        if (userText.isBlank()) return
        _messages.update { it + ChatMessage(userText, isUser = true) }
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val lang = if (_useKannada.value) "Kannada" else "English"
                val ctx  = "You are Namma-Pustaka, a friendly library assistant for a rural school in Karnataka. Always respond in $lang. Help students find books, check availability, and suggest reading material. Keep answers concise and age-appropriate."
                val reply = generativeModel.generateContent("$ctx\n\nUser: $userText").text
                    ?: "Sorry, I could not process that."
                _messages.update { it + ChatMessage(reply, isUser = false) }
            } catch (e: Exception) {
                e.printStackTrace() // 🔥 ADD THIS

                _messages.update {
                    it + ChatMessage("Error: ${e.message}", false)
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearHistory() { _messages.value = emptyList() }
}