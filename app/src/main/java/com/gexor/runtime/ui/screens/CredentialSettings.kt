package com.gexor.runtime.ui.screens

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gexor.runtime.data.credentials.CredentialStore
import kotlinx.coroutines.*

enum class KeyStatus(val label: String) {
    LOADING("Checking storage…"), ABSENT("Not configured"), SAVED("Saved on device · Unverified"),
    UNKNOWN("Storage unavailable")
}

class CredentialSettings(app: Application) : AndroidViewModel(app) {
    private val vault = CredentialStore(app)
    var status by mutableStateOf(KeyStatus.LOADING)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf(false)
        private set

    init { update {} }

    fun save(value: String) = update { vault.save(value) }
    fun remove() = update { vault.remove() }

    private fun update(operation: () -> Unit) {
        if (busy) return
        busy = true
        error = false
        viewModelScope.launch {
            try {
                status = withContext(Dispatchers.IO) {
                    operation()
                    if (vault.isSaved()) KeyStatus.SAVED else KeyStatus.ABSENT
                }
            } catch (c: CancellationException) {
                throw c
            } catch (_: Exception) {
                status = KeyStatus.UNKNOWN
                error = true
            } finally { busy = false }
        }
    }
}
