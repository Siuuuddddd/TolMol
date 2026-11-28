package com.tolmol

import com.tolmol.chat.domain.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DemoReplyMatcherTest {
    private val matcher=DemoReplyMatcher()
    private val templates=listOf(
        DemoReplyTemplate(1,"GREETING","hi|hello|hey","Hello {name}!","ANY",true),
        DemoReplyTemplate(2,"AVAILABILITY","still available|available","Yes, {lotTitle} is available.","SELLER",true),
        DemoReplyTemplate(3,"PRICE","price|best price","Rs {rate}/kg.","SELLER",true),
        DemoReplyTemplate(4,"LOCATION","where|pickup","Pickup is nearby.","ANY",true),
        DemoReplyTemplate(5,"FALLBACK","","Noted.","ANY",true),
        DemoReplyTemplate(6,"FALLBACK","","Sure.","ANY",true))
    @Test fun matchesNaturalMessagesAndFallsBack() {
        listOf("HI!!" to "GREETING","Is this still available?" to "AVAILABILITY",
            "What is the best price?" to "PRICE","Where is the pickup?" to "LOCATION","this" to "FALLBACK").forEach {(text,intent)->
            assertEquals(intent,matcher.choose(text,"SELLER",templates).category)
        }
        assertEquals("FALLBACK",matcher.choose("price","BUYER",templates).category)
    }
    @Test fun avoidsRepeatAndUnresolvedPlaceholders() {
        assertEquals(6,matcher.choose("unmatched","SELLER",templates,5).id)
        assertEquals("Rs 15/kg.",matcher.render(templates[2],mapOf("rate" to "15")))
        assertFalse(matcher.render(templates[2],emptyMap()).contains('{'))
    }
}
