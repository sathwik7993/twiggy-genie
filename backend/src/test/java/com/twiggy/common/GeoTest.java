package com.twiggy.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoTest {

    @Test
    void haversineMatchesKnownDistance() {
        // Bengaluru centre to Mumbai centre is about 845 km in a straight line
        double km = Geo.distanceKm(12.9716, 77.5946, 19.0760, 72.8777);
        assertThat(km).isCloseTo(845, within(10.0));
    }

    @Test
    void etaIsPrepPlusTravelPlusBuffer() {
        // 5 km at 20 km/h = 15 min, + 5 min buffer, + 10 min prep
        assertThat(Geo.etaMinutes(10, 5.0)).isEqualTo(30);
        assertThat(Geo.etaMinutes(10, 0.0)).isEqualTo(15);
    }
}
