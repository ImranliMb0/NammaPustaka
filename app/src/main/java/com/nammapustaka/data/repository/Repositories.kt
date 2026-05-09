package com.nammapustaka.data.repository

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.nammapustaka.data.dao.*
import com.nammapustaka.data.entities.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

private const val DATE_PATTERN  = "yyyy-MM-dd"
private const val MONTH_PATTERN = "MM-yyyy"

private fun formatDate(date: Date, pattern: String) =
    SimpleDateFormat(pattern, Locale.US).format(date)

private fun todayString()       = formatDate(Date(), DATE_PATTERN)
private fun plusDaysString(d: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, d)
    return formatDate(c.time, DATE_PATTERN)
}

// ─────────────────────────────────────────────────────────────
// BookRepository
// ─────────────────────────────────────────────────────────────
class BookRepository @Inject constructor(private val dao: BookDao) {
    val allBooks: Flow<List<Book>> = dao.getAllBooks()
    fun booksByCategory(category: BookCategory) = dao.getBooksByCategory(category)
    fun searchBooks(query: String) = dao.searchBooks(query)
    suspend fun getBookById(id: Long): Book? = dao.getBookById(id)
    suspend fun addBook(book: Book): Long = dao.insertBook(book)
    suspend fun updateBook(book: Book) = dao.updateBook(book)

    /** Upload a cover image to Firebase Storage and return the download URL */
    suspend fun uploadCoverImage(bookId: Long, imageUri: Uri): String {
        val ref = FirebaseStorage.getInstance()
            .reference.child("covers/$bookId.jpg")
        ref.putFile(imageUri).await()
        return ref.downloadUrl.await().toString()
    }
}

// ─────────────────────────────────────────────────────────────
// TransactionRepository
// ─────────────────────────────────────────────────────────────
class TransactionRepository @Inject constructor(
    private val transactionDao: TransactionDao,
    private val bookDao: BookDao,
    private val userDao: UserDao
) {
    val overdueTransactions: Flow<List<BookTransaction>> = transactionDao.getOverdueTransactions()
    val allTransactions: Flow<List<BookTransaction>>     = transactionDao.getAllTransactions()

    fun studentTransactions(studentId: Long) = transactionDao.getTransactionsByStudent(studentId)

    /** Returns the active (not yet returned) transaction for a book, or null */
    suspend fun getActiveTransactionForBook(bookId: Long): BookTransaction? =
        transactionDao.getActiveTransactionForBook(bookId)

    suspend fun issueBook(bookId: Long, studentId: Long): Boolean {
        if (transactionDao.getActiveTransactionForBook(bookId) != null) return false
        transactionDao.insertTransaction(
            BookTransaction(bookId = bookId, studentId = studentId,
                issueDate = todayString(), dueDate = plusDaysString(14))
        )
        bookDao.getBookById(bookId)?.let { bookDao.updateBook(it.copy(isAvailable = false)) }
        userDao.incrementBooksBorrowed(studentId)
        return true
    }

    /** Register a brand-new book from a QR scan, then issue it immediately */
    suspend fun registerBookFromQr(qrValue: String, studentId: Long): Book {
        val newId = bookDao.insertBook(
            Book(title = "Scanned Book", author = "Unknown",
                category = BookCategory.STORY, totalPages = 0, qrValue = qrValue)
        )
        val book = bookDao.getBookById(newId)!!
        transactionDao.insertTransaction(
            BookTransaction(bookId = newId, studentId = studentId,
                issueDate = todayString(), dueDate = plusDaysString(14))
        )
        bookDao.updateBook(book.copy(isAvailable = false))
        userDao.incrementBooksBorrowed(studentId)
        return book
    }

    suspend fun returnBook(bookId: Long, studentId: Long) {
        val active = transactionDao.getActiveTransactionForBook(bookId) ?: return
        transactionDao.updateTransaction(active.copy(returnDate = todayString(), isOverdue = false))
        bookDao.getBookById(bookId)?.let { bookDao.updateBook(it.copy(isAvailable = true)) }
    }

    suspend fun syncOverdueStatus() = transactionDao.flagOverdueTransactions(todayString())
}

// ─────────────────────────────────────────────────────────────
// ReviewRepository
// ─────────────────────────────────────────────────────────────
class ReviewRepository @Inject constructor(
    private val reviewDao: ReviewDao,
    private val bookDao: BookDao
) {
    fun getReviewsForBook(bookId: Long) = reviewDao.getReviewsForBook(bookId)

    suspend fun submitReview(review: Review) {
        reviewDao.insertReview(review)
        bookDao.refreshRating(review.bookId)
    }

    suspend fun hasStudentReviewed(studentId: Long, bookId: Long): Boolean =
        reviewDao.getStudentReviewForBook(studentId, bookId) != null
}

// ─────────────────────────────────────────────────────────────
// UserRepository
// ─────────────────────────────────────────────────────────────
class UserRepository @Inject constructor(private val dao: UserDao) {
    val leaderboard: Flow<List<User>> = dao.getLeaderboard()
    val allUsers: Flow<List<User>>    = dao.getAllUsers()

    suspend fun getUserById(id: Long): User?             = dao.getUserById(id)
    suspend fun getUserByFirebaseUid(uid: String): User? = dao.getUserByFirebaseUid(uid)
    suspend fun addUser(user: User): Long                = dao.insertUser(user)
    suspend fun updateUser(user: User)                   = dao.updateUser(user)
    fun students(): Flow<List<User>>                     = dao.getUsersByRole(UserRole.STUDENT)

    suspend fun login(userId: Long, pin: String, role: UserRole): User? =
        dao.login(userId, pin)?.takeIf { it.role == role }

    suspend fun loginLibrarian(pin: String): User? =
        dao.loginLibrarianByPin(pin)

    /** Seed the single librarian account on first launch */
    suspend fun seedLibrarianIfNeeded(): User {
        val existing = dao.getLibrarian()
        if (existing != null) {
            // Ensure PIN is correct (in case of data corruption or manual DB changes)
            if (existing.pin != "1234") {
                dao.updateUser(existing.copy(pin = "1234"))
                return dao.getUserById(existing.userId)!!
            }
            return existing
        }
        val month = formatDate(Date(), MONTH_PATTERN)
        val newId = dao.insertUser(User(
            name = "Librarian", role = UserRole.LIBRARIAN,
            pin = "1234", firebaseUid = "", monthYear = month
        ))
        return dao.getUserById(newId)!!
    }
}
