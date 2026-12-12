package com.ifce.adveditor.data.parser

import com.ifce.adveditor.data.model.AudioDescription
import org.junit.Assert.*
import org.junit.Test

class AdvCodecTest {
    private val parser = AdvParser()
    private val writer = AdvWriter()

    @Test fun writesCompatibleBytesInTimeOrder() {
        val bytes = writer.write(listOf(
            AudioDescription(
                id = 9,
                timeMs = 70_250,
                endTimeMs = 72_500,
                text = "A câmera mostra a área externa.",
                speed = 84,
                volume = 160,
                pitch = 40,
            ),
            AudioDescription(5, 5_500, "Uma pessoa entra na sala."),
        ))
        val expected = "1\r\n00:00:05,500 --> 00:00:05,500\r\n" +
            "70:200:50\r\nUma pessoa entra na sala.\r\n\r\n" +
            "2\r\n00:01:10,250 --> 00:01:12,500\r\n" +
            "84:160:40\r\nA câmera mostra a área externa.\r\n"
        assertArrayEquals(expected.toByteArray(Charsets.UTF_8), bytes)
        val loaded = parser.parse(bytes)
        assertEquals(listOf(5_500L, 70_250L), loaded.map { it.timeMs })
        assertEquals("A câmera mostra a área externa.", loaded[1].text)
        assertEquals(84, loaded[1].speed)
        assertEquals(160, loaded[1].volume)
        assertEquals(40, loaded[1].pitch)
        assertEquals(72_500L, loaded[1].endTimeMs)
    }

    @Test fun readsUnixLinesAndWhitespaceSeparators() {
        val text = "1\n00:00:01,000\n70:100\nUma pessoa.\n  \n2\n00:00:02,000\n84:0\nOutra pessoa.\n"
        val loaded = parser.parse(text.toByteArray(Charsets.UTF_8))
        assertEquals(2, loaded.size)
        assertEquals(200, loaded[0].volume)
        assertEquals(50, loaded[0].pitch)
    }

    @Test fun readsLegacyTimeRangeAndVoiceSettings() {
        val text = "1\n00:00:13,164 --> 00:00:13,164\n200:160:50\n" +
            "Uma pessoa bate com a bengala no chão.\n"
        val description = parser.parse(text.toByteArray(Charsets.UTF_8)).single()
        assertEquals(13_164L, description.timeMs)
        assertEquals(13_164L, description.endTimeMs)
        assertEquals(200, description.speed)
        assertEquals(160, description.volume)
        assertEquals(50, description.pitch)
    }

    @Test fun emptyScriptIsValid() {
        assertTrue(parser.parse(writer.write(emptyList())).isEmpty())
    }

    @Test fun rejectsInvalidTimesIncludingOverflow() {
        listOf("-1", "00:60:00,000", "00:00:60,000", "9999999999999999999:00:00,000")
            .forEach { assertNull(AdvTime.parse(it)) }
        assertEquals(3_723_004L, AdvTime.parse("01:02:03,004"))
    }

    @Test fun rejectsIncompleteOrInvalidBlocks() {
        listOf(
            "1\n00:00:01,000\n70:100", "1\n00:00:01,000\n70:101\nTexto",
            "1\n00:00:01,000\n70:201:50\nTexto",
            "1\n00:00:01,000\n70:100:100\nTexto",
            "1\n00:00:02,000 --> 00:00:01,000\n70:100:50\nTexto",
            "2\n00:00:01,000\n70:100\nTexto", "1\n00:70:01,000\n70:100\nTexto",
        ).forEach { text ->
            assertThrows(AdvFormatException::class.java) {
                parser.parse(text.toByteArray(Charsets.UTF_8))
            }
        }
    }

    @Test fun writesAndReadsUtf8Characters() {
        val text = "A criança observa o céu. El niño camina. Déjà vu. Uma “casa”."
        val loaded = parser.parse(
            writer.write(listOf(AudioDescription(1, 0, text)))
        ).single()
        assertEquals(text, loaded.text)
    }

    @Test fun rejectsBlankTextAndInvalidControlCharacters() {
        listOf(" ", "Texto\u0000inválido").forEach { text ->
            assertThrows(AdvFormatException::class.java) {
                writer.write(listOf(AudioDescription(1, 0, text)))
            }
        }
    }

    @Test fun rejectsInvalidUtf8() {
        assertThrows(AdvFormatException::class.java) {
            parser.parse(byteArrayOf(0xC3.toByte(), 0x28))
        }
    }

    @Test fun readsUtf8WithBom() {
        val content = "1\n00:00:01,000\n70:100\nDescrição em UTF-8."
            .toByteArray(Charsets.UTF_8)
        val bytes = byteArrayOf(
            0xEF.toByte(),
            0xBB.toByte(),
            0xBF.toByte()
        ) + content
        assertEquals("Descrição em UTF-8.", parser.parse(bytes).single().text)
    }

    @Test fun normalizesParagraphsWithoutCreatingExtraBlocks() {
        val bytes = writer.write(listOf(AudioDescription(1, 0, "Primeira linha.\n\nSegunda linha.")))
        assertEquals("Primeira linha. Segunda linha.", parser.parse(bytes).single().text)
    }

    @Test fun rejectsNegativeTimeAndReversedRange() {
        assertThrows(AdvFormatException::class.java) {
            writer.write(listOf(AudioDescription(1, -1, "Texto")))
        }

        assertThrows(AdvFormatException::class.java) {
            writer.write(
                listOf(
                    AudioDescription(
                        id = 1,
                        timeMs = 5_000,
                        endTimeMs = 4_000,
                        text = "Texto",
                    )
                )
            )
        }
    }

    @Test fun rejectsInvalidVoiceRangesWhenWriting() {
        listOf(
            AudioDescription(1, 0, "Texto", speed = 0),
            AudioDescription(1, 0, "Texto", volume = 201),
            AudioDescription(1, 0, "Texto", pitch = 100),
        ).forEach { description ->
            assertThrows(AdvFormatException::class.java) {
                writer.write(listOf(description))
            }
        }
    }
}
