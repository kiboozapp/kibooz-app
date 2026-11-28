package com.nthb.kibooz.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer

/**
 * Interseptor khusus mode pengembang/bypass (token berawalan "mock-").
 * Mencegah pengiriman token mock ke server live produksi yang pasti ditolak 401 (AUTH_TOKEN_INVALID),
 * dan langsung mengembalikan payload tiruan sukses agar eksplorasi antarmuka pengujian berjalan lancar.
 */
class DevBypassInterceptor(
    private val tokenProvider: TokenProvider
) : Interceptor {

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private data class MockStudent(
        val id: String,
        val fullName: String,
        var nisn: String,
        var nisnVerified: Boolean,
        var nisnNeedsUpdate: Boolean,
        val currentPoints: Int,
        val classRank: Int,
        val todayMood: String
    )

    private data class MockForumThread(
        val id: String,
        val classId: String?,
        val title: String,
        val body: String,
        val subjectCode: String?,
        val authorId: String,
        val authorName: String,
        val authorRole: String,
        val replyCount: Int,
        val createdAt: String
    )

    private val mockStudents = mutableListOf(
        MockStudent("std-demo-1", "Adit Pratama", "0012345671", nisnVerified = true, nisnNeedsUpdate = false, currentPoints = 120, classRank = 1, todayMood = "SENANG"),
        MockStudent("std-demo-2", "Bella Saphira", "0012345672", nisnVerified = false, nisnNeedsUpdate = false, currentPoints = 110, classRank = 2, todayMood = "SENANG"),
        MockStudent("std-demo-3", "Cahya Putra", "0012345673", nisnVerified = false, nisnNeedsUpdate = false, currentPoints = 95, classRank = 3, todayMood = "BINGUNG"),
        MockStudent("std-demo-4", "Dimas Anggara", "0012345672", nisnVerified = false, nisnNeedsUpdate = false, currentPoints = 80, classRank = 4, todayMood = "SEDIH")
    )

    private val mockForumThreads = mutableListOf(
        MockForumThread(
            id = "th-1",
            classId = null,
            title = "Diskusi Tugas Seni Budaya Pekan Ini",
            body = "Selamat pagi bapak ibu, mohon bimbingan untuk proyek kolase anorganik di rumah ya.",
            subjectCode = "SENI-A1",
            authorId = "guru-bypass-1",
            authorName = "Tika Sartika, S.Pd",
            authorRole = "GURU",
            replyCount = 3,
            createdAt = "2026-11-24T08:30:00Z"
        ),
        MockForumThread(
            id = "th-2",
            classId = null,
            title = "Konfirmasi Jadwal Kelas",
            body = "Apakah jadwal pertemuan besok tetap pukul 08.00 WIB?",
            subjectCode = null,
            authorId = "wali-bypass-1",
            authorName = "Budi Santoso",
            authorRole = "WALI",
            replyCount = 1,
            createdAt = "2026-11-24T09:15:00Z"
        )
    )

    private var mockGuruName = "Tika Sartika, S.Pd"
    private var mockGuruPhone = MOCK_PHONE
    private var mockGuruAddress = "Jl. Melati No. 14, Lowokwaru, Kota Malang"

    private var mockWaliName = "Budi Santoso"
    private var mockWaliPhone = MOCK_PHONE
    private var mockWaliWhatsapp = MOCK_PHONE
    private var mockWaliAddress = "Jl. Pendidikan No. 12, Malang"

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val token = tokenProvider.accessToken()

        // Hanya aktif jika sesi menggunakan token mock/bypass pengembang
        if (token?.startsWith("mock-") != true) {
            return chain.proceed(request)
        }

        val path = request.url.encodedPath
        val bodyMap = readBodyMap(request)
        val subjectCode = request.url.queryParameter("subjectCode")?.trim()?.takeIf { it.isNotEmpty() }
        val generalOnly = request.url.queryParameter("generalOnly").equals("true", ignoreCase = true)
        val json = mockResponseFor(path, request.method, bodyMap, subjectCode, generalOnly)
            ?: return chain.proceed(request)

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun readBodyMap(request: Request): Map<String, Any?> {
        val body = request.body ?: return emptyMap()
        return runCatching {
            val buffer = Buffer()
            body.writeTo(buffer)
            mapAdapter.fromJson(buffer.readUtf8()).orEmpty()
        }.getOrDefault(emptyMap())
    }

    private fun nonEmptyBodyField(body: Map<String, Any?>, key: String): String? =
        (body[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }

    private fun trimmedBodyField(body: Map<String, Any?>, key: String): String? =
        (body[key] as? String)?.trim()

    private fun mockResponseFor(
        path: String,
        method: String,
        body: Map<String, Any?>,
        subjectCode: String? = null,
        generalOnly: Boolean = false
    ): String? =
        handleMockProfileAndDashboard(path, method, body)
            ?: handleMockClassAndStudents(path, method)
            ?: handleMockClassroomContent(path, method, body, subjectCode, generalOnly)
            ?: handleMockTrashAndGuidance(path)
            ?: handleMockActivityAndNotifications(path, method, body)

    private fun handleMockProfileAndDashboard(
        path: String,
        method: String,
        body: Map<String, Any?>
    ): String? = when {
        path.endsWith(PATH_GURU_PROFILE) && method == METHOD_GET -> mockGuruProfileJson()
        path.endsWith("/guru/profile/detail") || (path.endsWith(PATH_GURU_PROFILE) && method == METHOD_PUT) ->
            mockGuruProfileDetailJson(method, body)
        path.endsWith("/wali/profile") && method == METHOD_PATCH -> mockWaliProfilePatchJson(body)
        path.endsWith("/guru/dashboard") -> mockGuruDashboardJson()
        path.endsWith("/wali/dashboard") -> mockWaliDashboardJson()
        path.endsWith("/guru/mood/analytics") -> mockMoodAnalyticsJson()
        else -> null
    }

    private fun handleMockClassAndStudents(path: String, method: String): String? = when {
        path.endsWith("/guru/classes") || (path.endsWith("/classes") && !path.contains(SEGMENT_STUDENTS)) ->
            mockClassesListJson()
        path.endsWith("/nisn-verification") -> handleMockNisnVerification(path, method)
        path.contains("/guru/classes/") && path.contains("/$SEGMENT_STUDENTS/") && method == METHOD_DELETE ->
            handleMockRemoveStudent(path)
        path.contains("/$SEGMENT_STUDENTS") -> mockStudentsListJson()
        path.endsWith("/wali/children") -> mockWaliChildrenJson()
        path.contains("/wali/child") && !isWaliChildSubRoute(path) -> mockWaliChildDetailJson()
        else -> null
    }

    // Riwayat dan permintaan pindah juga berada di bawah wali/children, dan dijawab oleh penangannya sendiri
    private fun isWaliChildSubRoute(path: String): Boolean =
        path.contains("/history") || path.contains("/move-requests")

    private fun handleMockClassroomContent(
        path: String,
        method: String,
        body: Map<String, Any?>,
        subjectCode: String?,
        generalOnly: Boolean
    ): String? = when {
        path.endsWith("/forum") || path.contains("/threads") ->
            handleMockForum(path, method, body, subjectCode, generalOnly)
        path.contains("/move-requests") -> mockMoveRequestJson()
        path.contains("/leaderboard") -> mockLeaderboardJson()
        path.contains("/videos") -> handleMockVideos(method)
        path.contains("/modules") -> handleMockModules(method)
        else -> null
    }

    private fun handleMockTrashAndGuidance(path: String): String? = when {
        path.endsWith("/trash/stats") -> mockTrashStatsJson()
        path.contains("/trash/scan-claim") -> mockTrashClaimJson()
        path.contains("/wali/guidance/apply") -> """{"success": true, "message": "Panduan berhasil diterapkan"}"""
        else -> null
    }

    private fun handleMockActivityAndNotifications(path: String, method: String, body: Map<String, Any?>): String? = when {
        path.endsWith("/guru/mood/log/batch") -> mockMoodBatchJson(body)
        path.endsWith("/guru/history") -> mockGuruHistoryJson()
        path.contains("/history") -> mockWaliHistoryJson()
        path.contains("/mood/scan") -> """{"success": true, "message": "Hasil scan berhasil disimpan"}"""
        path.contains("/notifications") -> handleMockNotifications(path, method)
        else -> null
    }

    /** Satu catatan tiruan untuk tiap entri yang dikirim, supaya simpan hasil scan selesai tanpa server. */
    private fun mockMoodBatchJson(body: Map<String, Any?>): String {
        val entries = (body["entries"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
        val logs = entries.mapIndexed { index, entry ->
            """{"logId": "mock-log-${index + 1}", "studentId": ${jsonString(entry["studentId"].toString())}, "recordedAt": "2026-11-28T08:00:00Z"}"""
        }.joinToString(",")
        return """{"success": true, "message": "Mood tersimpan", "data": {"logs": [$logs]}}"""
    }

    private fun mockGuruProfileJson(): String = """
        {
            "success": true,
            "data": {
                "id": "guru-bypass-1",
                "fullName": ${jsonString(mockGuruName)},
                "nip": "198705122010012003",
                "schoolName": "SD Negeri Percobaan",
                "avatarUrl": null
            }
        }
    """.trimIndent()

    private fun mockGuruProfileDetailJson(method: String, body: Map<String, Any?>): String {
        if (method == METHOD_PUT) {
            nonEmptyBodyField(body, KEY_FULL_NAME)?.let { mockGuruName = it }
            trimmedBodyField(body, KEY_PHONE)?.let { mockGuruPhone = it }
            trimmedBodyField(body, KEY_ADDRESS)?.let { mockGuruAddress = it }
        }
        return """
            {
                "success": true,
                "data": {
                    "id": "guru-bypass-1",
                    "fullName": ${jsonString(mockGuruName)},
                    "nip": "198705122010012003",
                    "schoolName": "SD Negeri Percobaan",
                    "avatarUrl": null,
                    "email": "tika.sartika@kibooz.com",
                    "phoneNumber": ${jsonString(mockGuruPhone)},
                    "address": ${jsonString(mockGuruAddress)},
                    "joinedAt": "2024-07-15T00:00:00Z"
                }
            }
        """.trimIndent()
    }

    private fun mockWaliProfilePatchJson(body: Map<String, Any?>): String {
        nonEmptyBodyField(body, KEY_FULL_NAME)?.let { mockWaliName = it }
        trimmedBodyField(body, KEY_PHONE)?.let { mockWaliPhone = it }
        trimmedBodyField(body, "whatsappNumber")?.let { mockWaliWhatsapp = it }
        trimmedBodyField(body, KEY_ADDRESS)?.let { mockWaliAddress = it }
        return """
            {
                "success": true,
                "data": {
                    "fullName": ${jsonString(mockWaliName)},
                    "email": "budi.santoso@kibooz.com",
                    "phoneNumber": ${jsonString(mockWaliPhone)},
                    "whatsappNumber": ${jsonString(mockWaliWhatsapp)},
                    "address": ${jsonString(mockWaliAddress)}
                }
            }
        """.trimIndent()
    }

    private fun mockGuruDashboardJson(): String = """
        {
            "success": true,
            "data": {
                "teacher": {
                    "fullName": "Tika Sartika, S.Pd",
                    "nip": "198705122010012003",
                    "avatarUrl": null
                },
                "classOverview": {
                    "classId": "class-demo-1",
                    "className": "Kelas 4A (Seni & Kreativitas)",
                    "joinCode": "SENI-A1",
                    "joinOpen": true,
                    "totalStudents": 24,
                    "presentStudents": 24,
                    "dominantMood": "SENANG"
                },
                "dailyMoodDistribution": {
                    "senang": 18,
                    "sedih": 2,
                    "marah": 0,
                    "bingung": 4
                }
            }
        }
    """.trimIndent()

    private fun mockMoodAnalyticsJson(): String = """
        {
            "success": true,
            "data": {
                "donutSummary": [
                    {"mood": "SENANG", "percentage": 58, "colorHex": "#F59E0B"},
                    {"mood": "BINGUNG", "percentage": 20, "colorHex": "#F97316"},
                    {"mood": "SEDIH", "percentage": 15, "colorHex": "#3B82F6"},
                    {"mood": "MARAH", "percentage": 7, "colorHex": "#EF4444"}
                ],
                "weeklyTrend": [
                    {"day": "Monday", "averageHappyScore": 75},
                    {"day": "Tuesday", "averageHappyScore": 82},
                    {"day": "Wednesday", "averageHappyScore": 88},
                    {"day": "Thursday", "averageHappyScore": 80},
                    {"day": "Friday", "averageHappyScore": 92}
                ],
                "monthlyDistribution": [
                    {"mood": "SENANG", "count": 68},
                    {"mood": "BINGUNG", "count": 18},
                    {"mood": "SEDIH", "count": 10},
                    {"mood": "MARAH", "count": 4}
                ]
            }
        }
    """.trimIndent()

    private fun mockClassesListJson(): String = """
        {
            "success": true,
            "data": {
                "page": 1,
                "limit": 50,
                "total": 1,
                "classes": [
                    {
                        "id": "class-demo-1",
                        "name": "Kelas 4A (Seni & Kreativitas)",
                        "gradeLevel": "4",
                        "schoolName": "SD Negeri Percobaan",
                        "academicYear": "2026/2027",
                        "joinCode": "SENI-A1",
                        "joinOpen": true,
                        "totalStudents": 24,
                        "createdAt": "2026-08-01T07:00:00Z",
                        "archivedAt": null
                    }
                ]
            }
        }
    """.trimIndent()

    private fun mockStudentsListJson(): String {
        val studentsJson = mockStudents.joinToString(",") { s ->
            """
            {
                "id": ${jsonString(s.id)},
                "fullName": ${jsonString(s.fullName)},
                "nisn": ${jsonString(s.nisn)},
                "nisnVerified": ${s.nisnVerified},
                "nisnNeedsUpdate": ${s.nisnNeedsUpdate},
                "avatarUrl": null,
                "currentPoints": ${s.currentPoints},
                "seasonPoints": ${s.currentPoints},
                "classRank": ${s.classRank},
                "todayMood": ${jsonString(s.todayMood)}
            }
            """.trimIndent()
        }
        return """
            {
                "success": true,
                "data": {
                    "page": 1,
                    "limit": 50,
                    "total": ${mockStudents.size},
                    "students": [$studentsJson]
                }
            }
        """.trimIndent()
    }

    private fun mockWaliDashboardJson(): String = """
        {
            "success": true,
            "data": {
                "student": {
                    "id": "child-demo-1",
                    "fullName": "Adit Pratama",
                    "classId": "class-demo-1",
                    "className": "Kelas 4A \u2022 SD Negeri Percobaan",
                    "joinCode": "SENI-A1",
                    "avatarUrl": null,
                    "nisn": "0012345671"
                },
                "todayMood": {
                    "moodType": "SENANG",
                    "label": "Senang",
                    "confidence": 0.94,
                    "recordedAt": "2026-11-24T07:15:00Z",
                    "teacherNotes": "Adit sangat aktif dan bersemangat dalam pembelajaran seni hari ini."
                },
                "pointsSummary": {
                    "totalPoints": 120,
                    "seasonPoints": 120,
                    "classRank": 1,
                    "organicCount": 8,
                    "anorganicCount": 6
                },
                "recommendedGuidance": {
                    "id": "guidance-demo-1",
                    "title": "Dukungan Eksplorasi Seni & Motorik Kreatif",
                    "category": "Kreativitas & Minat",
                    "bannerUrl": ""
                }
            }
        }
    """.trimIndent()

    private fun mockWaliChildrenJson(): String = """
        {
            "success": true,
            "data": {
                "children": [
                    {
                        "id": "child-demo-1",
                        "fullName": "Adit Pratama",
                        "nisn": "0012345671",
                        "avatarUrl": null,
                        "classId": "class-demo-1",
                        "className": "Kelas 4A (Seni & Kreativitas)",
                        "joinCode": "SENI-A1",
                        "nisnVerified": true,
                        "nisnNeedsUpdate": false,
                        "classArchivedAt": null
                    }
                ]
            }
        }
    """.trimIndent()

    private fun mockWaliChildDetailJson(): String = """
        {
            "success": true,
            "data": {
                "id": "child-demo-1",
                "fullName": "Adit Pratama",
                "nisn": "0012345671",
                "nisnVerified": true,
                "nisnNeedsUpdate": false,
                "avatarUrl": null,
                "classId": "class-demo-1",
                "className": "Kelas 4A (Seni & Kreativitas)",
                "joinCode": "SENI-A1",
                "gradeLevel": "4",
                "schoolName": "SD Negeri Percobaan",
                "academicYear": "2026/2027",
                "currentPoints": 120,
                "seasonPoints": 120,
                "classRank": 1,
                "guardian": {
                    "fullName": ${jsonString(mockWaliName)},
                    "email": "budi.santoso@kibooz.com",
                    "phoneNumber": ${jsonString(mockWaliPhone)},
                    "whatsappNumber": ${jsonString(mockWaliWhatsapp)},
                    "address": ${jsonString(mockWaliAddress)}
                }
            }
        }
    """.trimIndent()

    private fun mockMoveRequestJson(): String = """
        {
            "success": true,
            "message": "Move requested",
            "data": {
                "id": "move-req-demo-1",
                "studentId": "child-demo-1",
                "classId": "class-demo-2",
                "className": "Kelas 4B (Matematika & Logika)",
                "status": "pending",
                "requestedAt": "2026-11-24T15:41:17.304Z"
            }
        }
    """.trimIndent()

    private fun mockLeaderboardJson(): String = """
        {
            "success": true,
            "data": {
                "podium": [
                    {"rank": 1, "studentName": "Adit Pratama", "points": 120, "avatarUrl": null},
                    {"rank": 2, "studentName": "Bella Saphira", "points": 110, "avatarUrl": null},
                    {"rank": 3, "studentName": "Cahya Putra", "points": 95, "avatarUrl": null}
                ],
                "rankings": [
                    {"rank": 4, "studentName": "Dimas Anggara", "points": 80, "avatarUrl": null},
                    {"rank": 5, "studentName": "Eka Rahmawati", "points": 75, "avatarUrl": null}
                ]
            }
        }
    """.trimIndent()

    private fun mockTrashStatsJson(): String = """
        {
            "success": true,
            "data": {
                "student": {
                    "id": "child-demo-1",
                    "fullName": "Adit Pratama"
                },
                "totalPoints": 120,
                "seasonPoints": 120,
                "classRank": 1,
                "totalScans": 14,
                "breakdown": [
                    {"trashType": "ORGANIK", "scans": 8, "points": 80},
                    {"trashType": "ANORGANIK", "scans": 6, "points": 40},
                    {"trashType": "B3", "scans": 0, "points": 0}
                ],
                "todayScans": 3,
                "dailyLimit": 5,
                "remainingDailyScans": 2
            }
        }
    """.trimIndent()

    private fun mockTrashClaimJson(): String = """
        {
            "success": true,
            "data": {
                "pointsAdded": 10,
                "totalPoints": 130,
                "seasonPoints": 130,
                "newRank": 1,
                "remainingDailyScans": 1,
                "reducedPoints": false
            }
        }
    """.trimIndent()

    private fun mockGuruHistoryJson(): String = """
        {
            "success": true,
            "data": {
                "page": 1,
                "limit": 30,
                "total": 2,
                "events": [
                    {
                        "id": "hist-1",
                        "type": "mood",
                        "classId": "class-demo-1",
                        "className": "Kelas Bintang",
                        "studentId": "child-demo-1",
                        "studentName": "Adit Pratama",
                        "actorName": "Tika Sartika, S.Pd",
                        "moodType": "SENANG",
                        "confidenceScore": 0.94,
                        "title": "Adit Pratama: Happy / Cheerful",
                        "description": "Antusias mengikuti pelajaran",
                        "occurredAt": "2026-11-25T08:15:00Z"
                    },
                    {
                        "id": "hist-2",
                        "type": "video",
                        "classId": "class-demo-1",
                        "className": "Kelas Bintang",
                        "actorName": "Tika Sartika, S.Pd",
                        "title": "Mengenal Emosi Dasar Manusia",
                        "description": "Video materi kelas",
                        "occurredAt": "2026-11-24T08:00:00Z"
                    }
                ]
            }
        }
    """.trimIndent()

    private fun mockWaliHistoryJson(): String = """
        {
            "success": true,
            "data": {
                "page": 1,
                "limit": 30,
                "total": 2,
                "student": {
                    "id": "child-demo-1",
                    "fullName": "Adit Pratama",
                    "className": "Kelas 4A \u2022 SD Negeri Percobaan"
                },
                "events": [
                    {
                        "id": "w-hist-1",
                        "type": "mood",
                        "moodType": "SENANG",
                        "title": "Mood: Happy / Cheerful",
                        "description": "Ceria di kelas pagi ini",
                        "occurredAt": "2026-11-25T08:15:00Z"
                    },
                    {
                        "id": "w-hist-2",
                        "type": "trash",
                        "trashType": "ORGANIK",
                        "pointsAwarded": 10,
                        "title": "ORGANIK (+10 points)",
                        "occurredAt": "2026-11-24T10:00:00Z"
                    }
                ]
            }
        }
    """.trimIndent()

    private fun handleMockVideos(method: String): String = when (method) {
        METHOD_DELETE -> """{"success": true, "message": "Learning video deleted", "data": null}"""
        METHOD_PATCH -> """
            {
                "success": true,
                "message": "Learning video updated",
                "data": {
                    "id": "vid-1",
                    "title": "Video Pembelajaran Diperbarui",
                    "description": "Deskripsi diperbarui",
                    "videoUrl": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    "thumbnailUrl": null,
                    "durationSeconds": 300,
                    "createdAt": "2026-11-24T07:00:00Z"
                }
            }
        """.trimIndent()
        METHOD_POST -> """
            {
                "success": true,
                "message": "Learning video created",
                "data": {
                    "id": "vid-new",
                    "title": "Video Pembelajaran Baru",
                    "description": "Materi tambahan untuk kelas",
                    "videoUrl": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                    "thumbnailUrl": null,
                    "durationSeconds": 180,
                    "createdAt": "2026-11-25T12:00:00Z"
                }
            }
        """.trimIndent()
        else -> """
            {
                "success": true,
                "data": {
                    "page": 1,
                    "limit": 20,
                    "total": 2,
                    "videos": [
                        {
                            "id": "vid-1",
                            "title": "Mengenal Emosi Dasar Manusia",
                            "description": "Video animasi edukasi mengenal emosi senang, sedih, dan marah untuk anak.",
                            "videoUrl": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                            "thumbnailUrl": null,
                            "durationSeconds": 300,
                            "createdAt": "2026-11-24T07:00:00Z"
                        },
                        {
                            "id": "vid-2",
                            "title": "Panduan Memilah Sampah Sekolah",
                            "description": "Cara mudah membedakan sampah organik, anorganik, dan B3.",
                            "videoUrl": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                            "thumbnailUrl": null,
                            "durationSeconds": 240,
                            "createdAt": "2026-11-24T08:00:00Z"
                        }
                    ]
                }
            }
        """.trimIndent()
    }

    private fun handleMockModules(method: String): String = when (method) {
        METHOD_DELETE -> """{"success": true, "message": "Learning module deleted", "data": null}"""
        METHOD_PATCH -> """
            {
                "success": true,
                "message": "Learning module updated",
                "data": {
                    "id": "mod-1",
                    "meetingNumber": 1,
                    "title": "Pertemuan Diperbarui",
                    "description": "Materi kelas diperbarui",
                    "status": "completed",
                    "scheduledAt": "2026-11-25T08:00:00Z",
                    "createdAt": "2026-11-24T07:00:00Z",
                    "updatedAt": "2026-11-25T12:00:00Z"
                }
            }
        """.trimIndent()
        METHOD_POST -> """
            {
                "success": true,
                "message": "Learning module created",
                "data": {
                    "id": "mod-new",
                    "meetingNumber": 5,
                    "title": "Pertemuan Tambahan",
                    "description": "Materi pembelajaran baru",
                    "status": "upcoming",
                    "scheduledAt": "2026-11-30T08:00:00Z",
                    "createdAt": "2026-11-25T12:00:00Z",
                    "updatedAt": "2026-11-25T12:00:00Z"
                }
            }
        """.trimIndent()
        else -> """
            {
                "success": true,
                "data": {
                    "page": 1,
                    "limit": 50,
                    "total": 2,
                    "modules": [
                        {
                            "id": "mod-1",
                            "meetingNumber": 1,
                            "title": "Mengenal Warna Emosiku",
                            "description": "Pengenalan warna dasar dan ekspresi perasaan.",
                            "status": "completed",
                            "scheduledAt": "2026-11-20T08:00:00Z",
                            "createdAt": "2026-11-20T07:00:00Z",
                            "updatedAt": "2026-11-20T07:00:00Z"
                        },
                        {
                            "id": "mod-2",
                            "meetingNumber": 2,
                            "title": "Kolase Kertas Daur Ulang",
                            "description": "Membuat karya kolase bersama teman kelas.",
                            "status": "ongoing",
                            "scheduledAt": "2026-11-25T08:00:00Z",
                            "createdAt": "2026-11-24T07:00:00Z",
                            "updatedAt": "2026-11-24T07:00:00Z"
                        }
                    ]
                }
            }
        """.trimIndent()
    }

    private fun handleMockNotifications(path: String, method: String): String = when {
        method == METHOD_POST && path.endsWith("/read-all") ->
            """{"success": true, "message": "All notifications marked as read", "data": null}"""
        method == METHOD_POST && path.endsWith("/read") ->
            """{"success": true, "message": "Notification marked as read", "data": null}"""
        else -> """
            {
                "success": true,
                "data": {
                    "page": 1,
                    "limit": 30,
                    "total": 2,
                    "unreadCount": 1,
                    "notifications": [
                        {
                            "id": "notif-1",
                            "kind": "mood_logged",
                            "title": "Catatan Mood Baru",
                            "body": "Mood Adit Pratama hari ini tercatat Senang.",
                            "referenceType": "mood_log",
                            "referenceId": "child-demo-1",
                            "readAt": null,
                            "createdAt": "2026-11-25T08:15:00Z"
                        },
                        {
                            "id": "notif-2",
                            "kind": "video_added",
                            "title": "Video Pembelajaran Baru",
                            "body": "Guru menambahkan video Mengenal Emosi Dasar Manusia.",
                            "referenceType": "learning_video",
                            "referenceId": "vid-1",
                            "readAt": "2026-11-25T07:00:00Z",
                            "createdAt": "2026-11-24T07:00:00Z"
                        }
                    ]
                }
            }
        """.trimIndent()
    }

    private fun handleMockNisnVerification(path: String, method: String): String {
        val segments = path.split('/').filter { it.isNotEmpty() }
        val studentsIdx = segments.indexOf(SEGMENT_STUDENTS)
        val studentId = if (studentsIdx >= 0 && studentsIdx + 1 < segments.size) segments[studentsIdx + 1] else ""
        val target = mockStudents.find { it.id == studentId } ?: mockStudents.first()

        return if (method == METHOD_POST) {
            var displaced = 0
            if (target.nisn.isNotEmpty()) {
                mockStudents.forEach { other ->
                    if (other.id != target.id && !other.nisnVerified && other.nisn == target.nisn) {
                        other.nisn = ""
                        other.nisnNeedsUpdate = true
                        displaced++
                    }
                }
                target.nisnVerified = true
                target.nisnNeedsUpdate = false
            }
            """{"success":true,"message":"NISN verified","data":{"nisnVerified":true,"displaced":$displaced}}"""
        } else {
            target.nisnVerified = false
            """{"success":true,"message":"NISN verification removed","data":{"nisnVerified":false,"displaced":0}}"""
        }
    }

    private fun handleMockRemoveStudent(path: String): String {
        val segments = path.split('/').filter { it.isNotEmpty() }
        val studentsIdx = segments.indexOf(SEGMENT_STUDENTS)
        val studentId = if (studentsIdx >= 0 && studentsIdx + 1 < segments.size) segments[studentsIdx + 1] else ""
        mockStudents.removeAll { it.id == studentId }
        return """{"success":true,"message":"Student removed","data":null}"""
    }

    private fun extractForumClassId(path: String): String? {
        val segments = path.split('/').filter { it.isNotEmpty() }
        val classesIndex = segments.indexOf("classes")
        if (classesIndex >= 0 && classesIndex + 1 < segments.size) {
            return segments[classesIndex + 1].trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    private fun handleMockForum(
        path: String,
        method: String,
        body: Map<String, Any?>,
        subjectCode: String?,
        generalOnly: Boolean
    ): String {
        val requestClassId = extractForumClassId(path)
        if (method == METHOD_POST) {
            val createdSubject = nonEmptyBodyField(body, "subjectCode")
            val created = synchronized(mockForumThreads) {
                val item = MockForumThread(
                    id = "th-demo-${mockForumThreads.size + 1}",
                    classId = requestClassId,
                    title = nonEmptyBodyField(body, "title") ?: "Diskusi Kelas",
                    body = (body["body"] as? String).orEmpty(),
                    subjectCode = createdSubject,
                    authorId = "guru-bypass-1",
                    authorName = mockGuruName,
                    authorRole = "GURU",
                    replyCount = 0,
                    createdAt = "2026-11-27T10:00:00Z"
                )
                mockForumThreads.add(item)
                item
            }
            return """{"success":true,"data":${forumThreadJson(created)}}"""
        }

        val snapshot = synchronized(mockForumThreads) { mockForumThreads.toList() }
        val filtered = snapshot.filter { thread ->
            val classMatches = thread.classId == null || requestClassId == null || thread.classId == requestClassId
            classMatches && matchesForumFilter(thread, subjectCode, generalOnly)
        }
        val threadsArray = filtered.joinToString(",") { forumThreadJson(it) }
        return """{"success":true,"data":{"page":1,"limit":20,"total":${filtered.size},"threads":[$threadsArray]}}"""
    }

    private fun matchesForumFilter(
        thread: MockForumThread,
        subjectCode: String?,
        generalOnly: Boolean
    ): Boolean = when {
        subjectCode != null -> thread.subjectCode.equals(subjectCode, ignoreCase = true)
        generalOnly -> thread.subjectCode == null
        else -> true
    }

    private fun forumThreadJson(thread: MockForumThread): String {
        val subjectJson = thread.subjectCode?.let { jsonString(it) } ?: "null"
        return """{"id":${jsonString(thread.id)},"title":${jsonString(thread.title)},"body":${jsonString(thread.body)},"subjectCode":$subjectJson,"author":{"id":${jsonString(thread.authorId)},"fullName":${jsonString(thread.authorName)},"role":${jsonString(thread.authorRole)},"avatarUrl":null},"replyCount":${thread.replyCount},"createdAt":${jsonString(thread.createdAt)},"editedAt":null}"""
    }

    private fun jsonString(value: String): String =
        moshi.adapter(String::class.java).toJson(value)

    private companion object {
        const val MOCK_PHONE = "081234567890"
        const val METHOD_GET = "GET"
        const val METHOD_POST = "POST"
        const val METHOD_PUT = "PUT"
        const val METHOD_PATCH = "PATCH"
        const val METHOD_DELETE = "DELETE"
        const val PATH_GURU_PROFILE = "/guru/profile"
        const val SEGMENT_STUDENTS = "students"
        const val KEY_FULL_NAME = "fullName"
        const val KEY_PHONE = "phoneNumber"
        const val KEY_ADDRESS = "address"
    }
}
