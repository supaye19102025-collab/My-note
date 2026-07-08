package com.example.data

import com.example.security.CryptoHelper
import javax.crypto.spec.SecretKeySpec

class NoteRepository(private val noteDao: NoteDao) {

    suspend fun getDecryptedNotes(secretKey: SecretKeySpec): List<Note> {
        val entities = noteDao.getAllNotes()
        return entities.map { entity ->
            val title = CryptoHelper.decrypt(entity.encryptedTitle, entity.ivTitle, secretKey)
            val content = CryptoHelper.decrypt(entity.encryptedContent, entity.ivContent, secretKey)
            Note(
                id = entity.id,
                title = title,
                content = content,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt
            )
        }
    }

    suspend fun saveNote(note: Note, secretKey: SecretKeySpec): Int {
        val (encTitle, ivTitle) = CryptoHelper.encrypt(note.title, secretKey)
        val (encContent, ivContent) = CryptoHelper.encrypt(note.content, secretKey)
        
        val entity = NoteEntity(
            id = note.id,
            encryptedTitle = encTitle,
            encryptedContent = encContent,
            ivTitle = ivTitle,
            ivContent = ivContent,
            createdAt = note.createdAt,
            updatedAt = note.updatedAt
        )
        return noteDao.insertNote(entity).toInt()
    }

    suspend fun deleteNoteById(id: Int) {
        noteDao.deleteNoteById(id)
    }

    suspend fun clearAllNotes() {
        noteDao.clearAllNotes()
    }
}
