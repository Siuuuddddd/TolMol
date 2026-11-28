package com.tolmol.app.core.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tolmol.app.R
import com.tolmol.app.core.ui.NativeIcon
import com.tolmol.app.core.ui.theme.*

@Composable
fun ChatBubble(body:String,mine:Boolean,timestamp:String,delivery:String?=null,retry:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(mine) Arrangement.End else Arrangement.Start) {
        Column(Modifier.fillMaxWidth(.78f),horizontalAlignment=if(mine) Alignment.End else Alignment.Start) {
            val shape=RoundedCornerShape(topStart=16.dp,topEnd=16.dp,bottomStart=if(mine) 16.dp else 3.dp,bottomEnd=if(mine) 3.dp else 16.dp)
            Surface(Modifier.heightIn(min=48.dp).then(if(retry!=null) Modifier.clickable(onClick=retry) else Modifier)
                .border(GameDimens.Border,GameColors.Navy,shape),shape=shape,
                color=if(mine) GameColors.Blue else GameColors.Paper,contentColor=if(mine) GameColors.Paper else GameColors.Navy) {
                Text(body,Modifier.padding(GameDimens.Gap),style=MaterialTheme.typography.bodyMedium)
            }
            if(timestamp.isNotBlank() || delivery!=null) Text(listOfNotNull(timestamp.takeIf {it.isNotBlank()},delivery).joinToString(" · "),
                Modifier.padding(horizontal=4.dp,vertical=4.dp),style=MaterialTheme.typography.labelSmall,
                color=if(retry!=null) GameColors.RedShadow else GameColors.Muted)
        }
    }
}

@Composable
fun DateChip(label:String) {
    Box(Modifier.fillMaxWidth().padding(vertical=GameDimens.SmallGap),contentAlignment=Alignment.Center) {
        Surface(shape=GameShapes.small,color=GameColors.YellowLight,contentColor=GameColors.Navy) {
            Text(label,Modifier.padding(horizontal=GameDimens.Gap,vertical=4.dp),style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun LotSummaryCard(title:String,rate:String,status:String,expanded:Boolean,toggle:()->Unit,
    image:@Composable ()->Unit,view:()->Unit,actionLabel:String?,action:()->Unit) {
    BrickCard(Modifier.fillMaxWidth(),contentPadding=PaddingValues(start=12.dp,end=16.dp,top=20.dp,bottom=12.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick=view),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(GameDimens.Gap)) {
            if(expanded) Box(Modifier.size(64.dp).clip(GameShapes.medium).border(GameDimens.Border,GameColors.Navy,GameShapes.medium)) {image()}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(title,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                Text("Rs $rate/kg",style=MaterialTheme.typography.labelLarge)
                if(expanded) Text(status.lowercase().replaceFirstChar {it.titlecase()},style=MaterialTheme.typography.labelSmall,color=GameColors.Muted)
            }
        }
        if(expanded && actionLabel!=null) BrickButton(action,Modifier.fillMaxWidth()) {Text(actionLabel)}
        TextButton(toggle,Modifier.align(Alignment.End).heightIn(min=48.dp)) {Text(if(expanded) "Collapse lot" else "Show lot")}
    }
}

@Composable
fun MessageComposer(value:String,change:(String)->Unit,enabled:Boolean,canSend:Boolean,quickReplies:()->Unit,send:()->Unit) {
    Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
        GirderDivider(Modifier.height(3.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal=GameDimens.SmallGap,vertical=GameDimens.SmallGap),
            verticalAlignment=Alignment.Bottom,horizontalArrangement=Arrangement.spacedBy(GameDimens.SmallGap)) {
            IconButton(quickReplies,Modifier.size(48.dp).border(GameDimens.Border,GameColors.Navy,CircleShape),enabled=enabled) {
                NativeIcon(R.drawable.ic_ui_chat,"Quick replies")
            }
            TolMolTextField(value,{change(it.take(1000))},Modifier.weight(1f),enabled=enabled,
                placeholder={Text("Send a message…",style=MaterialTheme.typography.bodyMedium)},maxLines=4,shape=RoundedCornerShape(24.dp))
            IconButton(send,Modifier.size(48.dp).clip(CircleShape),enabled=canSend,
                colors=IconButtonDefaults.iconButtonColors(containerColor=GameColors.Red,contentColor=GameColors.Paper,
                    disabledContainerColor=GameColors.SteelLight,disabledContentColor=GameColors.Muted)) {
                NativeIcon(R.drawable.ic_chat_send,"Send message")
            }
        }
    }
}
