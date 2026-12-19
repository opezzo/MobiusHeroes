#!/usr/bin/env python3
"""
Packs the 13 approved Wave 1 clips (86 transparent 320x368 RGBA frames) pixel-identically
into 4 GPU-safe (<= 2048x2048) Android drawable-nodpi atlases:
  - sonic_wave1_core_atlas_v1.png  (1920x1840, 28 frames: idle, idle_run, mission_run, combat_ready)
  - sonic_wave1_emo_a_atlas_v1.png (1920x1472, 20 frames: sleep, happy, sad)
  - sonic_wave1_emo_b_atlas_v1.png (1920x1472, 20 frames: angry, curious, surprise)
  - sonic_wave1_emo_c_atlas_v1.png (1920x1104, 18 frames: afraid, low_health, victory)

Zero scaling, zero filtering, zero modification to approved artwork.
Verifies exact pixel-by-pixel identity for every packed frame rect.
"""

import hashlib
import json
import os
import subprocess

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
WAVE1_DIR = os.path.join(ROOT, "art_pipeline", "sonic", "production", "wave1")
FRAMES_DIR = os.path.join(WAVE1_DIR, "frames")
NODPI_DIR = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")

CELL_W = 320
CELL_H = 368
COLS = 6  # 6 * 320 = 1920 px (<= 2048 GPU limit)

ATLAS_LAYOUTS = [
    {
        "resource_name": "sonic_wave1_core_atlas_v1",
        "rows": 5,  # 5 * 368 = 1840 px (30 slots; 28 used)
        "clips": [
            ("sonic_idle", 8),
            ("sonic_idle_run", 8),
            ("sonic_mission_run", 6),
            ("sonic_combat_ready", 6),
        ],
    },
    {
        "resource_name": "sonic_wave1_emo_a_atlas_v1",
        "rows": 4,  # 4 * 368 = 1472 px (24 slots; 20 used)
        "clips": [
            ("sonic_emo_sleep", 8),
            ("sonic_emo_happy", 6),
            ("sonic_emo_sad", 6),
        ],
    },
    {
        "resource_name": "sonic_wave1_emo_b_atlas_v1",
        "rows": 4,  # 4 * 368 = 1472 px (24 slots; 20 used)
        "clips": [
            ("sonic_emo_angry", 6),
            ("sonic_emo_curious", 8),
            ("sonic_emo_surprise", 6),
        ],
    },
    {
        "resource_name": "sonic_wave1_emo_c_atlas_v1",
        "rows": 3,  # 3 * 368 = 1104 px (18 slots; 18 used)
        "clips": [
            ("sonic_emo_afraid", 6),
            ("sonic_emo_low_health", 6),
            ("sonic_emo_victory", 6),
        ],
    },
]


def sha256_file(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for b in iter(lambda: f.read(65536), b""):
            h.update(b)
    return h.hexdigest()


def read_rgba(path: str) -> bytes:
    return subprocess.check_output(["convert", path, "-depth", "8", "rgba:-"])


def main():
    os.makedirs(NODPI_DIR, exist_ok=True)
    atlas_records = []
    clip_rects = {}

    for layout in ATLAS_LAYOUTS:
        res_name = layout["resource_name"]
        atlas_w = COLS * CELL_W
        atlas_h = layout["rows"] * CELL_H
        assert atlas_w <= 2048 and atlas_h <= 2048, f"Atlas {res_name} exceeds 2048px GPU cap"

        out_path = os.path.join(NODPI_DIR, f"{res_name}.png")
        cmd = ["convert", "-size", f"{atlas_w}x{atlas_h}", "xc:none"]

        slot = 0
        expected_placements = []
        for clip_id, count in layout["clips"]:
            rects = []
            for i in range(1, count + 1):
                fp = os.path.join(FRAMES_DIR, clip_id, f"{clip_id}_f{i:02d}.png")
                assert os.path.isfile(fp), f"Missing approved frame {fp}"
                r = slot // COLS
                c = slot % COLS
                x = c * CELL_W
                y = r * CELL_H
                cmd.extend([fp, "-geometry", f"+{x}+{y}", "-composite"])
                rects.append({"x": x, "y": y, "width": CELL_W, "height": CELL_H})
                expected_placements.append((fp, x, y))
                slot += 1
            clip_rects[clip_id] = {
                "atlas_resource_name": res_name,
                "frame_count": count,
                "frames": rects,
            }

        cmd.append("PNG32:" + out_path)
        subprocess.run(cmd, check=True)

        # Verify pixel-exact equality for every placed frame inside the output PNG
        atlas_rgba = read_rgba(out_path)
        assert len(atlas_rgba) == atlas_w * atlas_h * 4
        for fp, x, y in expected_placements:
            fraw = read_rgba(fp)
            for row_y in range(CELL_H):
                a_off = ((y + row_y) * atlas_w + x) * 4
                f_off = row_y * CELL_W * 4
                assert atlas_rgba[a_off : a_off + CELL_W * 4] == fraw[f_off : f_off + CELL_W * 4], (
                    f"Pixel mismatch packing {fp} into {res_name} at ({x},{y})"
                )

        size_bytes = os.path.getsize(out_path)
        atlas_sha = sha256_file(out_path)
        atlas_records.append({
            "resource_name": res_name,
            "path": os.path.relpath(out_path, ROOT),
            "width": atlas_w,
            "height": atlas_h,
            "frames_packed": slot,
            "size_bytes": size_bytes,
            "sha256": atlas_sha,
            "pixel_exact_verified": True,
        })
        print(
            f"PACKED {res_name:26s} | {atlas_w}x{atlas_h} | {slot:2d} frames | "
            f"{size_bytes/1024:.1f} KB | pixelExact=True | sha256={atlas_sha[:16]}..."
        )

    manifest = {
        "wave": "Wave 1 Production Multi-Atlas Pack",
        "total_atlases": len(atlas_records),
        "total_clips": len(clip_rects),
        "total_frames": sum(a["frames_packed"] for a in atlas_records),
        "atlases": atlas_records,
        "clips": clip_rects,
    }
    manifest_out = os.path.join(WAVE1_DIR, "WAVE1_ATLAS_MANIFEST.json")
    with open(manifest_out, "w") as f:
        json.dump(manifest, f, indent=2)
    print(f"MANIFEST WRITTEN: {os.path.relpath(manifest_out, ROOT)}")


if __name__ == "__main__":
    main()
