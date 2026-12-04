package com.galileobank.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.galileobank.shared.domain.UnauthorizedException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthenticatedUserTest {

    @Test
    void devuelveElIdDelClienteDesdeElNombreDelPrincipal() {
        UUID id = UUID.randomUUID();

        assertThat(AuthenticatedUser.idOf(id::toString)).isEqualTo(id);
    }

    @Test
    void sinPrincipalOConUnSujetoQueNoEsUnIdResponde401() {
        assertThatThrownBy(() -> AuthenticatedUser.idOf(null)).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> AuthenticatedUser.idOf(() -> "no-es-un-uuid"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code").isEqualTo("NO_AUTENTICADO");
    }
}
