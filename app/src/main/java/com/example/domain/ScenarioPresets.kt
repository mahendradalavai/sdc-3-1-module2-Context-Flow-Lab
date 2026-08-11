package com.example.domain

data class ScenarioStep(
    val stepIndex: Int,
    val userPrompt: String,
    val expectedContextBehavior: String,
    val followUpNote: String
)

data class ScenarioPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val systemInstruction: String,
    val recommendedStrategy: ContextStrategy,
    val steps: List<ScenarioStep>
)

object ScenarioPresets {

    val defaultScenarios = listOf(
        ScenarioPreset(
            id = "state_mutation",
            title = "Personal Assistant & Memory Mutation",
            subtitle = "Tests state extraction, follow-up query resolution, and entity updates.",
            category = "Entity State",
            systemInstruction = "You are a helpful personal assistant. Maintain strict track of user preferences and answer follow-up questions concisely based on context.",
            recommendedStrategy = ContextStrategy.ENTITY_MEMORY,
            steps = listOf(
                ScenarioStep(
                    stepIndex = 1,
                    userPrompt = "Hi! My name is Alex, and my favorite programming language is Kotlin.",
                    expectedContextBehavior = "Extracts user_name = Alex, preferred_language = Kotlin.",
                    followUpNote = "Initial context initialization turn."
                ),
                ScenarioStep(
                    stepIndex = 2,
                    userPrompt = "What is my favorite language?",
                    expectedContextBehavior = "Resolves 'my favorite language' from extracted memory block.",
                    followUpNote = "Direct memory recall test."
                ),
                ScenarioStep(
                    stepIndex = 3,
                    userPrompt = "What framework is best for building UIs with it?",
                    expectedContextBehavior = "Resolves 'it' -> Kotlin.",
                    followUpNote = "Pronoun anaphora resolution follow-up."
                ),
                ScenarioStep(
                    stepIndex = 4,
                    userPrompt = "Actually, change my favorite language to Rust.",
                    expectedContextBehavior = "Overrides preferred_language = Rust in context memory.",
                    followUpNote = "State mutation & entity override test."
                ),
                ScenarioStep(
                    stepIndex = 5,
                    userPrompt = "Now what is it?",
                    expectedContextBehavior = "Confirms updated value (Rust) using updated context memory.",
                    followUpNote = "Post-mutation recall test."
                )
            )
        ),

        ScenarioPreset(
            id = "travel_concierge",
            title = "Travel Concierge & Anaphora Resolution",
            subtitle = "Evaluates implicit references like 'there', 'that hotel', and 'tomorrow'.",
            category = "Multi-turn Reference",
            systemInstruction = "You are an expert travel concierge assistant. Pay close attention to locations, dates, and implicit references across conversation turns.",
            recommendedStrategy = ContextStrategy.SLIDING_WINDOW,
            steps = listOf(
                ScenarioStep(
                    stepIndex = 1,
                    userPrompt = "I'm planning a 3-day trip to Tokyo in September.",
                    expectedContextBehavior = "Establishes location = Tokyo, duration = 3 days, month = September.",
                    followUpNote = "Topic and constraint setting."
                ),
                ScenarioStep(
                    stepIndex = 2,
                    userPrompt = "What's the average weather there during that time?",
                    expectedContextBehavior = "Resolves 'there' -> Tokyo, 'that time' -> September.",
                    followUpNote = "Spatial and temporal follow-up."
                ),
                ScenarioStep(
                    stepIndex = 3,
                    userPrompt = "Recommend 3 top sushi spots near the main station.",
                    expectedContextBehavior = "Maintains Tokyo context implicitly.",
                    followUpNote = "Implicit location narrowing."
                ),
                ScenarioStep(
                    stepIndex = 4,
                    userPrompt = "How far is the second one from Haneda Airport?",
                    expectedContextBehavior = "Resolves 'the second one' -> 2nd sushi restaurant from Turn 3.",
                    followUpNote = "Ordinal list item reference follow-up."
                )
            )
        ),

        ScenarioPreset(
            id = "code_debugging",
            title = "Code Refactoring & Context Window Limits",
            subtitle = "Tests context window retention when dealing with code blocks and refactoring instructions.",
            category = "Technical Context",
            systemInstruction = "You are a senior Kotlin and Android architect. Provide clear code refactoring advice and remember code snippets shared in prior turns.",
            recommendedStrategy = ContextStrategy.SUMMARY_BUFFER,
            steps = listOf(
                ScenarioStep(
                    stepIndex = 1,
                    userPrompt = "I have a ViewModel with a MutableStateFlow<List<Item>>. What is the recommended way to expose it to Jetpack Compose?",
                    expectedContextBehavior = "Stores ViewModel architecture context.",
                    followUpNote = "Technical concept inquiry."
                ),
                ScenarioStep(
                    stepIndex = 2,
                    userPrompt = "Can you show how to collect it in Compose safely?",
                    expectedContextBehavior = "Resolves 'it' -> MutableStateFlow in ViewModel, suggests collectAsStateWithLifecycle().",
                    followUpNote = "Implementation follow-up."
                ),
                ScenarioStep(
                    stepIndex = 3,
                    userPrompt = "What dependency is needed for that lifecycle collector?",
                    expectedContextBehavior = "Resolves 'that lifecycle collector' -> androidx.lifecycle.runtime.compose.",
                    followUpNote = "Dependency reference query."
                )
            )
        )
    )
}
