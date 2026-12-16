package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createPlatformHttpClient(): HttpClient = HttpClient(Darwin) {
    expectSuccess = false
    engine {
        configureRequest {
            setAllowsCellularAccess(true)
            setTimeoutInterval(30.0)
        }
    }
}

actual fun createPlatformStreamHttpClient(): HttpClient = HttpClient(Darwin) {
    expectSuccess = false
    engine {
        configureRequest {
            setAllowsCellularAccess(true)
            setTimeoutInterval(1800.0)
        }
    }
}
