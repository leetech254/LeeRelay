package com.leetec.relay.dtos

data class NativeLoginInput(
    val email: String,
    val password: String,
    val deviceName: String? = null,
)

data class NativeLoginUser(
    val _id: String? = null,
    val email: String? = null,
    val name: String? = null,
)

data class NativeLoginData(
    val apiKey: String,
    val user: NativeLoginUser? = null,
)

data class NativeLoginResponse(
    val data: NativeLoginData? = null,
)
