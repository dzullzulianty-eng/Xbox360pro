package xendroid.compose.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerGamePresetsTest {
    @Test fun lite_profile_contains_supported_mali_safe_limits() {
        val lite = PerGamePresets.all.firstOrNull { it.id == "lite" }
        assertNotNull("Lite preset missing", lite)
        val values = requireNotNull(lite).values
        assertEquals("96", values["GPU|texture_cache_memory_limit_soft"])
        assertEquals("256", values["GPU|texture_cache_memory_limit_hard"])
        assertEquals("512", values["GPU|texture_skip_top_mip_min_size"])
        assertEquals("true", values["GPU|rt_cache_skip_transfers_for_full_clears"])
        assertEquals("false", values["GPU|clear_memory_page_state"])
        assertEquals("true", values["GPU|half_pixel_offset"])
        // This CVar is exposed globally, not in a per-game preset: native code reads it once.
        assertNotNull(SettingsSchema.byKey["GPU|render_target_height_cap"])
    }

    @Test fun lite_profile_values_match_their_schema_types_and_ranges() {
        val lite = requireNotNull(PerGamePresets.all.firstOrNull { it.id == "lite" })
        val allSettings = SettingsSchema.categories.flatMap { it.settings }
        assertEquals(allSettings.size, allSettings.map { it.key }.toSet().size)
        lite.values.forEach { (key, raw) ->
            val setting = requireNotNull(SettingsSchema.byKey[key])
            when (setting) {
                is Setting.Bool -> assertTrue("Invalid boolean for $key: $raw", raw == "true" || raw == "false")
                is Setting.IntRange -> {
                    val value = raw.toIntOrNull()
                    assertNotNull("Invalid integer for $key: $raw", value)
                    assertTrue("Out-of-range value for $key: $raw", requireNotNull(value) in setting.min..setting.max)
                }
                // An empty list value is the schema's explicit default sentinel (e.g. bilinear/no AA).
                is Setting.ListChoice -> assertTrue(
                    "Unsupported choice for $key: $raw",
                    raw == setting.default || setting.options.any { it.value == raw },
                )
                is Setting.Action -> assertTrue("Action setting cannot be set by Lite: $key", false)
            }
        }
    }

    @Test fun native_global_defaults_match_the_settings_schema() {
        fun intDefault(key: String) = (requireNotNull(SettingsSchema.byKey[key]) as Setting.IntRange).default
        fun boolDefault(key: String) = (requireNotNull(SettingsSchema.byKey[key]) as Setting.Bool).default
        fun choiceDefault(key: String) = (requireNotNull(SettingsSchema.byKey[key]) as Setting.ListChoice).default

        assertEquals(96, intDefault("GPU|texture_cache_memory_limit_soft"))
        assertEquals(256, intDefault("GPU|texture_cache_memory_limit_hard"))
        assertEquals(256, intDefault("GPU|texture_skip_top_mip_min_size"))
        assertEquals(768, intDefault("GPU|render_target_height_cap"))
        assertEquals(true, boolDefault("Vulkan|vulkan_fragment_shading_rate_dynamic"))
        assertEquals(true, boolDefault("Vulkan|thermal_governor"))
        assertEquals(false, boolDefault("Vulkan|vulkan_fragment_shading_rate_alpha_tested"))
        assertEquals("0", choiceDefault("Vulkan|vulkan_fragment_shading_rate"))
    }

    @Test fun lite_profile_only_uses_keys_present_in_settings_schema() {
        val lite = requireNotNull(PerGamePresets.all.firstOrNull { it.id == "lite" })
        lite.values.keys.forEach { key -> assertNotNull("Missing schema key: $key", SettingsSchema.byKey[key]) }
    }
}
