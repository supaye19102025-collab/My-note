package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val encryptedTitle: String,
    val encryptedContent: String,
    val ivTitle: String,
    val ivContent: String,
    val createdAt: Long,
    val updatedAt: Long
)
