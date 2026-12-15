package com.example.securedialer.sim

import android.telecom.PhoneAccountHandle

data class SimInfo(
    val handle: PhoneAccountHandle,
    val slotIndex: Int, // 0-based
    val carrierName: String,
) {
    val label: String get() = "SIM ${slotIndex + 1} - $carrierName"
}
