#!/usr/bin/env python3
"""Static consistency checks for the XenDroid Mali G88 Lite integration."""
from pathlib import Path
import re
import sys
import tomllib

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "src/xendroid-src"
UI = ROOT / "src/xendroid-ui"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"FAIL: {message}")


def text(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def parse_lite(presets_path: Path) -> dict[str, str]:
    source = text(presets_path)
    match = re.search(
        r'GamePreset\(\s*id\s*=\s*"lite"(?P<body>.*?)\n\s*\),\s*GamePreset\(',
        source,
        re.S,
    )
    require(match is not None, f"Lite preset not found in {presets_path}")
    pairs = re.findall(
        r'k\("([^"]+)"\s*,\s*"([^"]+)"\)\s*to\s*"([^"]*)"',
        match.group("body"),
    )
    values = {f"{section}|{name}": value for section, name, value in pairs}
    require(len(values) == len(pairs), f"Duplicate key in Lite preset: {presets_path}")
    return values


def schema_keys(schema_path: Path) -> set[str]:
    source = text(schema_path)
    return {
        f"{section}|{name}"
        for section, name in re.findall(
            r'\b(?:b|i|l)\("([^"]+)"\s*,\s*"([^"]+)"', source
        )
    }


def cvar_default(path: Path, cvar: str, expected: str) -> None:
    source = text(path)
    pattern = rf"\bDEFINE_(?:bool|u?int32)\s*\(\s*{re.escape(cvar)}\s*,\s*{re.escape(expected)}\s*,"
    require(re.search(pattern, source, re.S) is not None,
            f"native default mismatch/missing: {cvar} expected {expected} in {path}")


configs = [
    SRC / "emulator-core/src/main/assets/config/default_config.toml",
    UI / "emulator-core/src/main/assets/config/default_config.toml",
]
parsed = []
for config_path in configs:
    try:
        parsed.append(tomllib.loads(text(config_path)))
    except Exception as exc:
        raise SystemExit(f"FAIL: invalid or duplicate TOML key in {config_path}: {exc}")

for section in ("GPU", "Vulkan"):
    require(parsed[0][section] == parsed[1][section],
            f"default_config.toml {section} section differs between source and UI variants")

gpu = parsed[0]["GPU"]
vulkan = parsed[0]["Vulkan"]
for key, expected in {
    "texture_cache_memory_limit_soft": 96,
    "texture_cache_memory_limit_hard": 256,
    "texture_cache_memory_limit_soft_lifetime": 3,
    "texture_cache_memory_limit_render_to_texture": 24,
    "texture_skip_top_mip_min_size": 256,
    "render_target_height_cap": 768,
    "clear_memory_page_state": False,
    "half_pixel_offset": True,
}.items():
    require(gpu.get(key) == expected, f"GPU default {key}: expected {expected}, got {gpu.get(key)}")
for key, expected in {
    "vulkan_fragment_shading_rate_dynamic": True,
    "thermal_governor": True,
    "vulkan_fragment_shading_rate": 0,
    "vulkan_fragment_shading_rate_alpha_tested": False,
}.items():
    require(vulkan.get(key) == expected, f"Vulkan default {key}: expected {expected}, got {vulkan.get(key)}")

src_presets = SRC / "app/src/main/java/xendroid/compose/settings/PerGamePresets.kt"
ui_presets = UI / "app/src/main/java/xendroid/compose/settings/PerGamePresets.kt"
src_schema = SRC / "app/src/main/java/xendroid/compose/settings/SettingsSchema.kt"
ui_schema = UI / "app/src/main/java/xendroid/compose/settings/SettingsSchema.kt"
src_lite = parse_lite(src_presets)
ui_lite = parse_lite(ui_presets)
require(src_lite == ui_lite, "Lite preset values differ between source and UI variants")
for label, values, schema in (
    ("source", src_lite, src_schema),
    ("UI", ui_lite, ui_schema),
):
    missing = sorted(set(values) - schema_keys(schema))
    require(not missing, f"Lite preset has keys absent from {label} SettingsSchema: {missing}")

require(src_lite.get("GPU|texture_cache_memory_limit_soft") == "96", "Lite soft cache budget must be 96 MB")
require(src_lite.get("GPU|texture_cache_memory_limit_hard") == "256", "Lite hard cache budget must be 256 MB")
require(src_lite.get("GPU|texture_skip_top_mip_min_size") == "512", "Lite top-mip threshold must be 512")
require(src_lite.get("GPU|clear_memory_page_state") == "false", "Lite must keep page-state refresh disabled as authored")
require(src_lite.get("GPU|half_pixel_offset") == "true", "Lite must preserve half-pixel offset")

cpp = SRC / "emulator-core/src/main/cpp/xenia/src/xenia/gpu"
cvar_default(cpp / "texture_cache.cc", "texture_cache_memory_limit_soft", "96")
cvar_default(cpp / "texture_cache.cc", "texture_cache_memory_limit_soft_lifetime", "3")
cvar_default(cpp / "texture_cache.cc", "texture_cache_memory_limit_hard", "256")
cvar_default(cpp / "texture_cache.cc", "texture_cache_memory_limit_render_to_texture", "24")
cvar_default(cpp / "vulkan/vulkan_texture_cache.cc", "texture_skip_top_mip_min_size", "256")
cvar_default(cpp / "render_target_cache.cc", "render_target_height_cap", "768")
cvar_default(cpp / "vulkan/vulkan_command_processor.cc", "thermal_governor", "true")
cvar_default(cpp / "vulkan/vulkan_command_processor.cc", "vulkan_fragment_shading_rate", "0")
cvar_default(cpp / "vulkan/vulkan_command_processor.cc", "vulkan_fragment_shading_rate_alpha_tested", "false")
cvar_default(SRC / "emulator-core/src/main/cpp/xenia/src/xenia/ui/vulkan/vulkan_device.cc",
             "vulkan_fragment_shading_rate_dynamic", "true")

texture_cache = text(cpp / "texture_cache.cc")
require("Texture* next_texture = texture->used_next_;" in texture_cache,
        "texture-cache eviction must save the next LRU pointer before an erase")
require("texture->MarkAsUsed();" not in texture_cache[texture_cache.index("void TextureCache::CompletedSubmissionUpdated"):texture_cache.index("bool TextureCache::RecreateTextureForHostChange")],
        "pinned-texture eviction must not rotate/update usage through MarkAsUsed")
require("pinned_textures_skipped" not in texture_cache,
        "old map-size-based pinned-texture scan remains")
header = text(cpp / "texture_cache.h")
require("friend class TextureCache;" in header,
        "TextureCache friendship for safe LRU traversal is missing")

print("PASS: both TOML files parse and GPU/Vulkan sections match")
print("PASS: Lite preset values match across both app variants")
print("PASS: every Lite key exists in both settings schemas")
print("PASS: native CVar defaults match the shipped settings")
print("PASS: pinned texture eviction walks the LRU once without MarkAsUsed rotation")
