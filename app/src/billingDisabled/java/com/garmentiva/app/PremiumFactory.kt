package com.garmentiva.app

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource

@Composable fun TesterSignInPanel() = Unit
fun clearTesterSessions(context: Context): Boolean = true
@Composable fun PrivacyDetailText() { Text(stringResource(R.string.privacy_detail)) }

fun createPremiumController(context: Context): PremiumController = object : PremiumController {
    override val available = false
    override val state = mutableStateOf(PremiumState())
    override fun connect() = Unit
    override fun restore() = Unit
    override fun close() = Unit
}
