package app.unison.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant

class UnisonVM : ViewModel() {
    private val _s = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _s.asStateFlow()

    private var channel: RealtimeChannel? = null
    private var rtJob: Job? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            supa.auth.sessionStatus.collect { st ->
                when (st) {
                    is SessionStatus.Authenticated -> {
                        val uid = st.session.user?.id
                        if (uid != null) onSignedIn(uid) else onSignedOut()
                    }
                    is SessionStatus.NotAuthenticated -> onSignedOut()
                    else -> {} // Initializing и прочее: ждём
                }
            }
        }
        // Если сессия так и не определилась (например, нет сети), показываем вход
        viewModelScope.launch {
            delay(6000)
            _s.update { if (it.screen == Screen.Loading) it.copy(screen = Screen.Auth) else it }
        }
        viewModelScope.launch { refreshSite() }
    }

    // ---------- вспомогательное ----------

    private fun say(t: String?, ok: Boolean = false) = _s.update { it.copy(msg = t, msgOk = ok) }

    private fun human(e: Throwable): String {
        val m = (e.message ?: "").lowercase()
        return when {
            m.contains("banned") -> "Аккаунт заблокирован администратором."
            m.contains("registration_closed") || m.contains("database error saving") -> "Регистрация сейчас закрыта."
            m.contains("invalid login") -> "Неверный ник, почта или пароль."
            m.contains("already registered") -> "Эта почта уже зарегистрирована. Войдите."
            m.contains("password") -> "Пароль должен быть не короче 6 символов."
            m.contains("rate limit") -> "Слишком много попыток. Подождите минуту."
            m.contains("unable to resolve") || m.contains("timeout") || m.contains("failed to connect") -> "Нет соединения. Проверьте интернет."
            m.contains("email") -> "Проверьте адрес почты."
            else -> "Не получилось. Проверьте данные и попробуйте ещё раз."
        }
    }

    private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
        _s.update { it.copy(busy = true, msg = null) }
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            say(human(e))
        } finally {
            _s.update { it.copy(busy = false) }
        }
    }

    // ---------- сайт и профиль ----------

    private suspend fun refreshSite() {
        try {
            val s = supa.from("site_settings")
                .select(Columns.raw("closed,message,registration_open")) { filter { eq("id", 1) } }
                .decodeSingleOrNull<SiteSettings>()
            if (s != null) _s.update { it.copy(site = s) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun loadProfile(uid: String): Profile? = try {
        supa.from("profiles").select(Columns.raw("id,username,role,blocked")) { filter { eq("id", uid) } }
            .decodeSingleOrNull<Profile>()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        try {
            supa.from("profiles").select(Columns.raw("id,username")) { filter { eq("id", uid) } }
                .decodeSingleOrNull<Profile>()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun onSignedIn(uid: String) {
        refreshSite()
        val p = loadProfile(uid)
        if (p == null) {
            say("Не удалось загрузить профиль. Проверьте интернет.")
            _s.update { it.copy(screen = Screen.Auth) }
            return
        }
        if (p.blocked == true) {
            say("Аккаунт заблокирован администратором.")
            supa.auth.signOut()
            return
        }
        if (_s.value.site.closed == true && !p.isStaff) {
            say("Сейчас вход доступен только администраторам.")
            supa.auth.signOut()
            return
        }
        _s.update { it.copy(me = p, screen = if (it.room != null) Screen.Room else Screen.Lobby) }
    }

    private fun onSignedOut() {
        leaveLocal()
        _s.update { it.copy(me = null, room = null, pb = null, members = emptyList(), screen = Screen.Auth) }
        viewModelScope.launch { refreshSite() }
    }

    // ---------- вход и регистрация ----------

    fun signIn(idRaw: String, pass: String) {
        launchBusy {
            val id = idRaw.trim()
            val mail = if (id.contains("@")) id else lookupEmail(id)
            if (mail == null) {
                say("Неверный ник, почта или пароль.")
                return@launchBusy
            }
            supa.auth.signInWith(Email) {
                email = mail
                password = pass
            }
        }
    }

    private suspend fun lookupEmail(nick: String): String? {
        val raw = supa.postgrest.rpc("email_by_username", buildJsonObject {
            put("p_username", nick.removePrefix("@"))
        }).data
        return json.parseToJsonElement(raw).jsonPrimitive.contentOrNull
    }

    fun signUp(nameRaw: String, mailRaw: String, pass: String) {
        launchBusy {
            if (_s.value.site.registrationOpen == false) {
                say("Регистрация сейчас закрыта.")
                return@launchBusy
            }
            val name = nameRaw.trim()
            if (!Regex("^[A-Za-z0-9_]{3,20}$").matches(name)) {
                say("Ник: от 3 до 20 символов, латиница, цифры и «_».")
                return@launchBusy
            }
            val free = supa.postgrest.rpc("username_available", buildJsonObject { put("p_username", name) }).data
            if (free.trim() == "false") {
                say("Этот ник занят. Выберите другой.")
                return@launchBusy
            }
            supa.auth.signUpWith(Email) {
                email = mailRaw.trim()
                password = pass
                data = buildJsonObject {
                    put("username", name)
                    put("display_name", name)
                }
            }
            if (supa.auth.currentSessionOrNull() == null) {
                say("Аккаунт создан. Подтвердите почту по письму и войдите.", true)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            say(null)
            try {
                supa.auth.signOut()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onSignedOut()
            }
        }
    }

    // ---------- комнаты ----------

    private fun parseRoom(raw: String): Room {
        val el = json.parseToJsonElement(raw)
        val obj = if (el is JsonArray) el.first() else el
        return json.decodeFromJsonElement(Room.serializer(), obj)
    }

    fun createRoom(title: String) {
        launchBusy {
            val raw = supa.postgrest.rpc("create_room", buildJsonObject {
                put("p_title", title.trim().ifBlank { "Комната" })
                put("p_mode", "sync")
            }).data
            enter(parseRoom(raw))
        }
    }

    fun joinRoom(code: String) {
        viewModelScope.launch {
            _s.update { it.copy(busy = true, msg = null) }
            try {
                val raw = supa.postgrest.rpc("join_room", buildJsonObject {
                    put("p_code", code.trim().uppercase())
                }).data
                enter(parseRoom(raw))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                say("Комната с таким кодом не найдена.")
            } finally {
                _s.update { it.copy(busy = false) }
            }
        }
    }

    private suspend fun enter(r: Room) {
        leaveLocal()
        _s.update { it.copy(room = r, pb = null, members = emptyList(), myRole = "listener", screen = Screen.Room, msg = null) }
        refreshRoom()
        // Живые обновления; если realtime недоступен, работает запасной опрос ниже
        try {
            val ch = supa.channel("room-${r.id}")
            val pbFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "playback_states" }
            val memFlow = ch.postgresChangeFlow<PostgresAction>(schema = "public") { table = "room_members" }
            channel = ch
            rtJob = viewModelScope.launch {
                try {
                    merge(pbFlow, memFlow).collect { refreshRoom() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }
            ch.subscribe()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(4000)
                refreshRoom()
            }
        }
    }

    private fun leaveLocal() {
        rtJob?.cancel(); rtJob = null
        pollJob?.cancel(); pollJob = null
        val ch = channel
        channel = null
        if (ch != null) viewModelScope.launch {
            try {
                supa.realtime.removeChannel(ch)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun leaveRoom() {
        val r = _s.value.room ?: return
        leaveLocal()
        _s.update { it.copy(room = null, pb = null, members = emptyList(), screen = Screen.Lobby, msg = null) }
        viewModelScope.launch {
            try {
                supa.postgrest.rpc("leave_room", buildJsonObject { put("p_room", r.id) })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun refreshRoom() {
        val r = _s.value.room ?: return
        val myId = _s.value.me?.id ?: supa.auth.currentUserOrNull()?.id ?: return
        try {
            val pb = supa.from("playback_states")
                .select { filter { eq("room_id", r.id) } }
                .decodeSingleOrNull<Playback>()
            val members = supa.from("room_members")
                .select(Columns.raw("user_id,role,profiles(username)")) {
                    filter { eq("room_id", r.id) }
                    order("joined_at", Order.ASCENDING)
                }
                .decodeList<Member>()
            val mine = members.find { it.userId == myId }
            if (mine == null) {
                // Ведущий убрал нас из комнаты или комнату закрыли
                leaveLocal()
                _s.update {
                    it.copy(room = null, pb = null, members = emptyList(), screen = Screen.Lobby,
                        msg = "Вы больше не в этой комнате.", msgOk = false)
                }
                return
            }
            _s.update { if (it.room?.id == r.id) it.copy(pb = pb, members = members, myRole = mine.role) else it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Нет связи: оставляем прежнее состояние, следующее обновление попробует снова
        }
    }

    // ---------- управление воспроизведением ----------

    private fun updatePb(build: JsonObjectBuilder.() -> Unit) {
        val st = _s.value
        val r = st.room ?: return
        if (st.myRole == "listener") {
            say("Управлять может только ведущий и те, кому он дал право.")
            return
        }
        viewModelScope.launch {
            try {
                val body = buildJsonObject {
                    build()
                    put("updated_by", st.me?.id)
                    put("updated_at", Instant.now().toString())
                }
                supa.from("playback_states").update(body) { filter { eq("room_id", r.id) } }
                say(null)
                refreshRoom()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                say("Не удалось обновить.")
            }
        }
    }

    private fun now() = System.currentTimeMillis()

    fun togglePlay() {
        val pb = _s.value.pb ?: return
        val pos = pb.position(now())
        updatePb {
            put("is_playing", !pb.isPlaying)
            put("position_seconds", pos)
        }
    }

    fun seekBy(deltaSeconds: Int) {
        val pb = _s.value.pb ?: return
        val pos = (pb.position(now()) + deltaSeconds).coerceAtLeast(0.0)
        updatePb { put("position_seconds", pos) }
    }

    fun setTrack(url: String, title: String, artist: String) {
        val u = url.trim()
        if (u.isNotEmpty() && !Regex("^https://music\\.yandex\\.[a-z]+/").containsMatchIn(u)) {
            say("Вставьте ссылку с music.yandex.ru.")
            return
        }
        updatePb {
            put("track_url", u.ifEmpty { null })
            put("track_title", title.trim().ifEmpty { null })
            put("artist_name", artist.trim().ifEmpty { null })
            put("position_seconds", 0)
            put("is_playing", true)
        }
    }

    // ---------- участники (для ведущего) ----------

    fun toggleController(m: Member) {
        val r = _s.value.room ?: return
        val to = if (m.role == "controller") "listener" else "controller"
        viewModelScope.launch {
            try {
                supa.from("room_members").update(buildJsonObject { put("role", to) }) {
                    filter {
                        eq("room_id", r.id)
                        eq("user_id", m.userId)
                    }
                }
                refreshRoom()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                say("Не удалось изменить права.")
            }
        }
    }

    fun kick(m: Member) {
        val r = _s.value.room ?: return
        viewModelScope.launch {
            try {
                supa.from("room_members").delete {
                    filter {
                        eq("room_id", r.id)
                        eq("user_id", m.userId)
                    }
                }
                refreshRoom()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                say("Не удалось убрать участника.")
            }
        }
    }

    fun clearMsg() = say(null)
}
