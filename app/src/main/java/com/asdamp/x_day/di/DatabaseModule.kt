package com.asdamp.x_day.di

import android.content.Context
import androidx.room.Room
import com.asdamp.x_day.database.DateDao
import com.asdamp.x_day.database.LEGACY_MIGRATIONS
import com.asdamp.x_day.database.XdayDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): XdayDatabase =
        Room.databaseBuilder(context, XdayDatabase::class.java, "date.db")
            .addMigrations(*LEGACY_MIGRATIONS)
            .build()

    @Provides
    fun provideDateDao(db: XdayDatabase): DateDao = db.dateDao()
}
