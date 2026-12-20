package com.example.ui.gameplay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.EconomyWallet
import com.example.domain.simulation.BossCombatPhase
import com.example.domain.simulation.SquadCharacterIds
import com.example.ui.components.GoldRingIcon
import com.example.ui.components.PersistentTopHud
import com.example.ui.theme.MobiusGoldRing
import com.example.ui.theme.MobiusLightPalette

/**
 * Unobtrusive, edge-to-edge gameplay HUD presenting:
 * - Top bar: 48.dp Pause button, stage/act title, elapsed run time, simultaneous checkpoint badge
 *   + objective label, progress bar with landmark ticks, and gold ring counter
 * - Squad strip: individual HP bars + aerial ability status and cooldown/energy gauge
 * - Boss HP bar: animated visibility strictly during `BOSS_ENCOUNTER` with readable telegraph callouts
 * - Transient contextual cue banner: brief once-per-encounter mechanic hints (non-blocking)
 * - Bottom bar: compact gesture hint + primary Attack button (`56.dp`+ touch target)
 * - Explicit lifecycle overlays: `LOADING`, `READY`, `PAUSED`, `ACT_COMPLETED`, `FAILED`, `ERROR`
 *   with legitimate runtime-backed results summaries and double-tap protection.
 */
@Composable
fun GameplayHudOverlay(
  snapshot: GameplayUiSnapshot,
  onStart: () -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onRestart: () -> Unit,
  onRecoverAtCheckpoint: () -> Unit,
  onAttack: () -> Unit,
  onExit: () -> Unit,
  modifier: Modifier = Modifier,
  onNextAct: ((String) -> Unit)? = null,
  wallet: EconomyWallet = EconomyWallet(goldRings = 0, chaosShards = 0),
  playerName: String = "Alex",
  accountLevel: Int = 1,
  favoriteColorHex: Long = 0xFF0077FF,
  environmentAccent: Color = MobiusLightPalette.ElectricBlue,
  onOpenProfile: (() -> Unit)? = null,
) {
  val hud = snapshot.hud
  val isPlayable = snapshot.phase == GameplayScreenPhase.RUNNING ||
    snapshot.phase == GameplayScreenPhase.BOSS_ENCOUNTER

  // Guard overlay buttons against rapid double-taps triggering duplicate transitions
  var actionDispatched by remember(snapshot.phase, snapshot.transitionErrorMessage) {
    mutableStateOf(false)
  }
  val runOnce: (() -> Unit) -> Unit = { action ->
    if (!actionDispatched) {
      actionDispatched = true
      action()
    }
  }

  Box(modifier = modifier.fillMaxSize()) {
    // Active HUD chrome (resource bar, stage header, squad strip, boss bar, contextual cue, attack button)
    if (hud != null) {
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        if (onOpenProfile != null) {
          PersistentTopHud(
            wallet = wallet,
            playerName = playerName,
            accountLevel = accountLevel,
            favoriteColorHex = favoriteColorHex,
            onProfileClick = onOpenProfile,
            useLightFoundation = true,
            environmentAccent = environmentAccent,
            compact = true,
            applyStatusBarPadding = false,
          )
        }

        // 1. Primary stage HUD bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
            shape = CircleShape,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
          ) {
            IconButton(
              onClick = { if (snapshot.phase == GameplayScreenPhase.PAUSED) onResume() else onPause() },
              enabled = isPlayable || snapshot.phase == GameplayScreenPhase.PAUSED,
              modifier = Modifier
                .size(48.dp)
                .testTag("gameplay_pause_button"),
            ) {
              Icon(
                imageVector = if (snapshot.phase == GameplayScreenPhase.PAUSED) {
                  Icons.Filled.PlayArrow
                } else {
                  Icons.Filled.Pause
                },
                contentDescription = stringResource(R.string.gameplay_pause_cd),
                tint = MobiusLightPalette.InkPrimary,
              )
            }
          }

          // Stage title, act, elapsed time, simultaneous checkpoint + objective, progress bar + landmarks
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
            modifier = Modifier.weight(1f),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Text(
                    text = formatStageHeader(hud),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MobiusLightPalette.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = formatRunTime(hud.elapsedSeconds),
                    style = MaterialTheme.typography.labelSmall,
                    color = MobiusLightPalette.InkMuted,
                    maxLines = 1,
                    modifier = Modifier.testTag("gameplay_elapsed_time"),
                  )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  if (hud.checkpointLabel != null) {
                    Surface(
                      color = MobiusLightPalette.EmeraldGreen.copy(alpha = 0.14f),
                      shape = RoundedCornerShape(8.dp),
                      border = BorderStroke(1.dp, MobiusLightPalette.EmeraldGreen.copy(alpha = 0.55f)),
                      modifier = Modifier.testTag("gameplay_checkpoint_badge"),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Flag,
                          contentDescription = null,
                          tint = MobiusLightPalette.EmeraldGreen,
                          modifier = Modifier.size(11.dp),
                        )
                        Text(
                          text = hud.checkpointLabel,
                          fontSize = 9.sp,
                          fontWeight = FontWeight.Bold,
                          color = MobiusLightPalette.EmeraldGreen,
                          maxLines = 1,
                        )
                      }
                    }
                  }
                  Text(
                    text = hud.objectiveLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (snapshot.phase == GameplayScreenPhase.BOSS_ENCOUNTER) {
                      Color(0xFFD32F2F)
                    } else {
                      MobiusLightPalette.InkSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("gameplay_objective_label"),
                  )
                }
              }

              // Progress bar with real-level landmark dots (checkpoint, boss arena, goal signpost)
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp),
                contentAlignment = Alignment.Center,
              ) {
                LinearProgressIndicator(
                  progress = { hud.stageProgressFraction },
                  color = if (hud.isSpeedBoostActive) Color(0xFF00B8D4) else MobiusLightPalette.ElectricBlue,
                  trackColor = MobiusLightPalette.SoftDivider.copy(alpha = 0.65f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .testTag("gameplay_progress_bar"),
                )
                if (hud.landmarks.isNotEmpty()) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height * 0.5f
                    hud.landmarks.forEach { marker ->
                      val mx = (marker.fraction * size.width).coerceIn(4f, size.width - 4f)
                      val dotColor = when (marker.kind) {
                        StageLandmarkKind.CHECKPOINT -> MobiusLightPalette.EmeraldGreen
                        StageLandmarkKind.BOSS_ARENA -> Color(0xFFD32F2F)
                        StageLandmarkKind.GOAL -> MobiusGoldRing
                      }
                      drawCircle(Color.White, radius = 4.6f, center = Offset(mx, cy))
                      drawCircle(dotColor, radius = 3.2f, center = Offset(mx, cy))
                    }
                  }
                }
              }
            }
          }

          // Contextual in-stage held ring counter (run shield counter, distinct from wallet Coins HUD)
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.90f),
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, MobiusGoldRing.copy(alpha = 0.65f)),
            modifier = Modifier
              .semantics { contentDescription = "${hud.ringsHeld} stage rings held" }
              .testTag("gameplay_ring_count"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              GoldRingIcon(modifier = Modifier.size(14.dp))
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "RUN",
                  fontSize = 7.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = Color(0xFF945E00),
                  lineHeight = 8.sp,
                )
                Text(
                  text = hud.ringsHeld.toString(),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MobiusLightPalette.InkPrimary,
                  lineHeight = 13.sp,
                )
              }
            }
          }
        }

        // 2. Compact 3-character squad status strip (HP + aerial ability status & cooldown bar)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          hud.characters.forEach { char ->
            SquadMemberHudPill(
              state = char,
              modifier = Modifier.weight(1f),
            )
          }
        }

        // 3. Boss HP bar strictly visible during BOSS_ENCOUNTER
        AnimatedVisibility(
          visible = hud.boss != null && snapshot.phase == GameplayScreenPhase.BOSS_ENCOUNTER,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          hud.boss?.let { boss ->
            BossHealthHudBar(boss = boss)
          }
        }

        // 4. Brief, non-blocking contextual mechanic cue banner (once per run/encounter)
        val cue = hud.contextualCue
        if (isPlayable && cue != null && cue.alpha > 0.02f) {
          Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
          ) {
            ContextualCueBanner(cue = cue)
          }
        }
      }

      // Bottom action bar: gesture legend + Attack button
      if (isPlayable) {
        Row(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = MobiusLightPalette.PureWhite.copy(alpha = 0.78f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
          ) {
            Text(
              text = stringResource(R.string.gameplay_controls_hint),
              style = MaterialTheme.typography.labelSmall,
              color = MobiusLightPalette.InkSecondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
          }

          Button(
            onClick = onAttack,
            colors = ButtonDefaults.buttonColors(
              containerColor = if (hud.attackReady) {
                MobiusLightPalette.ElectricBlue
              } else {
                MobiusLightPalette.ElectricBlue.copy(alpha = 0.72f)
              },
              contentColor = MobiusLightPalette.PureWhite,
            ),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
              .height(56.dp)
              .widthIn(min = 120.dp)
              .testTag("gameplay_attack_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Bolt,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.gameplay_attack_label),
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
            )
          }
        }
      }
    }

    // Lifecycle Status Overlays
    when (snapshot.phase) {
      GameplayScreenPhase.LOADING -> {
        OverlayBackdropCard(title = stringResource(R.string.gameplay_loading_title)) {
          CircularProgressIndicator(color = MobiusLightPalette.ElectricBlue)
        }
      }

      GameplayScreenPhase.READY -> {
        OverlayBackdropCard(
          title = hud?.let { formatStageHeader(it) } ?: stringResource(R.string.gameplay_ready_title),
          subtitle = stringResource(R.string.gameplay_ready_subtitle),
        ) {
          if (hud != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SummaryChip(
                label = "Squad",
                value = hud.characters.joinToString(" · ") { it.displayName },
                modifier = Modifier.weight(1.4f),
              )
              if (hud.hasBossEncounter) {
                SummaryChip(
                  label = "Goal",
                  value = "Boss + Signpost",
                  accentColor = Color(0xFFD32F2F),
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
          Button(
            onClick = { runOnce(onStart) },
            colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.ElectricBlue),
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("gameplay_play_button"),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.gameplay_start_action), fontWeight = FontWeight.Bold)
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = { runOnce(onExit) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_exit_button"),
          ) {
            Text(stringResource(R.string.gameplay_exit_action))
          }
        }
      }

      GameplayScreenPhase.PAUSED -> {
        OverlayBackdropCard(
          title = stringResource(R.string.gameplay_paused_title),
          subtitle = stringResource(R.string.gameplay_paused_subtitle),
        ) {
          Button(
            onClick = { runOnce(onResume) },
            colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.ElectricBlue),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_resume_button"),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.gameplay_resume_action), fontWeight = FontWeight.Bold)
          }
          if (hud?.canRecoverAtCheckpoint == true) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { runOnce(onRecoverAtCheckpoint) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_checkpoint_button"),
            ) {
              Text(stringResource(R.string.gameplay_checkpoint_action))
            }
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = { runOnce(onRestart) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_restart_button"),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.gameplay_restart_action))
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = { runOnce(onExit) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_exit_button"),
          ) {
            Text(stringResource(R.string.gameplay_exit_action))
          }
        }
      }

      GameplayScreenPhase.ACT_COMPLETED -> {
        val summary = hud?.completionSummary
        val isZoneComplete = hud?.isZoneComplete == true
        val nextLevelId = hud?.nextLevelId
        OverlayBackdropCard(
          title = if (isZoneComplete) {
            stringResource(R.string.gameplay_zone_clear_title)
          } else {
            stringResource(R.string.gameplay_act_clear_title)
          },
          subtitle = hud?.let {
            if (isZoneComplete) "${formatStageHeader(it)} · Zone Complete!"
            else formatStageHeader(it)
          },
          accentIcon = true,
        ) {
          if (summary != null) {
            StageResultsGrid(
              summary = summary,
              showBossRow = hud.hasBossEncounter,
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("gameplay_completion_summary"),
            )
          }
          if (!snapshot.transitionErrorMessage.isNullOrBlank()) {
            Text(
              text = snapshot.transitionErrorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD32F2F),
              modifier = Modifier
                .padding(bottom = 8.dp)
                .testTag("gameplay_transition_error"),
            )
          }
          if (nextLevelId != null && onNextAct != null) {
            Button(
              onClick = { runOnce { onNextAct(nextLevelId) } },
              colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.ElectricBlue),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_next_act_button"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.gameplay_next_act_action), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { runOnce(onRestart) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_replay_button"),
            ) {
              Text(stringResource(R.string.gameplay_replay_action), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { runOnce(onExit) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_exit_button"),
            ) {
              Text(stringResource(R.string.gameplay_exit_action))
            }
          } else if (isZoneComplete) {
            Button(
              onClick = { runOnce(onExit) },
              colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.EmeraldGreen),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_exit_button"),
            ) {
              Text(stringResource(R.string.gameplay_return_map_action), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { runOnce(onRestart) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_replay_button"),
            ) {
              Text(stringResource(R.string.gameplay_replay_action), fontWeight = FontWeight.Bold)
            }
          } else {
            Button(
              onClick = { runOnce(onRestart) },
              colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.EmeraldGreen),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_replay_button"),
            ) {
              Text(stringResource(R.string.gameplay_replay_action), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = { runOnce(onExit) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_exit_button"),
            ) {
              Text(stringResource(R.string.gameplay_exit_action))
            }
          }
        }
      }

      GameplayScreenPhase.FAILED -> {
        val summary = hud?.completionSummary
        OverlayBackdropCard(
          title = stringResource(R.string.gameplay_failed_title),
          subtitle = hud?.failureReason ?: "Squad defeated.",
        ) {
          if (summary != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("gameplay_failure_summary"),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SummaryChip(
                label = stringResource(R.string.gameplay_stat_checkpoints),
                value = "${summary.checkpointsReached}/${summary.totalCheckpoints}",
                modifier = Modifier.weight(1f),
              )
              SummaryChip(
                label = stringResource(R.string.gameplay_stat_rings_held),
                value = summary.ringsHeld.toString(),
                accentColor = MobiusGoldRing,
                modifier = Modifier.weight(1f),
              )
              SummaryChip(
                label = stringResource(R.string.gameplay_stat_time),
                value = formatRunTime(summary.clearTimeSeconds),
                modifier = Modifier.weight(1f),
              )
            }
          }
          if (hud?.canRecoverAtCheckpoint == true) {
            Button(
              onClick = { runOnce(onRecoverAtCheckpoint) },
              colors = ButtonDefaults.buttonColors(containerColor = MobiusLightPalette.ElectricBlue),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gameplay_retry_checkpoint_button"),
            ) {
              Text(stringResource(R.string.gameplay_checkpoint_action), fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
          }
          OutlinedButton(
            onClick = { runOnce(onRestart) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_restart_button"),
          ) {
            Text(stringResource(R.string.gameplay_restart_action))
          }
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedButton(
            onClick = { runOnce(onExit) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_exit_button"),
          ) {
            Text(stringResource(R.string.gameplay_exit_action))
          }
        }
      }

      GameplayScreenPhase.ERROR -> {
        OverlayBackdropCard(
          title = stringResource(R.string.gameplay_error_title),
          subtitle = snapshot.errorMessage ?: "Stage data could not be loaded.",
        ) {
          OutlinedButton(
            onClick = { runOnce(onExit) },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("gameplay_exit_button"),
          ) {
            Text(stringResource(R.string.gameplay_exit_action))
          }
        }
      }

      GameplayScreenPhase.RUNNING,
      GameplayScreenPhase.BOSS_ENCOUNTER,
      -> Unit
    }
  }
}

@Composable
private fun ContextualCueBanner(cue: GameplayContextualCue) {
  val accent = Color(cue.accentHex)
  Surface(
    color = MobiusLightPalette.PureWhite.copy(alpha = 0.94f),
    shape = RoundedCornerShape(14.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(1.25.dp, accent.copy(alpha = 0.72f)),
    modifier = Modifier
      .alpha(cue.alpha)
      .testTag("gameplay_contextual_cue"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(accent),
      )
      Text(
        text = cue.message,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MobiusLightPalette.InkPrimary,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SquadMemberHudPill(
  state: GameplayCharacterPresentationState,
  modifier: Modifier = Modifier,
) {
  val accent = when (state.characterId) {
    SquadCharacterIds.SONIC -> MobiusLightPalette.ElectricBlue
    SquadCharacterIds.TAILS -> Color(0xFFFF8F00)
    SquadCharacterIds.KNUCKLES -> Color(0xFFD32F2F)
    else -> MobiusLightPalette.ElectricBlue
  }
  val energyReadyFraction = (1f - state.abilityCooldownFraction).coerceIn(0f, 1f)

  Surface(
    color = MobiusLightPalette.PureWhite.copy(alpha = if (state.isAlive) 0.88f else 0.56f),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(
      width = if (state.abilityActive) 1.5.dp else 1.dp,
      color = if (state.abilityActive) accent else MobiusLightPalette.SoftDivider,
    ),
    modifier = modifier.testTag("gameplay_hud_${state.characterId}"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = state.displayName,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = MobiusLightPalette.InkPrimary,
          maxLines = 1,
        )
        Text(
          text = "${state.hp}/${state.maxHp}",
          fontSize = 10.sp,
          color = MobiusLightPalette.InkSecondary,
        )
      }
      LinearProgressIndicator(
        progress = { state.hpFraction },
        color = if (state.hpFraction > 0.35f) accent else Color(0xFFE53935),
        trackColor = MobiusLightPalette.SoftDivider.copy(alpha = 0.6f),
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp)),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = when {
            !state.isAlive -> "DOWN"
            state.abilityActive -> "${state.abilityLabel} ●"
            state.abilityAvailable -> "${state.abilityLabel} RDY"
            else -> "${state.abilityLabel} CD"
          },
          fontSize = 9.sp,
          fontWeight = FontWeight.SemiBold,
          color = when {
            !state.isAlive -> Color(0xFFE53935)
            state.abilityActive -> accent
            state.abilityAvailable -> MobiusLightPalette.EmeraldGreen
            else -> MobiusLightPalette.InkMuted
          },
          maxLines = 1,
        )
      }
      // Aerial ability energy / cooldown bar driven directly by runtime state
      LinearProgressIndicator(
        progress = { if (state.isAlive) energyReadyFraction else 0f },
        color = when {
          state.abilityActive -> accent
          state.abilityAvailable -> MobiusLightPalette.EmeraldGreen
          else -> MobiusLightPalette.InkMuted.copy(alpha = 0.55f)
        },
        trackColor = MobiusLightPalette.SoftDivider.copy(alpha = 0.45f),
        modifier = Modifier
          .fillMaxWidth()
          .height(2.5.dp)
          .clip(RoundedCornerShape(2.dp))
          .testTag("gameplay_ability_bar_${state.characterId}"),
      )
    }
  }
}

@Composable
private fun BossHealthHudBar(boss: GameplayBossHudState) {
  val phaseColor = when (boss.phase) {
    BossCombatPhase.TELEGRAPHING -> Color(0xFFFFA000)
    BossCombatPhase.ATTACKING -> Color(0xFFD32F2F)
    BossCombatPhase.VULNERABLE -> MobiusLightPalette.EmeraldGreen
    else -> MobiusLightPalette.RichPurple
  }
  val phaseLabel = when (boss.phase) {
    BossCombatPhase.TELEGRAPHING -> stringResource(R.string.gameplay_boss_incoming)
    BossCombatPhase.ATTACKING -> stringResource(R.string.gameplay_boss_dodge)
    BossCombatPhase.VULNERABLE -> stringResource(R.string.gameplay_boss_strike)
    else -> stringResource(R.string.gameplay_boss_active)
  }
  val barBg = if (boss.phase == BossCombatPhase.VULNERABLE) {
    Color(0xFFECFDF3).copy(alpha = 0.96f)
  } else {
    MobiusLightPalette.PureWhite.copy(alpha = 0.94f)
  }

  Surface(
    color = barBg,
    shape = RoundedCornerShape(14.dp),
    shadowElevation = 4.dp,
    border = BorderStroke(
      width = if (boss.phase == BossCombatPhase.VULNERABLE) 2.dp else 1.5.dp,
      color = phaseColor.copy(alpha = 0.85f),
    ),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("gameplay_boss_hp_bar"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = boss.displayName,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MobiusLightPalette.InkPrimary,
        )
        Surface(
          color = phaseColor.copy(alpha = 0.14f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "$phaseLabel · ${boss.currentHp}/${boss.maxHp}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = phaseColor,
            modifier = Modifier
              .padding(horizontal = 6.dp, vertical = 1.dp)
              .testTag("gameplay_boss_phase_label"),
          )
        }
      }
      LinearProgressIndicator(
        progress = { boss.hpFraction },
        color = if (boss.phase == BossCombatPhase.VULNERABLE) {
          MobiusLightPalette.EmeraldGreen
        } else {
          Color(0xFFD32F2F)
        },
        trackColor = MobiusLightPalette.SoftDivider,
        modifier = Modifier
          .fillMaxWidth()
          .height(7.dp)
          .clip(RoundedCornerShape(4.dp)),
      )
    }
  }
}

