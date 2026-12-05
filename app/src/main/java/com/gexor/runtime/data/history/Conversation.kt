package com.gexor.runtime.data.history

import com.gexor.runtime.provider.*
import java.util.Locale
import java.text.Normalizer

data class ChatHeader(val id: String, val title: String, val named: Boolean, val updated: Long,
    val created: Long = updated, val pinned: Boolean = false, val archived: Boolean = false,
    val recallAllowed: Boolean = true)
data class ChatTurn(
    val id: String, val prompt: String, val model: String, val epoch: String,
    val reply: StreamState = StreamState(Phase.SENDING), val sources: List<String> = emptyList(),
    val choices: List<String> = emptyList(), val local: Boolean = false,
    val created: Long = System.currentTimeMillis(), val sourceTurns: List<String> = emptyList(),
    val recallStatus: String = "NONE", val contextTurns: List<String> = emptyList()
)

private val words = Regex("[\\p{L}\\p{M}\\p{N}]+")
internal fun tokens(text: String) = words.findAll(java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKC).lowercase(Locale.ROOT)).map { it.value }.toList()
private val aliases = mapOf("बिल्ड" to "build", "बिल्ड्स" to "build", "बिल्डस" to "build", "संस्करण" to "version", "वर्जन" to "version", "वर्ज़न" to "version", "अपडेट" to "update", "स्थिति" to "status", "स्टेटस" to "status", "एपीके" to "apk", "चैट" to "chat", "प्लान" to "plan", "योजना" to "plan")
private fun canonical(word: String) = aliases[word] ?: word
internal fun normalizedTerms(text: String) = tokens(text).map(::canonical)
// Canonicalize aliases before FTS tokenization (unicode61 splits some Indic words).
// Null means the original text can be indexed without an extra stored copy.
internal fun indexText(text: String): String? {
    if (text.all { it.code < 128 }) return null
    val normalized = Normalizer.normalize(text, Normalizer.Form.NFKC)
    val indexed = words.replace(normalized) { match -> aliases[match.value] ?: match.value }
    return indexed.takeUnless { it == text }
}
internal fun indexedExpression(terms: Collection<String>, all: Boolean = false, prefix: Boolean = false) =
    terms.distinct().joinToString(if (all) " AND " else " OR ") { "\"$it${if (prefix) "*" else ""}\"" }
internal fun queryTerms(terms: Collection<String>): Set<String> = (terms + aliases.filterValues { it in terms }.keys).toSet()
internal fun wordCount(text: String) = tokens(text).size
private val greetings = setOf("hi","hello","hey","bro","bhai","yaar","namaste","हाय","हेलो","भाई","ok","okay","thanks","please","suno","haan","ha")

internal fun topicTitle(prompt: String): String? {
    val compact = prompt.trim().replace(Regex("\\s+"), " ")
    val first = words.findAll(compact).firstOrNull { it.value.lowercase(Locale.ROOT) !in greetings } ?: return null
    val topic = compact.substring(first.range.first)
        .replace(Regex("(?i)^(?:(?:can|could) you |please )?(?:help me (?:with |to )?|explain |tell me about |give me (?:a |an )?)"), "")
        .replace(Regex("(?i)\\s+(?:ke baare mein batao|ke bare me batao|samjhao|batao)$"), "").trim()
    val phrase = topic.ifBlank { compact.substring(first.range.first) }
        .replace(Regex("""(?iu)^(?:mujhe|humko|please|pls)\s+(?:batao|samjhao|bataye|explain)\s+"""), "")
        .trim().trimEnd('?', '.', '!')
    if (phrase.length <= 56) return phrase
    return phrase.take(55).substringBeforeLast(' ', phrase.take(55)).trimEnd() + "…"
}

