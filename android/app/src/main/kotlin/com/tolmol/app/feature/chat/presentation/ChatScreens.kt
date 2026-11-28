package com.tolmol.app.feature.chat.presentation
import com.tolmol.app.core.ui.ScreenViewModel
import com.tolmol.app.feature.chat.domain.*




class ConversationsViewModel(private val chat: ChatUseCase) : ScreenViewModel<List<Conversation>>() {
    val live = chat.live
    fun refresh() = load { chat.mine() }
    fun more() = load {
        val current = state.value.value.orEmpty()
        current + chat.mine(current.lastOrNull()?.id)
    }
}

class OpenChatViewModel(private val chat: ChatUseCase) : ScreenViewModel<Conversation>() {
    fun open(listing: String) = load { chat.open(listing) }
}
