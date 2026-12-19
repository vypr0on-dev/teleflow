package com.example

import android.app.Application
import com.example.data.TelegramRepository
import com.example.data.ThemePreferences

class TeleFlowApplication : Application() {
    lateinit var telegramRepository: TelegramRepository
        private set

    lateinit var themePreferences: ThemePreferences
        private set

    override fun onCreate() {
        super.onCreate()
        themePreferences = ThemePreferences(this)
        telegramRepository = TelegramRepository(this)
    }
}
