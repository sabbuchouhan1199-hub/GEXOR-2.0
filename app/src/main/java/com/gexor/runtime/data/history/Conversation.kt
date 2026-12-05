package com.gexor.runtime.data.history

import com.gexor.runtime.provider.*
import java.util.Locale

data class ChatHeader(val id: String, val title: String, val named: Boolean, val updated: Long)
data class ChatTurn(
    val id: String, val prompt: String, val model: String, val epoch: String,
    val reply: StreamState = StreamState(Phase.SENDING), val sources: List<String> = emptyList(),
    val choices: List<String> = emptyList(), val local: Boolean = false
)

private val words = Regex("[\\p{L}\\p{M}\\p{N}]+")
private fun tokens(text: String) = words.findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()
private val greetings = setOf("hi","hello","hey","bro","bhai","yaar","namaste","हाय","हेलो","भाई","ok","okay","thanks","please","suno","haan","ha")

internal fun topicTitle(prompt: String): String? {
    val compact = prompt.trim().replace(Regex("\\s+"), " ")
    val first = words.findAll(compact).firstOrNull { it.value.lowercase(Locale.ROOT) !in greetings } ?: return null
    val topic = compact.substring(first.range.first)
        .replace(Regex("(?i)^(?:(?:can|could) you |please )?(?:help me (?:with |to )?|explain |tell me about |give me (?:a |an )?)"), "")
        .replace(Regex("(?i)\\s+(?:ke baare mein batao|ke bare me batao|samjhao|batao)$"), "").trim()
    val phrase = topic.ifBlank { compact.substring(first.range.first) }.trimEnd('?', '.', '!')
    if (phrase.length <= 56) return phrase
    return phrase.take(55).substringBeforeLast(' ', phrase.take(55)).trimEnd() + "…"
}

internal const val RECALL_LIMIT = 10
internal const val REFERENCE_LIMIT = 1800
private val recallIntent = Regex(
    """(?iu)\b(?:previous|prior|past|earlier|other|last|old|yesterday'?s?)\s+(?:(?:\w+)\s+){0,3}(?:chats?|conversations?|discussion|plan|session)\b|\b(?:what|which|how) (?:did|had) (?:we|i|you) (?:decide|discuss|say|mention|agree|plan)|\b(?:we|i) (?:discussed|mentioned|decided|talked about) (?:before|earlier|yesterday)|\b(?:yaad hai|pichh?l[iea]|pichl[iea]|pur[ai]+n[iea]|pehle|kal|last|wali|wala)\b.{0,50}\b(?:chat|baat|plan|decide|discuss|bola|kaha|btaya|bataya|continue)\b|\b(?:chat|plan)\b.{0,24}\b(?:mein|me|wala|wali)\b.{0,35}\b(?:decide|kaha|bola|discuss|tha|thi)\b|(?:पिछल|पुरान|कल की|कल का|याद है).{0,50}(?:चैट|बात|प्लान|तय|कहा|बताया)"""
)
private val declineHistory = Regex("""(?i)(?:ignore|skip|forget|without|do not use|don't use|don’t use).{0,45}(?:chats?|history|conversation)|(?:chat|history|बात|चैट).{0,35}(?:mat dekh|mat use|mat lena|ignore kar|मत देख|मत लो)""")
internal fun requestsHistory(prompt: String) = recallIntent.containsMatchIn(prompt) && !declineHistory.containsMatchIn(prompt)
private val filler = tokens("what did we i you about recap summarize summary tell show remind retrieve recall for the a an in of on my me our and from previous last past old chat chats conversation earlier yesterday discuss discussed decide decided say plan discussed talking baare bare tha thi bolo batao btana batana dikhao dekho bata continue was is tell which topic remember k kal pichhli pichli pichle purani apni mere meri humne hamne kya tha thi the hai wala wali wale mein se par karo karna ki ka ke ko ne baat hua huaa पिछली चैट में क्या था की का के हमने तय").toSet()

data class Passage(val chatId: String, val text: String, val score: Int)
internal fun bestPassage(prompt: String, header: ChatHeader, turns: Sequence<ChatTurn>): Passage? {
    val terms = tokens(prompt).filter { it !in filler && it !in greetings }.toSet()
    val titleScore = tokens(header.title).intersect(terms).size * 2
    var best: Passage? = null
    for (turn in turns) {
        if (turn.local) continue
        val reply = turn.reply.text.takeIf { turn.reply.phase in setOf(Phase.COMPLETED, Phase.CANCELED, Phase.INTERRUPTED) }.orEmpty()
        val excerpts = if (reply.isBlank()) listOf("") else reply.chunked(1200)
        for (excerpt in excerpts) {
            val score = titleScore + terms.intersect(tokens(turn.prompt).toSet()).size * 2 + terms.intersect(tokens(excerpt).toSet()).size
            if ((score > 0 || terms.isEmpty()) && (best == null || score >= best.score)) {
                val text = listOf(turn.prompt.take(550), excerpt).filter(String::isNotBlank).joinToString("\n").take(REFERENCE_LIMIT)
                best = Passage(header.id, text, score)
            }
        }
    }
    return best
}
