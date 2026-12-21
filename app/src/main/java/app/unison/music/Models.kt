package app.unison.music

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

/** Поля с null в базе объявлены как nullable, чтобы разбор JSON не падал. */
@Serializable
data class Profile(
    val id: String,
    val username: String,
    val role: String? = null,
    val blocked: Boolean? = null,
) {
    val isStaff get() = role == "admin" || role == "owner"
}

@Serializable
data class SiteSettings(
    val closed: Boolean? = null,
    val message: String? = null,
    @SerialName("registration_open") val registrationOpen: Boolean? = null,
)

@Serializable
data class Room(
    val id: String,
    val title: String? = null,
    @SerialName("invite_code") val inviteCode: String? = null,
)

@Serializable
data class Playback(
    @SerialName("room_id") val roomId: String? = null,
    @SerialName("is_playing") val isPlaying: Boolean = false,
    @SerialName("position_seconds") val positionSeconds: Double = 0.0,
    @SerialName("track_url") val trackUrl: String? = null,
    @SerialName("track_title") val trackTitle: String? = null,
    @SerialName("artist_name") val artistName: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class ProfileName(val username: String? = null)

@Serializable
data class Member(
    @SerialName("user_id") val userId: String,
    val role: String,
    val profiles: ProfileName? = null,
)

/** Текущая позиция трека: у всех одно состояние, время идёт от updated_at. */
fun Playback?.position(nowMs: Long): Double {
    if (this == null) return 0.0
    if (!isPlaying) return positionSeconds
    val t = updatedAt?.let {
        try {
            OffsetDateTime.parse(it).toInstant().toEpochMilli()
        } catch (e: Exception) {
            null
        }
    } ?: nowMs
    return positionSeconds + (nowMs - t) / 1000.0
}

fun fmtTime(seconds: Double): String {
    val s = seconds.toLong().coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

enum class Screen { Loading, Auth, Lobby, Room }

data class UiState(
    val screen: Screen = Screen.Loading,
    val me: Profile? = null,
    val site: SiteSettings = SiteSettings(),
    val room: Room? = null,
    val pb: Playback? = null,
    val members: List<Member> = emptyList(),
    val myRole: String = "listener",
    val busy: Boolean = false,
    val msg: String? = null,
    val msgOk: Boolean = false,
)
