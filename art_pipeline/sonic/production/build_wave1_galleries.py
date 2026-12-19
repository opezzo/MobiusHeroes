#!/usr/bin/env python3
"""
Builds high-resolution Wave 1 Visual Approval Galleries directly from the
actual extracted transparent RGBA production sheets on a dark checkerboard backdrop.

Outputs saved durably to:
  art_pipeline/sonic/production/wave1/galleries/
and mirrored to the active AI Studio artifact directory for immediate review.
"""

import json
import os
import shutil
import subprocess
import tempfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
WAVE1_DIR = os.path.join(ROOT, "art_pipeline", "sonic", "production", "wave1")
REPORT_PATH = os.path.join(WAVE1_DIR, "WAVE1_VALIDATION_REPORT.json")
GALLERY_OUT = os.path.join(WAVE1_DIR, "galleries")
ARTIFACT_DIR = os.path.join(ROOT, ".aistudio", "artifacts", "brain", "73b94c7d-04f9-4674-9e2f-81c84bc288d2")

FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REG = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

CARD_W = 1320
HEADER_H = 128
BG_PAGE = "#0B1020"
BG_CARD = "#131C33"
BORDER = "#2A3B66"
TEXT_MAIN = "#F8FAFC"
TEXT_SUB = "#CBD5E1"
TEXT_MUTED = "#94A3B8"

GALLERY_SPECS = [
    {
        "filename": "sonic_wave1_gallery_01_core_locomotion.png",
        "title": "WAVE 1 APPROVAL GALLERY (1 OF 3) — CORE IDLE & LOCOMOTION (v8 BENCHMARK)",
        "subtitle": "Actual transparent RGBA sheets (320x368 cells, pivot 0.5/1.0, nearest-neighbor). All 4 clips TECH=PASS, status PENDING USER APPROVAL.",
        "clip_ids": ["sonic_idle", "sonic_idle_run", "sonic_mission_run", "sonic_combat_ready"],
    },
    {
        "filename": "sonic_wave1_gallery_02_emotions_a.png",
        "title": "WAVE 1 APPROVAL GALLERY (2 OF 3) — EMOTIONS PART A (v8 BENCHMARK)",
        "subtitle": "Actual transparent RGBA sheets (Sleep 8f, Happy 6f, Sad 6f, Angry 6f, Curious 8f). All 5 clips TECH=PASS, status PENDING USER APPROVAL.",
        "clip_ids": ["sonic_emo_sleep", "sonic_emo_happy", "sonic_emo_sad", "sonic_emo_angry", "sonic_emo_curious"],
    },
    {
        "filename": "sonic_wave1_gallery_03_emotions_b.png",
        "title": "WAVE 1 APPROVAL GALLERY (3 OF 3) — EMOTIONS PART B + NEW CLIPS (v8 BENCHMARK)",
        "subtitle": "Actual transparent RGBA sheets including NEW sonic_emo_afraid & sonic_emo_victory (alias sonic_exit_victory). All 4 clips TECH=PASS, PENDING USER APPROVAL.",
        "clip_ids": ["sonic_emo_surprise", "sonic_emo_afraid", "sonic_emo_low_health", "sonic_emo_victory"],
    },
]


def esc(text: str) -> str:
    return text.replace("\\", "\\\\").replace("'", "\\'").replace("%", "%%")


def make_banner(title: str, subtitle: str, out_path: str) -> None:
    subprocess.run(
        [
            "convert",
            "-size", f"{CARD_W}x96", "xc:#0F1A36",
            "-fill", "#1448A8", "-draw", f"rectangle 0,0 14,96",
            "-font", FONT_BOLD, "-pointsize", "22", "-fill", "#FFFFFF",
            "-annotate", "+30+40", esc(title),
            "-font", FONT_REG, "-pointsize", "15", "-fill", "#93C5FD",
            "-annotate", "+30+72", esc(subtitle),
            "-bordercolor", "#1E3A8A", "-border", "2x2",
            out_path,
        ],
        check=True,
    )


