package com.nammapustaka.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────
// USER
// ─────────────────────────────────────────────────────────────
enum class UserRole { STUDENT, LIBRARIAN }

@Entity(tableName = "users")
data class User(
    @PrimaryKey(autoGenerate = true) val userId: Long = 0,
    val name: String,
    val role: UserRole,
    val pin: String,
    val firebaseUid: String = "",
    val totalBooksBorrowed: Int = 0,
    val totalPagesRead: Int = 0,
    val monthYear: String = "",
    val phone: String = "",
    val grade: String = "",
    val profileImageUrl: String = ""
)

// ─────────────────────────────────────────────────────────────
// BOOK
// ─────────────────────────────────────────────────────────────
enum class BookCategory { STORY, SCIENCE, HISTORY }

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true) val bookId: Long = 0,
    val title: String,
    val author: String,
    val category: BookCategory,
    val totalPages: Int,
    val coverImagePath: String = "",
    val coverImageUrl: String = "",
    val isAvailable: Boolean = true,
    val averageRating: Float = 0f,
    val ratingCount: Int = 0,
    val qrValue: String = ""
)

// ─────────────────────────────────────────────────────────────
// TRANSACTION
// ─────────────────────────────────────────────────────────────
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = Book::class, parentColumns = ["bookId"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = User::class, parentColumns = ["userId"], childColumns = ["studentId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("bookId"), Index("studentId")]
)
data class BookTransaction(
    @PrimaryKey(autoGenerate = true) val transactionId: Long = 0,
    val bookId: Long,
    val studentId: Long,
    val issueDate: String,
    val dueDate: String,
    val returnDate: String? = null,
    val isOverdue: Boolean = false
)

// ─────────────────────────────────────────────────────────────
// REVIEW
// ─────────────────────────────────────────────────────────────
@Entity(
    tableName = "reviews",
    foreignKeys = [
        ForeignKey(entity = Book::class, parentColumns = ["bookId"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = User::class, parentColumns = ["userId"], childColumns = ["studentId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("bookId"), Index("studentId")]
)
data class Review(
    @PrimaryKey(autoGenerate = true) val reviewId: Long = 0,
    val bookId: Long,
    val studentId: Long,
    val starRating: Int,
    val reviewText: String,
    val reviewDate: String
)
