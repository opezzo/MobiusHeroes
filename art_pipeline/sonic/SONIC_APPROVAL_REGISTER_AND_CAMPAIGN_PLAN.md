# Mobius Heroes — Sonic Approval Register & Consolidated Production Campaign Plan

**Baseline Commit:** `1e84fa1626c55a7785143fe2ec4ef5a034b2de38`
**Previous Production Checkpoint:** `49245827e085014fc81b2285060a500ee83e25c7`
**Locked Character Benchmark:** `app/src/main/res/drawable/sonic_turnaround_v8_1797652950820.jpg` (NOT subject to redesign approval)
**Approved Production Vertical Slice:** `sonic_idle` (`app/src/main/res/drawable-nodpi/sonic_idle_atlas_v1.png`, 960×736 RGBA, 6× 320×368 frames)

> **Approval Governance Rule:** Old `APPROVED_PREVIEW` catalog statuses are **NOT** treated as final artistic approval. No user approval status is changed without explicit user sign-off, and no new final Sonic artwork will be generated until the user reviews the visual gallery sheets.

---

## 1. Visual Approval Gallery Sheets (10 Groups / 13 High-Resolution PNGs)

Generated directly from the actual repository JPEGs/PNGs (zero generated approximations, zero superseded drafts mixed into approval cards) at **1280×714 px** per strip:

| Group | Gallery File (`art_pipeline/sonic/galleries/`) | Coverage |
|---|---|---|
| 01 | `sonic_gallery_01_design_turnaround.png` | Locked turnaround `v8`, approved `sonic_idle_atlas_v1.png`, list of 11 superseded design/turnaround drafts |
| 02A | `sonic_gallery_02a_idle_expressions_1.png` | `sonic_idle`, `sonic_emo_surprise`, `sonic_emo_happy`, `sonic_emo_sad` |
| 02B | `sonic_gallery_02b_idle_expressions_2.png` | `sonic_emo_angry`, `sonic_emo_curious`, `sonic_emo_low_health`, `sonic_emo_sleep`, `sonic_emo_afraid` [MISSING] |
| 03 | `sonic_gallery_03_running_movement.png` | `sonic_idle_run`, `sonic_mission_run` + cross-ref to missing traversal entrances/exits |
| 04A | `sonic_gallery_04a_combat_defense.png` | `sonic_combat_ready`, `sonic_def_guard`, `sonic_def_dodge`, `sonic_enter_to_combat_ready` [MISSING] |
| 04B | `sonic_gallery_04b_hit_knockback.png` | `sonic_react_hit_light`, `sonic_react_hit_heavy`, `sonic_react_hit_powerful`, `sonic_react_knockback`, `sonic_react_knockback_land` |
| 04C | `sonic_gallery_04c_stun_knockdown_recovery.png` | `sonic_react_stunned`, `sonic_react_knockdown`, `sonic_react_unconscious`, `sonic_react_recover_stun`, `sonic_react_recover_knockdown` |
| 05 | `sonic_gallery_05_standard_attacks.png` | `sonic_atk_h01_m1`, `sonic_atk_h01_m2` |
| 06 | `sonic_gallery_06_ultimate_attacks.png` | `sonic_atk_h01_ult` |
| 07 | `sonic_gallery_07_victory_defeat_mission.png` | `sonic_win_s_rank`, `sonic_emo_defeat` + 6 missing victory/mission/entrance/exit cards |
| 08 | `sonic_gallery_08_status_effects.png` | 3 missing status cards (`burned`, `poisoned`, `frozen`) + 2 alias reference strips (`stunned`, `unconscious`) |
| 09 | `sonic_gallery_09_support_team.png` | All 4 missing support cards (`heal_ally`, `shield_ally`, `boost_ally`, `revive_ally`) |
| 10 | `sonic_gallery_10_cleanup_and_missing.png` | Cleanup candidates (`sleep`, `defeat`, `h01_m2`, `knockback`, + 5 overlap list) + complete 15-clip missing matrix |

---

## 2. Complete Sonic Approval Register (All 43 Canonical Clips + 3 Aliases + Turnaround Benchmark)

