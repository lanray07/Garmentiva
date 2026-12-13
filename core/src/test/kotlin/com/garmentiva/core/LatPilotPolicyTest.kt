package com.garmentiva.core

import org.junit.Assert.*
import org.junit.Test

class LatPilotPolicyTest {
    private val account = "a".repeat(64)
    private val permit = LatPilotPolicy(account, LatPilotPolicy.digest("sdk-owner"), 2000)
    @Test fun requiresExactTrustedBoundOwner() {
        assertTrue(permit.allows(account, "sdk-owner", "sdk-owner", "PRODUCTION", true, 1000))
        for (mode in listOf("SANDBOX", "UNKNOWN", "")) assertFalse(permit.allows(account,"sdk-owner","sdk-owner",mode,true,1000))
        assertFalse(permit.allows(account,"sdk-owner",null,"PRODUCTION",true,1000))
        assertFalse(permit.allows(account,"foreign","foreign","PRODUCTION",true,1000))
        assertFalse(permit.allows("b".repeat(64),"sdk-owner","sdk-owner","PRODUCTION",true,1000))
        assertFalse(permit.allows(account,"sdk-owner","sdk-owner","PRODUCTION",false,1000))
    }
    @Test fun expiredMalformedOrOverlongPermitsFailClosed() {
        for (now in listOf(0L, 2000L, 2001L)) assertFalse(permit.allows(account,"sdk-owner","sdk-owner","PRODUCTION",true,now))
        assertFalse(permit.copy(expiresAt = 1000 + LatPilotPolicy.MAX_SECONDS + 1).allows(account,"sdk-owner","sdk-owner","PRODUCTION",true,1000))
        assertFalse(permit.copy(account="").allows("","sdk-owner","sdk-owner","PRODUCTION",true,1000))
    }
}
