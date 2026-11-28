package com.tolmol.chat.service

import com.tolmol.chat.domain.model.DemoReplyMatcher
import org.springframework.context.annotation.*
import org.springframework.context.event.EventListener
import org.springframework.core.env.Environment
import org.springframework.core.env.Profiles
import org.springframework.core.type.AnnotatedTypeMetadata
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.slf4j.LoggerFactory
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

class DemoAutoReplyEnabled:Condition {
    override fun matches(context:ConditionContext,metadata:AnnotatedTypeMetadata)=enabled(context.environment)
    companion object {
        fun enabled(env:Environment)=!env.acceptsProfiles(Profiles.of("prod","production")) &&
            env.getProperty("tolmol.demo.autoreply.enabled",Boolean::class.java,env.acceptsProfiles(Profiles.of("demo")))
    }
}

@Service
@Conditional(DemoAutoReplyEnabled::class)
class DemoAutoReplyService(private val store:DemoReplyStore,private val chat:ChatService,private val env:Environment) {
    private val matcher=DemoReplyMatcher()
    private val log=LoggerFactory.getLogger(javaClass)
    private val allowDemoSender=env.getProperty("tolmol.demo.autoreply.allow-demo-sender",Boolean::class.java,false)
    private val minimum=env.getProperty("tolmol.demo.autoreply.delay-ms-min",Long::class.java,700L).coerceAtLeast(0)
    private val maximum=env.getProperty("tolmol.demo.autoreply.delay-ms-max",Long::class.java,1500L).coerceAtLeast(minimum)
    private val rateLimit=env.getProperty("tolmol.demo.autoreply.max-per-thread-per-minute",Int::class.java,10).coerceAtLeast(0)

    @EventListener
    fun committed(event:ChatMessageCommitted) {
        try {
            if(event.demoReply || (!allowDemoSender && store.isDemo(event.message.sender))) return
            val (thread,writable)=chat.details(event.message.sender,event.message.threadId)
            val recipient=if(event.message.sender==thread.seller) thread.buyer else thread.seller
            if(writable && store.isDemo(recipient)) store.enqueue(event.message,recipient,
                Instant.now().plusMillis(if(maximum==minimum) minimum else Random.nextLong(minimum,maximum+1)))
        } catch(e:Exception) {log.warn("Demo reply enqueue skipped for message {}: {}",event.message.id,e.javaClass.simpleName)}
    }

    @Scheduled(fixedDelayString="\${tolmol.demo.autoreply.poll-ms:100}")
    fun deliverDue() {
        for(job in store.due()) try {
            store.deliver(job,rateLimit) {previous ->
                if(!store.isDemo(job.replier)) return@deliver null
                val context=chat.overview(job.replier,job.threadId)
                if(!context.writable) return@deliver null
                val source=chat.history(job.replier,job.threadId,job.sourceId-1).firstOrNull {it.id==job.sourceId}
                    ?: return@deliver null
                if(!allowDemoSender && store.isDemo(source.sender)) return@deliver null
                val role=if(job.replier==context.thread.seller) "SELLER" else "BUYER"
                val template=matcher.choose(source.body,role,store.templates(),previous)
                val body=matcher.render(template,mapOf("name" to context.counterpartName,"lotTitle" to context.lot.title,
                    "rate" to context.lot.startingRate.stripTrailingZeros().toPlainString(),"weight" to context.lot.weight.stripTrailingZeros().toPlainString(),
                    "availability" to if(context.lot.status=="OPEN") "Bidding is open" else "Please follow the awarded deal details"))
                val key=UUID.nameUUIDFromBytes("tolmol.demo.reply:${job.sourceId}".toByteArray())
                DemoReplyResult(template.id,chat.send(job.replier,job.threadId,body,key,isDemoReply=true).id)
            }
        } catch(e:Exception) {log.warn("Demo reply delivery deferred for message {}: {}",job.sourceId,e.javaClass.simpleName)}
    }
}
