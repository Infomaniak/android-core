/*
 * Infomaniak Core - Android
 * Copyright (C) 2025 Infomaniak Network SA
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
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.infomaniak.core.network.api

import com.infomaniak.core.network.isNetworkException
import com.infomaniak.core.network.isSerializationException
import com.infomaniak.core.network.models.ApiError
import com.infomaniak.core.network.models.ApiResponse
import com.infomaniak.core.network.models.ApiResponseStatus
import com.infomaniak.core.network.models.ResponseHeaders
import com.infomaniak.core.network.models.exceptions.NetworkException
import com.infomaniak.core.network.models.exceptions.ServerErrorException
import com.infomaniak.core.network.networking.DefaultHttpClientProvider
import com.infomaniak.core.network.networking.HttpUtils
import com.infomaniak.core.network.networking.ManualAuthorizationRequired
import com.infomaniak.core.network.utils.ErrorCodeTranslated
import com.infomaniak.core.network.utils.await
import com.infomaniak.core.network.utils.bodyAsStringOrNull
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.serializerOrNull
import kotlin.reflect.typeOf
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.UnknownHostException

object ApiController {

    /** Contains config from `io.ktor.serialization.kotlinx.json.DefaultJson` */
    val json = Json {
        //region DefaultJson config
        encodeDefaults = true
        isLenient = true
        allowSpecialFloatingPointValues = true
        allowStructuredMapKeys = true
        prettyPrint = false
        useArrayPolymorphism = false
        //endregion

        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /**
     * Encoding-only config, left separate from [json] so response decoding behavior stays unchanged:
     * matches Gson's previous behavior of omitting null properties from request bodies.
     */
    @PublishedApi
    internal val requestBodyJson = Json(from = json) { explicitNulls = false }

    /**
     * Executes an API request to the given URL with the specified parameters.
     * Use [DefaultHttpClientProvider.okHttpClient] or an authenticated OkHttpClient supplied by the Auth module.
     */
    suspend inline fun <reified T> callApi(
        url: String,
        method: ApiMethod,
        okHttpClient: OkHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)? = null,
    ): T {
        return executeRequest(
            url,
            method,
            generateRequestBody(JsonNull),
            okHttpClient,
            buildErrorResult,
        )
    }

    suspend inline fun <reified T, reified B> callApi(
        url: String,
        method: ApiMethod,
        body: B?,
        okHttpClient: OkHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)? = null,
    ): T {
        val requestBody: RequestBody = generateRequestBody(body)
        return executeRequest(url, method, requestBody, okHttpClient, buildErrorResult)
    }

    @Deprecated(
        message = "This method is blocking. As much as possible, use the suspended version: `callApi()`.",
        replaceWith = ReplaceWith("callApi")
    )
    inline fun <reified T> callApiBlocking(
        url: String,
        method: ApiMethod,
        okHttpClient: OkHttpClient = DefaultHttpClientProvider.okHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)? = null,
    ): T {
        return executeRequestBlocking(
            url,
            method,
            generateRequestBody(JsonNull),
            okHttpClient,
            buildErrorResult,
        )
    }

    @Deprecated(
        message = "This method is blocking. As much as possible, use the suspended version: `callApi()`.",
        replaceWith = ReplaceWith("callApi")
    )
    inline fun <reified T, reified B> callApiBlocking(
        url: String,
        method: ApiMethod,
        body: B?,
        okHttpClient: OkHttpClient = DefaultHttpClientProvider.okHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)? = null,
    ): T {
        val requestBody: RequestBody = generateRequestBody(body)
        return executeRequestBlocking(url, method, requestBody, okHttpClient, buildErrorResult)
    }

    inline fun <reified T> generateRequestBody(body: T?): RequestBody {
        val jsonMediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val toJson = when (body) {
            is JsonElement -> body.toString()
            is String -> body
            null -> "null"
            // Dynamic bodies whose static type has no serializer (e.g. heterogeneous maps previously serialized
            // by Gson) fall back to a Gson-compatible conversion, while typed bodies keep their real serializer.
            else -> {
                val serializer = serializerOrNull(typeOf<T>())
                if (serializer != null) requestBodyJson.encodeToString(serializer, body)
                else body.toRequestBodyJsonElement().toString()
            }
        }
        return toJson.toRequestBody(jsonMediaType)
    }

    /**
     * Converts dynamic request bodies, which Gson used to serialize by reflection, into [JsonElement]s.
     * Follows Gson's defaults: null map values are omitted, and null collection elements are kept as nulls.
     */
    @PublishedApi
    internal fun Any?.toRequestBodyJsonElement(): JsonElement = when (this) {
        null -> JsonNull
        is JsonElement -> this
        is String -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        is Char -> JsonPrimitive(toString())
        is Number -> JsonPrimitive(this)
        is Map<*, *> -> buildJsonObject {
            forEach { (key, value) -> if (value != null) put(key.toString(), value.toRequestBodyJsonElement()) }
        }
        is Iterable<*> -> buildJsonArray { forEach { add(it.toRequestBodyJsonElement()) } }
        is Array<*> -> buildJsonArray { forEach { add(it.toRequestBodyJsonElement()) } }
        else -> throw IllegalArgumentException(
            "Unsupported request body of type ${this.javaClass.name}: " +
                "use an @Serializable model, a String, a JsonElement, or collections of those."
        )
    }

    class RefreshTokenException : Exception()

    /**
     * `executeRequest()` & `executeRequestBlocking()` are mostly duplicated.
     * If one is modified, the other should too.
     */
    suspend inline fun <reified T> executeRequest(
        url: String,
        method: ApiMethod,
        requestBody: RequestBody,
        okHttpClient: OkHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)?,
    ): T {
        var bodyResponse = ""
        try {
            val request = createRequest(url, method, requestBody)

            okHttpClient.newCall(request).await().use { response ->
                bodyResponse = response.bodyAsStringOrNull() ?: ""
                return when {
                    response.code >= 500 -> {
                        if (response.code != 503) {
                            Sentry.captureMessage("An API error ${response.code} occurred", SentryLevel.ERROR) { scope ->
                                scope.setExtra("bodyResponse", bodyResponse)
                            }
                        }
                        createErrorResponse(
                            InternalTranslatedErrorCode.UnknownError,
                            InternalErrorPayload(ServerErrorException(bodyResponse), bodyResponse),
                            buildErrorResult = buildErrorResult,
                        )
                    }
                    bodyResponse.isBlank() -> createInternetErrorResponse(buildErrorResult = buildErrorResult)
                    else -> createApiResponse<T>(bodyResponse, headers = response.headers)
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (refreshTokenException: RefreshTokenException) {
            refreshTokenException.printStackTrace()
            return createErrorResponse(InternalTranslatedErrorCode.UnknownError, buildErrorResult = buildErrorResult)
        } catch (exception: Exception) {
            exception.printStackTrace()

            return if (exception.isNetworkException()) {
                createInternetErrorResponse(noNetwork = exception is UnknownHostException, buildErrorResult = buildErrorResult)
            } else {

                if (exception.isSerializationException()) {
                    Sentry.captureMessage("Error while decoding API Response", SentryLevel.ERROR) { scope ->
                        scope.setExtra("bodyResponse", bodyResponse)
                    }
                }

                createErrorResponse(
                    internalErrorCode = InternalTranslatedErrorCode.UnknownError,
                    payload = InternalErrorPayload(exception, bodyResponse),
                    buildErrorResult = buildErrorResult,
                )
            }
        }
    }

    /**
     * `executeRequest()` & `executeRequestBlocking()` are mostly duplicated.
     * If one is modified, the other should too.
     */
    @Deprecated(
        message = "This method is blocking. As much as possible, use the suspended version: `executeRequest()`.",
        replaceWith = ReplaceWith("executeRequest")
    )
    inline fun <reified T> executeRequestBlocking(
        url: String,
        method: ApiMethod,
        requestBody: RequestBody,
        okHttpClient: OkHttpClient,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)?,
    ): T {
        var bodyResponse = ""
        try {
            val request = createRequest(url, method, requestBody)

            okHttpClient.newCall(request).execute().use { response ->
                bodyResponse = response.body.string()
                return when {
                    response.code >= 500 -> {
                        if (response.code != 503) {
                            Sentry.captureMessage("An API error ${response.code} occurred", SentryLevel.ERROR) { scope ->
                                scope.setExtra("bodyResponse", bodyResponse)
                            }
                        }
                        createErrorResponse(
                            InternalTranslatedErrorCode.UnknownError,
                            InternalErrorPayload(ServerErrorException(bodyResponse), bodyResponse),
                            buildErrorResult = buildErrorResult,
                        )
                    }
                    bodyResponse.isBlank() -> createInternetErrorResponse(buildErrorResult = buildErrorResult)
                    else -> createApiResponse<T>(bodyResponse, response.headers)
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (refreshTokenException: RefreshTokenException) {
            refreshTokenException.printStackTrace()
            return createErrorResponse(InternalTranslatedErrorCode.UnknownError, buildErrorResult = buildErrorResult)
        } catch (exception: Exception) {
            exception.printStackTrace()

            return if (exception.isNetworkException()) {
                createInternetErrorResponse(noNetwork = exception is UnknownHostException, buildErrorResult = buildErrorResult)
            } else {

                if (exception.isSerializationException()) {
                    Sentry.captureMessage("Error while decoding API Response", SentryLevel.ERROR) { scope ->
                        scope.setExtra("bodyResponse", bodyResponse)
                    }
                }

                createErrorResponse(
                    InternalTranslatedErrorCode.UnknownError,
                    InternalErrorPayload(exception, bodyResponse),
                    buildErrorResult = buildErrorResult,
                )
            }
        }
    }

    @OptIn(ManualAuthorizationRequired::class)
    fun createRequest(
        url: String,
        method: ApiMethod,
        requestBody: RequestBody
    ): Request = Request.Builder()
        .url(url)
        .headers(HttpUtils.getHeaders())
        .apply {
            when (method) {
                ApiMethod.GET -> get()
                ApiMethod.POST -> post(requestBody)
                ApiMethod.DELETE -> delete(requestBody)
                ApiMethod.PUT -> put(requestBody)
                ApiMethod.PATCH -> patch(requestBody)
            }
        }
        .build()

    inline fun <reified T> createApiResponse(bodyResponse: String, headers: Headers): T {
        val apiResponse = json.decodeFromString<T>(bodyResponse)

        if (apiResponse is ApiResponse<*> && apiResponse.result == ApiResponseStatus.ERROR) {
            @Suppress("DEPRECATION")
            apiResponse.translatedError = InternalTranslatedErrorCode.UnknownError.translateRes
        }
        if (apiResponse is ApiResponse<*>) apiResponse.headers = ResponseHeaders(headers)

        return apiResponse
    }

    inline fun <reified T> createInternetErrorResponse(
        noNetwork: Boolean = false,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)?,
    ): T = createErrorResponse<T>(
        if (noNetwork) InternalTranslatedErrorCode.NoConnection else InternalTranslatedErrorCode.ConnectionError,
        InternalErrorPayload(NetworkException()),
        buildErrorResult = buildErrorResult,
    )

    inline fun <reified T> createErrorResponse(
        internalErrorCode: InternalTranslatedErrorCode,
        payload: InternalErrorPayload? = null,
        noinline buildErrorResult: ((apiError: ApiError?, translatedErrorRes: Int) -> T)?,
    ): T {
        val apiError = createDetailedApiError(internalErrorCode, payload)
        val translatedError = internalErrorCode.translateRes

        return buildErrorResult?.invoke(apiError, translatedError)
            ?: ApiResponse<Any>(result = ApiResponseStatus.ERROR, error = apiError, translatedError = translatedError) as T
    }

    enum class ApiMethod {
        GET, PUT, POST, DELETE, PATCH
    }

    data class InternalErrorPayload(
        val exception: Exception? = null,
        val bodyResponse: String? = null,
    )

    fun ErrorCodeTranslated.toApiError(): ApiError = createDetailedApiError(this, null)

    fun createDetailedApiError(errorCode: ErrorCodeTranslated, payload: InternalErrorPayload? = null): ApiError {
        return ApiError(
            code = errorCode.code,
            // Malformed or non-object bodies (e.g. HTML gateway errors) are kept as a raw payload for diagnostics.
            contextJson = payload?.bodyResponse?.let { body ->
                runCatching {
                    json.parseToJsonElement(body).jsonObject
                }.getOrElse {
                    buildJsonObject { put("bodyResponse", body) }
                }
            },
            exception = payload?.exception
        )
    }
}
