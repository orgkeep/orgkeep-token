package org.orgkeep.token;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeatureTest {

    @Test
    void parsesOnTheFirstColon() {
        Feature feature = Feature.parse("billing:search");

        assertThat(feature).isEqualTo(new Feature("billing", "search"));
        assertThat(feature.role()).isEqualTo("billing:search");
    }

    @Test
    void rejectsWhatIsNotProductColonFeature() {
        assertThatThrownBy(() -> Feature.parse("billing")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Feature.parse("billing:search:more")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Feature.parse(":search")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lightweightMarker() {
        assertThat(LightweightMarker.isMarked(Map.of("lightweight", true))).isTrue();
        assertThat(LightweightMarker.isMarked(Map.of("lightweight", "true"))).isFalse();
        assertThat(LightweightMarker.isMarked(Map.of())).isFalse();
        assertThat(LightweightMarker.isMarked(null)).isFalse();
    }
}
