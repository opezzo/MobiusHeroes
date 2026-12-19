#!/usr/bin/env python3
"""
Phase 2B reproducible extraction & packing tool for Sonic's `sonic_idle` vertical slice.

Source (preserved untouched):
  app/src/main/res/drawable/sonic_anim_idle_v3_1797653453716.jpg

Outputs:
  - 6 cleaned, normalized transparent PNG frames (320x368 each):
      art_pipeline/sonic/idle/sonic_idle_frame_01.png .. sonic_idle_frame_06.png
  - 1 production lossless transparent PNG sprite atlas (960x736, 3x2 grid):
      app/src/main/res/drawable-nodpi/sonic_idle_atlas_v1.png
  - Optional dark/checkerboard inspection contact sheet when --inspect-out is supplied.
"""

import argparse
import hashlib
import os
import struct
import subprocess
import zlib
from collections import deque

SOURCE_JPG = "app/src/main/res/drawable/sonic_anim_idle_v3_1797653453716.jpg"
FRAMES_DIR = "art_pipeline/sonic/idle"
ATLAS_OUT = "app/src/main/res/drawable-nodpi/sonic_idle_atlas_v1.png"

SRC_W, SRC_H = 1376, 768
CHAR_Y_TOP = 100
CHAR_Y_BOTTOM = 563  # Crisp shoe sole ends cleanly on y=563; baseline bar starts at y=564

CELL_W, CELL_H = 320, 368
ATLAS_COLS, ATLAS_ROWS = 3, 2
ATLAS_W, ATLAS_H = CELL_W * ATLAS_COLS, CELL_H * ATLAS_ROWS  # 960 x 736


def write_rgba_png(path: str, width: int, height: int, rgba: bytearray) -> None:
  os.makedirs(os.path.dirname(path), exist_ok=True)
  raw_rows = bytearray()
  stride = width * 4
  for y in range(height):
    raw_rows.append(0)  # Filter type 0 (None)
    start = y * stride
    raw_rows.extend(rgba[start : start + stride])

  def chunk(tag: bytes, payload: bytes) -> bytes:
    crc = zlib.crc32(tag + payload) & 0xFFFFFFFF
    return struct.pack(">I", len(payload)) + tag + payload + struct.pack(">I", crc)

  ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)  # 8-bit RGBA
  png = (
    b"\x89PNG\r\n\x1a\n"
    + chunk(b"IHDR", ihdr)
    + chunk(b"IDAT", zlib.compress(bytes(raw_rows), level=9))
    + chunk(b"IEND", b"")
  )
  with open(path, "wb") as f:
    f.write(png)


def decode_jpeg_rgb(path: str) -> bytes:
  proc = subprocess.run(
    ["convert", path, "-depth", "8", "rgb:-"],
    check=True,
    capture_output=True,
  )
  if len(proc.stdout) != SRC_W * SRC_H * 3:
    raise RuntimeError(f"Unexpected RGB buffer size: {len(proc.stdout)}")
  return proc.stdout


