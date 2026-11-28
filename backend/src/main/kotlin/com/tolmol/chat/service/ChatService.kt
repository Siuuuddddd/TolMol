package com.tolmol.chat.service

import com.tolmol.chat.domain.model.*
import com.tolmol.chat.domain.exception.*
import com.tolmol.marketplace.service.MarketplaceService
import com.tolmol.bidding.service.BiddingService
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class ChatService(private val store: ChatStore,private val market: MarketplaceService,private val bidding: BiddingService,
    private val users: com.tolmol.user.service.AuthService,
    private val photos: com.tolmol.marketplace.service.ListingPhotoService) {
    fun overview(user: UUID,id: UUID): ConversationInfo {
        val thread=participant(user,id)
        val lot=market.listing(thread.listing)
        val winner=if(lot.status=="OPEN") null else bidding.winningBuyer(lot.id)
        return ConversationInfo(thread,writable(thread),users.display(if(user==thread.seller) thread.buyer else thread.seller).first,
            lot,store.history(id,null).lastOrNull(),photos.list(lot.id).firstOrNull()?.id,
            winner!=null && (user==thread.seller || user==winner))
    }
    fun mine(user: UUID,after: UUID?,limit: Int): List<Conversation> {
        require(limit in 1..100) { "Limit must be 1–100" }
        return store.mine(user,after,limit)
    }
    fun open(buyer: UUID,listing: UUID): Conversation {
        val lot = market.listing(listing)
        if (lot.status=="OPEN") {
            market.eligible(buyer,listing)
            if (lot.deadline<=Instant.now()) throw ChatClosedException()
        } else if (lot.status!="AWARDED" || bidding.winningBuyer(listing)!=buyer) throw ChatClosedException()
        return store.open(listing,lot.seller,buyer)
    }
    private fun participant(user: UUID,id: UUID): Conversation {
        val thread = store.thread(id)
        if (user!=thread.seller && user!=thread.buyer) throw ConversationUnavailableException()
        return thread
    }
    fun details(user: UUID, id: UUID): Pair<Conversation, Boolean> {
        val thread = participant(user, id)
        return thread to writable(thread)
    }
    private fun writable(thread: Conversation): Boolean {
        val lot = market.listing(thread.listing)
        return when (lot.status) {
            "OPEN" -> Instant.now()<lot.deadline
            "AWARDED" -> bidding.winningBuyer(lot.id)==thread.buyer
            else -> false
        }
    }
    fun send(user: UUID,id: UUID,body: String,clientId: UUID,isDemoReply:Boolean=false): Message {
        require(body.isNotBlank() && body.length<=4000) { "Message must contain 1–4000 characters" }
        val thread = participant(user,id)
        if (!writable(thread)) throw ChatClosedException()
        return store.send(thread,user,body.trim(),clientId,isDemoReply)
    }
    fun history(user: UUID,id: UUID,after: Long?): List<Message> {
        participant(user,id)
        require(after==null || after>=0)
        return store.history(id,after)
    }
}

data class ConversationInfo(val thread:Conversation,val writable:Boolean,val counterpartName:String,
    val lot:com.tolmol.marketplace.domain.model.Listing,val lastMessage:Message?,val coverPhotoId:UUID?,val canViewDeal:Boolean)
