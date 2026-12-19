#!/usr/bin/env python3
"""
Builds high-resolution Sonic Visual Approval Gallery sheets directly from actual
repository artwork (zero generated approximations or superseded-draft mixing).

Outputs:
  - art_pipeline/sonic/galleries/sonic_gallery_*.png
  - Copies into the active AI Studio artifact directory if present
"""
import os
import shutil
import subprocess
import tempfile

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
DRAWABLE_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable")
NODPI_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res", "drawable-nodpi")
OUT_DIR = os.path.join(REPO_ROOT, "art_pipeline", "sonic", "galleries")
ARTIFACT_DIR = os.path.join(
    REPO_ROOT, ".aistudio", "artifacts", "brain", "73b94c7d-04f9-4674-9e2f-81c84bc288d2"
)

CARD_W = 1280
STRIP_H = 714  # 1280 / (1376/768) = 714.4
HEADER_H = 132
MISSING_H = 204
BG_PAGE = "#0B1120"
BG_CARD = "#131D35"
BORDER_COLOR = "#2A3B63"

STATUS_COLORS = {
    "APPROVED": "#22C55E",
    "LOCKED BENCHMARK": "#38BDF8",
    "PENDING USER REVIEW": "#F59E0B",
    "NEEDS CLEANUP": "#F97316",
    "NEEDS GENERATION": "#EF4444",
    "ALIAS REFERENCE": "#A78BFA",
}


def esc(text: str) -> str:
    return text.replace("\\", "\\\\").replace("'", "\\'").replace("%", "%%")


def make_banner(title: str, subtitle: str, out_path: str) -> None:
    subprocess.run(
        [
            "convert",
            "-size",
            f"{CARD_W}x96",
            "xc:#0F172A",
            "-fill",
            "#1E3A8A",
            "-draw",
            f"rectangle 0,90 {CARD_W},96",
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "26",
            "-fill",
            "#F8FAFC",
            "-gravity",
            "NorthWest",
            "-annotate",
            "+24+16",
            esc(title),
            "-font",
            "DejaVu-Sans",
            "-pointsize",
            "15",
            "-fill",
            "#93C5FD",
            "-annotate",
            "+24+56",
            esc(subtitle),
            out_path,
        ],
        check=True,
    )


def make_art_card(entry: dict, out_path: str, tmp_dir: str) -> None:
    src = entry["path"]
    review_status = entry["review_status"]
    badge_color = STATUS_COLORS.get(review_status, "#94A3B8")

    # Resize actual repository artwork cleanly while preserving aspect ratio
    resized = os.path.join(tmp_dir, f"resized_{entry['id']}.png")
    target_h = entry.get("image_h", STRIP_H)
    bg_fill = entry.get("canvas_bg", "#FFFFFF")
    subprocess.run(
        [
            "convert",
            src,
            "-resize",
            f"{CARD_W}x{target_h}",
            "-background",
            bg_fill,
            "-gravity",
            "Center",
            "-extent",
            f"{CARD_W}x{target_h}",
            resized,
        ],
        check=True,
    )

    header = os.path.join(tmp_dir, f"hdr_{entry['id']}.png")
    line1 = f"{entry['name']}  [{entry['id']}]"
    if entry.get("alias_note"):
        line1 += f"  |  {entry['alias_note']}"
    line2 = f"Source: {entry['filename']}  |  Rev: {entry['revision']}  |  Catalog: {entry['catalog_status']}"
    line3 = f"Timing: {entry['frames']}  |  Separation: {entry['separation']}"
    line4 = f"Defects/Notes: {entry['defects']}"

    subprocess.run(
        [
            "convert",
            "-size",
            f"{CARD_W}x{HEADER_H}",
            f"xc:{BG_CARD}",
            "-fill",
            badge_color,
            "-draw",
            f"rectangle 0,0 10,{HEADER_H}",
            "-fill",
            badge_color,
            "-draw",
            f"roundrectangle {CARD_W - 268},12 {CARD_W - 18},44 6,6",
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "14",
            "-fill",
            "#090D16",
            "-gravity",
            "NorthEast",
            "-annotate",
            "+30+20",
            esc(review_status),
            "-gravity",
            "NorthWest",
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "20",
            "-fill",
            "#F8FAFC",
            "-annotate",
            "+24+12",
            esc(line1),
            "-font",
            "DejaVu-Sans-Mono",
            "-pointsize",
            "12.5",
            "-fill",
            "#CBD5E1",
            "-annotate",
            "+24+48",
            esc(line2),
            "-font",
            "DejaVu-Sans-Mono",
            "-pointsize",
            "12.5",
            "-fill",
            "#93C5FD",
            "-annotate",
            "+24+74",
            esc(line3),
            "-font",
            "DejaVu-Sans",
            "-pointsize",
            "13",
            "-fill",
            "#FDE68A" if "OVERLAP" in entry["separation"] or "DEFECT" in entry["defects"].upper() else "#A7F3D0",
            "-annotate",
            "+24+100",
            esc(line4),
            header,
        ],
        check=True,
    )

    subprocess.run(
        [
            "convert",
            header,
            resized,
            "-append",
            "-bordercolor",
            BORDER_COLOR,
            "-border",
            "2x2",
            out_path,
        ],
        check=True,
    )


