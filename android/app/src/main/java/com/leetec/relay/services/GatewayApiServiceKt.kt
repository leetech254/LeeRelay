package com.leetec.relay.services

import com.leetec.relay.dtos.DeviceLinkInputDTO
import com.leetec.relay.dtos.GatewayStatsResponse
import com.leetec.relay.dtos.MessagesResponse
import com.leetec.relay.dtos.NativeLoginInput
import com.leetec.relay.dtos.NativeLoginResponse
import com.leetec.relay.dtos.RegisterDeviceInputDTO
import com.leetec.relay.dtos.RegisterDeviceResponseDTO
import com.leetec.relay.dtos.SendSmsRequest
import com.leetec.relay.dtos.SubscriptionResponse
import com.leetec.relay.dtos.UserProfileWrapper
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface GatewayApiServiceKt {

    @POST("auth/native-login")
    suspend fun nativeLogin(
        @Body body: NativeLoginInput
    ): Response<NativeLoginResponse>

    @GET("auth/who-am-i")
    suspend fun whoAmI(
        @Header("x-api-key") apiKey: String
    ): Response<UserProfileWrapper>

    @GET("gateway/stats")
    suspend fun getStats(
        @Header("x-api-key") apiKey: String
    ): Response<GatewayStatsResponse>

    @POST("gateway/devices")
    suspend fun registerDevice(
        @Header("x-api-key") apiKey: String,
        @Body body: RegisterDeviceInputDTO
    ): Response<RegisterDeviceResponseDTO>

    @GET("billing/current-subscription")
    suspend fun getCurrentSubscription(
        @Header("x-api-key") apiKey: String
    ): Response<SubscriptionResponse>

    @PATCH("gateway/devices/{deviceId}")
    suspend fun updateDevice(
        @Path("deviceId") deviceId: String,
        @Header("x-api-key") apiKey: String,
        @Body body: RegisterDeviceInputDTO
    ): Response<RegisterDeviceResponseDTO>

    @GET("gateway/devices/{deviceId}/messages")
    suspend fun getMessages(
        @Path("deviceId") deviceId: String,
        @Header("x-api-key") apiKey: String,
        @Query("page") page: Int,
        @Query("limit") limit: Int,
        @Query("type") type: String
    ): Response<MessagesResponse>

    // Sign-in answers are read as text, so one unexpected field cannot fail the whole answer
    @POST("auth/device-links")
    suspend fun createDeviceLink(
        @Body body: DeviceLinkInputDTO
    ): Response<ResponseBody>

    @POST("auth/device-links/poll")
    suspend fun pollDeviceLink(
        @Body body: Map<String, String>
    ): Response<ResponseBody>

    @POST("gateway/devices/{deviceId}/disconnect")
    suspend fun disconnectDevice(
        @Path("deviceId") deviceId: String,
        @Header("x-api-key") apiKey: String
    ): Response<ResponseBody>

    @POST("gateway/devices/{deviceId}/send-sms")
    suspend fun sendSms(
        @Path("deviceId") deviceId: String,
        @Header("x-api-key") apiKey: String,
        @Body body: SendSmsRequest
    ): Response<Any>
}
