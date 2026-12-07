package com.galileobank.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000f1");
    private static final UUID USER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final Instant T0 = Instant.parse("2026-12-06T10:00:00Z");
    private static final Instant EXPIRA = Instant.parse("2026-12-06T11:00:00Z");

    @Test
    void alAbrirseTomaElDispositivoYLaActividadEsLaCreacion() {
        Session s = Session.open(ID, USER, new DeviceInfo("Chrome en Android", true), T0, EXPIRA);

        assertThat(s.deviceName()).isEqualTo("Chrome en Android");
        assertThat(s.mobile()).isTrue();
        assertThat(s.createdAt()).isEqualTo(T0);
        assertThat(s.lastSeenAt()).isEqualTo(T0);
        assertThat(s.expiresAt()).isEqualTo(EXPIRA);
    }

    @Test
    void seenAtSoloCambiaLaUltimaActividad() {
        Session s = Session.open(ID, USER, DeviceInfo.UNKNOWN, T0, EXPIRA);
        Instant despues = T0.plusSeconds(90);

        Session vista = s.seenAt(despues);

        assertThat(vista.lastSeenAt()).isEqualTo(despues);
        assertThat(vista).usingRecursiveComparison().ignoringFields("lastSeenAt").isEqualTo(s);
    }

    @Test
    void venceEnElInstanteExactoDelVencimiento() {
        Session s = Session.open(ID, USER, DeviceInfo.UNKNOWN, T0, EXPIRA);

        assertThat(s.isExpiredAt(EXPIRA.minusSeconds(1))).isFalse();
        assertThat(s.isExpiredAt(EXPIRA)).isTrue();
        assertThat(s.isExpiredAt(EXPIRA.plusSeconds(1))).isTrue();
    }

    @Test
    void ningunCampoPuedeSerNulo() {
        assertThatThrownBy(() -> new Session(null, USER, "x", false, T0, T0, EXPIRA)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(ID, null, "x", false, T0, T0, EXPIRA)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(ID, USER, null, false, T0, T0, EXPIRA)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(ID, USER, "x", false, null, T0, EXPIRA)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(ID, USER, "x", false, T0, null, EXPIRA)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Session(ID, USER, "x", false, T0, T0, null)).isInstanceOf(NullPointerException.class);
    }
}