private fun formatStageHeader(hud: GameplayHudSnapshot): String =
  if (hud.levelTitle.contains(hud.actLabel, ignoreCase = true)) {
    hud.levelTitle
  } else {
    "${hud.levelTitle} · ${hud.actLabel}"
  }

@Composable
private fun StageResultsGrid(
  summary: GameplayCompletionSummary,
  showBossRow: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_rings_earned),
        value = summary.ringsEarned.toString(),
        accentColor = MobiusGoldRing,
        modifier = Modifier.weight(1f),
      )
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_xp_earned),
        value = summary.experienceEarned.toString(),
        accentColor = MobiusLightPalette.ElectricBlue,
        modifier = Modifier.weight(1f),
      )
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_rings_held),
        value = summary.ringsHeld.toString(),
        modifier = Modifier.weight(1f),
      )
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_enemies),
        value = summary.enemiesDefeated.toString(),
        modifier = Modifier.weight(1f),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_checkpoints),
        value = "${summary.checkpointsReached}/${summary.totalCheckpoints}",
        accentColor = MobiusLightPalette.EmeraldGreen,
        modifier = Modifier.weight(1f),
      )
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_time),
        value = formatRunTime(summary.clearTimeSeconds),
        modifier = Modifier.weight(1f),
      )
      SummaryChip(
        label = stringResource(R.string.gameplay_stat_survivors),
        value = "${summary.aliveSquadCount}/${summary.totalSquadCount}",
        modifier = Modifier.weight(1f),
      )
      if (showBossRow) {
        SummaryChip(
          label = stringResource(R.string.gameplay_stat_boss),
          value = if (summary.bossDefeated) {
            stringResource(R.string.gameplay_boss_defeated)
          } else {
            stringResource(R.string.gameplay_boss_pending)
          },
          accentColor = if (summary.bossDefeated) {
            MobiusLightPalette.EmeraldGreen
          } else {
            MobiusLightPalette.InkSecondary
          },
          modifier = Modifier.weight(1.25f),
        )
      }
    }
  }
}

@Composable
private fun SummaryChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  accentColor: Color = MobiusLightPalette.InkPrimary,
) {
  Surface(
    color = MobiusLightPalette.PearlSurface,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, MobiusLightPalette.SoftDivider),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = label,
        fontSize = 9.sp,
        color = MobiusLightPalette.InkMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = value,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun OverlayBackdropCard(
  title: String,
  subtitle: String? = null,
  accentIcon: Boolean = false,
  content: @Composable () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.34f)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = MobiusLightPalette.PureWhite,
      shape = RoundedCornerShape(22.dp),
      shadowElevation = 10.dp,
      border = BorderStroke(1.25.dp, MobiusLightPalette.SoftDivider),
      modifier = Modifier
        .padding(horizontal = 20.dp, vertical = 12.dp)
        .widthIn(max = 460.dp)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        if (accentIcon) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MobiusLightPalette.EmeraldGreen,
            modifier = Modifier
              .size(28.dp)
              .padding(bottom = 2.dp),
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MobiusLightPalette.InkPrimary,
        )
        if (!subtitle.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MobiusLightPalette.InkSecondary,
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        content()
      }
    }
  }
}

