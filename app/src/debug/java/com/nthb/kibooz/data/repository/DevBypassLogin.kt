package com.nthb.kibooz.data.repository

import com.nthb.kibooz.data.session.Role
import com.nthb.kibooz.data.session.Session
import com.nthb.kibooz.data.session.SessionUser

/** Shortcut bypass pengujian manual untuk login cepat sebagai Guru atau Wali. Hanya ada di build debug. */
suspend fun AuthRepository.bypassLogin(role: Role): SessionUser {
    val user = if (role == Role.GURU) {
        SessionUser(
            id = "guru-bypass-1",
            email = "guru.tika@kibooz.com",
            fullName = "Tika Sartika, S.Pd",
            role = Role.GURU,
            avatarUrl = null
        )
    } else {
        SessionUser(
            id = "wali-bypass-1",
            email = "budi.santoso@kibooz.com",
            fullName = "Budi Santoso",
            role = Role.WALI,
            avatarUrl = null
        )
    }
    val session = Session(
        accessToken = "mock-bypass-token",
        refreshToken = "mock-bypass-refresh-token",
        user = user
    )
    persist(session)
    return user
}
