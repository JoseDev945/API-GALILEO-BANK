package com.galileobank.support.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.support.application.FindPlacesUseCase;
import com.galileobank.support.application.ListFaqsUseCase;
import com.galileobank.support.application.PlaceWithDistance;
import com.galileobank.support.domain.Faq;
import com.galileobank.support.domain.FaqCategory;
import com.galileobank.support.domain.GeoPoint;
import com.galileobank.support.domain.Place;
import com.galileobank.support.domain.PlaceType;
import io.micrometer.tracing.Tracer;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AyudaController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class AyudaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListFaqsUseCase listFaqs;

    @MockitoBean
    private FindPlacesUseCase findPlaces;

    @MockitoBean
    private Tracer tracer;

    private static PlaceWithDistance sucursal(Double km) {
        return new PlaceWithDistance(new Place("l2", PlaceType.SUCURSAL, "Sucursal Obarrio", "Av. Samuel Lewis",
                "Lun–Vie 8:00–17:00", "+507 300-0001", true, new GeoPoint(8.9889, -79.5206)), km);
    }

    @Test
    void faqsDevuelveLaCategoriaConElTextoDeLaApp() throws Exception {
        when(listFaqs.execute()).thenReturn(List.of(new Faq("f5", FaqCategory.TARJETAS, "¿Cómo bloqueo?", "Así.")));

        mockMvc.perform(get("/api/v1/ayuda/faqs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("f5"))
                .andExpect(jsonPath("$[0].categoria").value("Tarjetas"))
                .andExpect(jsonPath("$[0].pregunta").value("¿Cómo bloqueo?"))
                .andExpect(jsonPath("$[0].respuesta").value("Así."));
    }

    @Test
    void ubicacionesConCoordenadasDevuelveLaDistanciaConUnDecimal() throws Exception {
        when(findPlaces.execute(any(), any())).thenReturn(List.of(sucursal(0.8349)));

        mockMvc.perform(get("/api/v1/ubicaciones").param("lat", "8.9824").param("lng", "-79.5199"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("sucursal"))
                .andExpect(jsonPath("$[0].distanciaKm").value(0.8))
                .andExpect(jsonPath("$[0].abierto").value(true))
                .andExpect(jsonPath("$[0].telefono").value("+507 300-0001"))
                .andExpect(jsonPath("$[0].lat").value(8.9889));

        verify(findPlaces).execute(eq(new GeoPoint(8.9824, -79.5199)), isNull());
    }

    @Test
    void sinCoordenadasOmiteLaDistanciaYAceptaElTipoEnMinusculas() throws Exception {
        when(findPlaces.execute(any(), any())).thenReturn(List.of(sucursal(null)));

        mockMvc.perform(get("/api/v1/ubicaciones").param("tipo", "atm"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].distanciaKm").doesNotExist());

        verify(findPlaces).execute(isNull(), eq(PlaceType.ATM));
    }

    @Test
    void unaSolaCoordenadaDevuelve422() throws Exception {
        mockMvc.perform(get("/api/v1/ubicaciones").param("lat", "8.9"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("UBICACION_INCOMPLETA"));
    }

    @Test
    void coordenadasFueraDeRangoDevuelven400() throws Exception {
        mockMvc.perform(get("/api/v1/ubicaciones").param("lat", "95").param("lng", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unTipoDesconocidoDevuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/ubicaciones").param("tipo", "banco"))
                .andExpect(status().isBadRequest());
    }
}