def make_missing_card(entry: dict, out_path: str) -> None:
    badge_color = STATUS_COLORS["NEEDS GENERATION"]
    line1 = f"{entry['name']}  [{entry['id']}]"
    if entry.get("alias_note"):
        line1 += f"   |   {entry['alias_note']}"
    line2 = f"Source: NONE (MISSING ARTWORK)   |   Rev: None   |   {entry['frames']}   |   Catalog: {entry['catalog_status']}"
    line3 = f"Separation/Usability: N/A (No source sheet)   |   Production Requirement: {entry['defects']}"

    subprocess.run(
        [
            "convert",
            "-size",
            f"{CARD_W}x{MISSING_H}",
            "xc:#1C121D",
            "-fill",
            badge_color,
            "-draw",
            f"rectangle 0,0 10,{MISSING_H}",
            "-stroke",
            "#7F1D1D",
            "-strokewidth",
            "2",
            "-fill",
            "#2A1522",
            "-draw",
            f"roundrectangle 24,108 {CARD_W - 24},{MISSING_H - 18} 8,8",
            "-stroke",
            "none",
            "-fill",
            badge_color,
            "-draw",
            f"roundrectangle {CARD_W - 260},14 {CARD_W - 18},48 6,6",
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "15",
            "-fill",
            "#FFFFFF",
            "-gravity",
            "NorthEast",
            "-annotate",
            "+32+22",
            "NEEDS GENERATION",
            "-gravity",
            "NorthWest",
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "21",
            "-fill",
            "#FCA5A5",
            "-annotate",
            "+24+14",
            esc(line1),
            "-font",
            "DejaVu-Sans-Mono",
            "-pointsize",
            "14",
            "-fill",
            "#E2E8F0",
            "-annotate",
            "+24+48",
            esc(line2),
            "-font",
            "DejaVu-Sans",
            "-pointsize",
            "14",
            "-fill",
            "#FECACA",
            "-annotate",
            "+24+76",
            esc(line3),
            "-font",
            "DejaVu-Sans-Bold",
            "-pointsize",
            "18",
            "-fill",
            "#F87171",
            "-gravity",
            "North",
            "-annotate",
            "+0+128",
            "MISSING ARTWORK — DO NOT INVENT DESIGN BEFORE USER APPROVAL",
            "-bordercolor",
            "#7F1D1D",
            "-border",
            "2x2",
            out_path,
        ],
        check=True,
    )


def make_note_box(title: str, lines: list[str], out_path: str) -> None:
    h = 56 + len(lines) * 24 + 20
    cmd = [
        "convert",
        "-size",
        f"{CARD_W}x{h}",
        "xc:#10182C",
        "-fill",
        "#38BDF8",
        "-draw",
        f"rectangle 0,0 8,{h}",
        "-gravity",
        "NorthWest",
        "-font",
        "DejaVu-Sans-Bold",
        "-pointsize",
        "18",
        "-fill",
        "#7DD3FC",
        "-annotate",
        "+24+16",
        esc(title),
        "-font",
        "DejaVu-Sans-Mono",
        "-pointsize",
        "13",
        "-fill",
        "#CBD5E1",
    ]
    y = 48
    for ln in lines:
        cmd.extend(["-annotate", f"+24+{y}", esc(ln)])
        y += 24
    cmd.extend(["-bordercolor", BORDER_COLOR, "-border", "2x2", out_path])
    subprocess.run(cmd, check=True)


def D(filename: str) -> str:
    return os.path.join(DRAWABLE_DIR, filename)


def N(filename: str) -> str:
    return os.path.join(NODPI_DIR, filename)


