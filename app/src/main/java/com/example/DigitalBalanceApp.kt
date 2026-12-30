package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.repository.BalanceRepository

class DigitalBalanceApp : Application() {
    val repository: BalanceRepository by lazy {
        val db = AppDatabase.getInstance(this)
        BalanceRepository(this, db)
    }
}
