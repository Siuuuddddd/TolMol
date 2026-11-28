package com.tolmol.chat.api.dto

import java.util.UUID
import java.time.Instant
data class SendMessageRequest(val threadId: UUID,val clientId: UUID,val body: String)
data class MessageDto(val id: Long,val threadId: UUID,val sender: UUID,val body: String,val sentAt: Instant)
data class ConversationDto(val id: UUID,val listing: UUID,val seller: UUID,val buyer: UUID,val writable: Boolean,
    val counterpartName:String,val lot:ChatLotDto,val lastMessage:MessageDto?,val canViewDeal:Boolean)
data class ChatLotDto(val id:UUID,val title:String,val category:String,val startingRate:java.math.BigDecimal,
    val status:String,val deadline:Instant,val weight:java.math.BigDecimal,val imageKey:String?,val coverPhotoUrl:String?)
