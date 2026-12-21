package app.unison.music

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.Json

/** Те же адрес и публичный ключ, что на сайте и в Windows-приложении. */
val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
}

val supa = createSupabaseClient(
    supabaseUrl = "https://sqpiiurmzjijpossklxu.supabase.co",
    supabaseKey = "sb_publishable_aP7X6Agpypv6SeDIEZRpKQ_E-GmQggU",
) {
    defaultSerializer = KotlinXSerializer(json)
    install(Auth)
    install(Postgrest)
    install(Realtime)
}
