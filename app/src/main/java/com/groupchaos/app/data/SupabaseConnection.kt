package com.groupchaos.app.data

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest

/** Created only when a future opt-in feature requests it. */
object SupabaseConnection {
    const val URL = "https://vkexkjowwmaruesksouu.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_8z4e9JxSaJ_s8E-kjlvO7A_-V4mYrc8"
    val client by lazy {
        createSupabaseClient(
            supabaseUrl = URL,
            supabaseKey = PUBLISHABLE_KEY
        ) {
            install(Postgrest)
        }
    }
}
