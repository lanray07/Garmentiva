package com.garmentiva.app

import android.content.Context
import androidx.compose.runtime.mutableStateOf

fun createPremiumController(context: Context): PremiumController = object : PremiumController {
    override val available = false
    override val state = mutableStateOf(PremiumState())
    override fun connect() = Unit
    override fun restore() = Unit
    override fun close() = Unit
}