Allowed review statuses: `APPROVED`, `REVISION REQUESTED`, `REJECTED`, `NEEDS GENERATION`, `NEEDS CLEANUP`, `SUPERSEDED` (plus `PENDING USER REVIEW` for unapproved existing preview strips awaiting first user decision).

### 2A. Character Benchmark & Packed Production Slice
| Asset ID | Group | Canonical File | Rev | Catalog Status | Approval Register Status | Notes |
|---|---|---|---|---|---|---|
| `sonic_turnaround_v8` | 01 | `sonic_turnaround_v8_1797652950820.jpg` | v8 | Locked Benchmark | **APPROVED (LOCKED)** | Locked seasoned-Sonic anatomy & palette `#1448A8`; 11 other design sheets are `SUPERSEDED` |
| `sonic_idle` | 02A | `sonic_anim_idle_v3_1797653453716.jpg` → `drawable-nodpi/sonic_idle_atlas_v1.png` | v3 | `PACKED_ATLAS` | **APPROVED** | Phase 2B production vertical slice (6f @ 8fps LOOP); v1 & v2 are `SUPERSEDED` |

### 2B. All 42 Remaining Canonical Clips (43 Total Including `sonic_idle`)
| # | Clip ID | Display Name | Group | Latest Source Filename | Rev (Superseded) | Frames / Timing | Catalog Status | Approval Status | Separation & Visual Audit Notes |
|---:|---|---|---|---|---|---|---|---|---|
| 1 | `sonic_idle` | Core Idle | 02A | `sonic_anim_idle_v3_1797653453716.jpg` | v3 (v1, v2) | 6f @ 8fps LOOP | `PACKED_ATLAS` | **APPROVED** | Packed in `sonic_idle_atlas_v1.png` |
| 2 | `sonic_idle_run` | Idle Jog | 03 | `sonic_anim_idle_run_v2_1797653637631.jpg` | v2 (v1) | 6f @ 12fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; matches idle v3 pixel density |
| 3 | `sonic_mission_run` | Mission Sprint | 03 | `sonic_anim_mission_run_1797653392188.jpg` | v1 | 6f @ 14fps LOOP | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | Overlap between f3 hand/quills & f4 shoe; f5-f6 touch |
| 4 | `sonic_combat_ready` | Combat Ready | 04A | `sonic_anim_combat_ready_v4_1797653471435.jpg` | v4 (v1-v3) | 6f @ 8fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; matches idle v3 pixel density |
| 5 | `sonic_atk_h01_m1` | Momentum Strike [TBD] | 05 | `sonic_anim_h01_m1_1797653613257.jpg` | v1 | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; strip faint kick arc on f3 during extraction |
| 6 | `sonic_atk_h01_m2` | Vector Surge [TBD] | 05 | `sonic_anim_h01_m2_1797653615319.jpg` | v1 | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | Baked cyan sparkles/eye-glow on f3-f4 + f3/f4/f5 limb overlap |
| 7 | `sonic_atk_h01_ult` | Overdrive Volley [TBD] | 06 | `sonic_anim_h01_ult_v2_1797653638540.jpg` | v2 (v1) | 6f @ 16fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; strip tiny dust dots on f5 landing |
| 8 | `sonic_react_hit_light` | Light Hit | 04B | `sonic_anim_light_hit_v2_1797654081706.jpg` | v2 (v1) | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; taller v8 proportion cluster |
| 9 | `sonic_react_hit_heavy` | Heavy Hit | 04B | `sonic_anim_hit_heavy_1797653396494.jpg` | v1 | 6f @ 12fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | f3-f4 shoes overlap + baked dust dots between f3-f4 |
| 10 | `sonic_react_hit_powerful` | Powerful Hit | 04B | `sonic_anim_powerful_hit_1797654043512.jpg` | v1 | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | f2 hand touches f3 quills; f3-f4 shoes overlap; f5-f6 tight |
| 11 | `sonic_react_knockback` | Knockback | 04B | `sonic_anim_knockback_v2_1797654083451.jpg` | v2 (v1) | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | Aerial f3 overlaps f4 head/quills vertically |
| 12 | `sonic_react_knockback_land` | Knockback Land | 04B | `sonic_anim_knockback_land_v2_1797654084861.jpg` | v2 (v1) | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; strip small baked dust on f1-f2 |
| 13 | `sonic_def_guard` | Guard | 04A | `sonic_anim_guard_v2_1797654085888.jpg` | v2 (v1) | 6f @ 12fps HOLD(f2) | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; matches idle v3 pixel density |
| 14 | `sonic_def_dodge` | Dodge | 04A | `sonic_anim_dodge_v2_1797654460066.jpg` | v2 (v1) | 6f @ 16fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; strip tiny dust dots at f4-f5 feet |
| 15 | `sonic_react_stunned` | Stunned | 04C | `sonic_anim_stunned_1797655082748.jpg` | v1 | 6f @ 8fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Separated (tight f4-f5 clearance); alias `sonic_status_stunned` |
| 16 | `sonic_react_knockdown` | Knockdown | 04C | `sonic_anim_knockdown_v3_1797655136102.jpg` | v3 (v1, v2) | 6f @ 12fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; normalize small scale; baked f4 dust & f6 swirl |
| 17 | `sonic_react_unconscious` | Unconscious | 04C | `sonic_anim_unconscious_v3_1797655136256.jpg` | v3 (v1, v2) | 4f @ 4fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean 4f separation; normalize scale; alias `sonic_status_unconscious` |
| 18 | `sonic_react_recover_stun` | Recover Stun | 04C | `sonic_anim_recover_stun_v2_1797655112389.jpg` | v2 (v1) | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; taller v8 proportion cluster |
| 19 | `sonic_react_recover_knockdown` | Recover Knockdown | 04C | `sonic_anim_recover_knockdown_1797655088172.jpg` | v1 | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Separated; strip tiny dust dots at f5 feet |
| 20 | `sonic_emo_surprise` | Surprise | 02A | `sonic_anim_surprise_1797655357574.jpg` | v1 | 6f @ 12fps ONCE | `APPROVED_PREVIEW` | PENDING USER REVIEW | Mostly separated (f3 hand very close to f4 quills) |
| 21 | `sonic_emo_happy` | Happy | 02A | `sonic_anim_happy_1797655359153.jpg` | v1 | 6f @ 12fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | Frame 3 raised fist overlaps frame 4 leg |
| 22 | `sonic_emo_sad` | Sad | 02A | `sonic_anim_sad_1797655360930.jpg` | v1 | 6f @ 7fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; taller lineart cluster |
| 23 | `sonic_emo_angry` | Angry | 02B | `sonic_anim_angry_1797655363276.jpg` | v1 | 6f @ 10fps HOLD(f5) | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; strip tiny dust specks around f3 feet |
| 24 | `sonic_emo_curious` | Curious | 02B | `sonic_anim_curious_v3_1797655712327.jpg` | v3 (v1, v2) | 6f @ 9fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; matches v8 turnaround proportions |
| 25 | `sonic_emo_low_health` | Low Health | 02B | `sonic_anim_low_health_1797655832904.jpg` | v1 | 6f @ 8fps LOOP | `APPROVED_PREVIEW` | PENDING USER REVIEW | Clean separation; matches idle v3 pixel density |
| 26 | `sonic_emo_sleep` | Sleep | 02B / 10 | `sonic_anim_sleep_1797655829268.jpg` | v1 | 6f @ 5fps LOOP | `NEEDS_CLEANUP` | **NEEDS CLEANUP** | Standing arms-crossed; f2 arms drop behind back inconsistently |
| 27 | `sonic_emo_defeat` | Defeat | 07 / 10 | `sonic_anim_defeat_1797655831811.jpg` | v1 | 6f @ 10fps HOLD(f5) | `NEEDS_CLEANUP` | **NEEDS CLEANUP** | Kneels f3 -> stands back up f4-f5 -> kneels f6 + baked dust |
| 28 | `sonic_win_s_rank` | S-Rank Victory | 07 | `sonic_anim_s_rank_v2_1797653435057.jpg` | v2 (v1) | 6f @ 14fps ONCE | `APPROVED_PREVIEW` | **NEEDS CLEANUP** | f3 shoe touches f4 quills; f4 touches f5 trailing shoe |
| 29 | `sonic_emo_afraid` | Afraid | 02B / 10 | *NONE* | — | 6f @ 10fps LOOP | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 30 | `sonic_emo_victory` | Victory | 07 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (shared by alias `sonic_exit_victory`) |
| 31 | `sonic_status_burned` | Burned | 08 / 10 | *NONE* | — | 6f @ 10fps LOOP | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `STATUS_BURNED` Glass VFX) |
| 32 | `sonic_status_poisoned` | Poisoned | 08 / 10 | *NONE* | — | 6f @ 8fps LOOP | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `STATUS_POISONED` Glass VFX) |
| 33 | `sonic_status_frozen` | Frozen | 08 / 10 | *NONE* | — | 6f @ 6fps HOLD(f2) | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `STATUS_FROZEN` Glass VFX) |
| 34 | `sonic_support_heal_ally` | Heal Ally | 09 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `SUPPORT_HALO` Glass VFX) |
| 35 | `sonic_support_shield_ally` | Shield Ally | 09 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `SUPPORT_HALO` Glass VFX) |
| 36 | `sonic_support_boost_ally` | Boost Ally | 09 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `SUPPORT_HALO` Glass VFX) |
| 37 | `sonic_support_revive_ally` | Revive Ally | 09 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork (live `SUPPORT_HALO` Glass VFX) |
| 38 | `sonic_enter_battle` | Battle Entrance | 07 / 10 | *NONE* | — | 6f @ 14fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 39 | `sonic_enter_deployment` | Deployment | 07 / 10 | *NONE* | — | 6f @ 14fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 40 | `sonic_enter_to_combat_ready` | To Combat Ready | 04A / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 41 | `sonic_exit_defeat` | Defeat Exit | 07 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 42 | `sonic_exit_withdraw` | Withdraw | 07 / 10 | *NONE* | — | 6f @ 14fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |
| 43 | `sonic_win_standard` | Standard Completion | 07 / 10 | *NONE* | — | 6f @ 12fps ONCE | `PENDING_GENERATION` | **NEEDS GENERATION** | Missing artwork |

