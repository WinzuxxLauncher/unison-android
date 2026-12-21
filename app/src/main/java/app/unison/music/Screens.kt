package app.unison.music

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
private fun Brand(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        BrandBars()
        Spacer(Modifier.width(8.dp))
        Text("Унисон", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = TextMain)
    }
}

@Composable
private fun Msg(text: String?, ok: Boolean) {
    if (text.isNullOrBlank()) return
    Text(text, color = if (ok) Yellow else Err, fontSize = 15.sp, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    enabled: Boolean = true,
    maxLen: Int = 200,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= maxLen) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = modifier.fillMaxWidth(),
    )
}

// ---------------------------------------------------------------- Вход и регистрация

@Composable
fun AuthScreen(s: UiState, vm: UnisonVM) {
    var up by rememberSaveable { mutableStateOf(false) }
    var id by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var mail by rememberSaveable { mutableStateOf("") }
    var pass2 by rememberSaveable { mutableStateOf("") }
    val regClosed = s.site.registrationOpen == false

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Brand(Modifier.padding(top = 24.dp, bottom = 8.dp).enterIn(0))
        Text("Слушайте музыку вместе", color = Muted, fontSize = 16.sp, modifier = Modifier.enterIn(1))
        Spacer(Modifier.height(10.dp))

        if (s.site.closed == true) {
            Text(
                s.site.message?.takeIf { it.isNotBlank() }
                    ?: "Сейчас на сайте технические проблемы. Войти могут только администраторы.",
                color = Err, fontSize = 15.sp,
                modifier = Modifier.enterIn(2),
            )
        }

        PanelBox(Modifier.enterIn(3)) {
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(Color.Black).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for ((label, isUp) in listOf("Вход" to false, "Регистрация" to true)) {
                    val sel = up == isUp
                    val tabBg by animateColorAsState(if (sel) Yellow else Color.Transparent, tween(250), label = "tabBg")
                    val tabFg by animateColorAsState(if (sel) Color.Black else Muted, tween(250), label = "tabFg")
                    Box(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(tabBg)
                            .clickable { up = isUp; vm.clearMsg() }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label, fontWeight = FontWeight.Bold,
                            color = tabFg,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            AnimatedContent(
                targetState = up,
                transitionSpec = {
                    (fadeIn(tween(320)) + slideInVertically(tween(320)) { 24 }) togetherWith fadeOut(tween(160))
                },
                label = "authForm",
            ) { isUp ->
                Column {
                if (!isUp) {
                    Field(id, { id = it }, "Ник или почта", Modifier.padding(top = 8.dp), KeyboardType.Email)
                    Field(pass, { pass = it }, "Пароль", Modifier.padding(top = 8.dp), password = true)
                    YButton("Войти", Modifier.fillMaxWidth().padding(top = 18.dp), enabled = !s.busy) {
                        vm.signIn(id, pass)
                    }
                } else {
                    if (regClosed) {
                        Text(
                            "Регистрация сейчас закрыта. Создать аккаунт нельзя, загляните позже. Войти в существующий аккаунт можно на вкладке «Вход».",
                            color = Err, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    Field(name, { name = it }, "Ник (латиница, цифры, _)", Modifier.padding(top = 8.dp), enabled = !regClosed, maxLen = 20)
                    Field(mail, { mail = it }, "Почта", Modifier.padding(top = 8.dp), KeyboardType.Email, enabled = !regClosed)
                    Field(pass2, { pass2 = it }, "Пароль (минимум 6 символов)", Modifier.padding(top = 8.dp), password = true, enabled = !regClosed)
                    YButton("Создать аккаунт", Modifier.fillMaxWidth().padding(top = 18.dp), enabled = !s.busy && !regClosed) {
                        vm.signUp(name, mail, pass2)
                    }
                }
                }
            }
            Msg(s.msg, s.msgOk)
        }
    }
}

// ---------------------------------------------------------------- Лобби

@Composable
fun LobbyScreen(s: UiState, vm: UnisonVM) {
    var title by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.enterIn(0), verticalAlignment = Alignment.CenterVertically) {
            Brand()
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.enterIn(1), verticalAlignment = Alignment.CenterVertically) {
            Text("@${s.me?.username ?: ""}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain, modifier = Modifier.weight(1f))
            GButton("Выйти", Modifier.height(42.dp)) { vm.logout() }
        }

        PanelBox(Modifier.enterIn(2)) {
            Text("Новая комната", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain)
            Field(title, { title = it }, "Название, например «Вечер пятницы»", Modifier.padding(top = 12.dp), maxLen = 60)
            YButton("Создать", Modifier.fillMaxWidth().padding(top = 12.dp), enabled = !s.busy) { vm.createRoom(title) }
        }
        PanelBox(Modifier.enterIn(3)) {
            Text("Войти по коду", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain)
            Field(code, { code = it.uppercase() }, "Код комнаты", Modifier.padding(top = 12.dp), maxLen = 6)
            YButton("Присоединиться", Modifier.fillMaxWidth().padding(top = 12.dp), enabled = !s.busy && code.isNotBlank()) { vm.joinRoom(code) }
        }
        Msg(s.msg, s.msgOk)
    }
}

// ---------------------------------------------------------------- Комната

private val roleNames = mapOf("host" to "ведущий", "controller" to "управляет", "listener" to "слушает")

@Composable
fun RoomScreen(s: UiState, vm: UnisonVM) {
    val room = s.room ?: return
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            now = System.currentTimeMillis()
        }
    }
    val pb = s.pb
    val canControl = s.myRole != "listener"
    val isHost = s.myRole == "host"
    val code = room.inviteCode.orEmpty()

    var link by rememberSaveable { mutableStateOf("") }
    var trackTitle by rememberSaveable { mutableStateOf("") }
    var artist by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 20.dp).enterIn(0), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(room.title ?: "Комната", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = TextMain)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("Код $code", Modifier.weight(1f).height(42.dp)) { clipboard.setText(AnnotatedString(code)) }
                    GButton("Позвать", Modifier.weight(1f).height(42.dp)) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Заходи в мою комнату в Унисоне. Код: $code")
                        }
                        ctx.startActivity(Intent.createChooser(send, "Позвать друга"))
                    }
                    GButton("Выйти", Modifier.weight(1f).height(42.dp), danger = true) { vm.leaveRoom() }
                }
            }
        }

        item {
            val playing = pb?.isPlaying == true
            val inf = rememberInfiniteTransition(label = "cover")
            val breathe by inf.animateFloat(
                1f, 1.045f,
                infiniteRepeatable(tween(1100), RepeatMode.Reverse),
                label = "breathe",
            )
            val amp by animateFloatAsState(if (playing) 1f else 0f, tween(400), label = "amp")
            PanelBox(Modifier.enterIn(1)) {
                Box(
                    Modifier.size(120.dp)
                        .graphicsLayer {
                            val k = 1f + (breathe - 1f) * amp
                            scaleX = k
                            scaleY = k
                        }
                        .clip(RoundedCornerShape(20.dp)).background(Yellow).align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Color.Black))
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Yellow))
                    AnimatedVisibility(
                        visible = playing,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        enter = fadeIn(tween(300)),
                        exit = fadeOut(tween(200)),
                    ) { EqBadge() }
                }
                Text(
                    pb?.trackTitle ?: "Ничего не играет",
                    fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextMain,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
                Text(
                    pb?.artistName.orEmpty(), color = Muted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
                Text(
                    fmtTime(pb.position(now)),
                    fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Yellow,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("−10 с", Modifier.weight(1f), enabled = canControl && pb != null) { vm.seekBy(-10) }
                    YButton(if (pb?.isPlaying == true) "Пауза" else "Играть", Modifier.weight(1.3f), enabled = canControl && pb != null) { vm.togglePlay() }
                    GButton("+10 с", Modifier.weight(1f), enabled = canControl && pb != null) { vm.seekBy(10) }
                }
                if (!pb?.trackUrl.isNullOrBlank()) {
                    GButton("Открыть в Яндекс.Музыке", Modifier.fillMaxWidth().padding(top = 10.dp)) {
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pb!!.trackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }
                }
                if (!canControl) {
                    Text(
                        "Управлять может только ведущий и те, кому он дал право.",
                        color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }

        if (canControl) {
            item {
                PanelBox(Modifier.enterIn(2)) {
                    Text("Сменить трек", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain)
                    Field(link, { link = it }, "Ссылка на трек в Яндекс.Музыке", Modifier.padding(top = 12.dp), KeyboardType.Uri)
                    Field(trackTitle, { trackTitle = it }, "Название", Modifier.padding(top = 8.dp))
                    Field(artist, { artist = it }, "Автор", Modifier.padding(top = 8.dp))
                    YButton("Включить для всех", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        vm.setTrack(link, trackTitle, artist)
                    }
                }
            }
        }

        item {
            PanelBox(Modifier.enterIn(3)) {
                Text("Участники", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextMain)
            }
        }
        items(s.members, key = { it.userId }) { m ->
            val mine = m.userId == s.me?.id
            PanelBox(Modifier.enterIn(0)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("@${m.profiles?.username ?: "?"}${if (mine) " (вы)" else ""}", fontWeight = FontWeight.SemiBold, color = TextMain)
                        Text(roleNames[m.role] ?: m.role, color = Muted, fontSize = 13.sp)
                    }
                }
                if (isHost && !mine) {
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GButton(
                            if (m.role == "controller") "Забрать управление" else "Дать управление",
                            Modifier.weight(1f).height(42.dp),
                        ) { vm.toggleController(m) }
                        GButton("Убрать", Modifier.height(42.dp), danger = true) { vm.kick(m) }
                    }
                }
            }
        }
        item {
            Msg(s.msg, s.msgOk)
            Spacer(Modifier.height(24.dp))
        }
    }
}
