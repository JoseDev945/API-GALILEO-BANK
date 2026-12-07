package com.galileobank.cards.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.cards.application.ListCardsUseCase;
import com.galileobank.cards.application.UpdateCardSettingsUseCase;
import com.galileobank.cards.domain.Card;
import com.galileobank.cards.domain.CardErrors;
import com.galileobank.cards.domain.CardNetwork;
import com.galileobank.cards.domain.CardType;
import com.galileobank.shared.domain.Money;
import io.micrometer.tracing.Tracer;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(TarjetasController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class TarjetasControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID CARD_ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000c1");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListCardsUseCase listCards;

    @MockitoBean
    private UpdateCardSettingsUseCase updateSettings;

    @MockitoBean
    private Tracer tracer;

    private static Card debit() {
        return new Card(CARD_ID, OWNER, CardType.DEBITO, CardNetwork.VISA, "4821", "ANA MORALES",
                YearMonth.of(2029, 8), null, null, false, true, false);
    }

    private static Card credit() {
        return new Card(UUID.randomUUID(), OWNER, CardType.CREDITO, CardNetwork.MASTERCARD, "7710", "ANA MORALES",
                YearMonth.of(2028, 3), Money.of("5000"), Money.of("2800"), false, true, true);
    }

    private ResultActions patchear(String id, String json) throws Exception {
        return mockMvc.perform(patch("/api/v1/tarjetas/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json).principal(OWNER::toString));
    }

    @Test
    void devuelveLasTarjetasDelClienteConElContratoDelFront() throws Exception {
        when(listCards.execute(OWNER)).thenReturn(List.of(debit(), credit()));

        mockMvc.perform(get("/api/v1/tarjetas").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(CARD_ID.toString()))
                .andExpect(jsonPath("$[0].tipo").value("debito"))
                .andExpect(jsonPath("$[0].red").value("VISA"))
                .andExpect(jsonPath("$[0].ultimos4").value("4821"))
                .andExpect(jsonPath("$[0].titular").value("ANA MORALES"))
                .andExpect(jsonPath("$[0].vence").value("08/29"))
                .andExpect(jsonPath("$[0].bloqueada").value(false))
                .andExpect(jsonPath("$[0].comprasEnLinea").value(true))
                .andExpect(jsonPath("$[0].internacional").value(false))
                .andExpect(jsonPath("$[0].limite").doesNotExist())
                .andExpect(jsonPath("$[0].disponible").doesNotExist())
                .andExpect(jsonPath("$[1].tipo").value("credito"))
                .andExpect(jsonPath("$[1].red").value("MASTERCARD"))
                .andExpect(jsonPath("$[1].vence").value("03/28"))
                .andExpect(jsonPath("$[1].limite").value(5000.00))
                .andExpect(jsonPath("$[1].disponible").value(2800.00))
                // El id del cliente nunca sale en la respuesta.
                .andExpect(content().string(not(containsString(OWNER.toString()))));
    }

    @Test
    void patchPasaSoloLosInterruptoresEnviadosYDevuelveLaTarjeta() throws Exception {
        when(updateSettings.execute(OWNER, CARD_ID, true, null, null)).thenReturn(debit().withSettings(true, null, null));

        patchear(CARD_ID.toString(), "{\"bloqueada\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueada").value(true))
                .andExpect(jsonPath("$.ultimos4").value("4821"));

        verify(updateSettings).execute(OWNER, CARD_ID, true, null, null);
    }

    @Test
    void unaTarjetaAjenaOInexistenteDevuelve404() throws Exception {
        when(updateSettings.execute(OWNER, CARD_ID, false, null, null)).thenThrow(CardErrors.notFound());

        patchear(CARD_ID.toString(), "{\"bloqueada\":false}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TARJETA_NO_ENCONTRADA"));
    }

    @Test
    void cuerpoVacioOIdInvalidoDevuelven400SinLlamarAlCasoDeUso() throws Exception {
        patchear(CARD_ID.toString(), "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));
        patchear(CARD_ID.toString(), "{\"bloqueada\":\"quizas\"}").andExpect(status().isBadRequest());
        patchear("no-es-un-id", "{\"bloqueada\":true}").andExpect(status().isBadRequest());

        verifyNoInteractions(updateSettings);
    }

    @Test
    void sinClienteAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/tarjetas")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
        mockMvc.perform(patch("/api/v1/tarjetas/" + CARD_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloqueada\":true}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(listCards, updateSettings);
    }
}
