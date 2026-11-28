package com.tolmol.app.feature.chat.presentation

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tolmol.app.R
import com.tolmol.app.core.common.LiveUpdate
import com.tolmol.app.core.ui.*
import com.tolmol.app.core.ui.components.*
import com.tolmol.app.core.ui.theme.*
import com.tolmol.app.feature.chat.domain.*
import kotlinx.coroutines.flow.*
import java.time.*
import java.time.format.DateTimeFormatter

private val suggestions=listOf("Is this still available?","Can you pick up today?","What is the best price?")
private fun instant(value:String)=runCatching {Instant.parse(value).atZone(ZoneId.systemDefault())}.getOrNull()
internal fun messageTime(value:String)=instant(value)?.format(DateTimeFormatter.ofPattern("HH:mm")).orEmpty()
private fun messageDay(value:String):String {
    val date=instant(value)?.toLocalDate() ?: return "Messages"
    return when(date) {LocalDate.now()->"Today";LocalDate.now().minusDays(1)->"Yesterday";else->date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))}
}

@Composable
fun ChatThreadScreen(vm:ChatViewModel,id:String,user:String,viewLot:(Conversation)->Unit,viewDeal:(Conversation)->Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val navigation=LocalBackNavigation.current
    var draft by rememberSaveable(id) {mutableStateOf("")}
    LaunchedEffect(vm,id) {vm.observe(id)}
    LaunchedEffect(state.lastSent) {if(draft.trim()==state.lastSent) draft=""}
    ChatThreadContent(state,user,draft,{draft=it},{vm.send(id,draft)},
        {state.pending?.let {vm.send(id,it.body)}},vm::refresh,vm::loadOlder,
        {navigation?.back()}, {state.conversation?.let(viewLot)},{state.conversation?.let(viewDeal)})
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChatThreadContent(state:ChatUiState,user:String,draft:String,change:(String)->Unit,send:()->Unit,
    retrySend:()->Unit,retry:()->Unit,older:()->Unit,back:()->Unit,viewLot:()->Unit,viewDeal:()->Unit) {
    val conversation=state.conversation
    val name=conversation?.counterpartName ?: "Conversation"
    val mineIsSeller=conversation?.seller==user
    var menu by remember {mutableStateOf(false)}
    var replies by rememberSaveable {mutableStateOf(false)}
    var expanded by rememberSaveable(conversation?.id) {mutableStateOf(true)}
    val scroll=rememberLazyListState()
    LaunchedEffect(state.messages.lastOrNull()?.id,state.pending?.clientId) {scroll.animateScrollToItem(0)}
    LaunchedEffect(scroll,state.olderAvailable) {
        snapshotFlow {scroll.layoutInfo.visibleItemsInfo.any {it.key=="older"}}.distinctUntilChanged().filter {it}.collect {older()}
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(GameColors.Cream)) {
        val compact=maxHeight<560.dp
        Column(Modifier.fillMaxSize()) {
            BrickTopBar("",back,titleContent={
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(GameDimens.SmallGap)) {
                    AvatarInitial(name,40)
                    Column(Modifier.weight(1f)) {
                        Text(name,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                        if(conversation!=null) Text(if(mineIsSeller) "Buyer" else "Seller",style=MaterialTheme.typography.labelSmall,color=GameColors.Muted)
                    }
                }
            }) {
                Box {
                    IconButton({menu=true},Modifier.size(48.dp).border(GameDimens.Border,GameColors.Navy,CircleShape),enabled=conversation?.lot!=null) {
                        NativeIcon(R.drawable.ic_ui_more,"Conversation options")
                    }
                    DropdownMenu(menu,{menu=false}) {
                        DropdownMenuItem(text={Text("View lot")},onClick={menu=false;viewLot()})
                    }
                }
            }
            if(state.reconnecting) DateChip("Reconnecting…")
            conversation?.lot?.let { lot ->
                val open=lot.status=="OPEN" && instant(lot.deadline)?.toInstant()?.isAfter(Instant.now())==true
                val action=when {conversation.canViewDeal->"View deal";open && conversation.writable->if(mineIsSeller) "View bids" else "Place bid";else->null}
                Box(Modifier.padding(horizontal=GameDimens.Gap,vertical=4.dp)) {
                    LotSummaryCard(lot.title,lot.startingRate,lot.status,expanded && !compact,{expanded=!expanded},
                        image={ScrapImage(lot.imageKey,lot.category,Modifier.fillMaxSize(),photoUrl=lot.coverPhotoUrl)},view=viewLot,
                        actionLabel=action,action=if(conversation.canViewDeal) viewDeal else viewLot)
                }
                Text("Keep chats and payments inside TolMol. Never share OTPs or bank details.",
                    Modifier.fillMaxWidth().padding(horizontal=GameDimens.Gap,vertical=4.dp),
                    style=MaterialTheme.typography.bodySmall,color=GameColors.Muted,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
            if(state.error!=null) BrickCard(Modifier.fillMaxWidth().padding(horizontal=GameDimens.Gap)) {
                Text(state.error,style=MaterialTheme.typography.bodySmall,color=GameColors.RedShadow)
                TextButton(retry) {Text("Retry")}
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=scroll,reverseLayout=true,
                contentPadding=PaddingValues(GameDimens.Gap),verticalArrangement=Arrangement.spacedBy(GameDimens.SmallGap)) {
                state.pending?.let {pending -> item(key="pending") {
                    ChatBubble(pending.body,true,"",if(pending.failed) "Failed, tap to retry" else "Sending…",
                        retry=if(pending.failed && conversation?.writable==true) retrySend else null)
                }}
                val reversed=state.messages.asReversed()
                itemsIndexed(reversed,key={_,message->"message-${message.id}"}) {index,message ->
                    Column {
                        if(messageDay(message.sentAt)!=reversed.getOrNull(index+1)?.let {messageDay(it.sentAt)}) DateChip(messageDay(message.sentAt))
                        ChatBubble(message.body,message.sender==user,messageTime(message.sentAt))
                    }
                }
                if(state.olderAvailable) item(key="older") {
                    if(state.loadingOlder) SkeletonBrick(Modifier.fillMaxWidth())
                    else TextButton(older,Modifier.fillMaxWidth()) {Text(if(state.historyError!=null) "Retry older messages" else "Load older messages")}
                }
                if(state.loading) items(3) { index ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(index%2==0) Arrangement.End else Arrangement.Start) {
                        SkeletonBrick(Modifier.fillMaxWidth(.7f).height(64.dp))
                    }
                } else if(state.messages.isEmpty() && state.pending==null && conversation!=null) item(key="empty") {
                    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                        CardboardStack(Modifier.size(56.dp))
                        Text("Say hello to $name",style=MaterialTheme.typography.titleMedium)
                        if(conversation.writable) suggestions.forEach {phrase ->
                            BrickChip(false,{change(phrase)},label={Text(phrase,style=MaterialTheme.typography.labelSmall)})
                        }
                    }
                }
            }
            if(conversation?.writable==true) MessageComposer(draft,change,!state.loading,
                canSend=draft.trim().isNotEmpty() && draft.trim().length<=1000 && state.pending==null,
                quickReplies={replies=true},send=send)
            else if(conversation!=null) BrickCard(Modifier.fillMaxWidth().padding(GameDimens.SmallGap)) {
                Text("This conversation is closed. Only the winning buyer and the seller can keep chatting.",style=MaterialTheme.typography.bodySmall,color=GameColors.Muted)
            }
        }
    }
    if(replies) ModalBottomSheet(onDismissRequest={replies=false},containerColor=GameColors.Cream) {
        Column(Modifier.fillMaxWidth().padding(GameDimens.Margin),verticalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
            Text("Quick replies",style=MaterialTheme.typography.titleLarge)
            suggestions.forEach {phrase ->
                BrickChip(false,{change(phrase);replies=false},label={Text(phrase)})
            }
        }
    }
}

@Composable
private fun AvatarInitial(name:String,size:Int=48) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(GameColors.Yellow).border(GameDimens.Border,GameColors.Navy,CircleShape),contentAlignment=Alignment.Center) {
        Text(name.firstOrNull()?.uppercase() ?: "T",style=MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun ConversationsScreen(vm:ConversationsViewModel,user:String,listing:String?,open:(Conversation)->Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) {
        vm.refresh()
        vm.live.collect {if(it is LiveUpdate.Connected || it is LiveUpdate.Event && it.type=="chat.message") vm.refresh()}
    }
    val threads=state.value?.filter {listing==null || it.listing==listing}
    Screen("Messages") {
        ScreenFeedback(state,vm::refresh)
        if(threads?.isEmpty()==true) EmptyState("No conversations yet","Open a scrap lot to message its seller.")
        threads.orEmpty().forEach {thread ->
            Row(Modifier.fillMaxWidth().heightIn(min=80.dp).clickable {open(thread)}.padding(vertical=GameDimens.SmallGap),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
                AvatarInitial(thread.counterpartName)
                Column(Modifier.weight(1f)) {
                    Text(thread.counterpartName,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(thread.lot?.title ?: "Scrap lot",style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(thread.lastMessage?.body ?: "No messages yet",style=MaterialTheme.typography.bodySmall,color=GameColors.Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                thread.lastMessage?.let {Text(messageTime(it.sentAt),style=MaterialTheme.typography.labelSmall,color=GameColors.Muted)}
            }
        }
        if(state.value.orEmpty().size>=25) TextButton(vm::more,enabled=!state.loading) {Text("Load more")}
    }
}

private val previewConversation=Conversation("thread","lot","buyer","seller",true,"Ananya Patil",
    ChatLot("lot","Newspaper bundles","PAPER","12","OPEN","2099-01-01T00:00:00Z","20","scrap_paper_01"))
@Composable private fun ThreadPreview(state:ChatUiState) {com.tolmol.app.core.ui.theme.TolMolTheme {ChatThreadContent(state,"buyer","",{},{},{},{},{},{},{},{})}}
@Preview(name="Chat empty",widthDp=390,heightDp=844)
@Composable fun EmptyChatPreview() {ThreadPreview(ChatUiState(previewConversation,loading=false))}
@Preview(name="Chat messages",widthDp=390,heightDp=844)
@Composable fun MessagesChatPreview() {ThreadPreview(ChatUiState(previewConversation,listOf(
    Message(1,"thread","buyer","Is this still available?","2026-11-29T09:00:00Z"),
    Message(2,"thread","seller","Yes, you can inspect it before pickup.","2026-11-29T09:01:00Z")),loading=false))}
@Preview(name="Chat closed",widthDp=390,heightDp=844)
@Composable fun ClosedChatPreview() {ThreadPreview(ChatUiState(previewConversation.copy(writable=false),loading=false))}
@Preview(name="Chat loading",widthDp=390,heightDp=844)
@Composable fun LoadingChatPreview() {ThreadPreview(ChatUiState())}
