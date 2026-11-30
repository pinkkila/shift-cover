package com.pinkkila.backend.scheduling;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TravelTimeTests {

    private static final GeoPoint HERE = new GeoPoint(60.17, 24.93);

    @Test
    void theSamePlaceTakesOnlyTheBuffer() {
        assertThat(TravelTime.minutes(HERE, HERE)).isEqualTo(10);
    }

    @Test
    void aTenthOfADegreeNorthIs11KilometresAnd45Minutes() {
        GeoPoint north = new GeoPoint(60.27, 24.93);

        // 11.12 km × 1.3 road factor = 14.46 km. At 25 km/h that is 34.7 min, rounded up to 35, plus the buffer.
        assertThat(HERE.distanceKmTo(north)).isCloseTo(11.12, within(0.01));
        assertThat(TravelTime.minutes(HERE, north)).isEqualTo(45);
    }

    @Test
    void aTenthOfADegreeEastIsShorterThisFarNorth() {
        GeoPoint east = new GeoPoint(60.17, 25.03);

        // A degree of longitude shrinks with cos(latitude): about half of 11.12 km at 60° N.
        assertThat(HERE.distanceKmTo(east)).isCloseTo(5.53, within(0.01));
        assertThat(TravelTime.minutes(HERE, east)).isEqualTo(28);
    }

    @Test
    void itTakesAsLongBothWays() {
        GeoPoint west = new GeoPoint(60.205, 24.655);

        assertThat(TravelTime.minutes(HERE, west)).isEqualTo(59).isEqualTo(TravelTime.minutes(west, HERE));
    }

}
