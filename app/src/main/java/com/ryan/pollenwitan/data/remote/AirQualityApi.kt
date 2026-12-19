package com.ryan.pollenwitan.data.remote

import com.ryan.pollenwitan.data.remote.dto.AirQualityResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*
import java.io.IOException

/**
 * Exception thrown when the Open-Meteo API returns a non-success HTTP status.
 */
class ApiException(
    val statusCode: Int,
    override val message: String
) : Exception("HTTP $statusCode: $message")

class AirQualityApi {

    private val client get() = httpClient

    suspend fun getAirQuality(
        latitude: Double,
        longitude: Double,
        forecastDays: Int = 1
    ): AirQualityResponse {
        return executeRequest(AIR_QUALITY_URL, AIR_QUALITY_HOURLY_PARAMS, latitude, longitude, forecastDays).body()
    }

    suspend fun getAirQualityRaw(
        latitude: Double,
        longitude: Double,
        forecastDays: Int = 1,
        pastDays: Int = 0
    ): String {
        return executeRequest(AIR_QUALITY_URL, AIR_QUALITY_HOURLY_PARAMS, latitude, longitude, forecastDays, pastDays).body()
    }

    suspend fun getDailyConditionsRaw(latitude: Double, longitude: Double): String {
        val response = executeRequest(
            WEATHER_URL, "$AIR_QUALITY_HOURLY_PARAMS,$WEATHER_HOURLY_PARAMS",
            latitude, longitude, forecastDays = 1, models = "best_match,cams_europe,cams_global"
        )
        return normalizeDailyConditions(response.body<String>())
    }

    private suspend fun executeRequest(
        url: String,
        hourlyParams: String,
        latitude: Double,
        longitude: Double,
        forecastDays: Int,
        pastDays: Int = 0,
        models: String? = null
    ): HttpResponse {
        return retryWithBackoff {
            client.get(url) {
                parameter("latitude", latitude)
                parameter("longitude", longitude)
                parameter("hourly", hourlyParams)
                if (models != null) parameter("models", models)
                parameter("timezone", java.time.ZoneId.systemDefault().id)
                parameter("forecast_days", forecastDays)
                if (pastDays > 0) parameter("past_days", pastDays)
            }
        }
    }

    private suspend fun retryWithBackoff(
        maxRetries: Int = 3,
        initialDelayMs: Long = 1000,
        block: suspend () -> HttpResponse
    ): HttpResponse {
        var currentDelay = initialDelayMs
        var lastException: Exception? = null

        repeat(maxRetries) { attempt ->
            try {
                val response = block()
                val status = response.status.value

                when {
                    status in 200..299 -> return response
                    status == 429 || status in 500..599 -> {
                        // Transient failures: rate-limit or server error — retry
                        lastException = ApiException(status, "Transient error (attempt ${attempt + 1}/$maxRetries)")
                    }
                    else -> {
                        // Client errors (4xx except 429) are not retryable
                        val body = runCatching { response.body<String>() }.getOrDefault("")
                        throw ApiException(status, body)
                    }
                }
            } catch (e: IOException) {
                // Network failures (timeout, DNS, connection reset) — retry
                lastException = e
            }

            if (attempt < maxRetries - 1) {
                delay(currentDelay)
                currentDelay *= 2
            }
        }

        // Final attempt — let exceptions propagate
        return try {
            val response = block()
            val status = response.status.value
            if (status in 200..299) {
                response
            } else {
                val body = runCatching { response.body<String>() }.getOrDefault("")
                throw ApiException(status, body)
            }
        } catch (e: IOException) {
            throw lastException ?: e
        }
    }

    companion object {
        private const val AIR_QUALITY_URL = "https://air-quality-api.open-meteo.com/v1/air-quality"
        private const val AIR_QUALITY_HOURLY_PARAMS = "birch_pollen,alder_pollen,grass_pollen,mugwort_pollen,ragweed_pollen,olive_pollen,pm2_5,pm10,european_aqi"

        private const val WEATHER_URL = "https://api.open-meteo.com/v1/forecast"
        private const val WEATHER_HOURLY_PARAMS = "wind_speed_10m,wind_direction_10m,precipitation_probability"

        // Multi-model responses suffix each series with its source. Store a single series
        // per field, preferring regional CAMS and filling gaps with the global model.
        internal fun normalizeDailyConditions(raw: String): String {
            val root = Json.parseToJsonElement(raw).jsonObject
            val hourly = root.getValue("hourly").jsonObject
            val times = hourly.getValue("time").jsonArray
            val merged = buildJsonObject {
                put("time", times)
                for (field in AIR_QUALITY_HOURLY_PARAMS.split(',')) {
                    val europe = hourly["${field}_cams_europe"] as? JsonArray
                    val global = hourly["${field}_cams_global"] as? JsonArray
                    put(field, JsonArray(times.indices.map { index ->
                        europe?.getOrNull(index)?.takeUnless { it is JsonNull }
                            ?: global?.getOrNull(index) ?: JsonNull
                    }))
                }
                for (field in WEATHER_HOURLY_PARAMS.split(',')) {
                    hourly["${field}_best_match"]?.let { put(field, it) }
                }
            }
            return buildJsonObject {
                put("latitude", root.getValue("latitude"))
                put("longitude", root.getValue("longitude"))
                put("hourly", merged)
            }.toString()
        }

        private const val CONNECT_TIMEOUT_MS = 15_000L
        private const val REQUEST_TIMEOUT_MS = 30_000L
        private const val SOCKET_TIMEOUT_MS = 15_000L

        private val httpClient by lazy {
            HttpClient(OkHttp) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = CONNECT_TIMEOUT_MS
                    requestTimeoutMillis = REQUEST_TIMEOUT_MS
                    socketTimeoutMillis = SOCKET_TIMEOUT_MS
                }
            }
        }
    }
}
