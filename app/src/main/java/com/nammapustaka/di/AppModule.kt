package com.nammapustaka.di

import android.content.Context
import androidx.room.Room
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.nammapustaka.BuildConfig
import com.nammapustaka.data.dao.*
import com.nammapustaka.data.db.NammaPustakaDatabase
import com.nammapustaka.data.repository.*
import com.google.ai.client.generativeai.GenerativeModel
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NammaPustakaDatabase =
        Room.databaseBuilder(context, NammaPustakaDatabase::class.java, "namma_pustaka.db")
            .fallbackToDestructiveMigration().build()

    @Provides fun provideBookDao(db: NammaPustakaDatabase): BookDao           = db.bookDao()
    @Provides fun provideTransactionDao(db: NammaPustakaDatabase): TransactionDao = db.transactionDao()
    @Provides fun provideReviewDao(db: NammaPustakaDatabase): ReviewDao       = db.reviewDao()
    @Provides fun provideUserDao(db: NammaPustakaDatabase): UserDao           = db.userDao()

    @Provides @Singleton
    fun provideBookRepository(dao: BookDao): BookRepository = BookRepository(dao)

    @Provides @Singleton
    fun provideTransactionRepository(
        transactionDao: TransactionDao, bookDao: BookDao, userDao: UserDao
    ): TransactionRepository = TransactionRepository(transactionDao, bookDao, userDao)

    @Provides @Singleton
    fun provideReviewRepository(reviewDao: ReviewDao, bookDao: BookDao): ReviewRepository =
        ReviewRepository(reviewDao, bookDao)

    @Provides @Singleton
    fun provideUserRepository(dao: UserDao): UserRepository = UserRepository(dao)

    @Provides @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance()

    @Provides @Singleton
    fun provideGenerativeModel(): GenerativeModel = GenerativeModel(
        modelName = "gemini-3-flash-preview",
        apiKey    = BuildConfig.GEMINI_API_KEY
    )
}
