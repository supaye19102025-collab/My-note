package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.Note
import com.example.data.NoteRepository
import com.example.security.BackupHelper
import com.example.security.CryptoHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.crypto.spec.SecretKeySpec

sealed interface Screen {
    object Splash : Screen
    object Login : Screen
    object Notes : Screen
    data class AddEditNote(val noteId: Int) : Screen
}

class NotesViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = NoteRepository(database.noteDao())

    // Secret Key derived from password
    private var secretKey: SecretKeySpec? = null

    // Screen State
    private val _currentScreen = MutableStateFlow<Screen>(Screen.Splash)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Login state
    val loginUsername = MutableStateFlow("")
    val loginPassword = MutableStateFlow("")
    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    // Notes State
    private val _allNotes = MutableStateFlow<List<Note>>(emptyList())
    val allNotes: StateFlow<List<Note>> = _allNotes.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Active Editing State
    private val _activeNote = MutableStateFlow<Note?>(null)
    val activeNote: StateFlow<Note?> = _activeNote.asStateFlow()

    // Dialog & Interaction states
    private val _deleteConfirmNote = MutableStateFlow<Note?>(null)
    val deleteConfirmNote: StateFlow<Note?> = _deleteConfirmNote.asStateFlow()

    private val _restoreConfirmUri = MutableStateFlow<Uri?>(null)
    val restoreConfirmUri: StateFlow<Uri?> = _restoreConfirmUri.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            kotlinx.coroutines.delay(2000)
            _currentScreen.value = Screen.Login
        }
    }

    fun login() {
        _loginError.value = null
        val u = loginUsername.value.trim()
        val p = loginPassword.value

        if (u == "supaye" && p == "12345678") {
            secretKey = CryptoHelper.deriveKey(p)
            loadNotes()
            _currentScreen.value = Screen.Notes
            // Reset fields
            loginUsername.value = ""
            loginPassword.value = ""
        } else {
            _loginError.value = "Invalid username or password"
        }
    }

    fun logout() {
        secretKey = null
        _allNotes.value = emptyList()
        _currentScreen.value = Screen.Login
    }

    fun loadNotes() {
        val key = secretKey ?: return
        viewModelScope.launch {
            try {
                val list = repository.getDecryptedNotes(key)
                _allNotes.value = list
            } catch (e: Exception) {
                e.printStackTrace()
                _allNotes.value = emptyList()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startCreateNote() {
        val key = secretKey ?: return
        viewModelScope.launch {
            val newNote = Note(
                title = "",
                content = "",
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            val generatedId = repository.saveNote(newNote, key)
            val noteWithId = newNote.copy(id = generatedId)
            _activeNote.value = noteWithId
            _currentScreen.value = Screen.AddEditNote(generatedId)
        }
    }

    fun startEditNote(note: Note) {
        _activeNote.value = note
        _currentScreen.value = Screen.AddEditNote(note.id)
    }

    fun updateActiveNote(title: String, content: String) {
        val active = _activeNote.value ?: return
        val key = secretKey ?: return
        
        val updated = active.copy(
            title = title,
            content = content,
            updatedAt = System.currentTimeMillis()
        )
        _activeNote.value = updated

        viewModelScope.launch {
            repository.saveNote(updated, key)
            val list = repository.getDecryptedNotes(key)
            _allNotes.value = list
        }
    }

    fun finishEditing() {
        val active = _activeNote.value
        val key = secretKey
        _activeNote.value = null
        _currentScreen.value = Screen.Notes

        if (active != null && key != null) {
            if (active.title.trim().isEmpty() && active.content.trim().isEmpty()) {
                viewModelScope.launch {
                    repository.deleteNoteById(active.id)
                    loadNotes()
                }
            }
        }
    }

    fun requestDeleteNote(note: Note) {
        _deleteConfirmNote.value = note
    }

    fun cancelDeleteNote() {
        _deleteConfirmNote.value = null
    }

    fun confirmDeleteNote() {
        val note = _deleteConfirmNote.value ?: return
        _deleteConfirmNote.value = null
        viewModelScope.launch {
            repository.deleteNoteById(note.id)
            showToast("Note deleted successfully")
            loadNotes()
        }
    }

    fun getBackupContent(): String? {
        val key = secretKey ?: return null
        val notes = _allNotes.value
        return try {
            BackupHelper.createBackupString(notes, key)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun requestRestoreBackup(uri: Uri) {
        _restoreConfirmUri.value = uri
    }

    fun cancelRestoreBackup() {
        _restoreConfirmUri.value = null
    }

    fun confirmRestoreBackup(uri: Uri, contentResolver: android.content.ContentResolver) {
        _restoreConfirmUri.value = null
        val key = secretKey ?: return
        viewModelScope.launch {
            try {
                val backupStr = contentResolver.openInputStream(uri)?.use { inputStream ->
                    inputStream.bufferedReader().use { it.readText() }
                }
                if (backupStr.isNullOrEmpty()) {
                    showToast("Backup file is empty or unreadable.")
                    return@launch
                }

                val restoredNotes = BackupHelper.restoreFromBackupString(backupStr, key)
                repository.clearAllNotes()
                for (note in restoredNotes) {
                    repository.saveNote(note, key)
                }
                
                showToast("Restored ${restoredNotes.size} notes successfully!")
                loadNotes()
            } catch (e: SecurityException) {
                showToast("Failed to decrypt: Incorrect password or corrupted file.")
            } catch (e: Exception) {
                showToast("Failed to restore: Invalid backup file.")
                e.printStackTrace()
            }
        }
    }

    fun showToast(msg: String) {
        viewModelScope.launch {
            _toastMessage.emit(msg)
        }
    }
}
