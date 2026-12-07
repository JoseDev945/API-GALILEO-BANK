package com.galileobank.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeviceInfoTest {

    private static final String CHROME_ANDROID =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";
    private static final String SAFARI_IPHONE =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1";
    private static final String EDGE_WINDOWS =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 Edg/126.0.0.0";
    private static final String FIREFOX_LINUX = "Mozilla/5.0 (X11; Linux x86_64; rv:127.0) Gecko/20100101 Firefox/127.0";
    private static final String SAFARI_MAC =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Safari/605.1.15";

    @Test
    void reconoceNavegadorYSistemaConUnNombreLegible() {
        assertThat(DeviceInfo.fromUserAgent(CHROME_ANDROID)).isEqualTo(new DeviceInfo("Chrome en Android", true));
        assertThat(DeviceInfo.fromUserAgent(SAFARI_IPHONE)).isEqualTo(new DeviceInfo("Safari en iOS", true));
        assertThat(DeviceInfo.fromUserAgent(EDGE_WINDOWS)).isEqualTo(new DeviceInfo("Edge en Windows", false));
        assertThat(DeviceInfo.fromUserAgent(FIREFOX_LINUX)).isEqualTo(new DeviceInfo("Firefox en Linux", false));
        assertThat(DeviceInfo.fromUserAgent(SAFARI_MAC)).isEqualTo(new DeviceInfo("Safari en macOS", false));
    }

    @Test
    void otrosNavegadoresConocidos() {
        assertThat(DeviceInfo.fromUserAgent("Mozilla/5.0 (Linux; Android 13) OPR/80.0 Chrome/120 Mobile").name())
                .isEqualTo("Opera en Android");
        assertThat(DeviceInfo.fromUserAgent("Mozilla/5.0 (Linux; Android 13) SamsungBrowser/24.0 Chrome/117 Mobile").name())
                .isEqualTo("Samsung Internet en Android");
        assertThat(DeviceInfo.fromUserAgent("Mozilla/5.0 (X11; CrOS x86_64 14541) Chrome/120").name())
                .isEqualTo("Chrome en ChromeOS");
        assertThat(DeviceInfo.fromUserAgent("Mozilla/5.0 (iPad; CPU OS 17_5 like Mac OS X) CriOS/126 Mobile").name())
                .isEqualTo("Chrome en iOS");
    }

    @Test
    void sinNavegadorReconocibleSeDiceSoloElSistemaOSeUsaElNombreGenerico() {
        assertThat(DeviceInfo.fromUserAgent("GalileoApp/1.0 (Android 14)")).isEqualTo(new DeviceInfo("Dispositivo Android", true));
        assertThat(DeviceInfo.fromUserAgent("curl/8.5.0")).isEqualTo(DeviceInfo.UNKNOWN);
        assertThat(DeviceInfo.fromUserAgent("Safari/605")).isEqualTo(new DeviceInfo("Safari", false));
    }

    @Test
    void sinCabeceraOVaciaEsDesconocido() {
        assertThat(DeviceInfo.fromUserAgent(null)).isEqualTo(DeviceInfo.UNKNOWN);
        assertThat(DeviceInfo.fromUserAgent("   ")).isEqualTo(DeviceInfo.UNKNOWN);
        assertThat(DeviceInfo.UNKNOWN.name()).isEqualTo("Dispositivo desconocido");
    }

    @Test
    void elTextoDelClienteNuncaSeCopiaAlNombre() {
        DeviceInfo hostil = DeviceInfo.fromUserAgent("<script>alert(1)</script> Chrome/1 Android'; DROP TABLE x;--");

        assertThat(hostil.name()).isEqualTo("Chrome en Android");
        assertThat(DeviceInfo.fromUserAgent("<script>alert(1)</script>")).isEqualTo(DeviceInfo.UNKNOWN);
    }

    @Test
    void soloMiraLosPrimeros300Caracteres() {
        String largo = "x".repeat(300) + " Chrome/1 Android";

        assertThat(DeviceInfo.fromUserAgent(largo)).isEqualTo(DeviceInfo.UNKNOWN);
    }
}
