package com.galileobank.support.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GeoPointTest {

    @Test
    void laDistanciaAUnMismoPuntoEsCero() {
        GeoPoint p = new GeoPoint(8.98, -79.52);

        assertThat(p.distanceKmTo(p)).isZero();
    }

    @Test
    void calculaLaDistanciaEntreDosPuntosConocidos() {
        // Un grado de latitud son ~111,2 km.
        double km = new GeoPoint(0, 0).distanceKmTo(new GeoPoint(1, 0));

        assertThat(km).isBetween(111.0, 111.4);
    }

    @Test
    void laDistanciaEsSimetrica() {
        GeoPoint a = new GeoPoint(8.9824, -79.5199);
        GeoPoint b = new GeoPoint(8.9526, -79.5359);

        assertThat(a.distanceKmTo(b)).isEqualTo(b.distanceKmTo(a));
    }

    @ParameterizedTest
    @CsvSource({"91,0", "-91,0", "0,181", "0,-181", "NaN,0", "0,NaN"})
    void rechazaCoordenadasImposibles(double lat, double lng) {
        assertThatThrownBy(() -> new GeoPoint(lat, lng)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aceptaLosLimitesExactos() {
        assertThat(new GeoPoint(90, 180).lat()).isEqualTo(90);
        assertThat(new GeoPoint(-90, -180).lng()).isEqualTo(-180);
    }
}
