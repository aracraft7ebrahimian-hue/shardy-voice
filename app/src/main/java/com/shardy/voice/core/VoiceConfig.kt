package com.shardy.voice.core

object VoiceConfig {
    const val APP_NAME_EN = "Shardy Voice"
    const val APP_NAME_FA = "صدای شاردی"
    const val VERSION_NAME = "1.1.0"
    const val LICENSE_NAME = "Apache License 2.0"
    const val GITHUB_URL = "https://github.com/aracraft7ebrahimian-hue/shardy-voice"
    const val MODEL_SOURCE_LABEL = "Hugging Face — TelegramMessenger/TinyASR (Apache 2.0)"

    const val AUDIO_SAMPLE_RATE = 16_000
    const val DEFAULT_BEAM_SIZE = 3

    const val ASR_FA_URL = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/fa.tzf.gz"
    const val ASR_FA_COMPRESSED_BYTES = 35_815_690L
    const val ASR_FA_UNCOMPRESSED_BYTES = 40_114_515L

    const val ASR_EN_URL = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/en-es-it-pt.tzf.gz"
    const val ASR_EN_COMPRESSED_BYTES = 32_201_841L
    const val ASR_EN_UNCOMPRESSED_BYTES = 36_000_000L

    const val VAD_URL = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz"
    const val VAD_COMPRESSED_BYTES = 1_936_861L
    const val VAD_UNCOMPRESSED_BYTES = 2_204_103L
}
