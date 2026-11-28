package com.nthb.kibooz.data.remote

import com.nthb.kibooz.data.repository.ForumRepository
import com.nthb.kibooz.util.ForumSubject
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class DevBypassInterceptorForumTest {

    @get:Rule
    val timeout: Timeout = Timeout(30, TimeUnit.SECONDS)

    private fun bypassClient(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(DevBypassInterceptor(object : TokenProvider {
            override fun accessToken(): String = "mock-bypass-token"
        }))
        .build()

    private fun mockBody(client: OkHttpClient, path: String): String =
        client.newCall(Request.Builder().url("https://kibooz.invalid/api/v1/$path").build()).execute().use {
            it.body?.string().orEmpty()
        }

    private fun createBypassRepository(): ForumRepository {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val client = bypassClient()
        val api = Retrofit.Builder()
            .baseUrl("https://kibooz.invalid/api/v1/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ForumApi::class.java)
        return ForumRepository(api, moshi)
    }

    @Test
    fun `mock forum applies subjectCode and generalOnly query filters consistently`() = runBlocking {
        val repo = createBypassRepository()
        val classId = "cls-1"
        val all = repo.threads(classId)
        assertTrue(all is ApiResult.Success)
        assertEquals(2, (all as ApiResult.Success).data.total)

        val seniCode = ForumSubject.SENI.code
        val seni = repo.threads(classId, subjectCode = seniCode)
        assertTrue(seni is ApiResult.Success)
        assertEquals(1, (seni as ApiResult.Success).data.total)
        assertEquals(seniCode, seni.data.threads.first().subjectCode)

        val logikaCode = ForumSubject.LOGIKA.code
        val logika = repo.threads(classId, subjectCode = logikaCode)
        assertTrue(logika is ApiResult.Success)
        assertEquals(0, (logika as ApiResult.Success).data.total)

        val general = repo.threads(classId, generalOnly = true)
        assertTrue(general is ApiResult.Success)
        assertEquals(1, (general as ApiResult.Success).data.total)
        assertNull(general.data.threads.first().subjectCode)

        val created = repo.createThread(classId, "Logika", "Belajar pola", subjectCode = logikaCode)
        assertTrue(created is ApiResult.Success)
        val logikaAfter = repo.threads(classId, subjectCode = logikaCode)
        assertEquals(1, (logikaAfter as ApiResult.Success).data.total)

        val otherClassLogika = repo.threads("cls-2", subjectCode = logikaCode)
        assertEquals(0, (otherClassLogika as ApiResult.Success).data.total)
    }

    @Test
    fun `mock wali history and move request routes are not taken by the child detail route`() {
        val client = bypassClient()
        val history = mockBody(client, "wali/children/child-1/history")
        assertTrue(history.contains("\"limit\": 30"))
        val moveRequests = mockBody(client, "wali/children/child-1/move-requests")
        assertTrue(moveRequests.contains("move-req-demo-1"))
    }

    @Test
    fun `mock mood batch route answers one log for each entry`() {
        val body = """{"classId":"c1","entries":[{"studentId":"s1"},{"studentId":"s2"}]}"""
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("https://kibooz.invalid/api/v1/guru/mood/log/batch").post(body).build()

        val answer = bypassClient().newCall(request).execute().use { it.body?.string().orEmpty() }

        assertTrue(answer.contains("mock-log-1"))
        assertTrue(answer.contains("mock-log-2"))
        assertTrue(answer.contains("s2"))
    }
}
