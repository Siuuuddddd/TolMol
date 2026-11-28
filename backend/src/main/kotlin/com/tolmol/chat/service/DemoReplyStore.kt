package com.tolmol.chat.service

import com.tolmol.chat.domain.model.*
import java.time.Instant
import java.util.UUID

data class ChatMessageCommitted(val message:Message,val demoReply:Boolean)
data class DemoReplyJob(val sourceId:Long,val threadId:UUID,val replier:UUID)
data class DemoReplyResult(val templateId:Int,val messageId:Long)
interface DemoReplyStore {
    fun isDemo(user:UUID):Boolean
    fun templates():List<DemoReplyTemplate>
    fun enqueue(message:Message,replier:UUID,due:Instant)
    fun due():List<DemoReplyJob>
    fun deliver(job:DemoReplyJob,limit:Int,action:(Int?)->DemoReplyResult?)
}
