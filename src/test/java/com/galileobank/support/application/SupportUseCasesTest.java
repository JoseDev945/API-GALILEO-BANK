package com.galileobank.support.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.galileobank.support.domain.Faq;
import com.galileobank.support.domain.FaqCategory;
import com.galileobank.support.domain.GeoPoint;
import com.galileobank.support.domain.Place;
import com.galileobank.support.domain.PlaceType;
import java.util.List;
import org.junit.jupiter.api.Test;

class SupportUseCasesTest {

    private static Place place(String id, PlaceType type, String name, double lat, double lng) {
        return new Place(id, type, name, "dir", "24 horas", null, true, new GeoPoint(lat, lng));
    }

    private final List<Place> places = List.of(
            place("lejos", PlaceType.ATM, "Zeta", 9.5, -79.5),
            place("cerca", PlaceType.SUCURSAL, "Beta", 9.001, -79.5),
            place("medio", PlaceType.ATM, "Alfa", 9.2, -79.5));
    private final FindPlacesUseCase findPlaces = new FindPlacesUseCase(() -> places);

    @Test
    void devuelveLasPreguntasDelCatalogoTalCual() {
        Faq faq = new Faq("f1", FaqCategory.CUENTA, "¿Y?", "Sí.");

        assertThat(new ListFaqsUseCase(() -> List.of(faq)).execute()).containsExactly(faq);
    }

    @Test
    void conUbicacionOrdenaPorCercaniaYCalculaLaDistancia() {
        List<PlaceWithDistance> result = findPlaces.execute(new GeoPoint(9.0, -79.5), null);

        assertThat(result).extracting(r -> r.place().id()).containsExactly("cerca", "medio", "lejos");
        assertThat(result.get(0).distanceKm()).isLessThan(0.2);
        assertThat(result.get(2).distanceKm()).isBetween(55.0, 56.0);
    }

    @Test
    void sinUbicacionOrdenaPorNombreYNoDevuelveDistancia() {
        List<PlaceWithDistance> result = findPlaces.execute(null, null);

        assertThat(result).extracting(r -> r.place().name()).containsExactly("Alfa", "Beta", "Zeta");
        assertThat(result).allSatisfy(r -> assertThat(r.distanceKm()).isNull());
    }

    @Test
    void filtraPorTipo() {
        assertThat(findPlaces.execute(null, PlaceType.ATM)).extracting(r -> r.place().id())
                .containsExactly("medio", "lejos");
        assertThat(findPlaces.execute(null, PlaceType.SUCURSAL)).extracting(r -> r.place().id())
                .containsExactly("cerca");
    }
}
