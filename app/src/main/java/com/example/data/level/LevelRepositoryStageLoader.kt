package com.example.data.level

import com.example.domain.simulation.StageLevelLoadOutcome
import com.example.domain.simulation.StageLevelLoader

/**
 * Clean bridge adapting Phase 2's [LevelRepository] to Phase 3E's pure-Kotlin [StageLevelLoader]
 * port without introducing Android or data-layer imports into `com.example.domain.simulation`.
 */
class LevelRepositoryStageLoader(
  private val levelRepository: LevelRepository,
) : StageLevelLoader {

  override suspend fun loadValidatedLevel(levelId: String): StageLevelLoadOutcome =
    when (val result = levelRepository.loadLevel(levelId)) {
      is LevelLoadResult.Success -> StageLevelLoadOutcome.Loaded(
        level = result.level,
        validationWarningCount = result.validationReport.warnings.size,
      )

      is LevelLoadResult.Failure -> StageLevelLoadOutcome.Failed(
        requestedLevelId = result.levelId,
        reason = result.error.message,
      )
    }
}
