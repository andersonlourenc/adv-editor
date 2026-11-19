package com.ifce.adveditor.data.parser

import com.ifce.adveditor.data.model.AudioDescription

class AdvFormatException(message: String) : IllegalArgumentException(message)

class AdvParser {
    fun parse(bytes: ByteArray): List<AudioDescription> {
        val content = bytes.toString(Charsets.ISO_8859_1)
            .replace("\r\n", "\n").replace('\r', '\n').trim()
        if (content.isEmpty()) return emptyList()

        return content.split(Regex("\n[ \\t]*\n(?:[ \\t]*\n)*"))
            .mapIndexed { index, block ->
                val lines = block.lines()
                fun invalid(): Nothing = throw AdvFormatException(
                    "O bloco ${index + 1} do ADV está inválido.",
                )
                if (lines.size < 4) invalid()
                if (lines[0].trim().toIntOrNull() != index + 1) invalid()
                val timeRange = AdvTime.parseRange(lines[1]) ?: invalid()
                val settings = lines[2].trim().split(':')
                if (settings.size !in 2..3) invalid()
                val speed = settings[0].trim().toIntOrNull() ?: invalid()
                val storedVolume = settings[1].trim().toIntOrNull() ?: invalid()
                val volume = if (settings.size == 2) {
                    if (storedVolume !in 0..100) invalid()
                    storedVolume * 2
                } else {
                    if (storedVolume !in 0..200) invalid()
                    storedVolume
                }
                val pitch = if (settings.size == 3) {
                    settings[2].trim().toIntOrNull() ?: invalid()
                } else {
                    50
                }
                if (speed <= 0 || pitch !in 0..99) invalid()
                val text = lines.drop(3).joinToString("\n").trim()
                if (text.isBlank()) invalid()
                AudioDescription(
                    id = index + 1L,
                    timeMs = timeRange.first,
                    endTimeMs = timeRange.last,
                    text = text,
                    speed = speed,
                    volume = volume,
                    pitch = pitch,
                )
            }.sortedBy { it.timeMs }
    }
}
