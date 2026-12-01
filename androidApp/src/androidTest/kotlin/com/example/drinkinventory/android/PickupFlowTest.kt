package com.example.drinkinventory.android

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.drinkinventory.data.local.AppDatabase
import com.example.drinkinventory.data.repository.LocalDrinkRepository
import com.example.drinkinventory.model.DrinkInput
import com.example.drinkinventory.model.PickupOutcome
import com.example.drinkinventory.model.SaveResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the exact demo script against a real (in-memory) Room database on a device. */
@RunWith(AndroidJUnit4::class)
class PickupFlowTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: LocalDrinkRepository
    private var now = 1_000L

    private val cola = DrinkInput(name = "Cola", itemId = "COLA-500", priceMinor = 4000, hsnCode = "0402", quantity = 2)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder<AppDatabase>(context).build()
        repo = LocalDrinkRepository(db.inventoryDao()) { now++ }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun demoScript_twoUnits_twoScans_thenOutOfStock() = runBlocking {
        val saved = repo.addDrink(cola) as SaveResult.Success
        assertEquals("0402:COLA-500", saved.drink.itemCode)

        val first = repo.recordPickup("0402:COLA-500") as PickupOutcome.Success
        assertEquals(1, first.remainingStock)
        val second = repo.recordPickup("0402:COLA-500") as PickupOutcome.Success
        assertEquals(0, second.remainingStock)
        assertTrue(repo.recordPickup("0402:COLA-500") is PickupOutcome.OutOfStock)

        assertEquals(0, repo.getDrink(saved.drink.id)!!.quantity)
        val history = repo.observePickups().first()
        assertEquals(2, history.size)
        assertTrue("newest first", history[0].pickedUpAt > history[1].pickedUpAt)
    }

    @Test
    fun unknownAndInvalidCodes_changeNothing() = runBlocking {
        val saved = repo.addDrink(cola) as SaveResult.Success

        assertTrue(repo.recordPickup("9999:NOPE") is PickupOutcome.UnknownItem)
        assertTrue(repo.recordPickup("https://example.com") is PickupOutcome.InvalidCode)

        assertEquals(2, repo.getDrink(saved.drink.id)!!.quantity)
        assertEquals(0, repo.observePickups().first().size)
    }

    @Test
    fun addStock_afterOutOfStock_allowsPickupAgain() = runBlocking {
        val saved = repo.addDrink(cola.copy(quantity = 0)) as SaveResult.Success
        assertTrue(repo.recordPickup("0402:COLA-500") is PickupOutcome.OutOfStock)

        val restocked = repo.addStock(saved.drink.id, 3) as SaveResult.Success
        assertEquals(3, restocked.drink.quantity)
        assertTrue(repo.recordPickup("0402:COLA-500") is PickupOutcome.Success)
        assertTrue(repo.addStock(999L, 1) is SaveResult.NotFound)
    }

    @Test
    fun duplicateItemId_isRejected_caseInsensitive() = runBlocking {
        repo.addDrink(cola)
        assertTrue(repo.addDrink(cola.copy(name = "Other")) is SaveResult.DuplicateItemId)
        assertTrue(repo.addDrink(cola.copy(itemId = "cola-500")) is SaveResult.DuplicateItemId)
    }

    @Test
    fun editingCodeChangesQr_andHistorySurvivesDelete() = runBlocking {
        val saved = repo.addDrink(cola) as SaveResult.Success
        repo.recordPickup("0402:COLA-500")

        val edited = repo.updateDrink(saved.drink.id, cola.copy(hsnCode = "2202", quantity = 5)) as SaveResult.Success
        assertEquals("2202:COLA-500", edited.drink.itemCode)
        assertEquals(saved.drink.createdAt, edited.drink.createdAt)
        assertTrue("old code no longer matches", repo.recordPickup("0402:COLA-500") is PickupOutcome.UnknownItem)
        assertTrue(repo.recordPickup("2202:COLA-500") is PickupOutcome.Success)

        assertTrue(repo.deleteDrink(saved.drink.id))
        val history = repo.observePickups().first()
        assertEquals(2, history.size)
        assertEquals("Cola", history.last().drinkName)
        assertEquals("0402:COLA-500", history.last().itemCode)
    }
}
