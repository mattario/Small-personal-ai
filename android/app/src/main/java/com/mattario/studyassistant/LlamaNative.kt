package com.mattario.studyassistant

internal object LlamaNative {
    init {
        System.loadLibrary("pocketacademic_llama")
    }

    external fun nativeLoadModel(path: String, threads: Int): Boolean
    external fun nativeGenerate(prompt: String, maxTokens: Int): String?
    external fun nativeUnloadModel()
}
