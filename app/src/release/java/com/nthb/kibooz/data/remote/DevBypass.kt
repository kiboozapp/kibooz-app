package com.nthb.kibooz.data.remote

import okhttp3.Interceptor

/** Build rilis tidak membawa interseptor tiruan pengembang, jadi tidak ada yang dipasang. */
object DevBypass {
    @Suppress("UNUSED_PARAMETER")
    fun interceptor(tokenProvider: TokenProvider): Interceptor? = null
}
