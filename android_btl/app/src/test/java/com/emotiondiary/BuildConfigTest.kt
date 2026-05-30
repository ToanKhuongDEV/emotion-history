package com.emotiondiary

import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Wave 0 unit test — verifies BuildConfig.GEMINI_API_KEY field exists.
 * Covers FND-03: Gemini API key loaded from local configuration into BuildConfig.
 *
 * This test verifies the field is present and non-null (even if empty).
 * An empty key is expected in CI where local.properties is not available.
 * The actual non-blank check happens at runtime before any Gemini API call (Phase 3, D-17).
 */
class BuildConfigTest {

    @Test
    fun geminiApiKeyFieldExists() {
        // Verifies field exists (compile-time) and is non-null (runtime)
        // Will be an empty string in CI — that is correct behavior per D-17
        val key: String = BuildConfig.GEMINI_API_KEY
        assertNotNull(
            "BuildConfig.GEMINI_API_KEY must exist and be non-null (may be empty in CI)",
            key
        )
    }

    @Test
    fun geminiApiKeyIsStringType() {
        // The field type must be String, not null or any other type
        val key = BuildConfig.GEMINI_API_KEY
        assert(key is String) { "GEMINI_API_KEY must be a String, got: ${key::class.simpleName}" }
    }
}