GALLERIES = [
    {
        "filename": "sonic_gallery_01_design_turnaround.png",
        "title": "GROUP 01 — CHARACTER DESIGN & TURNAROUND (USER-APPROVED CANONICAL v8)",
        "subtitle": "User-approved sole canonical Sonic benchmark v8 (proportions, #1448A8 palette, quills, style locked) + Phase 2B idle reference slice. 11 obsolete design sheets removed.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_turnaround_v8",
                "name": "Sole Canonical Sonic Character Turnaround Benchmark (USER APPROVED)",
                "filename": "sonic_turnaround_v8_1797652950820.jpg",
                "path": D("sonic_turnaround_v8_1797652950820.jpg"),
                "revision": "v8 (SOLE CANONICAL BENCHMARK; 11 obsolete design/turnaround sheets SUPERSEDED & REMOVED)",
                "frames": "4 views + 3 facial insets + palette",
                "catalog_status": "CANONICAL BENCHMARK",
                "review_status": "APPROVED",
                "separation": "CANONICAL DESIGN & PROPORTION BENCHMARK (BYTE-FOR-BYTE LOCKED)",
                "defects": "None — locked proportions, royal sapphire #1448A8, quill silhouette, face/eyes/gloves/shoes, pixel-art style.",
            },
            {
                "type": "art",
                "id": "sonic_idle_atlas_v1",
                "name": "Phase 2B Production Vertical Slice — Packed Idle Atlas (Temp Production Ref)",
                "filename": "drawable-nodpi/sonic_idle_atlas_v1.png",
                "path": N("sonic_idle_atlas_v1.png"),
                "revision": "v1 (packed from sonic_anim_idle_v3_1797653453716.jpg; preserved as temporary production reference)",
                "frames": "6 frames (320x368 each in 960x736 3x2 grid) @ 8 fps · LOOP",
                "catalog_status": "PACKED_ATLAS",
                "review_status": "APPROVED",
                "separation": "SEPARATED / PHASE 2B VERIFIED SLICE (TEMP REF UNTIL v8 REPLACEMENT)",
                "defects": "None — transparent RGBA, <=1px foot baseline variance, live in HeroAnimatedSprite.",
                "canvas_bg": "#182442",
                "image_h": 736,
            },
            {
                "type": "note",
                "title": "OBSOLETE TURNAROUND & DESIGN SHEETS (11 FILES — SUPERSEDED & REMOVED)",
                "lines": [
                    "1. sonic_design_sheet_1797650594350.jpg               | 7.  sonic_turnaround_v4_1797652715154.jpg",
                    "2. sonic_approval_turnaround_1797651524361.jpg        | 8.  sonic_turnaround_fresh_v5_1797652731132.jpg",
                    "3. sonic_turnaround_final_1797651544266.jpg           | 9.  sonic_turnaround_v6_1797652850977.jpg",
                    "4. sonic_turnaround_approved_draft_1797651563018.jpg  | 10. sonic_turnaround_v7_1797652869731.jpg",
                    "5. sonic_turnaround_clean_v2_1797651577171.jpg        | 11. sonic_turnaround_v9_1797652966980.jpg",
                    "6. sonic_turnaround_v3_1797652699005.jpg              | All 48 sonic_anim_*.jpg strips preserved as temporary references.",
                ],
            },
        ],
    },
    {
        "filename": "sonic_gallery_02a_idle_expressions_1.png",
        "title": "GROUP 02 (PART A) — IDLE, BREATHING & EXPRESSIONS (1 of 2)",
        "subtitle": "Canonical latest-revision strips for sonic_idle, sonic_emo_surprise, sonic_emo_happy, sonic_emo_sad. Superseded drafts excluded.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_idle",
                "name": "Core Idle",
                "filename": "sonic_anim_idle_v3_1797653453716.jpg",
                "path": D("sonic_anim_idle_v3_1797653453716.jpg"),
                "revision": "v3 (supersedes v1, v2)",
                "frames": "6 frames @ 8 fps · LOOP",
                "catalog_status": "PACKED_ATLAS",
                "review_status": "APPROVED",
                "separation": "SEPARATED / USABLE (ALREADY PACKED)",
                "defects": "None — verified in Phase 2B vertical slice.",
            },
            {
                "type": "art",
                "id": "sonic_emo_surprise",
                "name": "Surprise",
                "filename": "sonic_anim_surprise_1797655357574.jpg",
                "path": D("sonic_anim_surprise_1797655357574.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 12 fps · ONCE · aerial=[2,3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "MOSTLY SEPARATED (tight gap f3 hand / f4 quills)",
                "defects": "Taller/finer lineart than idle v3; minor touch between f3 right hand and f4 left quill.",
            },
            {
                "type": "art",
                "id": "sonic_emo_happy",
                "name": "Happy",
                "filename": "sonic_anim_happy_1797655359153.jpg",
                "path": D("sonic_anim_happy_1797655359153.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 12 fps · ONCE · aerial=[2,3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3 fist touches f4 leg)",
                "defects": "DEFECT: Frame 3 raised fist overlaps frame 4 leg; taller lineart scale than idle v3.",
            },
            {
                "type": "art",
                "id": "sonic_emo_sad",
                "name": "Sad",
                "filename": "sonic_anim_sad_1797655360930.jpg",
                "path": D("sonic_anim_sad_1797655360930.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 7 fps · LOOP",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean separation; taller/finer lineart proportion cluster than idle v3.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_02b_idle_expressions_2.png",
        "title": "GROUP 02 (PART B) — IDLE, BREATHING & EXPRESSIONS (2 of 2)",
        "subtitle": "Canonical latest-revision strips for sonic_emo_angry, sonic_emo_curious, sonic_emo_low_health, sonic_emo_sleep + missing sonic_emo_afraid.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_emo_angry",
                "name": "Angry",
                "filename": "sonic_anim_angry_1797655363276.jpg",
                "path": D("sonic_anim_angry_1797655363276.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 10 fps · HOLD(f5) · dust=[2]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Tiny baked dust specks around frame 3 feet (strip during extraction for live biome dust).",
            },
            {
                "type": "art",
                "id": "sonic_emo_curious",
                "name": "Curious",
                "filename": "sonic_anim_curious_v3_1797655712327.jpg",
                "path": D("sonic_anim_curious_v3_1797655712327.jpg"),
                "revision": "v3 (supersedes v1, v2)",
                "frames": "6 frames @ 9 fps · LOOP · dust=[2,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean separation matching v8 turnaround proportions (taller than idle v3 pixel cluster).",
            },
            {
                "type": "art",
                "id": "sonic_emo_low_health",
                "name": "Low Health",
                "filename": "sonic_anim_low_health_1797655832904.jpg",
                "path": D("sonic_anim_low_health_1797655832904.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 8 fps · LOOP",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "None — matches compact pixel-art scale of sonic_idle v3 cleanly.",
            },
            {
                "type": "art",
                "id": "sonic_emo_sleep",
                "name": "Sleep",
                "filename": "sonic_anim_sleep_1797655829268.jpg",
                "path": D("sonic_anim_sleep_1797655829268.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 5 fps · LOOP",
                "catalog_status": "NEEDS_CLEANUP",
                "review_status": "NEEDS CLEANUP",
                "separation": "SEPARATED (POSE / DESIGN CLEANUP NEEDED)",
                "defects": "DEFECT: Standing arms-crossed pose with inconsistent f2 arm drop behind back; weak sleep silhouette.",
            },
            {
                "type": "missing",
                "id": "sonic_emo_afraid",
                "name": "Afraid",
                "frames": "6 frames @ 10 fps · LOOP",
                "catalog_status": "PENDING_GENERATION",
                "defects": "6-pose apprehensive/bracing expression loop matching locked Sonic v8 benchmark.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_03_running_movement.png",
        "title": "GROUP 03 — RUNNING, TRAVERSAL & MOVEMENT",
        "subtitle": "Canonical latest-revision strips for sonic_idle_run and sonic_mission_run. Traversal entrances/exits cross-referenced in Group 07.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_idle_run",
                "name": "Idle Jog",
                "filename": "sonic_anim_idle_run_v2_1797653637631.jpg",
                "path": D("sonic_anim_idle_run_v2_1797653637631.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 12 fps · LOOP · dust=[1,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "None — crisp pixel-art density matching sonic_idle v3; clean horizontal gaps.",
            },
            {
                "type": "art",
                "id": "sonic_mission_run",
                "name": "Mission Sprint",
                "filename": "sonic_anim_mission_run_1797653392188.jpg",
                "path": D("sonic_anim_mission_run_1797653392188.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 14 fps · LOOP · dust=[0,3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3-f4 & f5-f6 touch)",
                "defects": "DEFECT: Frame 3 glove/quills overlap frame 4 trailing shoe; frame 5-6 tight touch. Needs extraction cleanup.",
            },
            {
                "type": "note",
                "title": "MOVEMENT-RELATED ENTRANCE / EXIT CLIPS (MISSING ARTWORK — DETAILED IN GROUP 07 & GROUP 10)",
                "lines": [
                    "- sonic_enter_battle       (6f @ 14fps · ONCE · dust=[3,4])             -> NEEDS GENERATION",
                    "- sonic_enter_deployment   (6f @ 14fps · ONCE · aerial=[1,2], dust=[3]) -> NEEDS GENERATION",
                    "- sonic_exit_withdraw      (6f @ 14fps · ONCE · dust=[1,2])             -> NEEDS GENERATION",
                ],
            },
        ],
    },
    {
        "filename": "sonic_gallery_04a_combat_defense.png",
        "title": "GROUP 04 (PART A) — COMBAT-READY & DEFENSE (1 of 3)",
        "subtitle": "Canonical latest-revision strips for sonic_combat_ready, sonic_def_guard, sonic_def_dodge + missing sonic_enter_to_combat_ready.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_combat_ready",
                "name": "Combat Ready",
                "filename": "sonic_anim_combat_ready_v4_1797653471435.jpg",
                "path": D("sonic_anim_combat_ready_v4_1797653471435.jpg"),
                "revision": "v4 (supersedes v1, v2, v3)",
                "frames": "6 frames @ 8 fps · LOOP",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "None — matches sonic_idle v3 pixel density cleanly with well-spaced stance poses.",
            },
            {
                "type": "art",
                "id": "sonic_def_guard",
                "name": "Guard",
                "filename": "sonic_anim_guard_v2_1797654085888.jpg",
                "path": D("sonic_anim_guard_v2_1797654085888.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 12 fps · HOLD(f2) · HEX_GUARD_PANE · dust=[3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "None — clean pixel-art separation; pairs with live Stage 4 HEX_GUARD_PANE glass shield.",
            },
            {
                "type": "art",
                "id": "sonic_def_dodge",
                "name": "Dodge",
                "filename": "sonic_anim_dodge_v2_1797654460066.jpg",
                "path": D("sonic_anim_dodge_v2_1797654460066.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 16 fps · ONCE · REFRACTION_GHOST · aerial=[3] · dust=[4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Minor baked dust dots around frame 4-5 feet (strip cleanly during extraction).",
            },
            {
                "type": "missing",
                "id": "sonic_enter_to_combat_ready",
                "name": "To Combat Ready",
                "frames": "6 frames @ 12 fps · ONCE",
                "catalog_status": "PENDING_GENERATION",
                "defects": "6-pose transition from neutral idle into combat-ready stance matching locked Sonic v8.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_04b_hit_knockback.png",
        "title": "GROUP 04 (PART B) — HIT REACTIONS & KNOCKBACK (2 of 3)",
        "subtitle": "Canonical latest-revision strips for light hit, heavy hit, powerful hit, knockback, and knockback land.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_react_hit_light",
                "name": "Light Hit",
                "filename": "sonic_anim_light_hit_v2_1797654081706.jpg",
                "path": D("sonic_anim_light_hit_v2_1797654081706.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 14 fps · ONCE · IMPACT_SHARD_LIGHT",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean separation; taller v8 turnaround proportion cluster.",
            },
            {
                "type": "art",
                "id": "sonic_react_hit_heavy",
                "name": "Heavy Hit",
                "filename": "sonic_anim_hit_heavy_1797653396494.jpg",
                "path": D("sonic_anim_hit_heavy_1797653396494.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 12 fps · ONCE · IMPACT_SHARD_HEAVY · dust=[2,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3-f4 shoes overlap)",
                "defects": "DEFECT: Frame 3 trailing shoe overlaps frame 4 shoe + baked dust dots between f3-f4.",
            },
            {
                "type": "art",
                "id": "sonic_react_hit_powerful",
                "name": "Powerful Hit",
                "filename": "sonic_anim_powerful_hit_1797654043512.jpg",
                "path": D("sonic_anim_powerful_hit_1797654043512.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 14 fps · ONCE · IMPACT_SHARD_POWERFUL · aerial=[1,2]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f2-f3 & f3-f4 overlap)",
                "defects": "DEFECT: Frame 2 hand touches f3 quills; frame 3 shoe overlaps f4 shoe; f5 glove touches f6 leg.",
            },
            {
                "type": "art",
                "id": "sonic_react_knockback",
                "name": "Knockback",
                "filename": "sonic_anim_knockback_v2_1797654083451.jpg",
                "path": D("sonic_anim_knockback_v2_1797654083451.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 14 fps · ONCE · aerial=[1,2,3,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3 overlaps f4 vertically)",
                "defects": "DEFECT: Frame 3 aerial pose overlaps frame 4 head/quills vertically; needs pose separation.",
            },
            {
                "type": "art",
                "id": "sonic_react_knockback_land",
                "name": "Knockback Land",
                "filename": "sonic_anim_knockback_land_v2_1797654084861.jpg",
                "path": D("sonic_anim_knockback_land_v2_1797654084861.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 14 fps · ONCE · dust=[0,1,2]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Minor baked dust puffs on frames 1-2 (strip cleanly during extraction so live biome dust renders).",
            },
        ],
    },
    {
        "filename": "sonic_gallery_04c_stun_knockdown_recovery.png",
        "title": "GROUP 04 (PART C) — STUN, KNOCKDOWN & RECOVERY (3 of 3)",
        "subtitle": "Canonical latest-revision strips for stunned, knockdown, unconscious, recover stun, and recover knockdown.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_react_stunned",
                "name": "Stunned",
                "alias_note": "Alias: sonic_status_stunned",
                "filename": "sonic_anim_stunned_1797655082748.jpg",
                "path": D("sonic_anim_stunned_1797655082748.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 8 fps · LOOP",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE (tight gap f4-f5)",
                "defects": "Very tight clearance between f4 glove and f5 quills; taller v8 proportion cluster.",
            },
            {
                "type": "art",
                "id": "sonic_react_knockdown",
                "name": "Knockdown",
                "filename": "sonic_anim_knockdown_v3_1797655136102.jpg",
                "path": D("sonic_anim_knockdown_v3_1797655136102.jpg"),
                "revision": "v3 (supersedes v1, v2)",
                "frames": "6 frames @ 12 fps · ONCE · aerial=[1,2] · dust=[3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Small canvas scale (normalize to idle height); baked dust on f4 and tiny dizzy swirl on f6.",
            },
            {
                "type": "art",
                "id": "sonic_react_unconscious",
                "name": "Unconscious",
                "alias_note": "Alias: sonic_status_unconscious",
                "filename": "sonic_anim_unconscious_v3_1797655136256.jpg",
                "path": D("sonic_anim_unconscious_v3_1797655136256.jpg"),
                "revision": "v3 (supersedes v1, v2)",
                "frames": "4 frames @ 4 fps · LOOP",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean 4-frame lying cycle; normalize horizontal/vertical scale to match upright Sonic frames.",
            },
            {
                "type": "art",
                "id": "sonic_react_recover_stun",
                "name": "Recover Stun",
                "filename": "sonic_anim_recover_stun_v2_1797655112389.jpg",
                "path": D("sonic_anim_recover_stun_v2_1797655112389.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 14 fps · ONCE",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean separation; taller v8 turnaround proportion cluster.",
            },
            {
                "type": "art",
                "id": "sonic_react_recover_knockdown",
                "name": "Recover Knockdown",
                "filename": "sonic_anim_recover_knockdown_1797655088172.jpg",
                "path": D("sonic_anim_recover_knockdown_1797655088172.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 14 fps · ONCE · aerial=[2,3] · dust=[4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Minor baked dust specks at frame 5 feet (strip cleanly during extraction).",
            },
        ],
    },
    {
        "filename": "sonic_gallery_05_standard_attacks.png",
        "title": "GROUP 05 — STANDARD ATTACKS",
        "subtitle": "Canonical latest-revision strips for Sonic standard moves h01_m1 and h01_m2 ([TBD] move hooks preserved).",
        "cards": [
            {
                "type": "art",
                "id": "sonic_atk_h01_m1",
                "name": "Momentum Strike [TBD]",
                "alias_note": "Linked Move: h01_m1",
                "filename": "sonic_anim_h01_m1_1797653613257.jpg",
                "path": D("sonic_anim_h01_m1_1797653613257.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 14 fps · ONCE · SLASH_CRESCENT · dust=[1,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Faint baked motion arc under frame 3 kick (strip cleanly so Stage 4 SLASH_CRESCENT renders live).",
            },
            {
                "type": "art",
                "id": "sonic_atk_h01_m2",
                "name": "Vector Surge [TBD]",
                "alias_note": "Linked Move: h01_m2",
                "filename": "sonic_anim_h01_m2_1797653615319.jpg",
                "path": D("sonic_anim_h01_m2_1797653615319.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 14 fps · ONCE · CHEVRON_SURGE · dust=[1,3]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3-f4 & f4-f5 touch)",
                "defects": "DEFECT: Baked cyan sparkles & eye-glow on f3-f4 (must strip for Glass VFX) + tight f3/f4/f5 limb overlap.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_06_ultimate_attacks.png",
        "title": "GROUP 06 — ULTIMATE ATTACKS",
        "subtitle": "Canonical latest-revision strip for Sonic ultimate move h01_ult ([TBD] move hook preserved).",
        "cards": [
            {
                "type": "art",
                "id": "sonic_atk_h01_ult",
                "name": "Overdrive Volley [TBD]",
                "alias_note": "Linked Move: h01_ult",
                "filename": "sonic_anim_h01_ult_v2_1797653638540.jpg",
                "path": D("sonic_anim_h01_ult_v2_1797653638540.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 16 fps · ONCE · ORBIT_SHATTER_VOLLEY · aerial=[2,3] · dust=[0,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "SEPARATED / USABLE",
                "defects": "Clean pixel-art separation matching sonic_idle v3; tiny baked dust specks on f5 landing (strip cleanly).",
            },
        ],
    },
    {
        "filename": "sonic_gallery_07_victory_defeat_mission.png",
        "title": "GROUP 07 — VICTORY, DEFEAT & MISSION ANIMATIONS",
        "subtitle": "2 existing strips (S-Rank Victory + Defeat cleanup candidate) and 7 clearly labeled missing-artwork entries.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_win_s_rank",
                "name": "S-Rank Victory",
                "filename": "sonic_anim_s_rank_v2_1797653435057.jpg",
                "path": D("sonic_anim_s_rank_v2_1797653435057.jpg"),
                "revision": "v2 (supersedes v1)",
                "frames": "6 frames @ 14 fps · ONCE · S_RANK_PRISM_GLINT",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "PENDING USER REVIEW",
                "separation": "OVERLAP / CLEANUP NEEDED (f3-f4 & f4-f5 touch)",
                "defects": "DEFECT: Frame 3 shoe touches f4 quills; frame 4 touches f5 trailing shoe. Needs cleanup during extraction.",
            },
            {
                "type": "art",
                "id": "sonic_emo_defeat",
                "name": "Defeat",
                "filename": "sonic_anim_defeat_1797655831811.jpg",
                "path": D("sonic_anim_defeat_1797655831811.jpg"),
                "revision": "v1 (only revision)",
                "frames": "6 frames @ 10 fps · HOLD(f5) · dust=[2]",
                "catalog_status": "NEEDS_CLEANUP",
                "review_status": "NEEDS CLEANUP",
                "separation": "SEPARATED (SEQUENCE CONTINUITY DEFECT)",
                "defects": "DEFECT: Sonic kneels in f3, stands back up in f4-f5, then kneels again in f6; plus baked dust dots at f3.",
            },
            {
                "type": "missing",
                "id": "sonic_emo_victory",
                "name": "Victory",
                "alias_note": "Alias: sonic_exit_victory",
                "frames": "6 frames @ 12 fps · ONCE · aerial=[2]",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame celebratory victory pose sequence (shared by sonic_exit_victory alias).",
            },
            {
                "type": "missing",
                "id": "sonic_win_standard",
                "name": "Standard Completion",
                "frames": "6 frames @ 12 fps · ONCE",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame standard mission-clear sequence distinct from S-Rank Victory.",
            },
            {
                "type": "missing",
                "id": "sonic_enter_battle",
                "name": "Battle Entrance",
                "frames": "6 frames @ 14 fps · ONCE · dust=[3,4]",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame high-speed battle dash-in & skid arrival (no baked dust).",
            },
            {
                "type": "missing",
                "id": "sonic_enter_deployment",
                "name": "Deployment",
                "frames": "6 frames @ 14 fps · ONCE · aerial=[1,2] · dust=[3]",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame aerial drop-in & landing deployment sequence.",
            },
            {
                "type": "missing",
                "id": "sonic_exit_defeat",
                "name": "Defeat Exit",
                "frames": "6 frames @ 12 fps · ONCE",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame post-defeat retreat/warp-out exit sequence.",
            },
            {
                "type": "missing",
                "id": "sonic_exit_withdraw",
                "name": "Withdraw",
                "frames": "6 frames @ 14 fps · ONCE · dust=[1,2]",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame tactical retreat dash-out exit sequence.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_08_status_effects.png",
        "title": "GROUP 08 — STATUS EFFECTS (3 MISSING UNIQUE + 2 ALIAS REFERENCES)",
        "subtitle": "Burned, Poisoned, and Frozen require new artwork. Stunned and Unconscious are shared catalog aliases shown for reference.",
        "cards": [
            {
                "type": "missing",
                "id": "sonic_status_burned",
                "name": "Burned",
                "frames": "6 frames @ 10 fps · LOOP · STATUS_BURNED (live Glass VFX)",
                "catalog_status": "PENDING_GENERATION",
                "defects": "6-pose heat-flinch/pat-down loop; NO baked fire/embers (Stage 4 STATUS_BURNED renders live).",
            },
            {
                "type": "missing",
                "id": "sonic_status_poisoned",
                "name": "Poisoned",
                "frames": "6 frames @ 8 fps · LOOP · STATUS_POISONED (live Glass VFX)",
                "catalog_status": "PENDING_GENERATION",
                "defects": "6-pose nauseous/slumped sway loop; NO baked bubbles/gas (Stage 4 STATUS_POISONED renders live).",
            },
            {
                "type": "missing",
                "id": "sonic_status_frozen",
                "name": "Frozen",
                "frames": "6 frames @ 6 fps · HOLD(f2) · STATUS_FROZEN (live Glass VFX)",
                "catalog_status": "PENDING_GENERATION",
                "defects": "6-pose stiffened shiver-lock pose holding on f2; NO baked ice shell (Stage 4 STATUS_FROZEN renders live).",
            },
            {
                "type": "art",
                "id": "sonic_status_stunned",
                "name": "Status: Stunned (Alias -> sonic_react_stunned)",
                "alias_note": "Shared Catalog Alias",
                "filename": "sonic_anim_stunned_1797655082748.jpg",
                "path": D("sonic_anim_stunned_1797655082748.jpg"),
                "revision": "v1 (via sonic_react_stunned)",
                "frames": "6 frames @ 8 fps · LOOP",
                "catalog_status": "ALIAS -> APPROVED_PREVIEW",
                "review_status": "ALIAS REFERENCE",
                "separation": "SEPARATED / USABLE (shared with Group 04C)",
                "defects": "Review under canonical clip sonic_react_stunned.",
            },
            {
                "type": "art",
                "id": "sonic_status_unconscious",
                "name": "Status: Unconscious (Alias -> sonic_react_unconscious)",
                "alias_note": "Shared Catalog Alias",
                "filename": "sonic_anim_unconscious_v3_1797655136256.jpg",
                "path": D("sonic_anim_unconscious_v3_1797655136256.jpg"),
                "revision": "v3 (via sonic_react_unconscious)",
                "frames": "4 frames @ 4 fps · LOOP",
                "catalog_status": "ALIAS -> APPROVED_PREVIEW",
                "review_status": "ALIAS REFERENCE",
                "separation": "SEPARATED / USABLE (shared with Group 04C)",
                "defects": "Review under canonical clip sonic_react_unconscious.",
            },
        ],
    },
    {
        "filename": "sonic_gallery_09_support_team.png",
        "title": "GROUP 09 — SUPPORT & TEAM INTERACTIONS (ALL 4 MISSING)",
        "subtitle": "All four support actions await user-approved production generation. Live Stage 4 SUPPORT_HALO VFX remains separate.",
        "cards": [
            {
                "type": "missing",
                "id": "sonic_support_heal_ally",
                "name": "Heal Ally",
                "frames": "6 frames @ 12 fps · ONCE · SUPPORT_HALO",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame encouraging/restorative gesture sequence (no baked healing aura).",
            },
            {
                "type": "missing",
                "id": "sonic_support_shield_ally",
                "name": "Shield Ally",
                "frames": "6 frames @ 12 fps · ONCE · SUPPORT_HALO",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame protective barrier-projecting stance (no baked glass shield).",
            },
            {
                "type": "missing",
                "id": "sonic_support_boost_ally",
                "name": "Boost Ally",
                "frames": "6 frames @ 12 fps · ONCE · SUPPORT_HALO",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame kinetic rally/speed-up cheer sequence (no baked sparkles).",
            },
            {
                "type": "missing",
                "id": "sonic_support_revive_ally",
                "name": "Revive Ally",
                "frames": "6 frames @ 12 fps · ONCE · SUPPORT_HALO",
                "catalog_status": "PENDING_GENERATION",
                "defects": "Unique 6-frame urgent rally/revival gesture sequence (no baked rays).",
            },
        ],
    },
    {
        "filename": "sonic_gallery_10_cleanup_and_missing.png",
        "title": "GROUP 10 — CLEANUP & MISSING-ARTWORK CANDIDATES",
        "subtitle": "2 catalog NEEDS_CLEANUP strips + top overlap/baked-VFX cleanup candidates discovered in visual audit + complete 15-clip missing list.",
        "cards": [
            {
                "type": "art",
                "id": "sonic_emo_sleep",
                "name": "CLEANUP #1 (Catalog NEEDS_CLEANUP) — Sleep",
                "filename": "sonic_anim_sleep_1797655829268.jpg",
                "path": D("sonic_anim_sleep_1797655829268.jpg"),
                "revision": "v1",
                "frames": "6 frames @ 5 fps · LOOP",
                "catalog_status": "NEEDS_CLEANUP",
                "review_status": "NEEDS CLEANUP",
                "separation": "SEPARATED (POSE / SILHOUETTE REVISION NEEDED)",
                "defects": "DEFECT: Standing arms-crossed pose with inconsistent f2 arm drop behind back; weak sleep read.",
            },
            {
                "type": "art",
                "id": "sonic_emo_defeat",
                "name": "CLEANUP #2 (Catalog NEEDS_CLEANUP) — Defeat",
                "filename": "sonic_anim_defeat_1797655831811.jpg",
                "path": D("sonic_anim_defeat_1797655831811.jpg"),
                "revision": "v1",
                "frames": "6 frames @ 10 fps · HOLD(f5) · dust=[2]",
                "catalog_status": "NEEDS_CLEANUP",
                "review_status": "NEEDS CLEANUP",
                "separation": "SEPARATED (SEQUENCE CONTINUITY DEFECT)",
                "defects": "DEFECT: Kneels on f3, stands back up on f4-f5, kneels again on f6; plus baked dust dots at f3.",
            },
            {
                "type": "art",
                "id": "sonic_atk_h01_m2",
                "name": "AUDIT CLEANUP #3 (Baked VFX + Overlap) — Vector Surge [TBD]",
                "filename": "sonic_anim_h01_m2_1797653615319.jpg",
                "path": D("sonic_anim_h01_m2_1797653615319.jpg"),
                "revision": "v1",
                "frames": "6 frames @ 14 fps · ONCE · CHEVRON_SURGE",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "NEEDS CLEANUP",
                "separation": "OVERLAP / BAKED VFX CLEANUP NEEDED",
                "defects": "DEFECT: Baked cyan sparkles & eye glow on f3-f4 + limb touch across f3-f4-f5.",
            },
            {
                "type": "art",
                "id": "sonic_react_knockback",
                "name": "AUDIT CLEANUP #4 (Vertical Pose Overlap) — Knockback",
                "filename": "sonic_anim_knockback_v2_1797654083451.jpg",
                "path": D("sonic_anim_knockback_v2_1797654083451.jpg"),
                "revision": "v2",
                "frames": "6 frames @ 14 fps · ONCE · aerial=[1,2,3,4]",
                "catalog_status": "APPROVED_PREVIEW",
                "review_status": "NEEDS CLEANUP",
                "separation": "OVERLAP / CLEANUP NEEDED (f3 overlaps f4)",
                "defects": "DEFECT: Aerial frame 3 overlaps frame 4 head/quills vertically; requires clean re-spacing.",
            },
            {
                "type": "note",
                "title": "ADDITIONAL EXTRACTION-CLEANUP STRIPS (OVERLAP / BAKED SPECKS) + ALL 15 MISSING CLIPS",
                "lines": [
                    "OVERLAP CLEANUP ALSO FLAGGED DURING VISUAL AUDIT (5 strips):",
                    "  - sonic_emo_happy (v1): f3 fist overlaps f4 leg           | sonic_mission_run (v1): f3 glove/quills overlap f4 shoe",
                    "  - sonic_react_hit_heavy (v1): f3-f4 shoes overlap + dust  | sonic_react_hit_powerful (v1): f2-f3 & f3-f4 limb overlap",
                    "  - sonic_win_s_rank (v2): f3 shoe touches f4 quills, f4-f5 touch",
                    "MINOR BAKED-DUST / SCALE NORMALIZATION NOTES: sonic_emo_angry, sonic_def_dodge, sonic_react_knockback_land,",
                    "  sonic_react_knockdown (small scale + f6 swirl), sonic_react_recover_knockdown, sonic_atk_h01_m1 (f3 kick arc), sonic_atk_h01_ult.",
                    "--------------------------------------------------------------------------------------------------------------",
                    "ALL 15 MISSING ARTWORK CLIPS (NEEDS GENERATION — NO SOURCE STRIP IN REPOSITORY):",
                    "  1. sonic_emo_afraid           6. sonic_support_heal_ally    11. sonic_enter_deployment",
                    "  2. sonic_emo_victory          7. sonic_support_shield_ally  12. sonic_enter_to_combat_ready",
                    "  3. sonic_status_burned        8. sonic_support_boost_ally   13. sonic_exit_defeat",
                    "  4. sonic_status_poisoned      9. sonic_support_revive_ally  14. sonic_exit_withdraw",
                    "  5. sonic_status_frozen       10. sonic_enter_battle         15. sonic_win_standard",
                ],
            },
        ],
    },
]


def build_all() -> None:
    raw_dir = os.path.join(OUT_DIR, "raw_inspect")
    if os.path.isdir(raw_dir):
        shutil.rmtree(raw_dir)
    os.makedirs(OUT_DIR, exist_ok=True)
    copy_to_artifacts = os.path.isdir(ARTIFACT_DIR)

    with tempfile.TemporaryDirectory() as tmp:
        for spec in GALLERIES:
            parts = []
            banner = os.path.join(tmp, "banner.png")
            make_banner(spec["title"], spec["subtitle"], banner)
            parts.append(banner)

            for idx, card in enumerate(spec["cards"]):
                cpath = os.path.join(tmp, f"card_{idx}.png")
                if card["type"] == "art":
                    make_art_card(card, cpath, tmp)
                elif card["type"] == "missing":
                    make_missing_card(card, cpath)
                elif card["type"] == "note":
                    make_note_box(card["title"], card["lines"], cpath)
                parts.append(cpath)

            out_path = os.path.join(OUT_DIR, spec["filename"])
            cmd = ["convert"]
            for i, p in enumerate(parts):
                cmd.append(p)
                if i < len(parts) - 1:
                    cmd.extend(["-size", f"{CARD_W}x18", f"xc:{BG_PAGE}"])
            cmd.extend(
                [
                    "-background",
                    BG_PAGE,
                    "-gravity",
                    "Center",
                    "-append",
                    "-bordercolor",
                    BG_PAGE,
                    "-border",
                    "24x24",
                    out_path,
                ]
            )
            subprocess.run(cmd, check=True)
            size_kb = os.path.getsize(out_path) / 1024.0
            dims = subprocess.check_output(["identify", "-format", "%wx%h", out_path], text=True).strip()
            print(f"BUILT {spec['filename']} | {dims} | {size_kb:.1f} KB")

            if copy_to_artifacts:
                shutil.copy2(out_path, os.path.join(ARTIFACT_DIR, spec["filename"]))


if __name__ == "__main__":
    build_all()
