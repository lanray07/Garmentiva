package com.garmentiva.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Public contacts supplied by the project owner; no data is sent automatically. */
object SupportLinks {
    const val EMAIL = "banksmi@mail.com"
    const val SUPPORT = "https://github.com/lanray07/Garmentiva/issues"
    const val PRIVACY = "https://github.com/lanray07/Garmentiva/blob/main/docs/PRIVACY_POLICY.md"
    const val EMAIL_URI = "mailto:banksmi@mail.com"

    fun open(context: Context, target: String) {
        require(target in setOf(SUPPORT, PRIVACY, EMAIL_URI))
        val action = if (target == EMAIL_URI) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
        try {
            context.startActivity(Intent(action, Uri.parse(target)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.external_unavailable, Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, R.string.external_unavailable, Toast.LENGTH_LONG).show()
        }
    }
}
