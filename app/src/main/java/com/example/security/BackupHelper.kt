package com.example.security

import com.example.data.Note
import org.json.JSONArray
import org.json.JSONObject
import javax.crypto.spec.SecretKeySpec

object BackupHelper {

    // Converts notes list to a secure, encrypted backup string
    fun createBackupString(notes: List<Note>, secretKey: SecretKeySpec): String {
        val array = JSONArray()
        for (note in notes) {
            val obj = JSONObject()
            obj.put("title", note.title)
            obj.put("content", note.content)
            obj.put("createdAt", note.createdAt)
            obj.put("updatedAt", note.updatedAt)
            array.put(obj)
        }
        val jsonStr = array.toString()
        val (encryptedBase64, ivBase64) = CryptoHelper.encrypt(jsonStr, secretKey)
        return "$ivBase64:$encryptedBase64"
    }

    // Restores notes list from an encrypted backup string
    fun restoreFromBackupString(backupStr: String, secretKey: SecretKeySpec): List<Note> {
        val parts = backupStr.split(":")
        if (parts.size != 2) {
            throw IllegalArgumentException("Invalid backup file format.")
        }
        val ivBase64 = parts[0]
        val encryptedBase64 = parts[1]
        
        val decryptedJson = CryptoHelper.decrypt(encryptedBase64, ivBase64, secretKey)
        if (decryptedJson == "[Decryption Error]" || decryptedJson.isEmpty()) {
            throw SecurityException("Incorrect password or corrupted backup file.")
        }

        val list = mutableListOf<Note>()
        val array = JSONArray(decryptedJson)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                Note(
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    createdAt = obj.getLong("createdAt"),
                    updatedAt = obj.getLong("updatedAt")
                )
            )
        }
        return list
    }
}
