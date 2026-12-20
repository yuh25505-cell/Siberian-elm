package com.baiyu.phone.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.baiyu.phone.data.dao.ConversationDao
import com.baiyu.phone.data.dao.MessageDao
import com.baiyu.phone.data.entity.ConversationEntity
import com.baiyu.phone.data.entity.MessageEntity

@Database(
    entities = [ConversationEntity::class, MessageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao

    companion object {
        fun build(ctx: Context): AppDatabase =
            Room.databaseBuilder(ctx, AppDatabase::class.java, "baiyu.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
