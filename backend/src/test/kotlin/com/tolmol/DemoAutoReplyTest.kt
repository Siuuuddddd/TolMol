package com.tolmol

import com.tolmol.chat.service.*
import com.tolmol.platform.infra.config.Databases
import com.tolmol.user.domain.model.Role
import com.fasterxml.jackson.databind.JsonNode
import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import org.springframework.mock.env.MockEnvironment
import java.util.UUID
import java.time.Instant
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@TestPropertySource(properties=["tolmol.demo.autoreply.enabled=true","tolmol.demo.autoreply.delay-ms-min=0",
    "tolmol.demo.autoreply.delay-ms-max=0","tolmol.demo.autoreply.max-per-thread-per-minute=2",
    "tolmol.demo.autoreply.poll-ms=3600000"])
class DemoAutoReplyTest:SocketFixture() {
    @Autowired lateinit var db:Databases
    @Autowired lateinit var replies:DemoAutoReplyService
    @Autowired lateinit var store:DemoReplyStore
    private val demoUsers=mutableListOf<UUID>()
    private fun demo(role:Role)=user(role).also {
        db.users.sql.sql("update accounts set email=? where id=?").params("$it@tolmol.demo",it).update();demoUsers+=it
    }
    @AfterEach fun restoreAccounts() {demoUsers.forEach {db.users.sql.sql("update accounts set email=? where id=?").params("$it@example.org",it).update()}}
    private fun await(condition:()->Boolean) {
        val until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8)
        while(!condition() && System.nanoTime()<until) Thread.sleep(30)
        assertTrue(condition())
    }
    @Test fun replyPersistsPublishesAndReachesTheOriginalSenderWithoutDuplicates() {
        val seller=demo(Role.SELLER);val buyer=user(Role.BUYER)
        val thread=chat.open(buyer,lot(seller).id)
        val inbox=LinkedBlockingQueue<JsonNode>();val socket=connect(buyer,inbox)
        try {
            val key=UUID.randomUUID()
            val source=chat.send(buyer,thread.id,"What is the best price?",key)
            assertEquals(source.id,chat.send(buyer,thread.id,"What is the best price?",key).id)
            replies.committed(ChatMessageCommitted(source,false)) // Replay the after-commit notification.
            replies.deliverDue()
            await {chat.history(buyer,thread.id,null).size==2}
            val reply=chat.history(buyer,thread.id,null).last()
            assertEquals(seller,reply.sender);assertTrue(reply.body.contains("Rs 12"));assertFalse(reply.body.contains('{'))
            assertTrue(db.chat.sql.sql("select is_demo_reply from messages where id=?").param(reply.id).query(Boolean::class.java).single())
            relay.publishChat()
            var delivered=false
            val until=System.nanoTime()+TimeUnit.SECONDS.toNanos(8)
            while(!delivered && System.nanoTime()<until) {
                val event=inbox.poll(200,TimeUnit.MILLISECONDS)
                delivered=event?.findValue("messageId")?.asText()==reply.id.toString()
            }
            assertTrue(delivered,"Reply must traverse Kafka notification flow and WebSocket")
            assertEquals(1L,db.chat.sql.sql("select count(*) from outbox where aggregate_id=? and published and payload like ?")
                .params(thread.id,"%\"messageId\":\"${reply.id}\"%").query(Long::class.java).single())
            replies.committed(ChatMessageCommitted(reply,true));replies.deliverDue()
            assertEquals(2,chat.history(buyer,thread.id,null).size)
            assertEquals(30,store.templates().size)
        } finally {socket.abort()}
    }
    @Test fun realRecipientsDemoSendersAndReadOnlyThreadsAreSkipped() {
        val seller=user(Role.SELLER);val buyer=user(Role.BUYER)
        val realThread=chat.open(buyer,lot(seller).id)
        chat.send(buyer,realThread.id,"hi",UUID.randomUUID())
        val demoSeller=demo(Role.SELLER);val demoBuyer=demo(Role.BUYER)
        val demoThread=chat.open(demoBuyer,lot(demoSeller).id)
        chat.send(demoBuyer,demoThread.id,"hello",UUID.randomUUID())
        assertFalse(store.due().any {it.threadId in setOf(realThread.id,demoThread.id)})
        val closingLot=lot(demoSeller)
        val closing=chat.open(buyer,closingLot.id)
        // A delayed job must recheck the award rule, not only the state when it was enqueued.
        val winner=bid(user(Role.BUYER),closingLot.id,15)
        val source=chat.send(buyer,closing.id,"hi",UUID.randomUUID())
        bidding.accept(demoSeller,closingLot.id,winner.id)
        store.enqueue(source,demoSeller,Instant.now());replies.deliverDue()
        assertEquals(1,chat.history(buyer,closing.id,null).size)
    }
    @Test fun demoBuyerRepliesAndRollingRateLimitIsEnforced() {
        val seller=user(Role.SELLER);val buyer=demo(Role.BUYER)
        val thread=chat.open(buyer,lot(seller).id)
        for(text in listOf("hi","where is the pickup?","thanks")) {
            val message=chat.send(seller,thread.id,text,UUID.randomUUID())
            store.enqueue(message,buyer,Instant.now());replies.deliverDue()
        }
        val history=chat.history(seller,thread.id,null)
        assertEquals(2,history.count {it.sender==buyer})
        assertTrue(history.any {it.sender==buyer && it.body.contains("this evening")})
    }
}

class DemoAutoReplyEnablementTest {
    @Test fun offByDefaultAndAlwaysOffInProduction() {
        val env=MockEnvironment()
        assertFalse(DemoAutoReplyEnabled.enabled(env))
        env.setActiveProfiles("demo");assertTrue(DemoAutoReplyEnabled.enabled(env))
        env.setProperty("tolmol.demo.autoreply.enabled","false");assertFalse(DemoAutoReplyEnabled.enabled(env))
        env.setProperty("tolmol.demo.autoreply.enabled","true");env.setActiveProfiles("production")
        assertFalse(DemoAutoReplyEnabled.enabled(env))
        env.setActiveProfiles("prod","demo");assertFalse(DemoAutoReplyEnabled.enabled(env))
    }
}
