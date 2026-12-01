package com.ifce.adveditor.data.model

data class AudioDescription(
    val id: Long,
    val timeMs: Long,
    val text: String,
    val speed: Int = 70,
    val volume: Int = 200,
    val endTimeMs: Long = timeMs,
    val pitch: Int = 50,
)
