package com.fishbowl.app.core

/**
 * Immutable application-wide runtime and deployment configuration.
 */
data class RuntimeConfig(
    val appVersionName: String = "1.0.0-beta.1",
    val appVersionCode: Int = 1000001,
    val isArm64Supported: Boolean = true,
    val defaultJellyfinPort: Int = 8096,
    val maxConcurrentServiceStarts: Int = 3,
    val healthCheckTimeoutMs: Int = 3000
)
