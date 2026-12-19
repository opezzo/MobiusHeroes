# Mobius Heroes — Sonic Approval Register & Consolidated Production Campaign Plan

**Expected GitHub Baseline Commit:** `5eaafa7049d1cfff1998f6c4553ebe5b5a9079c3` (sandbox `.git` not mounted; Phase 0 checksum manifest persisted at `art_pipeline/sonic/production/PHASE0_CHECKPOINT_MANIFEST.json`)
**Previous Production Checkpoint:** `49245827e085014fc81b2285060a500ee83e25c7`
**Sole Canonical Character Benchmark (USER APPROVED & LOCKED):** `app/src/main/res/drawable/sonic_turnaround_v8_1797652950820.jpg` (`SHA-256: ff57fd23b1b4aefe4fed95655b4a42eef5399659e0adff5f94ddef21392a8638`, `668,591 B`) — preserved byte-for-byte; NOT subject to redesign, replacement, or regeneration.
**Temporary Production Reference Vertical Slice:** `sonic_idle` (`app/src/main/res/drawable-nodpi/sonic_idle_atlas_v1.png`, 960×736 RGBA, 6× 320×368 frames, plus 6 extracted frames in `art_pipeline/sonic/idle/`) — verified Phase 2B playback slice; retained alongside all 48 `sonic_anim_*.jpg` strips as temporary production references until individually illustrated replacements matching `v8` are reviewed, integrated, and verified.

> **Canonical Design Lock (`v8`) & Governance Rules:**
> - **Sole Canonical Design Benchmark:** The user has explicitly approved `sonic_turnaround_v8_1797652950820.jpg`. All future Sonic artwork MUST match its character proportions and anatomy, royal sapphire blue (`#1448A8`) palette, quill length and silhouette, face/eyes/gloves/shoes, and overall pixel-art rendering style.
> - **Obsolete Design Sheets Removed:** All 11 superseded turnaround/design sheets have been permanently removed from `app/src/main/res/drawable/` (`SUPERSEDED & REMOVED`).
> - **Temporary Production References Preserved:** All 48 existing `sonic_anim_*.jpg` strips, `drawable-nodpi/sonic_idle_atlas_v1.png`, and `art_pipeline/sonic/idle/sonic_idle_frame_01..06.png` are preserved intact as temporary production references until individually illustrated replacements are reviewed, integrated, and verified.
> - **Approval Governance (4 Independent Statuses):** Every wave and clip tracks four strictly separate statuses:
>   1. **ARTISTIC APPROVAL** (`APPROVED` / `PENDING USER APPROVAL` / `REVISION REQUESTED`) — granted exclusively by explicit user sign-off; technical validation never grants artistic approval.
>   2. **TECHNICAL VALIDATION** (`PASS` / `BLOCKED`) — strict hierarchical frame -> clip -> wave validation (`validate_wave1_assets.py`); zero silent overrides; warnings reported separately from required failures.
>   3. **PRODUCTION INTEGRATION** (`COMPLETE` / `INCOMPLETE`) — packed into GPU-safe `drawable-nodpi` atlases, wired in `SonicAnimationCatalog` + `SonicPresentationRouter` + live Compose screens.
>   4. **BUILD** (`PASS` / `FAIL`) — compilation, unit/Robolectric test suites, and APK assembly + signature verification.
> - **Wave 1 Sign-Off Record:** **ARTISTIC APPROVAL: APPROVED** (explicit user authorization for all 13 clips / 86 frames) · **TECHNICAL VALIDATION: PASS** · **PRODUCTION INTEGRATION: COMPLETE** · **BUILD: PASS**. Wave 2 has **NOT** started.

---

## 1. Visual Approval Gallery Sheets (10 Groups / 13 High-Resolution PNGs)

Generated directly from the actual repository JPEGs/PNGs (zero generated approximations, zero superseded drafts mixed into approval cards) at **1280×714 px** per strip:

| Group | Gallery File (`art_pipeline/sonic/galleries/`) | Coverage |
|---|---|---|
| 01 | `sonic_gallery_01_design_turnaround.png` | User-approved canonical turnaround `v8`, Phase 2B `sonic_idle_atlas_v1.png` reference slice, list of 11 `SUPERSEDED & REMOVED` design/turnaround sheets |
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

Allowed review statuses: `APPROVED`, `REVISION REQUESTED`, `REJECTED`, `NEEDS GENERATION`, `NEEDS CLEANUP`, `SUPERSEDED`, `SUPERSEDED & REMOVED` (plus `PENDING USER REVIEW` for unapproved existing preview strips awaiting explicit user artistic sign-off).

