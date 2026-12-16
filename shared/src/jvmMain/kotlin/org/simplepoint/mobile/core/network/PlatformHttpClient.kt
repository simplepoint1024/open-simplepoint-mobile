package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createPlatformHttpClient(): HttpClient = HttpClient(CIO) {
    expectSuccess = false
    engine {
        requestTimeout = 30_000
    }
}

actual fun createPlatformStreamHttpClient(): HttpClient = HttpClient(CIO) {
    expectSuccess = false
    engine {
        requestTimeout = 0
    }
}
