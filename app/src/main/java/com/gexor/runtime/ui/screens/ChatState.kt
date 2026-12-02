package com.gexor.runtime.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class ChatState : ViewModel() {
    var draft by mutableStateOf("")
        private set
    var showUnavailable by mutableStateOf(false)
        private set
    var confirmDiscard by mutableStateOf(false)
        private set
    val canSend get() = draft.isNotBlank()

    fun edit(text: String) {
        draft = text
        showUnavailable = false
    }

    fun send() {
        showUnavailable = canSend
    }

    fun requestNewChat() {
        confirmDiscard = draft.isNotEmpty()
    }

    fun keepDraft() { confirmDiscard = false }

    fun discard() {
        edit("")
        confirmDiscard = false
    }
}