### 2A. Canonical Character Benchmark & Phase 2B Vertical Slice Reference
| Asset ID | Group | Canonical File | Rev | Catalog Status | Approval Register Status | Notes |
|---|---|---|---|---|---|---|
| `sonic_turnaround_v8` | 01 | `app/src/main/res/drawable/sonic_turnaround_v8_1797652950820.jpg` | v8 | Canonical Benchmark | **APPROVED (SOLE CANONICAL BENCHMARK — LOCKED)** | Explicitly approved by user; SHA-256 `ff57fd23b1b4aefe4fed95655b4a42eef5399659e0adff5f94ddef21392a8638`; locks proportions/anatomy, royal sapphire `#1448A8` palette, quill length/silhouette, face/eyes/gloves/shoes, and pixel-art style. All 11 other design sheets are `SUPERSEDED & REMOVED`. |
| `sonic_idle` | 02A | `sonic_anim_idle_v3_1797653453716.jpg` → `drawable-nodpi/sonic_idle_atlas_v1.png` | v3 | `PACKED_ATLAS` | **PHASE 2B VERIFIED SLICE (TEMPORARY PRODUCTION REFERENCE)** | Technical vertical slice (6f @ 8fps LOOP) preserved intact alongside `art_pipeline/sonic/idle/sonic_idle_frame_01..06.png` until replaced by a reviewed & verified `v8`-proportioned production atlas; v1 & v2 strips remain preserved as temporary references (`SUPERSEDED`). |

### 2B. All 42 Remaining Canonical Clips (43 Total Including `sonic_idle`)
| # | Clip ID | Display Name | Group | Latest Source Filename | Rev (Superseded) | Frames / Timing | Catalog Status | Approval Status | Separation & Visual Audit Notes |
|---:|---|---|---|---|---|---|---|---|---|
| 1 | `sonic_idle` | Core Idle | 02A | `sonic_anim_idle_v3_1797653453716.jpg` | v3 (v1, v2) | 6f @ 8fps LOOP | `PACKED_ATLAS` | **PHASE 2B SLICE (TEMP REF)** | Packed in `sonic_idle_atlas_v1.png`; preserved as temporary production reference until `v8` replacement is verified |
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

### 2C. Aliases (3 Preserved), Removed Obsolete Design Sheets (11), & Preserved Superseded Animation Drafts (20)
- **Aliases (3 Preserved):** `sonic_status_stunned -> sonic_react_stunned`, `sonic_status_unconscious -> sonic_react_unconscious`, `sonic_exit_victory -> sonic_emo_victory`.
- **Obsolete Turnaround/Design Sheets — `SUPERSEDED & REMOVED` (11 files deleted from `app/src/main/res/drawable/`):**
  1. `sonic_design_sheet_1797650594350.jpg` — `SUPERSEDED & REMOVED`
  2. `sonic_approval_turnaround_1797651524361.jpg` — `SUPERSEDED & REMOVED`
  3. `sonic_turnaround_final_1797651544266.jpg` — `SUPERSEDED & REMOVED`
  4. `sonic_turnaround_approved_draft_1797651563018.jpg` — `SUPERSEDED & REMOVED`
  5. `sonic_turnaround_clean_v2_1797651577171.jpg` — `SUPERSEDED & REMOVED`
  6. `sonic_turnaround_v3_1797652699005.jpg` — `SUPERSEDED & REMOVED`
  7. `sonic_turnaround_v4_1797652715154.jpg` — `SUPERSEDED & REMOVED`
  8. `sonic_turnaround_fresh_v5_1797652731132.jpg` — `SUPERSEDED & REMOVED`
  9. `sonic_turnaround_v6_1797652850977.jpg` — `SUPERSEDED & REMOVED`
  10. `sonic_turnaround_v7_1797652869731.jpg` — `SUPERSEDED & REMOVED`
  11. `sonic_turnaround_v9_1797652966980.jpg` — `SUPERSEDED & REMOVED`
- **Superseded Animation Strip Drafts — `SUPERSEDED (PRESERVED AS TEMPORARY REFERENCE)` (20 files retained in `app/src/main/res/drawable/` alongside 28 latest strips = 48 `sonic_anim_*.jpg` total):** `idle` (v1, v2), `idle_run` (v1), `combat_ready` (v1, v2, v3), `h01_ult` (v1), `light_hit` (v1), `knockback` (v1), `knockback_land` (v1), `guard` (v1), `dodge` (v1), `knockdown` (v1, v2), `unconscious` (v1, v2), `recover_stun` (v1), `curious` (v1, v2), `s_rank` (v1). All 48 animation strips, `drawable-nodpi/sonic_idle_atlas_v1.png`, and `art_pipeline/sonic/idle/sonic_idle_frame_01..06.png` remain intact as temporary production references until individually illustrated replacements are reviewed, integrated, and verified.

