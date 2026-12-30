package com.stepbeat.app.data.network

import com.stepbeat.app.core.audio.SoundTimbre
import com.stepbeat.app.data.datastore.UserPreferences
import com.stepbeat.app.data.db.entity.CustomCourseEntity
import com.stepbeat.app.data.db.entity.LandmarkProgressEntity
import com.stepbeat.app.data.db.entity.WorkoutRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class CloudAuthResult(
    val token: String,
    val userId: Long,
    val username: String,
    val nickname: String,
    val buddyCode: String = "",
)

data class CloudSyncData(
    val records: List<WorkoutRecordEntity>,
    val customCourses: List<CustomCourseEntity>,
    val landmarkProgress: List<LandmarkProgressEntity>,
    val preferences: UserPreferences?,
)

data class TeamMemberStat(
    val nickname: String,
    val meters: Double,
)

data class EverestTeamInfo(
    val joined: Boolean = false,
    val name: String = "",
    val inviteCode: String = "",
    val targetMeters: Int = 8848,
    val totalMeters: Double = 0.0,
    val members: List<TeamMemberStat> = emptyList(),
)

class StepBeatCloudClient {

    suspend fun register(
        baseUrl: String,
        username: String,
        password: String,
        nickname: String,
    ): Result<CloudAuthResult> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
            put("nickname", nickname.trim().ifBlank { username.trim() })
        }
        postJson("$baseUrl/api/auth/register", body, token = null).map { parseAuthResponse(it) }
    }

    suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): Result<CloudAuthResult> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
        }
        postJson("$baseUrl/api/auth/login", body, token = null).map { parseAuthResponse(it) }
    }

    suspend fun pushSync(
        baseUrl: String,
        token: String,
        data: CloudSyncData,
    ): Result<Long> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put(
                "records",
                JSONArray().apply {
                    data.records.forEach { r ->
                        put(
                            JSONObject().apply {
                                put("startedAtMillis", r.startedAtMillis)
                                put("modeName", r.modeName)
                                put("landmarkId", r.landmarkId)
                                put("durationSeconds", r.durationSeconds)
                                put("totalSteps", r.totalSteps)
                                put("completedFloors", r.completedFloors)
                                put("elevationMeters", r.elevationMeters)
                                put("caloriesKcal", r.caloriesKcal)
                                put("averageSpm", r.averageSpm)
                                put("peakLevel", r.peakLevel)
                                put("minuteLevelsCsv", r.minuteLevelsCsv)
                            },
                        )
                    }
                },
            )
            put(
                "customCourses",
                JSONArray().apply {
                    data.customCourses.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("createdAtMillis", c.createdAtMillis)
                                put("name", c.name)
                                put("minuteLevelsCsv", c.minuteLevelsCsv)
                            },
                        )
                    }
                },
            )
            put(
                "landmarkProgress",
                JSONArray().apply {
                    data.landmarkProgress.forEach { l ->
                        put(
                            JSONObject().apply {
                                put("landmarkId", l.landmarkId)
                                put("accumulatedMeters", l.accumulatedMeters)
                                put("completedCount", l.completedCount)
                                put("updatedAtMillis", l.updatedAtMillis)
                            },
                        )
                    }
                },
            )
            data.preferences?.let { p ->
                put(
                    "preferences",
                    JSONObject().apply {
                        put("stepsPerFloor", p.stepsPerFloor)
                        put("stepHeightCm", p.stepHeightCm)
                        put("weightKg", p.weightKg)
                        put("soundTimbre", p.soundTimbre.name)
                        put("defaultBufferSeconds", p.defaultBufferSeconds)
                        put("updatedAtMillis", System.currentTimeMillis())
                    },
                )
            }
        }
        postJson("$baseUrl/api/sync/push", body, token = token).map { json ->
            json.optLong("syncedAt", System.currentTimeMillis())
        }
    }

    suspend fun pullSync(
        baseUrl: String,
        token: String,
    ): Result<CloudSyncData> = withContext(Dispatchers.IO) {
        getJson("$baseUrl/api/sync/pull", token = token).map { json ->
            val recordsArr = json.optJSONArray("records") ?: JSONArray()
            val records = List(recordsArr.length()) { i ->
                val o = recordsArr.getJSONObject(i)
                WorkoutRecordEntity(
                    startedAtMillis = o.getLong("startedAtMillis"),
                    modeName = o.getString("modeName"),
                    landmarkId = o.getString("landmarkId"),
                    durationSeconds = o.getInt("durationSeconds"),
                    totalSteps = o.getInt("totalSteps"),
                    completedFloors = o.getInt("completedFloors"),
                    elevationMeters = o.getDouble("elevationMeters"),
                    caloriesKcal = o.getInt("caloriesKcal"),
                    averageSpm = o.getInt("averageSpm"),
                    peakLevel = o.getInt("peakLevel"),
                    minuteLevelsCsv = o.getString("minuteLevelsCsv"),
                )
            }

            val coursesArr = json.optJSONArray("customCourses") ?: JSONArray()
            val courses = List(coursesArr.length()) { i ->
                val o = coursesArr.getJSONObject(i)
                CustomCourseEntity(
                    name = o.getString("name"),
                    minuteLevelsCsv = o.getString("minuteLevelsCsv"),
                    createdAtMillis = o.getLong("createdAtMillis"),
                )
            }

            val lmArr = json.optJSONArray("landmarkProgress") ?: JSONArray()
            val landmarks = List(lmArr.length()) { i ->
                val o = lmArr.getJSONObject(i)
                LandmarkProgressEntity(
                    landmarkId = o.getString("landmarkId"),
                    accumulatedMeters = o.getDouble("accumulatedMeters"),
                    completedCount = o.getInt("completedCount"),
                    updatedAtMillis = o.getLong("updatedAtMillis"),
                )
            }

            val prefsObj = json.optJSONObject("preferences")
            val prefs = prefsObj?.let { p ->
                UserPreferences(
                    stepsPerFloor = p.optInt("stepsPerFloor", 18),
                    stepHeightCm = p.optInt("stepHeightCm", 16),
                    weightKg = p.optInt("weightKg", 65),
                    soundTimbre = SoundTimbre.fromName(p.optString("soundTimbre")),
                    defaultBufferSeconds = p.optInt("defaultBufferSeconds", 45),
                )
            }

            CloudSyncData(
                records = records,
                customCourses = courses,
                landmarkProgress = landmarks,
                preferences = prefs,
            )
        }
    }

    suspend fun createTeam(baseUrl: String, token: String, name: String): Result<EverestTeamInfo> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply { put("name", name.ifBlank { "珠峰冲顶小队" }) }
            postJson("$baseUrl/api/team/create", body, token).map { parseTeamInfo(it) }
        }

    suspend fun joinTeam(baseUrl: String, token: String, inviteCode: String): Result<EverestTeamInfo> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply { put("inviteCode", inviteCode.trim().uppercase()) }
            postJson("$baseUrl/api/team/join", body, token).map { parseTeamInfo(it) }
        }

    suspend fun getMyTeam(baseUrl: String, token: String): Result<EverestTeamInfo> =
        withContext(Dispatchers.IO) {
            getJson("$baseUrl/api/team/my", token).map { parseTeamInfo(it) }
        }

    private fun parseTeamInfo(json: JSONObject): EverestTeamInfo {
        if (!json.optBoolean("joined", false)) return EverestTeamInfo(joined = false)
        val arr = json.optJSONArray("members") ?: JSONArray()
        val members = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TeamMemberStat(
                nickname = o.optString("nickname", "爬楼人"),
                meters = o.optDouble("meters", 0.0),
            )
        }
        return EverestTeamInfo(
            joined = true,
            name = json.optString("name", "珠峰冲顶小队"),
            inviteCode = json.optString("inviteCode", ""),
            targetMeters = json.optInt("targetMeters", 8848),
            totalMeters = json.optDouble("totalMeters", 0.0),
            members = members,
        )
    }

    private fun parseAuthResponse(json: JSONObject): CloudAuthResult {
        val user = json.getJSONObject("user")
        return CloudAuthResult(
            token = json.getString("token"),
            userId = user.getLong("id"),
            username = user.getString("username"),
            nickname = user.getString("nickname"),
            buddyCode = user.optString("buddyCode", ""),
        )
    }

    private fun postJson(urlStr: String, body: JSONObject, token: String?): Result<JSONObject> {
        return executeRequest(urlStr, "POST", body.toString(), token)
    }

    private fun getJson(urlStr: String, token: String?): Result<JSONObject> {
        return executeRequest(urlStr, "GET", null, token)
    }

    private fun executeRequest(
        urlStr: String,
        method: String,
        body: String?,
        token: String?,
    ): Result<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                if (token != null) {
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { it.write(body) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() } ?: ""
            if (code in 200..299) {
                Result.success(JSONObject(text.ifBlank { "{}" }))
            } else {
                val detail = try {
                    JSONObject(text).optString("detail").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                }
                Result.failure(Exception(detail ?: "服务器响应错误 ($code)"))
            }
        } catch (e: Exception) {
            Result.failure(Exception("网络请求失败：${e.localizedMessage ?: "无法连接服务器"}"))
        } finally {
            conn?.disconnect()
        }
    }
}
