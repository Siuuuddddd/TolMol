package com.tolmol.app.feature.chat

import androidx.lifecycle.viewModelScope
import com.tolmol.app.core.common.LiveUpdate
import com.tolmol.app.feature.chat.domain.*
import com.tolmol.app.feature.chat.presentation.ChatViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private class Fake:ChatRepository {
        override val live=MutableSharedFlow<LiveUpdate>(extraBufferCapacity=8)
        var conversation=Conversation("thread","lot","buyer","seller",true,"Ananya Patil")
        val stored=mutableListOf<Message>()
        val attempts=mutableListOf<Pair<String,String>>()
        var fail=false
        override suspend fun mine(after:String?)=listOf(conversation)
        override suspend fun open(listing:String)=conversation
        override suspend fun thread(id:String)=conversation
        override suspend fun messages(id:String,after:Long?)=if(after==null) stored.takeLast(50) else stored.filter {it.id>after}.take(50)
        override suspend fun send(id:String,clientId:String,text:String):Message {
            attempts+=clientId to text
            if(fail) throw ChatError.RequestFailed("Offline")
            return Message((stored.lastOrNull()?.id ?: 0)+1,id,"buyer",text,"2026-11-29T10:00:00Z").also {stored+=it}
        }
    }
    private fun check(block:suspend TestScope.(Fake,ChatViewModel)->Unit)=runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val source=Fake();val vm=ChatViewModel(ChatUseCase(source))
        try {vm.observe("thread");runCurrent();block(source,vm)}
        finally {vm.viewModelScope.cancel();Dispatchers.resetMain()}
    }
    @Test fun sendsTrimmedMessageAndRejectsBlankOrOversized()=check {source,vm ->
        vm.send("thread","  ");vm.send("thread","x".repeat(1001));runCurrent()
        assertTrue(source.attempts.isEmpty())
        vm.send("thread","  Pickup today?  ");runCurrent()
        assertEquals("Pickup today?",vm.state.value.messages.single().body)
        assertNull(vm.state.value.pending)
    }
    @Test fun readOnlyThreadCannotSend()=check {source,vm ->
        source.conversation=source.conversation.copy(writable=false);vm.refresh();runCurrent()
        vm.send("thread","Hello");runCurrent();assertTrue(source.attempts.isEmpty())
    }
    @Test fun failedRetryKeepsClientId()=check {source,vm ->
        source.fail=true;vm.send("thread","Hello");runCurrent()
        assertTrue(vm.state.value.pending!!.failed)
        source.fail=false;vm.send("thread","Hello");runCurrent()
        assertEquals(source.attempts[0].first,source.attempts[1].first)
        assertEquals(1,vm.state.value.messages.size)
    }
    @Test fun liveMessageAppendsWithoutDuplicates()=check {source,vm ->
        source.stored+=Message(1,"thread","seller","Yes","2026-11-29T10:00:00Z")
        repeat(2) {source.live.emit(LiveUpdate.Event("event","chat.message","thread",emptyMap()));runCurrent()}
        assertEquals(source.stored,vm.state.value.messages)
    }
    @Test fun loadsOlderHistoryThroughExistingForwardCursor()=check {source,vm ->
        repeat(60) {source.stored+=Message(it+1L,"thread","seller","Message $it","2026-11-29T10:00:00Z")}
        vm.refresh();runCurrent();assertEquals(50,vm.state.value.messages.size)
        vm.loadOlder();runCurrent()
        assertEquals(source.stored,vm.state.value.messages)
        assertFalse(vm.state.value.olderAvailable)
    }
    @Test fun incomingDemoReplyMergesAfterSendAndReconnectWithoutDuplicates()=check {source,vm ->
        vm.send("thread","Is this still available?");runCurrent()
        val reply=Message(2,"thread","seller","Yes, bidding is open.","2026-11-29T10:00:01Z")
        source.stored+=reply
        source.live.emit(LiveUpdate.Event("reply","chat.message","thread",mapOf("messageId" to "2")));runCurrent()
        assertEquals(reply,vm.state.value.messages.last())
        assertEquals("seller",vm.state.value.messages.last().sender)
        source.live.emit(LiveUpdate.Disconnected);runCurrent();assertTrue(vm.state.value.reconnecting)
        source.live.emit(LiveUpdate.Connected);runCurrent()
        source.live.emit(LiveUpdate.Event("reply","chat.message","thread",mapOf("messageId" to "2")));runCurrent()
        assertFalse(vm.state.value.reconnecting)
        assertEquals(listOf(1L,2L),vm.state.value.messages.map {it.id})
    }
}
