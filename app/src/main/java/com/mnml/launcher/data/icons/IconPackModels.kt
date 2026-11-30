package com.mnml.launcher.data.icons

import androidx.compose.runtime.Immutable

/**
 * Icon rendering mode persisted in DataStore.
 */
@Immutable
sealed interface IconStyle {
    data object System : IconStyle
    data object Monochrome : IconStyle
    data class IconPack(val packageName: String) : IconStyle

    fun serialize(): String = when (this) {
        System -> "SYSTEM"
        Monochrome -> "MONOCHROME"
        is IconPack -> "PACK:$packageName"
    }

    companion object {
        fun deserialize(raw: String?): IconStyle = when {
            raw.isNullOrBlank() -> Monochrome
            raw == "SYSTEM" -> System
            raw == "MONOCHROME" -> Monochrome
            raw.startsWith("PACK:") -> {
                val pkg = raw.removePrefix("PACK:").trim()
                if (pkg.isNotEmpty()) IconPack(pkg) else Monochrome
            }
            else -> Monochrome
        }
    }
}

@Immutable
data class InstalledIconPack(
    val packageName: String,
    val label: String
)

data class AppFilterData(
    val componentToDrawable: Map<String, String> = emptyMap(),
    val packageToDrawable: Map<String, String> = emptyMap(),
    val iconBacks: List<String> = emptyList(),
    val iconMask: String? = null,
    val iconUpon: String? = null,
    val scale: Float = 1.0f
)
