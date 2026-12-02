package com.example.data.remote

import com.example.BuildConfig

object SupabaseConfig {
    const val REDIRECT_URI = "sorevia://auth/callback"

    val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") &&
            !baseUrl.contains("your-project-id.supabase.co", ignoreCase = true) &&
            anonKey.isNotBlank() &&
            anonKey != "YOUR_SUPABASE_ANON_KEY"
}
