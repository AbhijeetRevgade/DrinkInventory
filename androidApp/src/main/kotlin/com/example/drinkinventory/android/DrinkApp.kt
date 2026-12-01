package com.example.drinkinventory.android

import android.app.Application
import android.content.Context
import com.example.drinkinventory.android.notification.DrinkNotifier
import com.example.drinkinventory.data.local.createAppDatabase
import com.example.drinkinventory.data.repository.DrinkRepository
import com.example.drinkinventory.data.repository.LocalDrinkRepository

class DrinkApp : Application() {
    /** Created once and shared by the whole app. */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        DrinkNotifier.createChannel(this)
    }
}

/**
 * Simple manual dependency injection: builds the database and the repository once.
 * To switch to an API-backed repository later, change only this class.
 */
class AppContainer(context: Context) {
    private val database = createAppDatabase(context)

    val repository: DrinkRepository = LocalDrinkRepository(
        dao = database.inventoryDao(),
        clock = { System.currentTimeMillis() },
    )
}
