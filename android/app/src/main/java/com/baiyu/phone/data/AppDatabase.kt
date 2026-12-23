package com.baiyu.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.baiyu.phone.data.dao.CallRecordDao
import com.baiyu.phone.data.dao.CharacterDao
import com.baiyu.phone.data.dao.MessageDao
import com.baiyu.phone.data.dao.StickerCategoryDao
import com.baiyu.phone.data.dao.StickerDao
import com.baiyu.phone.data.dao.WorldBookCategoryDao
import com.baiyu.phone.data.dao.WorldBookDao
import com.baiyu.phone.data.entity.CallRecordEntity
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageEntity
import com.baiyu.phone.data.entity.StickerCategoryEntity
import com.baiyu.phone.data.entity.StickerEntity
import com.baiyu.phone.data.entity.WorldBookCategoryEntity
import com.baiyu.phone.data.entity.WorldBookEntity

@Database(
    entities = [
        CharacterEntity::class,
        MessageEntity::class,
        WorldBookEntity::class,
        WorldBookCategoryEntity::class,
        StickerEntity::class,
        StickerCategoryEntity::class,
        CallRecordEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun characterDao(): CharacterDao
    abstract fun messageDao(): MessageDao
    abstract fun worldBookDao(): WorldBookDao
    abstract fun worldBookCategoryDao(): WorldBookCategoryDao
    abstract fun stickerDao(): StickerDao
    abstract fun stickerCategoryDao(): StickerCategoryDao
    abstract fun callRecordDao(): CallRecordDao

    companion object {
        fun build(ctx: Context): AppDatabase =
            Room.databaseBuilder(ctx, AppDatabase::class.java, "baiyu.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
