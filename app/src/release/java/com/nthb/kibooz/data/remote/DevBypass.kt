package com.nthb.kibooz.data.remote

import okhttp3.OkHttpClient

/** Build rilis tidak membawa interseptor tiruan pengembang, jadi klien dikembalikan apa adanya. */
object DevBypass {
    @Suppress("UNUSED_PARAMETER")
    fun addTo(builder: OkHttpClient.Builder, tokenProvider: TokenProvider): OkHttpClient.Builder = builder
}
