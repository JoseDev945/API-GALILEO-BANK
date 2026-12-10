package com.galileobank.contacts.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.contacts.application.ListFrequentContactsUseCase;
import com.galileobank.contacts.domain.FrequentContact;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ContactosController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class ContactosControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID LUIS = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000e1");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListFrequentContactsUseCase list;

    @MockitoBean
    private Tracer tracer;

    @Test
    void devuelveLosCuatroCamposDelFrontYNadaMas() throws Exception {
        when(list.execute(OWNER, 8)).thenReturn(List.of(
                new FrequentContact(OWNER, LUIS, "Luis Pérez", 3, Instant.parse("2026-12-06T15:00:00Z"))));

        mockMvc.perform(get("/api/v1/contactos/frecuentes").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(LUIS.toString()))
                .andExpect(jsonPath("$[0].nombre").value("Luis Pérez"))
                .andExpect(jsonPath("$[0].iniciales").value("LP"))
                .andExpect(jsonPath("$[0].tone").value(org.hamcrest.Matchers.anyOf(
                        org.hamcrest.Matchers.is("blue"), org.hamcrest.Matchers.is("gold"),
                        org.hamcrest.Matchers.is("green"), org.hamcrest.Matchers.is("navy"))))
                .andExpect(jsonPath("$[0].*").value(org.hamcrest.Matchers.hasSize(4)))
                .andExpect(jsonPath("$[0].sendCount").doesNotExist());
    }

    @Test
    void elColorEsEstableParaElMismoContactoYElLimiteSePasa() throws Exception {
        when(list.execute(OWNER, 3)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/contactos/frecuentes").param("limite", "3").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        FrequentContact luis = FrequentContact.first(OWNER, LUIS, "Luis Pérez", Instant.now());
        org.assertj.core.api.Assertions.assertThat(ContactoResponse.from(luis).tone())
                .isEqualTo(ContactoResponse.from(luis.sentAgain("Luis Pérez", Instant.now())).tone());
    }
}
