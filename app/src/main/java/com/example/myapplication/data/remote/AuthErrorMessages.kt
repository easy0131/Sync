package com.example.myapplication.data.remote

import retrofit2.HttpException

internal fun authRateLimitMessage(error: Throwable): String? {
    if (error !is HttpException || error.code() != 429) return null
    val seconds = error.response()?.headers()?.get("Retry-After")?.toLongOrNull()?.takeIf { it > 0 }?.coerceAtMost(3_600)
    val wait = when {
        seconds == null -> "잠시 후"
        seconds < 60 -> "${seconds}초 후"
        else -> "${(seconds + 59) / 60}분 후"
    }
    return "요청이 너무 많아요. $wait 다시 시도해 주세요."
}
