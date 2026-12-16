package org.simplepoint.mobile.core.network

import io.ktor.client.HttpClient

/** Creates the platform-native Ktor HTTP engine (OkHttp on Android, Darwin on iOS, CIO on JVM). */
expect fun createPlatformHttpClient(): HttpClient

/** Creates a long-lived HTTP client without total request/read timeouts for SSE streams. */
expect fun createPlatformStreamHttpClient(): HttpClient