### 2C. Aliases (3 Preserved) & Superseded Files (31 Excluded from Galleries)
- **Aliases:** `sonic_status_stunned -> sonic_react_stunned`, `sonic_status_unconscious -> sonic_react_unconscious`, `sonic_exit_victory -> sonic_emo_victory`.
- **Superseded Turnaround/Design Sheets (11):** `sonic_design_sheet`, `sonic_approval_turnaround`, `sonic_turnaround_final`, `sonic_turnaround_approved_draft`, `sonic_turnaround_clean_v2`, `v3`, `v4`, `fresh_v5`, `v6`, `v7`, `v9`.
- **Superseded Animation Strip Drafts (20):** `idle` (v1, v2), `idle_run` (v1), `combat_ready` (v1, v2, v3), `h01_ult` (v1), `light_hit` (v1), `knockback` (v1), `knockback_land` (v1), `guard` (v1), `dodge` (v1), `knockdown` (v1, v2), `unconscious` (v1, v2), `recover_stun` (v1), `curious` (v1, v2), `s_rank` (v1).

---

## 3. Consolidated Sonic Production Campaign Plan (Parts C & D — Gated on User Approval)

### Production Standards
- **Individually Illustrated Standard:** Every frame across all 43 clips is an individually illustrated sprite matching locked `sonic_turnaround_v8` (no skeletal/deforming rigs, no procedural approximations as final artwork, unique animation per Sonic move `h01_m1`, `h01_m2`, `h01_ult`).
- **Proportion Consistency Decision Needed Before Packing:** Visual inspection revealed two scale clusters across the 28 existing strips (12 compact pixel-art strips matching `sonic_idle` v3 vs. 16 taller/finer strips matching `sonic_turnaround_v8`). Confirm during gallery review whether to normalize all strips to the `sonic_idle_atlas_v1` pixel density or standardize on the taller `v8` scale.
- **Zero Baked VFX / Zero Baked Dust:** Strip baked dust specks and `h01_m2` cyan sparkles during cleanup/generation so live Stage 4 Glass VFX and Stage 5 biome dust render cleanly.

