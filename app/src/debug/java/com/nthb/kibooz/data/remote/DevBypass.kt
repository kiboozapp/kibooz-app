package com.nthb.kibooz.data.remote

import okhttp3.Interceptor

/** Pengait mode pengembang. Hanya build debug membawa interseptor tiruan, build rilis memakai pengait kosong di src/release. */
object DevBypass {
    fun interceptor(tokenProvider: TokenProvider): Interceptor? = DevBypassInterceptor(tokenProvider)
}
