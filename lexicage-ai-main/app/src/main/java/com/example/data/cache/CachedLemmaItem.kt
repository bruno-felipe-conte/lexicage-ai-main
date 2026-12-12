package com.example.data.cache

import androidx.compose.runtime.Immutable

@Immutable
data class CachedLemmaItem(
    val lemma: String,
    val pos: String = "NOUN",
    val translation: String = "",
    val count: Int = 1
)
