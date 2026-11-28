package com.tolmol.chat.api.mappers

import com.tolmol.chat.api.dto.MessageDto
import com.tolmol.chat.domain.model.Message
fun Message.toDto() = MessageDto(id,threadId,sender,body,sentAt)
fun com.tolmol.chat.service.ConversationInfo.toDto() = com.tolmol.chat.api.dto.ConversationDto(
    thread.id,thread.listing,thread.seller,thread.buyer,writable,counterpartName,
    com.tolmol.chat.api.dto.ChatLotDto(lot.id,lot.title ?: "${lot.category} scrap lot",lot.category,lot.startingRate,
        lot.status,lot.deadline,lot.weight,lot.imageKey,coverPhotoId?.let {"/api/listings/${lot.id}/photos/$it"}),
    lastMessage?.toDto(),canViewDeal)
