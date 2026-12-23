package com.example.squareswype

import com.example.squareswype.voice.LocalWhisperModelSlot
import com.example.squareswype.voice.LocalWhisperModelSlot.Companion.ROLE_DECODER
import com.example.squareswype.voice.LocalWhisperModelSlot.Companion.ROLE_ENCODER
import com.example.squareswype.voice.LocalWhisperModelSlot.Companion.ROLE_JOINER
import com.example.squareswype.voice.LocalWhisperModelSlot.Companion.ROLE_TOKENS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalOnnxSlotRoleTest {
    @Test
    fun mapsIvritAiZipformerExportNames() {
        assertEquals(ROLE_ENCODER, LocalWhisperModelSlot.roleOf("encoder.int8.onnx"))
        assertEquals(ROLE_DECODER, LocalWhisperModelSlot.roleOf("decoder.int8.onnx"))
        assertEquals(ROLE_JOINER, LocalWhisperModelSlot.roleOf("joiner.int8.onnx"))
        assertEquals(ROLE_TOKENS, LocalWhisperModelSlot.roleOf("tokens.txt"))
    }

    @Test
    fun mapsWhisperExportNames() {
        assertEquals(ROLE_ENCODER, LocalWhisperModelSlot.roleOf("tiny-encoder.onnx"))
        assertEquals(ROLE_DECODER, LocalWhisperModelSlot.roleOf("tiny-decoder.onnx"))
        assertEquals(ROLE_TOKENS, LocalWhisperModelSlot.roleOf("tiny-tokens.txt"))
    }

    @Test
    fun toleratesBrowserRenamesAndPaths() {
        assertEquals(ROLE_ENCODER, LocalWhisperModelSlot.roleOf("Download/Encoder.int8(1).onnx"))
        assertEquals(ROLE_TOKENS, LocalWhisperModelSlot.roleOf("tokens (2).txt"))
    }

    @Test
    fun ignoresUnrelatedAndPartialFiles() {
        assertNull(LocalWhisperModelSlot.roleOf("README.md"))
        assertNull(LocalWhisperModelSlot.roleOf("model.onnx"))
        assertNull(LocalWhisperModelSlot.roleOf("encoder.int8.onnx.crdownload"))
        assertNull(LocalWhisperModelSlot.roleOf("joiner.int8.onnx.part"))
    }
}
