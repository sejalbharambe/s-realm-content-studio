package com.srealm.contentstudio.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.srealm.contentstudio.domain.TransitionType;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TransitionTypeConstraintUpdaterTest {

  @Test
  void recognizesTheStaleOriginalTransitionConstraint() {
    String staleDefinition =
        "CHECK (((transition_type)::text = ANY ((ARRAY['NONE', 'CROSSFADE'])::text[])))";

    assertThat(TransitionTypeConstraintUpdater.supportsEveryTransition(staleDefinition)).isFalse();
  }

  @Test
  void generatedConstraintContainsEverySupportedTransition() {
    String values = TransitionTypeConstraintUpdater.transitionValuesSql();

    assertThat(Arrays.stream(TransitionType.values()).map(TransitionType::name))
        .allMatch(value -> values.contains("'" + value + "'"));
    assertThat(TransitionTypeConstraintUpdater.supportsEveryTransition(values)).isTrue();
  }
}
