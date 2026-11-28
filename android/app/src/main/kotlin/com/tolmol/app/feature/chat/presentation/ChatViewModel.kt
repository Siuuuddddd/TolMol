package com.tolmol.app.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tolmol.app.core.common.LiveUpdate
import com.tolmol.app.feature.chat.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

data class PendingChatMessage(val clientId:String,val body:String,val failed:Boolean=false)
data class ChatUiState(val conversation:Conversation?=null,val messages:List<Message> = emptyList(),
    val loading:Boolean=true,val refreshing:Boolean=false,val error:String?=null,val reconnecting:Boolean=false,
    val pending:PendingChatMessage?=null,val lastSent:String?=null,val olderAvailable:Boolean=false,
    val olderLoaded:Boolean=false,val loadingOlder:Boolean=false,val historyError:String?=null)

class ChatViewModel(private val chat:ChatUseCase):ViewModel() {
    private val mutable=MutableStateFlow(ChatUiState())
    val state=mutable.asStateFlow()
    private var threadId:String?=null
    private var observer:Job?=null
    private var reader:Job?=null
    private var sender:Job?=null
    private var refreshAgain=false

    fun observe(id:String) {
        if(threadId==id) return
        observer?.cancel();reader?.cancel();sender?.cancel()
        threadId=id;mutable.value=ChatUiState()
        refresh()
        observer=viewModelScope.launch {
            chat.live.collect { event ->
                when(event) {
                    LiveUpdate.Disconnected -> mutable.value=mutable.value.copy(reconnecting=true)
                    LiveUpdate.Connected -> {mutable.value=mutable.value.copy(reconnecting=false);refresh()}
                    is LiveUpdate.Event -> if(event.aggregate==id || event.aggregate==mutable.value.conversation?.listing) refresh()
                }
            }
        }
    }

    fun refresh() {
        val id=threadId ?: return
        if(reader?.isActive==true) {refreshAgain=true;return}
        reader=viewModelScope.launch {
            do {
                refreshAgain=false
                mutable.value=mutable.value.copy(refreshing=true,error=null)
                try {
                    val conversation=chat.thread(id)
                    val current=mutable.value.messages
                    var cursor=current.lastOrNull()?.id
                    val initial=cursor==null
                    val added=mutableListOf<Message>()
                    do {
                        val page=chat.messages(id,cursor)
                        added.addAll(page);cursor=page.lastOrNull()?.id
                    } while(!initial && page.size>=50 && cursor!=null)
                    mutable.value=mutable.value.copy(conversation=conversation,
                        messages=(mutable.value.messages+added).distinctBy {it.id}.sortedBy {it.id},
                        loading=false,refreshing=false,error=null,
                        olderAvailable=mutable.value.olderAvailable || (initial && added.size>=50 && !mutable.value.olderLoaded))
                } catch(e:CancellationException) {throw e}
                catch(e:Exception) {mutable.value=mutable.value.copy(loading=false,refreshing=false,error=e.message ?: "Could not load conversation.")}
            } while(refreshAgain)
        }
    }

    fun loadOlder() {
        val id=threadId ?: return
        val current=mutable.value
        if(!current.olderAvailable || current.loadingOlder) return
        mutable.value=current.copy(loadingOlder=true,historyError=null)
        viewModelScope.launch {
            try {
                val oldest=current.messages.firstOrNull()?.id ?: return@launch
                val older=mutableListOf<Message>();var cursor=0L
                // REST exposes a forward cursor only. Read the older prefix until it meets the loaded page.
                do {
                    val page=chat.messages(id,cursor)
                    older.addAll(page);val next=page.lastOrNull()?.id ?: break
                    if(next<=cursor) break
                    cursor=next
                } while(page.size>=50 && cursor<oldest)
                mutable.value=mutable.value.copy(messages=(mutable.value.messages+older).distinctBy {it.id}.sortedBy {it.id},
                    olderAvailable=false,olderLoaded=true,loadingOlder=false)
            } catch(e:CancellationException) {throw e}
            catch(e:Exception) {mutable.value=mutable.value.copy(loadingOlder=false,historyError=e.message ?: "Could not load older messages.")}
        }
    }

    fun send(id:String,text:String) {
        val body=text.trim();val current=mutable.value
        if(id!=threadId || current.conversation?.writable!=true || body.isEmpty() || body.length>1000 || sender?.isActive==true) return
        val pending=current.pending
        if(pending!=null && (!pending.failed || pending.body!=body)) return
        val attempt=pending ?: PendingChatMessage(UUID.randomUUID().toString(),body)
        mutable.value=current.copy(pending=attempt.copy(failed=false))
        sender=viewModelScope.launch {
            try {
                val message=chat.send(id,attempt.clientId,body)
                mutable.value=mutable.value.copy(messages=(mutable.value.messages+message).distinctBy {it.id}.sortedBy {it.id},
                    pending=null,lastSent=body)
            } catch(e:CancellationException) {throw e}
            catch(e:Exception) {
                mutable.value=mutable.value.copy(pending=attempt.copy(failed=true))
                refresh()
            }
        }
    }
}