---

## 3. Consolidated Sonic Production Campaign Plan (Parts C & D — Gated on User Approval)

### Production Standards
- **Individually Illustrated Standard:** Every frame across all 43 clips is an individually illustrated sprite matching the explicitly approved `sonic_turnaround_v8_1797652950820.jpg` benchmark (no skeletal/deforming rigs, no procedural approximations as final artwork, unique animation per Sonic move `h01_m1`, `h01_m2`, `h01_ult`).
- **Locked Visual Proportion & Style Benchmark (`sonic_turnaround_v8`):** Proportion standardization is **RESOLVED AND LOCKED** to `sonic_turnaround_v8_1797652950820.jpg`. All future Sonic animation artwork — whether cleaned/re-authored from temporary reference strips or newly generated — MUST match `v8`'s character proportions and anatomy, royal sapphire blue (`#1448A8`) palette, quill length and silhouette, face/eyes/gloves/shoes, and overall pixel-art rendering style. Existing strips (including the compact `sonic_idle` v3 cluster and taller existing strips) serve solely as temporary production references until replaced by reviewed, integrated, and verified `v8`-consistent production assets.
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

### Campaign Execution Progress & Waves (43 Canonical Clips + 3 Aliases)

#### Wave 1 — Core Presentation & Locomotion (13 / 13 Clips + `sonic_exit_victory` Alias)
- **ARTISTIC APPROVAL:** `APPROVED` (13 clips / 86 frames explicitly approved by user; 0 approved files modified byte-for-byte)
- **TECHNICAL VALIDATION:** `PASS` (`0` required failures, `7` documented non-blocking warnings, `86/86` unique frame hashes, `0px` grounded foot variance, `0` 2D touching pairs)
- **PRODUCTION INTEGRATION:** `COMPLETE` (4 GPU-safe `drawable-nodpi` PNG32 atlases packed pixel-identically and wired into `SonicAnimationCatalog`, `SpriteAtlasLoader`, `HeroAnimatedSprite`, `SonicPresentationRouter`, and 7 live Compose screens; Phase 2B `sonic_idle_atlas_v1.png` and all 48 legacy JPEG references preserved untouched for recovery)
- **BUILD:** `PASS` (`compile_applet` PASS · `14` test suites / `66` tests / `0` failures · `:app:assembleDebug` PASS · `app-debug.apk` ZIP & V2 `apksigner` verified)

**Packed Wave 1 `drawable-nodpi` Atlases (`WAVE1_ATLAS_MANIFEST.json`):**
1. `app/src/main/res/drawable-nodpi/sonic_wave1_core_atlas_v1.png` (`1920×1840`, 28 frames: `sonic_idle`, `sonic_idle_run`, `sonic_mission_run`, `sonic_combat_ready`)
2. `app/src/main/res/drawable-nodpi/sonic_wave1_emo_a_atlas_v1.png` (`1920×1472`, 20 frames: `sonic_emo_sleep`, `sonic_emo_happy`, `sonic_emo_sad`)
3. `app/src/main/res/drawable-nodpi/sonic_wave1_emo_b_atlas_v1.png` (`1920×1472`, 20 frames: `sonic_emo_angry`, `sonic_emo_curious`, `sonic_emo_surprise`)
4. `app/src/main/res/drawable-nodpi/sonic_wave1_emo_c_atlas_v1.png` (`1920×1104`, 18 frames: `sonic_emo_afraid`, `sonic_emo_low_health`, `sonic_emo_victory` + preserved alias `sonic_exit_victory`)

