/*
 * This file is part of HKBusETA.
 *
 * Copyright (C) 2026. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.loohp.hkbuseta.common.shared

import com.loohp.hkbuseta.common.objects.Operator
import com.loohp.hkbuseta.common.objects.Route
import com.loohp.hkbuseta.common.objects.RouteFareDocument
import com.loohp.hkbuseta.common.objects.RouteFareKey
import com.loohp.hkbuseta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.hkbuseta.common.utils.applyPlatformHeaders
import com.loohp.hkbuseta.common.utils.httpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

sealed interface RouteFareResult {

    data class Available(
        val document: RouteFareDocument,
        val isCachedFallback: Boolean = false,
    ) : RouteFareResult

    data object Unsupported : RouteFareResult

    data object NotFound : RouteFareResult

    data object Unavailable : RouteFareResult
}

class RouteFareRepository internal constructor(
    private val request: suspend (RouteFareKey) -> String? = ::fetchRouteFare,
    private val cacheLifetime: Duration = 30.minutes,
) {

    companion object {
        val shared: RouteFareRepository = RouteFareRepository()

        private const val CACHE_SIZE = 64
    }

    private data class CachedFare(val document: RouteFareDocument, val fetchedAt: TimeSource.Monotonic.ValueTimeMark)

    // A fare request can finish and populate the cache after its original caller leaves the screen.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private val cache = LinkedHashMap<RouteFareKey, CachedFare>()
    private val inFlight = mutableMapOf<RouteFareKey, Deferred<RouteFareResult>>()

    suspend fun load(route: Route, operator: Operator): RouteFareResult =
        RouteFareKey.from(route, operator)?.let { load(it) } ?: RouteFareResult.Unsupported

    suspend fun load(key: RouteFareKey): RouteFareResult {
        val pending = lock.withLock {
            val cached = cache[key]
            if (cached != null && cached.fetchedAt.elapsedNow() < cacheLifetime) {
                return RouteFareResult.Available(cached.document)
            }
            inFlight.getOrPut(key) { scope.async { refresh(key, cached) } }
        }
        return pending.await()
    }

    private suspend fun refresh(key: RouteFareKey, cached: CachedFare?): RouteFareResult {
        try {
            val body = request(key)
            if (body == null) {
                lock.withLock { cache.remove(key) }
                return RouteFareResult.NotFound
            }
            val document = JsonIgnoreUnknownKeys.decodeFromString<RouteFareDocument>(body)
            check(document.schemaVersion == 1) { "Unsupported route fare schema" }
            check(document.route.operator == key.operator.path && document.route.id == key.id) {
                "Fare document does not match the requested route"
            }
            lock.withLock {
                cache.remove(key)
                cache[key] = CachedFare(document, TimeSource.Monotonic.markNow())
                if (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
            }
            return RouteFareResult.Available(document)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return cached?.let { RouteFareResult.Available(it.document, isCachedFallback = true) }
                ?: RouteFareResult.Unavailable
        } finally {
            lock.withLock { inFlight.remove(key) }
        }
    }
}

private suspend fun fetchRouteFare(key: RouteFareKey): String? {
    val response = httpClient.get(key.url) {
        headers { applyPlatformHeaders() }
        timeout {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 5_000
        }
    }
    return when (response.status) {
        HttpStatusCode.OK -> response.bodyAsText()
        HttpStatusCode.NotFound -> null
        else -> error("Fare data returned HTTP ${response.status.value}")
    }
}
