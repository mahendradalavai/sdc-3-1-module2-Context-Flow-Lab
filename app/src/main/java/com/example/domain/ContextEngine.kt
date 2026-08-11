package com.example.domain

import com.example.data.api.GeminiContent
import com.example.data.api.GeminiPart
import com.example.data.api.GenerateContentRequest
import com.example.data.local.ExtractedMemoryEntity
import com.example.data.local.MessageTurnEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class ProcessedContext(
    val apiRequest: GenerateContentRequest,
    val includedTurns: List<MessageTurnEntity>,
    val excludedTurnsCount: Int,
    val extractedMemories: Map<String, String>,
    val estimatedTotalTokens: Int,
    val tokenSavingsPercent: Float,
    val detectedFollowUpIntent: String,
    val formattedJsonPayload: String
)

object ContextEngine {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val jsonAdapter = moshi.adapter(GenerateContentRequest::class.java).indent("  ")

    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        // Heuristic: ~4 characters per token for English text
        val words = text.split("\\s+".toRegex()).size
        val charBased = (text.length / 3.8).toInt()
        return maxOf(words, charBased)
    }

    fun extractMemoriesFromTurn(userText: String, currentMemories: List<ExtractedMemoryEntity>, sessionId: String, turnIndex: Int): List<ExtractedMemoryEntity> {
        val updatedMap = currentMemories.associate { it.key to it.value }.toMutableMap()
        val textLower = userText.lowercase()

        // Regex pattern matches for common entity declarations
        val nameMatch = Regex("(?:my name is|call me|i am|i'm)\\s+([A-Za-z]+)", RegexOption.IGNORE_CASE).find(userText)
        if (nameMatch != null) {
            updatedMap["user_name"] = nameMatch.groupValues[1].replaceFirstChar { it.uppercase() }
        }

        val colorMatch = Regex("(?:my favorite color is|i love the color|color is)\\s+([A-Za-z\\s]+)", RegexOption.IGNORE_CASE).find(userText)
        if (colorMatch != null) {
            updatedMap["favorite_color"] = colorMatch.groupValues[1].trim()
        }

        val cityMatch = Regex("(?:i live in|i am in|i'm based in|located in|from)\\s+([A-Za-z\\s]+)", RegexOption.IGNORE_CASE).find(userText)
        if (cityMatch != null && !cityMatch.groupValues[1].contains("a") && cityMatch.groupValues[1].length < 25) {
            updatedMap["user_location"] = cityMatch.groupValues[1].trim().replaceFirstChar { it.uppercase() }
        }

        val langMatch = Regex("(?:i code in|i write|programming in|favorite language is)\\s+([A-Za-z\\+#]+)", RegexOption.IGNORE_CASE).find(userText)
        if (langMatch != null) {
            updatedMap["preferred_language"] = langMatch.groupValues[1].trim()
        }

        val topicMatch = Regex("(?:let's discuss|interested in|learning about|focus on)\\s+([A-Za-z0-9\\s]+)", RegexOption.IGNORE_CASE).find(userText)
        if (topicMatch != null) {
            updatedMap["active_topic"] = topicMatch.groupValues[1].trim()
        }

        return updatedMap.map { (k, v) ->
            ExtractedMemoryEntity(
                sessionId = sessionId,
                key = k,
                value = v,
                sourceTurnIndex = turnIndex
            )
        }
    }

    fun analyzeFollowUpIntent(userText: String, previousTurns: List<MessageTurnEntity>, memories: Map<String, String>): String {
        val lower = userText.lowercase()
        val hasPronoun = lower.contains("it") || lower.contains("that") || lower.contains("there") || lower.contains("he") || lower.contains("she") || lower.contains("they") || lower.contains("this")
        val isShortFollowUp = userText.split("\\s+".toRegex()).size <= 6

        if (previousTurns.isEmpty()) {
            return "Initial Turn - Context Initialization"
        }

        val lastAssistantTurn = previousTurns.lastOrNull { it.sender == "ASSISTANT" }?.content ?: ""
        val lastUserTurn = previousTurns.lastOrNull { it.sender == "USER" }?.content ?: ""

        if (hasPronoun || isShortFollowUp) {
            val referentTarget = when {
                memories.containsKey("user_location") && (lower.contains("weather") || lower.contains("there") || lower.contains("temperature")) ->
                    "Resolved 'there' -> Location (${memories["user_location"]})"
                memories.containsKey("favorite_color") && (lower.contains("color") || lower.contains("that") || lower.contains("match")) ->
                    "Resolved 'that' -> Favorite Color (${memories["favorite_color"]})"
                lastAssistantTurn.isNotBlank() ->
                    "Resolved implicit reference -> Previous Assistant Response (\"${lastAssistantTurn.take(30)}...\")"
                else -> "Anaphora resolution linked to Turn #${previousTurns.size}"
            }
            return "Contextual Follow-up ($referentTarget)"
        }

        if (lower.startsWith("what about") || lower.startsWith("how about") || lower.startsWith("and ")) {
            return "Parametric Modification / Comparative Follow-up"
        }

        if (lower.contains("change") || lower.contains("update") || lower.contains("actually") || lower.contains("instead")) {
            return "Context State Mutation / Entity Override"
        }

        return "New Topic Query with Historical Context"
    }

    fun buildProcessedContext(
        systemInstructionText: String,
        strategy: ContextStrategy,
        windowSize: Int,
        allTurns: List<MessageTurnEntity>,
        extractedMemories: List<ExtractedMemoryEntity>,
        newTurnText: String
    ): ProcessedContext {

        val memoryMap = extractedMemories.associate { it.key to it.value }
        val fullHistoryTokens = allTurns.sumOf { estimateTokens(it.content) } + estimateTokens(newTurnText) + estimateTokens(systemInstructionText)

        val (includedTurns, excludedCount) = when (strategy) {
            ContextStrategy.FULL_HISTORY -> {
                allTurns to 0
            }
            ContextStrategy.SLIDING_WINDOW -> {
                val keepCount = maxOf(1, windowSize)
                val total = allTurns.size
                if (total <= keepCount) {
                    allTurns to 0
                } else {
                    val included = allTurns.takeLast(keepCount)
                    val excluded = total - keepCount
                    included to excluded
                }
            }
            ContextStrategy.ENTITY_MEMORY -> {
                // Keep memory block + last N turns
                val keepCount = maxOf(1, windowSize)
                val total = allTurns.size
                if (total <= keepCount) {
                    allTurns to 0
                } else {
                    val included = allTurns.takeLast(keepCount)
                    val excluded = total - keepCount
                    included to excluded
                }
            }
            ContextStrategy.SUMMARY_BUFFER -> {
                // Keep last windowSize turns
                val keepCount = maxOf(1, windowSize)
                val total = allTurns.size
                if (total <= keepCount) {
                    allTurns to 0
                } else {
                    val included = allTurns.takeLast(keepCount)
                    val excluded = total - keepCount
                    included to excluded
                }
            }
        }

        // Construct System Instruction with Strategy Extensions
        val effectiveSystemInstruction = StringBuilder(systemInstructionText)
        if (strategy == ContextStrategy.ENTITY_MEMORY && memoryMap.isNotEmpty()) {
            effectiveSystemInstruction.append("\n\n[CONTEXT MEMORY STORE]:\n")
            memoryMap.forEach { (k, v) ->
                effectiveSystemInstruction.append(" - $k: $v\n")
            }
        } else if (strategy == ContextStrategy.SUMMARY_BUFFER && excludedCount > 0) {
            val excludedText = allTurns.take(excludedCount).joinToString(" ") { it.content }
            val summary = "User discussed: ${excludedText.take(120)}..."
            effectiveSystemInstruction.append("\n\n[PRIOR DIALOGUE SUMMARY]:\n $summary\n")
        }

        val contentsList = mutableListOf<GeminiContent>()

        // Append included turns
        includedTurns.forEach { turn ->
            val role = if (turn.sender == "USER") "user" else "model"
            contentsList.add(
                GeminiContent(
                    role = role,
                    parts = listOf(GeminiPart(text = turn.content))
                )
            )
        }

        // Append current incoming turn
        contentsList.add(
            GeminiContent(
                role = "user",
                parts = listOf(GeminiPart(text = newTurnText))
            )
        )

        val apiRequest = GenerateContentRequest(
            contents = contentsList,
            systemInstruction = GeminiContent(
                role = "system",
                parts = listOf(GeminiPart(text = effectiveSystemInstruction.toString()))
            )
        )

        val formattedJson = try {
            jsonAdapter.toJson(apiRequest)
        } catch (e: Exception) {
            "{\"error\": \"${e.message}\"}"
        }

        val processedTokens = estimateTokens(effectiveSystemInstruction.toString()) +
                includedTurns.sumOf { estimateTokens(it.content) } +
                estimateTokens(newTurnText)

        val savings = if (fullHistoryTokens > 0 && processedTokens < fullHistoryTokens) {
            ((fullHistoryTokens - processedTokens).toFloat() / fullHistoryTokens.toFloat()) * 100f
        } else 0f

        val detectedIntent = analyzeFollowUpIntent(newTurnText, allTurns, memoryMap)

        return ProcessedContext(
            apiRequest = apiRequest,
            includedTurns = includedTurns,
            excludedTurnsCount = excludedCount,
            extractedMemories = memoryMap,
            estimatedTotalTokens = processedTokens,
            tokenSavingsPercent = savings,
            detectedFollowUpIntent = detectedIntent,
            formattedJsonPayload = formattedJson
        )
    }
}
