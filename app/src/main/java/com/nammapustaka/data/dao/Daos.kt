package com.nammapustaka.data.dao

import androidx.room.*
import com.nammapustaka.data.entities.*
import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────
// BookDao
// ─────────────────────────────────────────────────────────────
@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY title ASC")
    fun getAllBooks(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE category = :category ORDER BY title ASC")
    fun getBooksByCategory(category: BookCategory): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE title LIKE '%' || :query || '%' OR author LIKE '%' || :query || '%' ORDER BY title ASC")
    fun searchBooks(query: String): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE bookId = :id")
    suspend fun getBookById(id: Long): Book?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: Book): Long

    @Update
    suspend fun updateBook(book: Book)

    @Delete
    suspend fun deleteBook(book: Book)

    @Query("""
        UPDATE books
        SET averageRating = (SELECT AVG(starRating) FROM reviews WHERE bookId = :bookId),
            ratingCount = (SELECT COUNT(*) FROM reviews WHERE bookId = :bookId)
        WHERE bookId = :bookId
    """)
    suspend fun refreshRating(bookId: Long)
}

// ─────────────────────────────────────────────────────────────
// TransactionDao
// ─────────────────────────────────────────────────────────────
@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY issueDate DESC")
    fun getAllTransactions(): Flow<List<BookTransaction>>

    @Query("SELECT * FROM transactions WHERE studentId = :studentId ORDER BY issueDate DESC")
    fun getTransactionsByStudent(studentId: Long): Flow<List<BookTransaction>>

    @Query("SELECT * FROM transactions WHERE isOverdue = 1 AND returnDate IS NULL")
    fun getOverdueTransactions(): Flow<List<BookTransaction>>

    @Query("SELECT * FROM transactions WHERE bookId = :bookId AND returnDate IS NULL LIMIT 1")
    suspend fun getActiveTransactionForBook(bookId: Long): BookTransaction?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: BookTransaction): Long

    @Update
    suspend fun updateTransaction(transaction: BookTransaction)

    @Query("UPDATE transactions SET isOverdue = 1 WHERE returnDate IS NULL AND dueDate < :today")
    suspend fun flagOverdueTransactions(today: String)

    // For librarian dashboard — count active borrows per student
    @Query("SELECT COUNT(*) FROM transactions WHERE studentId = :studentId AND returnDate IS NULL")
    suspend fun getActiveBorrowCountForStudent(studentId: Long): Int
}

// ─────────────────────────────────────────────────────────────
// ReviewDao
// ─────────────────────────────────────────────────────────────
@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews WHERE bookId = :bookId ORDER BY reviewDate DESC")
    fun getReviewsForBook(bookId: Long): Flow<List<Review>>

    @Query("SELECT * FROM reviews WHERE studentId = :studentId AND bookId = :bookId LIMIT 1")
    suspend fun getStudentReviewForBook(studentId: Long, bookId: Long): Review?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: Review): Long
}

// ─────────────────────────────────────────────────────────────
// UserDao
// ─────────────────────────────────────────────────────────────
@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY name ASC")
    fun getAllUsers(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE role = 'STUDENT' ORDER BY totalBooksBorrowed DESC")
    fun getLeaderboard(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE userId = :id")
    suspend fun getUserById(id: Long): User?

    @Query("SELECT * FROM users WHERE firebaseUid = :uid LIMIT 1")
    suspend fun getUserByFirebaseUid(uid: String): User?

    @Query("SELECT * FROM users WHERE role = :role ORDER BY name ASC")
    fun getUsersByRole(role: UserRole): Flow<List<User>>

    @Query("SELECT * FROM users WHERE userId = :userId AND pin = :pin LIMIT 1")
    suspend fun login(userId: Long, pin: String): User?

    @Query("SELECT * FROM users WHERE role = :role AND pin = :pin LIMIT 1")
    suspend fun loginByRoleAndPin(role: UserRole, pin: String): User?

    @Query("SELECT * FROM users WHERE role = :role LIMIT 1")
    suspend fun getFirstUserByRole(role: UserRole): User?

    // Hardcoded-string variants — bypass Enum TypeConverter issues at runtime
    @Query("SELECT * FROM users WHERE role = 'LIBRARIAN' AND pin = :pin LIMIT 1")
    suspend fun loginLibrarianByPin(pin: String): User?

    @Query("SELECT * FROM users WHERE role = 'LIBRARIAN' LIMIT 1")
    suspend fun getLibrarian(): User?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User): Long

    @Update
    suspend fun updateUser(user: User)

    @Query("UPDATE users SET totalPagesRead = totalPagesRead + :pages WHERE userId = :userId")
    suspend fun addPagesRead(userId: Long, pages: Int)

    @Query("UPDATE users SET totalBooksBorrowed = totalBooksBorrowed + 1 WHERE userId = :userId")
    suspend fun incrementBooksBorrowed(userId: Long)

    @Query("UPDATE users SET totalBooksBorrowed = 0, totalPagesRead = 0, monthYear = :newMonth")
    suspend fun resetLeaderboard(newMonth: String)
}