def extract_six_poses(rgb_buf: bytes):
  def px(x: int, y: int):
    i = (y * SRC_W + x) * 3
    return rgb_buf[i], rgb_buf[i + 1], rgb_buf[i + 2]

  # 1. Foreground mask strictly inside character vertical zone (excludes title text & baseline bar)
  fg = bytearray(SRC_W * SRC_H)
  for y in range(CHAR_Y_TOP, CHAR_Y_BOTTOM + 1):
    row_off = y * SRC_W
    for x in range(SRC_W):
      r, g, b = px(x, y)
      if r < 235 or g < 235 or b < 235:
        fg[row_off + x] = 1

  # 2. Extract connected components (verifies 6 cleanly separated poses)
  visited = bytearray(SRC_W * SRC_H)
  comps = []
  for y in range(CHAR_Y_TOP, CHAR_Y_BOTTOM + 1):
    for x in range(SRC_W):
      idx = y * SRC_W + x
      if fg[idx] and not visited[idx]:
        q = deque([(x, y)])
        visited[idx] = 1
        pts = []
        minx = maxx = x
        miny = maxy = y
        while q:
          cx, cy = q.popleft()
          pts.append((cx, cy))
          if cx < minx:
            minx = cx
          if cx > maxx:
            maxx = cx
          if cy < miny:
            miny = cy
          if cy > maxy:
            maxy = cy
          for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = cx + dx, cy + dy
            if 0 <= nx < SRC_W and CHAR_Y_TOP <= ny <= CHAR_Y_BOTTOM:
              nidx = ny * SRC_W + nx
              if fg[nidx] and not visited[nidx]:
                visited[nidx] = 1
                q.append((nx, ny))
        if len(pts) >= 500:
          comps.append((minx, maxx, miny, maxy, pts))

  comps.sort(key=lambda c: c[0])
  if len(comps) != 6:
    raise RuntimeError(f"Expected exactly 6 pose components, found {len(comps)}")

  # Build a component ownership map so overlapping bounding boxes (Pose 2 & 3) stay strictly separated
  owner = bytearray(SRC_W * SRC_H)  # 1..6
  for comp_idx, (_, _, _, _, pts) in enumerate(comps, start=1):
    for cx, cy in pts:
      owner[cy * SRC_W + cx] = comp_idx

  frames = []
  for pose_idx, (minx, maxx, miny, maxy, pts) in enumerate(comps, start=1):
    # Compute consistent horizontal stance anchor from torso band (y=360..440)
    torso_xs = [p[0] for p in pts if 360 <= p[1] <= 440]
    torso_cx = (min(torso_xs) + max(torso_xs)) / 2.0
    anchor_x = int(round(torso_cx + 22.0))
    anchor_y = CHAR_Y_BOTTOM  # Bottom of shoe sole locks strictly to bottom baseline

    # Pad local extraction crop by 4px on all sides for clean flood-fill seeding
    pad = 4
    crop_x0 = max(0, minx - pad)
    crop_x1 = min(SRC_W - 1, maxx + pad)
    crop_y0 = max(CHAR_Y_TOP, miny - pad)
    crop_y1 = CHAR_Y_BOTTOM
    cw = crop_x1 - crop_x0 + 1
    ch = crop_y1 - crop_y0 + 1

    # Populate crop RGB, blanking out pixels owned by any neighboring pose component
    crop_rgba = bytearray(cw * ch * 4)
    for ly in range(ch):
      sy = crop_y0 + ly
      for lx in range(cw):
        sx = crop_x0 + lx
        o = owner[sy * SRC_W + sx]
        dst = (ly * cw + lx) * 4
        if o != 0 and o != pose_idx:
          # Belongs to neighbor pose -> treat as transparent background
          crop_rgba[dst : dst + 4] = b"\xff\xff\xff\x00"
        else:
          r, g, b = px(sx, sy)
          crop_rgba[dst] = r
          crop_rgba[dst + 1] = g
          crop_rgba[dst + 2] = b
          crop_rgba[dst + 3] = 255

    def is_bg_white(lx: int, ly: int, thresh: int = 236) -> bool:
      d = (ly * cw + lx) * 4
      if crop_rgba[d + 3] == 0:
        return True
      r, g, b = crop_rgba[d], crop_rgba[d + 1], crop_rgba[d + 2]
      return r >= thresh and g >= thresh and b >= thresh and (max(r, g, b) - min(r, g, b)) <= 16

    # 3. Exterior white-matte flood fill (4-connected from all 4 crop borders)
    bg_mask = bytearray(cw * ch)
    q = deque()
    for lx in range(cw):
      for ly in (0, ch - 1):
        if is_bg_white(lx, ly):
          bg_mask[ly * cw + lx] = 1
          q.append((lx, ly))
    for ly in range(ch):
      for lx in (0, cw - 1):
        if is_bg_white(lx, ly) and not bg_mask[ly * cw + lx]:
          bg_mask[ly * cw + lx] = 1
          q.append((lx, ly))

    def run_flood():
      while q:
        cx, cy = q.popleft()
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
          nx, ny = cx + dx, cy + dy
          if 0 <= nx < cw and 0 <= ny < ch:
            nidx = ny * cw + nx
            if not bg_mask[nidx] and is_bg_white(nx, ny):
              bg_mask[nidx] = 1
              q.append((nx, ny))

    run_flood()

    # 4. Also clear the enclosed white background pocket strictly between Sonic's legs (y=438..503)
    # Verified in preflight: every white region in y=438..503 surrounded by blue/black leg outlines
    # (never touching eyes y<=345, gloves y<=415, socks/shoes) is the inter-leg background gap.
    seen_leg = bytearray(cw * ch)
    for ly in range(ch):
      sy = crop_y0 + ly
      if not (438 <= sy <= 503):
        continue
      for lx in range(cw):
        idx = ly * cw + lx
        if not bg_mask[idx] and not seen_leg[idx] and is_bg_white(lx, ly, 240):
          bq = deque([(lx, ly)])
          seen_leg[idx] = 1
          blob = []
          min_sy = max_sy = sy
          while bq:
            bx, by = bq.popleft()
            blob.append((bx, by))
            abs_y = crop_y0 + by
            if abs_y < min_sy:
              min_sy = abs_y
            if abs_y > max_sy:
              max_sy = abs_y
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
              nx, ny = bx + dx, by + dy
              if 0 <= nx < cw and 0 <= ny < ch:
                nidx = ny * cw + nx
                if not bg_mask[nidx] and not seen_leg[nidx] and is_bg_white(nx, ny, 240):
                  seen_leg[nidx] = 1
                  bq.append((nx, ny))
          # Inter-leg background pocket spans >= 350px strictly within y=435..505
          if len(blob) >= 350 and min_sy >= 435 and max_sy <= 505:
            for bx, by in blob:
              bg_mask[by * cw + bx] = 1
              q.append((bx, by))
    run_flood()

    # Apply initial transparency from bg_mask
    for i in range(cw * ch):
      if bg_mask[i]:
        crop_rgba[i * 4 + 3] = 0

    # 5. Gentle 2-pass JPEG white-halo de-contamination strictly on exterior-adjacent pixels
    # Sonic's real white areas (eyes, gloves, socks, shoe stripes) are enclosed inside black outlines
    # and never touch exterior transparent pixels.
    for _pass in range(2):
      to_clear = []
      to_darken = []
      for ly in range(ch):
        for lx in range(cw):
          d = (ly * cw + lx) * 4
          if crop_rgba[d + 3] == 0:
            continue
          touches_bg = False
          for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = lx + dx, ly + dy
            if nx < 0 or nx >= cw or ny < 0 or ny >= ch or crop_rgba[(ny * cw + nx) * 4 + 3] == 0:
              touches_bg = True
              break
          if not touches_bg:
            continue
          r, g, b = crop_rgba[d], crop_rgba[d + 1], crop_rgba[d + 2]
          chroma = max(r, g, b) - min(r, g, b)
          luma = (r * 77 + g * 150 + b * 29) >> 8
          if chroma <= 24 and luma >= 190:
            # Bright achromatic JPEG halo pixel outside the dark outline -> clear cleanly
            to_clear.append(d)
          elif chroma <= 24 and luma >= 105:
            # Semi-light white-matted outline edge -> darken back to crisp outline ink (no chalky fringe)
            to_darken.append(d)
      for d in to_clear:
        crop_rgba[d + 3] = 0
      for d in to_darken:
        crop_rgba[d] = int(crop_rgba[d] * 0.25)
        crop_rgba[d + 1] = int(crop_rgba[d + 1] * 0.25)
        crop_rgba[d + 2] = int(crop_rgba[d + 2] * 0.30)

    # 6. Remove any tiny stray detached JPEG dust specks (opaque components <= 16px)
    op_seen = bytearray(cw * ch)
    for ly in range(ch):
      for lx in range(cw):
        idx = ly * cw + lx
        if crop_rgba[idx * 4 + 3] > 0 and not op_seen[idx]:
          sq = deque([(lx, ly)])
          op_seen[idx] = 1
          blob = []
          while sq:
            bx, by = sq.popleft()
            blob.append(by * cw + bx)
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
              nx, ny = bx + dx, by + dy
              if 0 <= nx < cw and 0 <= ny < ch:
                nidx = ny * cw + nx
                if crop_rgba[nidx * 4 + 3] > 0 and not op_seen[nidx]:
                  op_seen[nidx] = 1
                  sq.append((nx, ny))
          if len(blob) <= 16:
            for bidx in blob:
              crop_rgba[bidx * 4 + 3] = 0

    # 7. Normalize onto uniform CELL_W x CELL_H transparent canvas with bottom-center pivot (0.5, 1.0)
    cell = bytearray(CELL_W * CELL_H * 4)
    offset_x = (CELL_W // 2) - (anchor_x - crop_x0)
    offset_y = (CELL_H - 1) - (anchor_y - crop_y0)

    opaque_count = 0
    cell_minx, cell_maxx = CELL_W, -1
    cell_miny, cell_maxy = CELL_H, -1
    for ly in range(ch):
      dy = ly + offset_y
      if not (0 <= dy < CELL_H):
        continue
      for lx in range(cw):
        src_d = (ly * cw + lx) * 4
        if crop_rgba[src_d + 3] == 0:
          continue
        dx = lx + offset_x
        if not (0 <= dx < CELL_W):
          raise RuntimeError(f"Pose {pose_idx} clipped horizontally at dx={dx} (cellW={CELL_W})")
        dst_d = (dy * CELL_W + dx) * 4
        cell[dst_d : dst_d + 4] = crop_rgba[src_d : src_d + 4]
        opaque_count += 1
        if dx < cell_minx:
          cell_minx = dx
        if dx > cell_maxx:
          cell_maxx = dx
        if dy < cell_miny:
          cell_miny = dy
        if dy > cell_maxy:
          cell_maxy = dy

    frames.append(
      {
        "index": pose_idx,
        "rgba": cell,
        "opaque_pixels": opaque_count,
        "bounds": (cell_minx, cell_miny, cell_maxx, cell_maxy),
      }
    )
    print(
      f"Frame {pose_idx}: opaque={opaque_count}px, cell_bounds=x:{cell_minx}..{cell_maxx}, y:{cell_miny}..{cell_maxy} "
      f"(pad L={cell_minx}, R={CELL_W - 1 - cell_maxx}, T={cell_miny}, B={CELL_H - 1 - cell_maxy})"
    )

  return frames


def pack_atlas(frames) -> bytearray:
  atlas = bytearray(ATLAS_W * ATLAS_H * 4)
  for idx, frame in enumerate(frames):
    col = idx % ATLAS_COLS
    row = idx // ATLAS_COLS
    base_x = col * CELL_W
    base_y = row * CELL_H
    src = frame["rgba"]
    for y in range(CELL_H):
      dst_row = ((base_y + y) * ATLAS_W + base_x) * 4
      src_row = y * CELL_W * 4
      atlas[dst_row : dst_row + CELL_W * 4] = src[src_row : src_row + CELL_W * 4]
  return atlas


def build_inspection_sheet(frames, out_path: str) -> None:
  """Generates a 2-row visual audit sheet: Row 1 on dark crystal stage, Row 2 on checkerboard + pivot lines."""
  sheet_w = CELL_W * 6
  sheet_h = CELL_H * 2
  sheet = bytearray(sheet_w * sheet_h * 4)

  # Fill backgrounds: Row 0 = dark navy crystal (#0D1838), Row 1 = subtle light/grey checkerboard
  for y in range(sheet_h):
    for x in range(sheet_w):
      d = (y * sheet_w + x) * 4
      if y < CELL_H:
        sheet[d : d + 4] = bytes((13, 24, 56, 255))
      else:
        chk = ((x // 16) + (y // 16)) % 2 == 0
        c = 210 if chk else 175
        sheet[d : d + 4] = bytes((c, c, c, 255))

  # Draw subtle cyan pivot crosshair lines (vertical center & bottom baseline)
  for col in range(6):
    cx = col * CELL_W + CELL_W // 2
    for y in range(sheet_h):
      d = (y * sheet_w + cx) * 4
      sheet[d : d + 4] = bytes((0, 210, 255, 255))
  for row_base in (CELL_H - 1, sheet_h - 1):
    for x in range(sheet_w):
      d = (row_base * sheet_w + x) * 4
      sheet[d : d + 4] = bytes((255, 202, 44, 255))

  # Alpha-composite all 6 frames onto both rows
  for col, frame in enumerate(frames):
    src = frame["rgba"]
    for row_idx in range(2):
      by = row_idx * CELL_H
      bx = col * CELL_W
      for y in range(CELL_H):
        for x in range(CELL_W):
          sd = (y * CELL_W + x) * 4
          sa = src[sd + 3]
          if sa == 0:
            continue
          dd = ((by + y) * sheet_w + (bx + x)) * 4
          if sa == 255:
            sheet[dd : dd + 4] = src[sd : sd + 4]
          else:
            inv = 255 - sa
            sheet[dd] = (src[sd] * sa + sheet[dd] * inv) // 255
            sheet[dd + 1] = (src[sd + 1] * sa + sheet[dd + 1] * inv) // 255
            sheet[dd + 2] = (src[sd + 2] * sa + sheet[dd + 2] * inv) // 255
            sheet[dd + 3] = 255

  write_rgba_png(out_path, sheet_w, sheet_h, sheet)


def sha256_file(path: str) -> str:
  h = hashlib.sha256()
  with open(path, "rb") as f:
    h.update(f.read())
  return h.hexdigest()


def main():
  parser = argparse.ArgumentParser()
  parser.add_argument("--inspect-out", default=None)
  args = parser.parse_args()

  rgb = decode_jpeg_rgb(SOURCE_JPG)
  frames = extract_six_poses(rgb)

  os.makedirs(FRAMES_DIR, exist_ok=True)
  for f in frames:
    out_frame = os.path.join(FRAMES_DIR, f"sonic_idle_frame_{f['index']:02d}.png")
    write_rgba_png(out_frame, CELL_W, CELL_H, f["rgba"])

  atlas_rgba = pack_atlas(frames)
  write_rgba_png(ATLAS_OUT, ATLAS_W, ATLAS_H, atlas_rgba)

  if args.inspect_out:
    build_inspection_sheet(frames, args.inspect_out)

  print("\n=== SHA-256 Verification ===")
  print(f"SOURCE | {SOURCE_JPG} | {sha256_file(SOURCE_JPG)}")
  for f in frames:
    p = os.path.join(FRAMES_DIR, f"sonic_idle_frame_{f['index']:02d}.png")
    print(f"FRAME  | {p} | {sha256_file(p)}")
  print(f"ATLAS  | {ATLAS_OUT} | {sha256_file(ATLAS_OUT)}")


if __name__ == "__main__":
  main()
