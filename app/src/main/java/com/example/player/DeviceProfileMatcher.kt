package com.example.player

import com.example.settings.DeviceAudioProfile

data class ResolvedDeviceProfile(
    val profile: DeviceAudioProfile,
    val matchedSpecifically: Boolean
)

object DeviceProfileMatcher {

    private val deviceSlugRegex = Regex("[^a-z0-9]+")

    fun buildDeviceKey(deviceName: String?, routeKey: String): String {
        val cleanName = deviceName?.trim().orEmpty()
        if (cleanName.isEmpty() || routeKey == "SPEAKER" || cleanName.equals("Device Speaker", ignoreCase = true)) {
            return routeKey
        }
        val slug = cleanName.lowercase()
            .replace(deviceSlugRegex, "_")
            .trim('_')
            .take(48)
        return if (slug.isEmpty()) routeKey else "dev_${routeKey.lowercase()}_$slug"
    }

    fun resolveProfile(
        profiles: List<DeviceAudioProfile>,
        activeDeviceKey: String,
        activeDeviceLabel: String,
        activeRouteKey: String
    ): ResolvedDeviceProfile? {
        if (profiles.isEmpty()) return null

        val normalizedKey = activeDeviceKey.trim().lowercase()
        val normalizedLabel = activeDeviceLabel.trim().lowercase()
        val strippedLabel = activeDeviceLabel.substringBeforeLast("(").trim().lowercase()

        // 1. Exact device key match (preferred for Bluetooth headphones, USB DACs, etc.)
        profiles.firstOrNull { it.routeKey.trim().lowercase() == normalizedKey }?.let { exact ->
            return ResolvedDeviceProfile(
                profile = exact,
                matchedSpecifically = exact.isSpecificDevice || exact.routeKey != activeRouteKey
            )
        }

        // 2. Device name match (handles reconnects or same headphones over slightly changed descriptor)
        if (activeRouteKey != "SPEAKER" && strippedLabel.isNotBlank()) {
            profiles.firstOrNull { p ->
                p.isSpecificDevice && (
                    p.routeLabel.trim().lowercase() == normalizedLabel ||
                        p.routeLabel.substringBeforeLast("(").trim().lowercase() == strippedLabel
                    )
            }?.let { byName ->
                return ResolvedDeviceProfile(profile = byName, matchedSpecifically = true)
            }
        }

        // 3. Fallback to broad route type ("USB_DAC", "BLUETOOTH", "WIRED", "SPEAKER")
        return profiles.firstOrNull { it.routeKey == activeRouteKey }?.let { routeFallback ->
            ResolvedDeviceProfile(profile = routeFallback, matchedSpecifically = false)
        }
    }

    fun upsertSpecificDeviceProfile(
        existing: List<DeviceAudioProfile>,
        deviceKey: String,
        deviceLabel: String,
        eqPresetId: String,
        bandLevelsMb: List<Int>,
        preampDb: Float,
        bassBoostStrength: Int,
        virtualizerStrength: Int
    ): List<DeviceAudioProfile> {
        val isGeneric = deviceKey in setOf("SPEAKER", "WIRED", "BLUETOOTH", "USB_DAC")
        val updated = DeviceAudioProfile(
            routeKey = deviceKey,
            routeLabel = deviceLabel.ifBlank { deviceKey },
            eqPresetId = eqPresetId,
            preampDb = preampDb.coerceIn(-6f, 6f),
            bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
            customBandLevelsCsv = bandLevelsMb.joinToString(","),
            virtualizerStrength = virtualizerStrength.coerceIn(0, 1000),
            isSpecificDevice = !isGeneric
        )
        val filtered = existing.filterNot { it.routeKey.equals(deviceKey, ignoreCase = true) }
        return if (isGeneric) {
            filtered + updated
        } else {
            listOf(updated) + filtered
        }
    }

    fun removeSpecificDeviceProfile(
        existing: List<DeviceAudioProfile>,
        deviceKey: String
    ): List<DeviceAudioProfile> {
        if (deviceKey in setOf("SPEAKER", "WIRED", "BLUETOOTH", "USB_DAC")) return existing
        return existing.filterNot { it.routeKey.equals(deviceKey, ignoreCase = true) }
    }

    fun parseBandsCsv(csv: String): List<Int>? {
        val trimmed = csv.trim()
        if (trimmed.isEmpty()) return null
        val list = trimmed.split(",").mapNotNull { it.trim().toIntOrNull() }
        return list.takeIf { it.isNotEmpty() }
    }
}
