package com.galileobank.identity.infrastructure.sqlserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.galileobank.shared.domain.DomainException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProvincesTest {

    static ProvinceRef fila(int id, String nombre) {
        ProvinceRef ref = new ProvinceRef();
        ref.id = (short) id;
        ref.name = nombre;
        return ref;
    }

    private final Provinces provincias = new Provinces(List.of(fila(8, "Panamá"), fila(2, "Coclé")));

    @Test
    void buscaPorNombreSinImportarTildesNiMayusculas() {
        assertThat(provincias.idOf("Panamá")).isEqualTo((short) 8);
        assertThat(provincias.idOf("  panama ")).isEqualTo((short) 8);
        assertThat(provincias.idOf("COCLE")).isEqualTo((short) 2);
    }

    @Test
    void devuelveElNombreOficialDelCatalogo() {
        assertThat(provincias.nameOf((short) 8)).isEqualTo("Panamá");
        assertThat(provincias.nameOf((short) 99)).isEmpty();
    }

    @Test
    void unaProvinciaInexistenteEsUnErrorDeNegocio() {
        Throwable error = catchThrowable(() -> provincias.idOf("Narnia"));

        assertThat(error).isInstanceOf(DomainException.class);
        assertThat(((DomainException) error).code()).isEqualTo("PROVINCIA_INVALIDA");
    }
}