internal const val REFERENCE_LIMIT = 1800
internal const val TOTAL_REFERENCE_LIMIT = 5400
private val recallIntent = Regex(
    """(?iu)\b(?:previous|prior|past|earlier|other|last|old|yesterday'?s?)\s+(?:(?:\w+)\s+){0,3}(?:chats?|conversations?|discussion|plan|session)\b|\b(?:what|which|how) (?:did|had) (?:we|i|you) (?:decide|discuss|say|mention|agree|plan)|\b(?:we|i) (?:discussed|mentioned|decided|talked about) (?:before|earlier|yesterday)|\b(?:yaad hai|pichh?l[iea]|pichl[iea]|pur[ai]+n[iea]|pehle|kal|last|wali|wala)\b.{0,50}\b(?:chat|baat|plan|decide|discuss|bola|kaha|btaya|bataya|continue)\b|\b(?:chat|plan)\b.{0,24}\b(?:mein|me|wala|wali)\b.{0,35}\b(?:decide|kaha|bola|discuss|tha|thi)\b|(?:पिछल|पुरान|कल की|कल का|याद है).{0,50}(?:चैट|बात|प्लान|तय|कहा|बताया)"""
)
private val declineHistory = Regex("""(?i)(?:ignore|skip|forget|without|do not use|don't use|don’t use).{0,45}(?:chats?|history|conversation)|(?:chat|history|बात|चैट).{0,35}(?:mat dekh|mat use|mat lena|ignore kar|मत देख|मत लो)""")
private val personalRecall = Regex("""(?iu)\b(?:my|our|mere|meri|mera|hamare|humare|apne|apna)\b.{0,70}\b(?:last|latest|previous|earlier|pichh?l[iea]|pichl[iea]|purana|purani|decide|decided|yaad)\b|\b(?:last|latest|previous|pichh?l[iea]|pichl[iea])\b.{0,50}\b(?:build|version|decision|update|status|plan)\b.{0,35}\b(?:kya|tha|thi|our|my)\b|(?:मेरे|हमारे|अपना).{0,60}(?:पिछल|आखिरी|तय)""")
private val recentConversation = Regex("""(?iu)\b(?:last|latest|recent|previous|prior)\s+(?:(?:saved|previous|recent)\s+)?(?:chat|conversation|discussion|session)s?\b|\b(?:pichh?l[iea]|pichl[iea]|kal ki|kal ka)\s+(?:chat|baat|conversation|discussion)\b|(?:पिछली|पिछले|आखिरी|हाल की|कल की)\s*(?:चैट|बातचीत|बात)""")
internal fun explicitlyRequestsRecentConversation(prompt: String) =
    recentConversation.containsMatchIn(prompt) && !declineHistory.containsMatchIn(prompt)
internal fun requestsHistory(prompt: String) = (recallIntent.containsMatchIn(prompt) || personalRecall.containsMatchIn(prompt) || explicitlyRequestsRecentConversation(prompt)) && !declineHistory.containsMatchIn(prompt)
private val filler = tokens("what did we i you about recap summarize summary tell show remind retrieve recall for the a an in of on my me our and from previous last past old chat chats conversation earlier yesterday discuss discussed decide decided say plan discussed talking baare bare tha thi bolo batao btana batana dikhao dekho bata continue was is tell which topic remember k kal pichhli pichli pichle purani apni mere meri humne hamne kya tha thi the hai wala wali wale mein se par karo karna ki ka ke ko ne baat hua huaa पिछली चैट में क्या था की का के हमने तय").toSet()

