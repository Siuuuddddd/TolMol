package com.tolmol.chat.domain.model

import kotlin.random.Random

data class DemoReplyTemplate(val id:Int,val category:String,val keywords:String,val replyText:String,val role:String,val active:Boolean)

/** Local keyword matching only; word boundaries prevent e.g. 'hi' matching 'this'. */
class DemoReplyMatcher {
    private fun normalize(text:String)=text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+")," ").trim()
    fun choose(text:String,role:String,templates:List<DemoReplyTemplate>,previous:Int?=null):DemoReplyTemplate {
        val input=" ${normalize(text)} "
        val eligible=templates.filter {it.active && it.role in listOf(role,"ANY")}
        val scored=eligible.filter {it.category!="FALLBACK"}.map {template ->
            template to template.keywords.split('|').filter {it.isNotBlank()}.sumOf {keyword ->
                val phrase=normalize(keyword)
                if(input.contains(" $phrase ")) phrase.split(' ').size else 0
            }
        }
        val best=scored.maxOfOrNull {it.second} ?: 0
        val choices=if(best>0) scored.filter {it.second==best}.map {it.first} else eligible.filter {it.category=="FALLBACK"}
        return choices.filter {it.id!=previous}.ifEmpty {choices}.random(Random.Default)
    }
    fun render(template:DemoReplyTemplate,values:Map<String,String?>):String = template.replyText
        .split(Regex("(?<=[.!?])\\s+")).mapNotNull {sentence ->
            if(Regex("\\{(\\w+)\\}").findAll(sentence).any {values[it.groupValues[1]].isNullOrBlank()}) null
            else Regex("\\{(\\w+)\\}").replace(sentence) {values[it.groupValues[1]].orEmpty()}
        }.joinToString(" ").ifBlank {"Thanks for your message. Please check the lot details."}
}
