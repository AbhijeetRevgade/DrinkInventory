package com.example.drinkinventory.data.local

import com.example.drinkinventory.model.Drink
import com.example.drinkinventory.model.Pickup

fun DrinkEntity.toModel() = Drink(
    id = id,
    name = name,
    itemId = itemId,
    priceMinor = priceMinor,
    hsnCode = hsnCode,
    itemCode = itemCode,
    quantity = quantity,
    createdAt = createdAt,
)

fun PickupEntity.toModel() = Pickup(
    id = id,
    drinkId = drinkId,
    drinkName = drinkName,
    itemId = itemId,
    itemCode = itemCode,
    quantity = quantity,
    pickedUpAt = pickedUpAt,
)