data class Passage(val chatId: String, val text: String, val score: Int, val turnId: String = "", val updated: Long = 0)
data class SearchHit(val chatId: String, val turnId: String, val title: String, val excerpt: String, val updated: Long)
internal fun recallTerms(prompt: String): Set<String> {
    val meaningful = normalizedTerms(prompt).filter { it !in filler && it !in greetings && it !in setOf("last","latest","my","our","ka","me","kya","mere","mera","meri","humare","hamare","recent","prior","conversations","discussion","discussions","session","sessions","saved","pichli","pichhli","pichla","pichhla","चैट","chat","बातचीत","बात","हाल","आखिरी","पिछले","पिछली") }.take(24).toSet()
    val specific = meaningful - setOf("app", "status")
    return specific.ifEmpty { meaningful }
}
// Preview offsets and boundaries refer to the same normalized UTF-16 string.
// Only the displayed excerpt is normalized; canonical saved messages remain intact.
internal fun safeSlice(text: String, start: Int, length: Int): String {
    val from = start.coerceIn(0, text.length)
    val to = (from + length.coerceIn(0, text.length - from))
    val safeFrom = if (from > 0 && from < text.length && Character.isLowSurrogate(text[from]) &&
        Character.isHighSurrogate(text[from - 1])) from - 1 else from
    val safeTo = if (to > safeFrom && to < text.length && Character.isHighSurrogate(text[to - 1]) &&
        Character.isLowSurrogate(text[to])) to - 1 else to
    return text.substring(safeFrom, safeTo.coerceAtLeast(safeFrom))
}
internal fun searchExcerpt(content: String, terms: Set<String>): String {
    val normalized = Normalizer.normalize(content, Normalizer.Form.NFKC)
    val hit = queryTerms(terms).map { normalized.indexOf(it, ignoreCase = true) }
        .filter { it >= 0 }.minOrNull() ?: 0
    return safeSlice(normalized, (hit - 40).coerceAtLeast(0), 200)
}
internal fun searchExpression(terms: Collection<String>, prefix: Boolean = false): String = queryTerms(terms).take(48).joinToString(" OR ") { if(prefix) "$it*" else "\"$it\"" }
internal fun wantsRecent(prompt: String) = Regex("""(?iu)\b(?:last|latest|recent|previous|yesterday|kal|pichh?l[iea]|pichl[iea])\b|पिछल|आखिरी|कल का""").containsMatchIn(prompt)
internal fun wantsSeveral(prompt: String) = Regex("""(?iu)\b(?:all|both|multiple|compare|across|sab|saari|sari|dono|compare|summary|recap)\b|सभी|सारी|दोनों""").containsMatchIn(prompt)
internal fun permitsRecall(prompt: String) = !declineHistory.containsMatchIn(prompt)
internal fun bestPassage(prompt: String, header: ChatHeader, turns: Sequence<ChatTurn>): Passage? {
    val terms = recallTerms(prompt)
    val titleTokens = normalizedTerms(header.title).toSet()
    val titleScore = titleTokens.intersect(terms).size * 4
    var best: Passage? = null
    for (turn in turns) {
        if (turn.local) continue
        val reply = turn.reply.text.takeIf { turn.reply.phase in setOf(Phase.COMPLETED, Phase.CANCELED, Phase.INTERRUPTED) }.orEmpty()
        val excerpts = if (reply.isBlank()) listOf("") else (reply.indices step 1000).map { start ->
            val safeStart = if (reply[start].isLowSurrogate()) start+1 else start
            val end = minOf(reply.length,start+1200)
            val safeEnd = if (end<reply.length && reply[end].isLowSurrogate()) end-1 else end
            reply.substring(safeStart,safeEnd.coerceAtLeast(safeStart))
        }
        for (excerpt in excerpts) {
            val promptTerms = normalizedTerms(turn.prompt).toSet()
            val excerptTerms = normalizedTerms(excerpt).toSet()
            val coverage = terms.intersect(promptTerms + excerptTerms + titleTokens).size
            val phrase = terms.joinToString(" ")
            val phraseScore = if (terms.size > 1 && listOf(header.title, turn.prompt, excerpt).any { normalizedTerms(it).joinToString(" ").contains(phrase) }) 5 else 0
            val contentHits = terms.intersect(promptTerms + excerptTerms)
            val exactHits = terms.intersect(promptTerms + excerptTerms + titleTokens)
            val genericOnly = terms.isNotEmpty() && terms.all { it in setOf("app", "status") }
            val distinctive = exactHits.any { it.length >= 5 && it !in setOf("status", "about", "please", "thing", "things", "details", "issue", "problem") }
            // For a renamed title with no matching body, prefer substantive evidence over short filler.
            val titleDepth = if (titleScore > 0 && contentHits.isEmpty()) minOf(4, wordCount(excerpt) / 12) else 0
            val score = titleScore + terms.intersect(promptTerms).size * 3 + terms.intersect(excerptTerms).size * 2 + coverage * 2 + phraseScore + titleDepth
            if ((score > 0 || terms.isEmpty()) && (!genericOnly || coverage == terms.size) &&
                (terms.size < 3 || coverage >= 2 || distinctive) && (best == null || score > best.score)) {
                val text = ("Chat: " + header.title + "\nUser: " + safeSlice(turn.prompt,0,550) + "\nAssistant: " + excerpt).let { safeSlice(it,0,REFERENCE_LIMIT) }
                best = Passage(header.id, text, score, turn.id, turn.created)
            }
        }
    }
    return best
}