def make_clip_card(clip: dict, out_path: str, tmp: str) -> None:
    sheet_path = os.path.join(ROOT, clip["transparent_sheet"])
    sw, sh = map(int, clip["sheet_size"].split("x"))
    cols, rows = map(int, clip["sheet_grid"].split("x"))

    # Display area fits sheet cleanly inside 1280px wide with preserved aspect ratio
    target_w = 1280
    scale = min(1.0, target_w / sw)
    disp_w = int(round(sw * scale))
    disp_h = int(round(sh * scale))

    # Build dark checkerboard canvas to prove true alpha transparency
    checker = os.path.join(tmp, f"chk_{clip['clip_id']}.png")
    subprocess.run(
        [
            "convert",
            "-size", "32x32", "xc:#162038",
            "-fill", "#1D2A4A",
            "-draw", "rectangle 0,0 15,15 rectangle 16,16 31,31",
            checker,
        ],
        check=True,
    )

    body = os.path.join(tmp, f"body_{clip['clip_id']}.png")
    # Draw subtle cell gridlines + ground baseline guides on checkerboard, then composite sheet
    draw_cmds = []
    cell_dw = disp_w / cols
    cell_dh = disp_h / rows
    for c in range(1, cols):
        x = int(round(c * cell_dw))
        draw_cmds.append(f"line {x},0 {x},{disp_h}")
    for r in range(1, rows):
        y = int(round(r * cell_dh))
        draw_cmds.append(f"line 0,{y} {disp_w},{y}")

    # Subtle cyan ground baseline marker in each row (y = 364/368 of cell height)
    base_cmds = []
    for r in range(rows):
        gy = int(round((r + 364.0 / 368.0) * cell_dh))
        base_cmds.append(f"line 0,{gy} {disp_w},{gy}")

    cmd = [
        "convert",
        "-size", f"{CARD_W}x{disp_h + 24}", f"xc:{BG_CARD}",
        "(",
        "-size", f"{disp_w}x{disp_h}", f"tile:{checker}",
        "-stroke", "#334155", "-strokewidth", "1", "-draw", " ".join(draw_cmds),
        "-stroke", "#0EA5E955", "-strokewidth", "1", "-draw", " ".join(base_cmds),
        "(",
        sheet_path, "-filter", "point", "-resize", f"{disp_w}x{disp_h}!",
        ")",
        "-composite",
        ")",
        "-gravity", "Center",
        "-composite",
        body,
    ]
    subprocess.run(cmd, check=True)

    header = os.path.join(tmp, f"hdr_{clip['clip_id']}.png")
    line1 = f"{clip['clip_id']}   —   {clip['display_name']}   [{clip['category']}]"
    line2 = (
        f"Frames: {clip['frame_count']} unique ({clip['sheet_grid']} grid) @ {clip['fps']} fps · {clip['loop_mode']}   |   "
        f"Cell: {clip['cell_size']} px · Sheet: {clip['sheet_size']} px RGBA · Pivot: (0.5, 1.0)"
    )
    line3 = (
        f"Validation: TECH={clip['technical_validation_status']}   |   Transparent BG: {clip['all_frames_transparent_bg']}   |   "
        f"v8 Palette: {clip['all_frames_v8_palette_match']}   |   Grounded Foot Variance: {clip['grounded_foot_baseline_variance_px']} px"
    )
    line4 = f"Notes: {clip['notes']}"

    subprocess.run(
        [
            "convert",
            "-size", f"{CARD_W}x{HEADER_H}", f"xc:{BG_CARD}",
            "-font", FONT_BOLD, "-pointsize", "20", "-fill", TEXT_MAIN,
            "-annotate", "+20+30", esc(line1),
            "-font", FONT_REG, "-pointsize", "14", "-fill", "#93C5FD",
            "-annotate", "+20+56", esc(line2),
            "-font", FONT_REG, "-pointsize", "14", "-fill", "#86EFAC",
            "-annotate", "+20+80", esc(line3),
            "-font", FONT_REG, "-pointsize", "13", "-fill", TEXT_SUB,
            "-annotate", "+20+106", esc(line4),
            # Right-side status badge: PENDING USER APPROVAL (amber)
            "-fill", "#92400E", "-stroke", "#F59E0B", "-strokewidth", "2",
            "-draw", f"roundrectangle {CARD_W - 268},14 {CARD_W - 18},50 8,8",
            "-stroke", "none", "-font", FONT_BOLD, "-pointsize", "14", "-fill", "#FEF3C7",
            "-annotate", f"+{CARD_W - 252}+37", "PENDING USER APPROVAL",
            header,
        ],
        check=True,
    )

    subprocess.run(
        [
            "convert", header, body, "-append",
            "-bordercolor", BORDER, "-border", "2x2",
            out_path,
        ],
        check=True,
    )


def main():
    report = json.load(open(REPORT_PATH))
    clip_map = {c["clip_id"]: c for c in report["clips"]}
    os.makedirs(GALLERY_OUT, exist_ok=True)
    copy_artifacts = os.path.isdir(ARTIFACT_DIR)

    with tempfile.TemporaryDirectory() as tmp:
        for spec in GALLERY_SPECS:
            parts = []
            banner = os.path.join(tmp, "banner.png")
            make_banner(spec["title"], spec["subtitle"], banner)
            parts.append(banner)

            for cid in spec["clip_ids"]:
                cpath = os.path.join(tmp, f"card_{cid}.png")
                make_clip_card(clip_map[cid], cpath, tmp)
                parts.append(cpath)

            out_path = os.path.join(GALLERY_OUT, spec["filename"])
            cmd = ["convert"]
            for i, p in enumerate(parts):
                cmd.append(p)
                if i < len(parts) - 1:
                    cmd.extend(["-size", f"{CARD_W}x18", f"xc:{BG_PAGE}"])
            cmd.extend([
                "-background", BG_PAGE, "-gravity", "Center", "-append",
                "-bordercolor", BG_PAGE, "-border", "24x24",
                out_path,
            ])
            subprocess.run(cmd, check=True)
            dims = subprocess.check_output(["identify", "-format", "%wx%h", out_path], text=True).strip()
            kb = os.path.getsize(out_path) / 1024.0
            print(f"GALLERY BUILT: {spec['filename']} | {dims} | {kb:.1f} KB")

            if copy_artifacts:
                shutil.copy2(out_path, os.path.join(ARTIFACT_DIR, spec["filename"]))


if __name__ == "__main__":
    main()
