package com.tolmol.chat.infra.database.repositories

import com.tolmol.chat.domain.model.*
import com.tolmol.chat.service.*
import com.tolmol.platform.infra.config.Databases
import org.springframework.stereotype.Repository
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class DemoReplyRepository(private val db:Databases):DemoReplyStore {
    private val freshTransaction=TransactionTemplate(db.chat.transactions.transactionManager!!).apply {
        propagationBehavior=TransactionDefinition.PROPAGATION_REQUIRES_NEW
    }
    override fun isDemo(user:UUID)=db.users.sql.sql("select exists(select 1 from accounts where id=? and lower(email) like '%@tolmol.demo')")
        .param(user).query(Boolean::class.java).single()
    override fun templates()=db.chat.sql.sql("select * from demo_reply_template where active order by id")
        .query(DemoReplyTemplate::class.java).list()
    override fun enqueue(message:Message,replier:UUID,due:Instant) {
        // afterCommit callbacks still have the original transaction's resources bound.
        freshTransaction.executeWithoutResult {
            db.chat.sql.sql("insert into demo_reply_job(source_id,thread_id,replier,due_at) values(?,?,?,?) on conflict do nothing")
                .params(message.id,message.threadId,replier,Timestamp.from(due)).update()
        }
    }
    override fun due()=db.chat.sql.sql("select source_id,thread_id,replier from demo_reply_job where not completed and due_at<=now() order by due_at limit 25")
        .query(DemoReplyJob::class.java).list()
    override fun deliver(job:DemoReplyJob,limit:Int,action:(Int?)->DemoReplyResult?) {
        db.chat.transactions.executeWithoutResult {
            // Serialise per thread, including concurrent workers, before checking the rolling limit.
            val thread=db.chat.sql.sql("select id from threads where id=? for update").param(job.threadId).query(UUID::class.java).optional()
            if(thread.isEmpty) return@executeWithoutResult
            val pending=db.chat.sql.sql("select completed from demo_reply_job where source_id=? for update")
                .param(job.sourceId).query(Boolean::class.java).optional()
            if(pending.isEmpty || pending.get()) return@executeWithoutResult
            val count=db.chat.sql.sql("select count(*) from messages where thread_id=? and is_demo_reply and sent_at>now()-interval '1 minute'")
                .param(job.threadId).query(Long::class.java).single()
            val previous=db.chat.sql.sql("select template_id from demo_reply_job where thread_id=? and reply_id is not null order by reply_id desc limit 1")
                .param(job.threadId).query(Int::class.java).optional().orElse(null)
            val result=if(count<limit) action(previous) else null
            db.chat.sql.sql("update demo_reply_job set completed=true,template_id=?,reply_id=? where source_id=?")
                .params(listOf(result?.templateId,result?.messageId,job.sourceId)).update()
        }
    }
}