| # | Clip ID | Display Name | Frames / Timing | Packed Atlas (`drawable-nodpi`) | Artistic Approval | Technical Validation | Production Integration |
|---:|---|---|---|---|---|---|---|
| 1 | `sonic_idle` | Core Idle (8f Upgraded) | 8f @ 8 fps LOOP | `sonic_wave1_core_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 2 | `sonic_idle_run` | Idle Jog (8f) | 8f @ 12 fps LOOP | `sonic_wave1_core_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 3 | `sonic_mission_run` | Mission Sprint | 6f @ 14 fps LOOP | `sonic_wave1_core_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 4 | `sonic_combat_ready` | Combat Ready | 6f @ 8 fps LOOP | `sonic_wave1_core_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 5 | `sonic_emo_sleep` | Sleep (8f) | 8f @ 5 fps LOOP | `sonic_wave1_emo_a_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 6 | `sonic_emo_happy` | Happy | 6f @ 12 fps ONCE | `sonic_wave1_emo_a_atlas_v1` | **APPROVED** | `PASS` (1 warn: curated 6/8) | **COMPLETE** |
| 7 | `sonic_emo_sad` | Sad | 6f @ 7 fps LOOP | `sonic_wave1_emo_a_atlas_v1` | **APPROVED** | `PASS` (0 warns; f3–4 closed eyes) | **COMPLETE** |
| 8 | `sonic_emo_angry` | Angry | 6f @ 10 fps HOLD(f5) | `sonic_wave1_emo_b_atlas_v1` | **APPROVED** | `PASS` (2 warns: 1D 8px / 2D 24px; curated 6/8) | **COMPLETE** |
| 9 | `sonic_emo_curious` | Curious (8f) | 8f @ 9 fps LOOP | `sonic_wave1_emo_b_atlas_v1` | **APPROVED** | `PASS` (0 warns) | **COMPLETE** |
| 10 | `sonic_emo_surprise` | Surprise | 6f @ 12 fps ONCE | `sonic_wave1_emo_b_atlas_v1` | **APPROVED** | `PASS` (1 warn: curated 6/7) | **COMPLETE** |
| 11 | `sonic_emo_afraid` | Afraid [NEW] | 6f @ 10 fps LOOP | `sonic_wave1_emo_c_atlas_v1` | **APPROVED** | `PASS` (1 warn: curated 6/7) | **COMPLETE** |
| 12 | `sonic_emo_low_health` | Low Health | 6f @ 8 fps LOOP | `sonic_wave1_emo_c_atlas_v1` | **APPROVED** | `PASS` (0 warns; f2,4 closed eyes) | **COMPLETE** |
| 13 | `sonic_emo_victory` | Victory [NEW · alias `sonic_exit_victory`] | 6f @ 12 fps ONCE | `sonic_wave1_emo_c_atlas_v1` | **APPROVED** | `PASS` (2 warns: 1D -8px / 2D 18px; curated 6/7) | **COMPLETE** |

**Wave 1 Visual Approval Galleries (`art_pipeline/sonic/production/wave1/galleries/` — preserved unmodified):**
- `sonic_wave1_gallery_01_core_locomotion.png` (`sonic_idle`, `sonic_idle_run`, `sonic_mission_run`, `sonic_combat_ready`)
- `sonic_wave1_gallery_02_emotions_a.png` (`sonic_emo_sleep`, `sonic_emo_happy`, `sonic_emo_sad`, `sonic_emo_angry`, `sonic_emo_curious`)
- `sonic_wave1_gallery_03_emotions_b.png` (`sonic_emo_surprise`, `sonic_emo_afraid`, `sonic_emo_low_health`, `sonic_emo_victory`)

#### Remaining Production Waves (30 Canonical Clips Remaining — NOT STARTED)
- **Wave 2 — Combat & Defense (15 clips — AWAITING AUTHORIZATION):** `sonic_atk_h01_m1`, `sonic_atk_h01_m2`, `sonic_atk_h01_ult`, `sonic_def_guard`, `sonic_def_dodge`, `sonic_react_hit_light`, `sonic_react_hit_heavy`, `sonic_react_hit_powerful`, `sonic_react_knockback`, `sonic_react_knockback_land`, `sonic_react_stunned` (alias `sonic_status_stunned`), `sonic_react_knockdown`, `sonic_react_unconscious` (alias `sonic_status_unconscious`), `sonic_react_recover_stun`, `sonic_react_recover_knockdown`.
- **Wave 3 — Status Effects & Team Support (7 clips):** `sonic_status_burned`, `sonic_status_poisoned`, `sonic_status_frozen`, `sonic_support_heal_ally`, `sonic_support_shield_ally`, `sonic_support_boost_ally`, `sonic_support_revive_ally`.
- **Wave 4 — Battle Presentation (8 clips):** `sonic_enter_battle`, `sonic_enter_deployment`, `sonic_enter_to_combat_ready`, `sonic_emo_defeat`, `sonic_exit_defeat`, `sonic_exit_withdraw`, `sonic_win_standard`, `sonic_win_s_rank` (alias `sonic_exit_victory -> sonic_emo_victory` already active on Wave 1).
- **Remaining Integration & Verification:** Wave 2–4 clips remain unpacked on safe `ChibiRunnerCanvasSprite` fallback until generated, reviewed, approved, packed, and verified. Real-device frame pacing (60 FPS vs 30 FPS fallback) requires physical Android hardware profiling (not extrapolated from Robolectric).
