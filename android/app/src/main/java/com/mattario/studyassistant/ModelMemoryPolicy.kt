package com.mattario.studyassistant

internal object ModelMemoryPolicy {
    const val CONTEXT_TOKENS = 2048
    private const val EXTRA_MEMORY_BYTES = 512L * 1024 * 1024

    fun estimatedRequiredBytes(modelBytes: Long): Long {
        require(modelBytes > 0) { "Model size must be positive." }
        return Math.addExact(Math.addExact(modelBytes, modelBytes / 4), EXTRA_MEMORY_BYTES)
    }

    fun recommendedThreads(availableProcessors: Int): Int =
        (availableProcessors - 1).coerceIn(1, 4)
}
