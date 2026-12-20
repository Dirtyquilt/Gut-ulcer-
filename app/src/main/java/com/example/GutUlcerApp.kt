package com.example

import android.app.Application
import com.example.data.local.GutUlcerDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.HealthRepository
import com.example.reminders.ReminderScheduler

class GutUlcerApp : Application() {
    lateinit var database: GutUlcerDatabase
        private set
    lateinit var repository: HealthRepository
        private set
    lateinit var preferencesRepository: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = GutUlcerDatabase.getInstance(this)
        repository = HealthRepository(database)
        preferencesRepository = PreferencesRepository(this)
        ReminderScheduler.ensureChannel(this)
    }
}
