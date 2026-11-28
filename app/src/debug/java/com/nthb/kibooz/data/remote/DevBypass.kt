package com.nthb.kibooz.data.remote

import okhttp3.OkHttpClient

/** Pengait mode pengembang. Hanya build debug memasang interseptor tiruan, build rilis memakai pengait kosong di src/release. */
object DevBypass {
    fun addTo(builder: OkHttpClient.Builder, tokenProvider: TokenProvider): OkHttpClient.Builder =
        builder.addInterceptor(DevBypassInterceptor(tokenProvider))
}
