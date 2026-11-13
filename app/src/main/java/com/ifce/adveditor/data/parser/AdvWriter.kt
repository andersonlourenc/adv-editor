package com.ifce.adveditor.data.parser

import com.ifce.adveditor.data.model.AudioDescription

class AdvWriter {
    fun write(descriptions: List<AudioDescription>): ByteArray {
        val content = descriptions.sortedBy { it.timeMs }.mapIndexed { index, description ->
            if (description.timeMs < 0 || description.speed <= 0 || description.volume !in 0..100) {
                throw AdvFormatException("Tempo, velocidade ou volume inválido na descrição ${index + 1}.")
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
            "${index + 1}\r\n${AdvTime.format(description.timeMs)}\r\n" +
                "${description.speed}:${description.volume}\r\n$text"
        }.joinToString("\r\n\r\n")
        return (if (content.isEmpty()) content else "$content\r\n")
            .toByteArray(Charsets.ISO_8859_1)
    }
}