### 60 FPS Preferred / 30 FPS Fallback Playback Architecture (Part D)
- **Time-Based Progression:** `HeroAnimatedSprite` advances from accumulated monotonic nanoseconds (`SpritePlaybackClockState`), so 60 FPS preferred rendering and 30 FPS fallback both play every animation at identical real-world speed without reducing art quality.
- **Movement-Matched Drawing Density (NOT 60 drawings/sec):**
  - Rest/status loops: 4–8 fps (`unconscious` 4f @ 4fps, `sleep` 6f @ 5fps, `idle`/`combat_ready`/`stunned` 6f @ 8fps).
  - Locomotion & reactions: 10–14 fps (`idle_run` 12fps, `mission_run` 14fps, hits/recoveries 12–14fps).
  - High-impact attacks & evades: 14–16 fps (`h01_m1`/`h01_m2` 14fps, `dodge`/`h01_ult` 16fps) with per-frame timing support (`frameDurationsMs` optional extension on `AnimationClipSpec` if variable holds/anticipation beats are needed during campaign packing).
- **Atlas Strategy & Memory Discipline:**
  - Group Sonic's 43 clips into logical `drawable-nodpi` RGBA atlases (capped at `<= 2048×2048` px per atlas for safe GPU upload on `minSdk 24`, e.g., **Atlas A: Core Combat & Locomotion**, **Atlas B: Reactions & Recovery**, **Atlas C: Emotions, Status, Support & Mission**), keeping nearest-neighbor (`FilterQuality.None`) rendering and `SpriteAtlasRepository` single-decode caching.
  - Real-device frame pacing (60 FPS vs 30 FPS fallback) will be verified only via physical-device profiling once atlases are packed — never extrapolated from Robolectric timings.

