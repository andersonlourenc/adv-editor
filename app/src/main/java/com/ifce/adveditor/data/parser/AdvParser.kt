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
                val time = AdvTime.parse(lines[1]) ?: invalid()
                val settings = lines[2].trim().split(':')
                if (settings.size != 2) invalid()
                val speed = settings[0].toIntOrNull() ?: invalid()
                val volume = settings[1].toIntOrNull() ?: invalid()
                if (speed <= 0 || volume !in 0..100) invalid()
                val text = lines.drop(3).joinToString("\n").trim()
                if (text.isBlank()) invalid()
                AudioDescription(index + 1L, time, text, speed, volume)
            }.sortedBy { it.timeMs }
    }
}
