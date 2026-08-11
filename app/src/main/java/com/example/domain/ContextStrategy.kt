package com.example.domain

enum class ContextStrategy(
    val displayName: String,
    val description: String
) {
    FULL_HISTORY(
        displayName = "Full History",
        description = "Passes all past message turns to the model. Maximizes context depth but grows token footprint over time."
    ),
    SLIDING_WINDOW(
        displayName = "Sliding Window",
        description = "Retains only the most recent N turns. Keeps token cost bounded, but drops older details."
    ),
    ENTITY_MEMORY(
        displayName = "Entity & Key-Value Memory",
        description = "Extracts user facts (name, preferences, state) into an explicit memory block injected with recent turns."
    ),
    SUMMARY_BUFFER(
        displayName = "Summary Buffer",
        description = "Compresses older dialogue turns into a running summary paragraph alongside recent turns."
    );

    companion object {
        fun fromString(value: String): ContextStrategy {
            return entries.find { it.name.equals(value, ignoreCase = true) } ?: ENTITY_MEMORY
        }
    }
}
