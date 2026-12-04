package com.galileobank.support.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.support.domain.FaqCategory;
import com.galileobank.support.domain.PlaceType;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class StaticCatalogsTest {

    @Test
    void lasPreguntasTienenIdsUnicosYCubrenTodasLasCategorias() {
        var faqs = new StaticFaqCatalog().all();

        assertThat(faqs).extracting(f -> f.id()).doesNotHaveDuplicates();
        assertThat(faqs).extracting(f -> f.category()).containsAll(java.util.List.of(FaqCategory.values()));
        assertThat(faqs).allSatisfy(f -> assertThat(f.question()).isNotBlank());
    }

    @Test
    void losPuntosTienenIdsUnicosUbicacionYSoloLasSucursalesTienenTelefono() {
        var places = new StaticPlaceCatalog().all();

        assertThat(new HashSet<>(places.stream().map(p -> p.id()).toList())).hasSameSizeAs(places);
        assertThat(places).allSatisfy(p -> assertThat(p.location()).isNotNull());
        assertThat(places).filteredOn(p -> p.type() == PlaceType.SUCURSAL).allSatisfy(p -> assertThat(p.phone()).isNotNull());
        assertThat(places).filteredOn(p -> p.type() == PlaceType.ATM).allSatisfy(p -> assertThat(p.phone()).isNull());
    }
}
