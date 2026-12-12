package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class GrammarCorrection(
    val originalSnippet: String,
    val correctedSnippet: String,
    val explanation: String
)

@Immutable
data class StyleAdvice(
    val title: String,
    val description: String,
    val suggestion: String
)

@Immutable
data class WritingAnalysisResult(
    val originalText: String,
    val correctedText: String,
    val corrections: List<GrammarCorrection>,
    val styleAdvices: List<StyleAdvice>,
    val overallScore: Int = 85,
    val isHeuristic: Boolean = false
)
