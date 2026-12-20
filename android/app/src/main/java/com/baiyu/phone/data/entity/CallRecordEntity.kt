package com.baiyu.phone.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "call_records", indices = [Index("chatId")])
data class CallRecordEntity(
    @PrimaryKey val id: String,
    val chatId: String,
    val startedAt: Long,
    val duration: Int,
    val participants: String = "",
    val transcript: String = "",
    val customName: String = ""
)
