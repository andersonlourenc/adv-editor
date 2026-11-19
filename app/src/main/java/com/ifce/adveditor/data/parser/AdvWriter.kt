package com.ifce.adveditor.data.parser

import com.ifce.adveditor.data.model.AudioDescription

class AdvWriter {
    fun write(descriptions: List<AudioDescription>): ByteArray {
        val content = descriptions.sortedBy { it.timeMs }.mapIndexed { index, description ->
            if (description.timeMs < 0 || description.endTimeMs < description.timeMs ||
                description.speed <= 0 || description.volume !in 0..200 ||
                description.pitch !in 0..99
            ) {
                throw AdvFormatException(
                    "Tempo, velocidade, volume ou tom inválido na descrição ${index + 1}.",
                )
            }
            val text = description.text.trim().replace(Regex("[\\r\\n]+"), " ")
            if (text.isBlank()) throw AdvFormatException("A descrição ${index + 1} está vazia.")
            if (!Charsets.ISO_8859_1.newEncoder().canEncode(text) ||
                text.any { it.isISOControl() && it != '\t' }
            ) {
                throw AdvFormatException(
                    "A descrição ${index + 1} contém caracteres incompatíveis com ADV. " +
                        "Remova emojis ou substitua símbolos especiais.",
                )
            }
            "${index + 1}\r\n" +
                "${AdvTime.formatRange(description.timeMs, description.endTimeMs)}\r\n" +
                "${description.speed}:${description.volume}:${description.pitch}\r\n$text"
        }.joinToString("\r\n\r\n")
        return (if (content.isEmpty()) content else "$content\r\n")
            .toByteArray(Charsets.ISO_8859_1)
    }
}
