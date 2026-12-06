package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class JwtConfigTest {

    private final JwtConfig config = new JwtConfig();

    private static JwtProperties conSecreto(String secret) {
        return new JwtProperties(secret, Duration.ofHours(1), "galileo");
    }

    @Test
    void usaLaClaveConfiguradaDecodificadaDeBase64() {
        byte[] bytes = "0123456789abcdef0123456789abcdef".getBytes();

        SecretKey key = config.jwtSigningKey(conSecreto(Base64.getEncoder().encodeToString(bytes)));

        assertThat(key.getEncoded()).isEqualTo(bytes);
        assertThat(key.getAlgorithm()).isEqualTo("HmacSHA256");
    }

    @Test
    void sinClaveConfiguradaGeneraUnaAleatoriaDeLongitudSuficienteYDistintaCadaVez() {
        SecretKey a = config.jwtSigningKey(conSecreto(null));
        SecretKey b = config.jwtSigningKey(conSecreto("  "));

        assertThat(a.getEncoded()).hasSize(JwtConfig.MIN_KEY_BYTES);
        assertThat(a.getEncoded()).isNotEqualTo(b.getEncoded());
    }

    @Test
    void rechazaUnaClaveMasCortaQue256Bits() {
        String corta = Base64.getEncoder().encodeToString("muy-corta".getBytes());

        assertThatThrownBy(() -> config.jwtSigningKey(conSecreto(corta)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void rechazaUnaClaveQueNoEsBase64SinRevelarSuValor() {
        assertThatThrownBy(() -> config.jwtSigningKey(conSecreto("esto no es base64 !!!")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Base64")
                .hasMessageNotContaining("esto no es base64");
    }

    @Test
    void elToStringDeLasPropiedadesNoMuestraLaClave() {
        assertThat(conSecreto("secreto-super-privado").toString()).doesNotContain("secreto-super-privado");
    }
}