### Campaign Execution Waves (ONLY AFTER User Gallery Review & Sign-Off)
1. **Wave 1 — Clean Extraction & Packing of Approved Clean Strips (18–19 clips):** Extract, alpha-clean, baseline-lock (`pivot = (0.5, 1.0)`), and pack cleanly separated user-approved strips (`idle_run`, `combat_ready`, `def_guard`, `def_dodge`, `atk_h01_m1`, `atk_h01_ult`, `hit_light`, `knockback_land`, `stunned`, `knockdown`, `unconscious`, `recover_stun`, `recover_knockdown`, `surprise`, `sad`, `angry`, `curious`, `low_health`).
2. **Wave 2 — Cleanup & Separation Repairs (9 clips):** Repair sequence/design defects on `sonic_emo_sleep` and `sonic_emo_defeat`, strip baked VFX on `sonic_atk_h01_m2`, and separate overlapping limbs on `sonic_mission_run`, `sonic_react_hit_heavy`, `sonic_react_hit_powerful`, `sonic_react_knockback`, `sonic_emo_happy`, and `sonic_win_s_rank` (plus any user-requested revisions).
3. **Wave 3 — New Individually Illustrated Generation (15 missing clips):** Generate in themed batches anchored strictly to `sonic_turnaround_v8` for approval before packing:
   - *Batch 3A (Emotions & Victory — 3):* `sonic_emo_afraid`, `sonic_emo_victory`, `sonic_win_standard`
   - *Batch 3B (Status Effects — 3):* `sonic_status_burned`, `sonic_status_poisoned`, `sonic_status_frozen`
   - *Batch 3C (Support Actions — 4):* `sonic_support_heal_ally`, `sonic_support_shield_ally`, `sonic_support_boost_ally`, `sonic_support_revive_ally`
   - *Batch 3D (Entrances & Exits — 5):* `sonic_enter_battle`, `sonic_enter_deployment`, `sonic_enter_to_combat_ready`, `sonic_exit_defeat`, `sonic_exit_withdraw`
4. **Wave 4 — Final Multi-Atlas Packing, Catalog Wiring & Regression Verification:** Pack all 43 clips into `drawable-nodpi` atlases, wire manifest rectangles/aliases, and run full test + APK verification.
