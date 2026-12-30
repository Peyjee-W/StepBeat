package com.stepbeat.app.data.network

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

// =========================================================================
// Retrofit DTOs (Buddy, Ghost, Co-Climb Room, Full Cloud Sync)
// =========================================================================

data class BuddyAddReq(val buddyCode: String)
data class BuddyAddResp(val ok: Boolean = false, val buddyNickname: String = "", val buddyCode: String = "")

data class BuddyRankItem(
    val userId: Long = 0L,
    val nickname: String = "",
    val buddyCode: String = "",
    val isMe: Boolean = false,
    val weeklyMeters: Double = 0.0,
    val weeklyFloors: Int = 0,
    val inactiveDays: Int = 0,
    val canNudge: Boolean = false,
)

data class BuddyNudgeMsg(
    val fromNickname: String = "",
    val message: String = "",
    val createdAt: Long = 0L,
)

data class BuddyWeeklyRankResp(
    val myBuddyCode: String = "",
    val ranking: List<BuddyRankItem> = emptyList(),
    val nudges: List<BuddyNudgeMsg> = emptyList(),
)

data class BuddyNudgeReq(val targetUserId: Long, val message: String)

data class GhostShareReq(
    val modeName: String,
    val completedFloors: Int,
    val durationSeconds: Int,
    val averageSpm: Int,
    val minuteLevelsCsv: String,
)

data class GhostShareResp(val code: String = "", val creatorNickname: String = "")

data class GhostChallengeResp(
    val code: String = "",
    val creatorNickname: String = "",
    val modeName: String = "",
    val completedFloors: Int = 0,
    val durationSeconds: Int = 0,
    val averageSpm: Int = 72,
    val minuteLevelsCsv: String = "",
)

data class RoomCreateReq(
    val title: String = "阶拍共爬房",
    val goalLabel: String = "合力爬完 60 层",
    val targetFloors: Int = 60,
)

data class RoomCreateResp(
    val roomCode: String = "",
    val title: String = "",
    val goalLabel: String = "",
    val targetFloors: Int = 60,
)

data class WeekendClimbStatusResp(
    val weekKey: String = "",
    val title: String = "全服周末合力登顶",
    val subtitle: String = "合力爬升 100 万米，冲向空间站",
    val isActiveWeekend: Boolean = true,
    val statusLabel: String = "周末限时进行中",
    val totalMeters: Double = 0.0,
    val targetMeters: Double = 1_000_000.0,
    val participantCount: Int = 0,
    val myMeters: Double = 0.0,
    val rewardLabel: String = "宇航员头盔（小宠限定装扮）",
    val helmetUnlocked: Boolean = false,
)

data class WeekendContributeReq(
    val meters: Double,
    val floors: Int,
)

interface StepBeatRetrofitService {
    @POST("api/buddies/add")
    suspend fun addBuddy(
        @Header("Authorization") bearer: String,
        @Body req: BuddyAddReq,
    ): Response<BuddyAddResp>

    @GET("api/buddies/weekly-rank")
    suspend fun getWeeklyRank(
        @Header("Authorization") bearer: String,
    ): Response<BuddyWeeklyRankResp>

    @POST("api/buddies/nudge")
    suspend fun nudgeBuddy(
        @Header("Authorization") bearer: String,
        @Body req: BuddyNudgeReq,
    ): Response<Map<String, Any>>

    @POST("api/ghost/share")
    suspend fun shareGhost(
        @Header("Authorization") bearer: String,
        @Body req: GhostShareReq,
    ): Response<GhostShareResp>

    @GET("api/ghost/{code}")
    suspend fun getGhost(
        @Path("code") code: String,
    ): Response<GhostChallengeResp>

    @POST("api/rooms/create")
    suspend fun createRoom(
        @Header("Authorization") bearer: String,
        @Body req: RoomCreateReq,
    ): Response<RoomCreateResp>

    @GET("api/events/weekend-climb")
    suspend fun getWeekendClimb(
        @Header("Authorization") bearer: String?,
    ): Response<WeekendClimbStatusResp>

    @POST("api/events/weekend-climb/contribute")
    suspend fun contributeWeekendClimb(
        @Header("Authorization") bearer: String?,
        @Body req: WeekendContributeReq,
    ): Response<WeekendClimbStatusResp>
}

class StepBeatBuddyApiClient {

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedUrl: String = ""

    @Volatile
    private var cachedService: StepBeatRetrofitService? = null

    private fun serviceFor(baseUrl: String): StepBeatRetrofitService {
        val normalized = baseUrl.trim().trimEnd('/') + "/"
        val existing = cachedService
        if (existing != null && cachedUrl == normalized) return existing
        val created = Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(StepBeatRetrofitService::class.java)
        cachedUrl = normalized
        cachedService = created
        return created
    }

    suspend fun addBuddy(baseUrl: String, token: String, buddyCode: String): Result<BuddyAddResp> =
        safeCall { serviceFor(baseUrl).addBuddy("Bearer $token", BuddyAddReq(buddyCode.trim().uppercase())) }

    suspend fun getWeeklyRank(baseUrl: String, token: String): Result<BuddyWeeklyRankResp> =
        safeCall { serviceFor(baseUrl).getWeeklyRank("Bearer $token") }

    suspend fun nudgeBuddy(baseUrl: String, token: String, targetUserId: Long, message: String): Result<Unit> =
        safeCall { serviceFor(baseUrl).nudgeBuddy("Bearer $token", BuddyNudgeReq(targetUserId, message)) }.map { Unit }

    suspend fun shareGhost(baseUrl: String, token: String, req: GhostShareReq): Result<GhostShareResp> =
        safeCall { serviceFor(baseUrl).shareGhost("Bearer $token", req) }

    suspend fun fetchGhost(baseUrl: String, code: String): Result<GhostChallengeResp> =
        safeCall { serviceFor(baseUrl).getGhost(code.trim().uppercase()) }

    suspend fun createRoom(baseUrl: String, token: String, goalLabel: String, targetFloors: Int): Result<RoomCreateResp> =
        safeCall { serviceFor(baseUrl).createRoom("Bearer $token", RoomCreateReq(goalLabel = goalLabel, targetFloors = targetFloors)) }

    suspend fun getWeekendClimb(baseUrl: String, token: String): Result<WeekendClimbStatusResp> =
        safeCall {
            val auth = if (token.isNotBlank()) "Bearer $token" else null
            serviceFor(baseUrl).getWeekendClimb(auth)
        }

    suspend fun contributeWeekendClimb(
        baseUrl: String,
        token: String,
        meters: Double,
        floors: Int,
    ): Result<WeekendClimbStatusResp> =
        safeCall {
            val auth = if (token.isNotBlank()) "Bearer $token" else null
            serviceFor(baseUrl).contributeWeekendClimb(auth, WeekendContributeReq(meters = meters, floors = floors))
        }

    private suspend fun <T> safeCall(block: suspend () -> Response<T>): Result<T> {
        return try {
            val resp = block()
            if (resp.isSuccessful && resp.body() != null) {
                Result.success(resp.body()!!)
            } else {
                val errText = resp.errorBody()?.string()?.takeIf { it.isNotBlank() } ?: "请求失败 (${resp.code()})"
                Result.failure(Exception(errText))
            }
        } catch (e: Exception) {
            Result.failure(Exception("网络连接异常：${e.localizedMessage ?: "当前处于离线状态"}"))
        }
    }
}
