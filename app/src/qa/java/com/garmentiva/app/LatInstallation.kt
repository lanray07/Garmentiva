package com.garmentiva.app

import android.content.Context
import android.content.pm.PackageManager
import com.garmentiva.core.LatPilotPolicy
import java.security.MessageDigest

/** Amazon origin alone is NOT LAT proof. Operator must also verify the active test. */
internal object LatInstallation {
    const val AMAZON_CERT = "8e35b165d5a1dc14c10820cee25ed2c24e9c543ceb2f059b9f5bc93baa672297"
    @Suppress("DEPRECATION")
    fun certificate(context: Context): String {
        val signatures = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        check(signatures?.size == 1)
        return MessageDigest.getInstance("SHA-256").digest(signatures!![0].toByteArray()).joinToString("") { "%02x".format(it) }
    }
    @Suppress("DEPRECATION")
    fun trusted(context: Context): Boolean = runCatching {
        context.packageName == "com.garmentiva.app" && context.resources.getBoolean(R.bool.commercial_lat) &&
            context.packageManager.getInstallerPackageName(context.packageName) == "com.amazon.venezia" &&
            certificate(context) == AMAZON_CERT
    }.getOrDefault(false)
    fun permit(context: Context) = LatPilotPolicy(context.getString(R.string.billing_pilot_account),
        context.getString(R.string.billing_pilot_customer_hash), context.getString(R.string.billing_pilot_expires).toLongOrNull() ?: 0)
}
