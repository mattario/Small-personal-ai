package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ModelMemoryPolicyTest {
    @Test
    fun estimatesModelMemoryWithHeadroom() {
        assertEquals(
            1_792L * 1024 * 1024,
            ModelMemoryPolicy.estimatedRequiredBytes(1_073_741_824L),
        )
    }

    @Test
    fun rejectsEmptyModels() {
        assertThrows(IllegalArgumentException::class.java) {
            ModelMemoryPolicy.estimatedRequiredBytes(0)
        }
    }

    @Test
    fun capsCpuThreadsForMobileDevices() {
        assertEquals(1, ModelMemoryPolicy.recommendedThreads(1))
        assertEquals(3, ModelMemoryPolicy.recommendedThreads(4))
        assertEquals(4, ModelMemoryPolicy.recommendedThreads(16))
    }
}
