package com.nthb.kibooz.data.repository

import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.data.session.SessionUser

/** Build rilis tidak punya login bypass. Layar masuk hanya memanggilnya saat BuildConfig.DEBUG. */
@Suppress("UnusedReceiverParameter", "UNUSED_PARAMETER")
suspend fun AuthRepository.bypassLogin(role: Role): SessionUser =
    throw UnsupportedOperationException("Login bypass hanya ada di build debug")
