package com.nammapustaka.data.db

import androidx.room.*
import com.nammapustaka.data.dao.*
import com.nammapustaka.data.entities.*

class Converters {
    @TypeConverter fun fromUserRole(role: UserRole): String = role.name
    @TypeConverter fun toUserRole(name: String): UserRole = UserRole.valueOf(name)
    @TypeConverter fun fromBookCategory(cat: BookCategory): String = cat.name
    @TypeConverter fun toBookCategory(name: String): BookCategory = BookCategory.valueOf(name)
}

@Database(
    entities = [Book::class, BookTransaction::class, Review::class, User::class],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class NammaPustakaDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun transactionDao(): TransactionDao
    abstract fun reviewDao(): ReviewDao
    abstract fun userDao(): UserDao
}
