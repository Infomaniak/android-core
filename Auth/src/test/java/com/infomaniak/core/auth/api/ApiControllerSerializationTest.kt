/*
 * Infomaniak Core - Android
 * Copyright (C) 2026 Infomaniak Network SA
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
package com.infomaniak.core.auth.api

import com.infomaniak.core.login.ApiToken
import com.infomaniak.core.network.api.ApiController
import com.infomaniak.core.network.api.InternalTranslatedErrorCode
import com.infomaniak.core.network.models.ApiResponse
import io.kotest.matchers.shouldBe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.Headers
import okio.Buffer
import org.junit.Test

class ApiControllerSerializationTest {
    @Test
    fun requestBody_usesKotlinxSerializedNames() {
        val token = ApiToken("access-token", "refresh-token", "Bearer", userId = 42)
        val buffer = Buffer()

        ApiController.generateRequestBody(token).writeTo(buffer)

        val requestJson = Json.parseToJsonElement(buffer.readUtf8()).jsonObject
        requestJson["access_token"] shouldBe JsonPrimitive("access-token")
        requestJson["refresh_token"] shouldBe JsonPrimitive("refresh-token")
        requestJson.containsKey("expiresAt") shouldBe false
    }

    @Test
    fun requestBody_omitsNullProperties() {
        val buffer = Buffer()

        ApiController.generateRequestBody(PatchBody(keep = "kept")).writeTo(buffer)

        val requestJson = Json.parseToJsonElement(buffer.readUtf8()).jsonObject
        requestJson["keep"] shouldBe JsonPrimitive("kept")
        requestJson.containsKey("cleared") shouldBe false
    }

    @Test
    fun requestBody_serializesHeterogeneousMapLikeGson() {
        val body: Map<String, Any?> = mapOf(
            "action" to "add",
            "file_ids" to listOf(1, 2),
            "parent_id" to 3,
            "cleared" to null,
        )
        val buffer = Buffer()

        ApiController.generateRequestBody(body).writeTo(buffer)

        val requestJson = Json.parseToJsonElement(buffer.readUtf8()).jsonObject
        requestJson["action"] shouldBe JsonPrimitive("add")
        requestJson["file_ids"] shouldBe JsonArray(listOf(JsonPrimitive(1), JsonPrimitive(2)))
        requestJson["parent_id"] shouldBe JsonPrimitive(3)
        requestJson.containsKey("cleared") shouldBe false
    }

    @Test
    fun requestBody_keepsNullElementsInDynamicLists() {
        val buffer = Buffer()

        ApiController.generateRequestBody(listOf<Any?>("a", null, 1)).writeTo(buffer)

        Json.parseToJsonElement(buffer.readUtf8()) shouldBe
            JsonArray(listOf(JsonPrimitive("a"), JsonNull, JsonPrimitive(1)))
    }

    @Test
    fun requestBody_serializesDynamicArrays() {
        val buffer = Buffer()

        ApiController.generateRequestBody(arrayOf("x", "y")).writeTo(buffer)

        Json.parseToJsonElement(buffer.readUtf8()) shouldBe JsonArray(listOf(JsonPrimitive("x"), JsonPrimitive("y")))
    }

    @Test
    fun requestBody_stillUsesSerializersForTypedMaps() {
        val buffer = Buffer()

        ApiController.generateRequestBody(mapOf("body" to PatchBody(keep = "kept"))).writeTo(buffer)

        Json.parseToJsonElement(buffer.readUtf8()) shouldBe buildJsonObject {
            put("body", buildJsonObject { put("keep", "kept") })
        }
    }

    @Test
    fun apiError_parsesObjectBodyIntoContext() {
        val error = ApiController.createDetailedApiError(
            InternalTranslatedErrorCode.UnknownError,
            ApiController.InternalErrorPayload(bodyResponse = """{"message":"boom"}"""),
        )

        error.contextJson?.get("message") shouldBe JsonPrimitive("boom")
    }

    @Test
    fun apiError_keepsRawBodyWhenResponseIsNotAJsonObject() {
        val rawBody = "<html>Gateway error</html>"
        val error = ApiController.createDetailedApiError(
            InternalTranslatedErrorCode.UnknownError,
            ApiController.InternalErrorPayload(bodyResponse = rawBody),
        )

        error.contextJson?.get("bodyResponse") shouldBe JsonPrimitive(rawBody)
    }

    @Test
    fun apiResponse_decodesWithKotlinxSerialization() {
        val response = ApiController.createApiResponse<ApiResponse<ApiToken>>(
            bodyResponse = """{"result":"success","data":{"access_token":"access-token","token_type":"Bearer","user_id":42}}""",
            headers = Headers.headersOf()
        )

        response.data shouldBe ApiToken("access-token", tokenType = "Bearer", userId = 42)
    }

    @Serializable
    private data class PatchBody(val keep: String, val cleared: String? = null)
}
