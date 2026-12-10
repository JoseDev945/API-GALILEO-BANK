package com.galileobank.payments.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.payments.application.CancelScheduledPaymentUseCase;
import com.galileobank.payments.application.ListPaymentCategoriesUseCase;
import com.galileobank.payments.application.ListPaymentHistoryUseCase;
import com.galileobank.payments.application.ListUpcomingPaymentsUseCase;
import com.galileobank.payments.application.PayScheduledPaymentUseCase;
import com.galileobank.payments.application.SchedulePaymentUseCase;
import com.galileobank.payments.domain.PaymentCategory;
import com.galileobank.payments.domain.PaymentErrors;
import com.galileobank.payments.domain.PaymentReceipt;
import com.galileobank.payments.domain.ScheduledPayment;
import com.galileobank.shared.domain.Money;
import io.micrometer.tracing.Tracer;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(PagosController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
@Import(PagosControllerTest.RelojFijo.class)
class PagosControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000e1");
    private static final String URL = "/api/v1/pagos";

    @TestConfiguration
    static class RelojFijo {
        @Bean
        Clock clock() {
            // 6 de diciembre de 2026, 10:42 en Panamá.
            return Clock.fixed(Instant.parse("2026-12-06T15:42:10Z"), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListPaymentCategoriesUseCase categories;

    @MockitoBean
    private ListUpcomingPaymentsUseCase upcoming;

    @MockitoBean
    private SchedulePaymentUseCase schedule;

    @MockitoBean
    private CancelScheduledPaymentUseCase cancel;

    @MockitoBean
    private PayScheduledPaymentUseCase pay;

    @MockitoBean
    private ListPaymentHistoryUseCase history;

    @MockitoBean
    private Tracer tracer;

    private static ScheduledPayment payment() {
        return new ScheduledPayment(ID, OWNER, "electricidad", "Electricidad", "NIS-0045123", Money.of("38.75"),
                LocalDate.of(2026, 12, 10), Instant.parse("2026-12-06T15:42:10Z"));
    }

    private ResultActions programar(String json) throws Exception {
        return mockMvc.perform(post(URL + "/programados").contentType(MediaType.APPLICATION_JSON).content(json)
                .principal(OWNER::toString));
    }

    private static String body(String categoria, String referencia, String monto, String vence) {
        return """
                {"categoriaId":"%s","referencia":"%s","monto":%s,"vence":"%s"}""".formatted(categoria, referencia, monto, vence);
    }

    @Test
    void listaLasCategoriasConElContratoDelFront() throws Exception {
        when(categories.execute()).thenReturn(List.of(new PaymentCategory("electricidad", "Electricidad", "bolt")));

        mockMvc.perform(get(URL + "/categorias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("electricidad"))
                .andExpect(jsonPath("$[0].nombre").value("Electricidad"))
                .andExpect(jsonPath("$[0].icon").value("bolt"));
    }

    @Test
    void losProximosPagosTraenLosCuatroCamposDelFrontMasLosExtra() throws Exception {
        when(upcoming.execute(OWNER)).thenReturn(List.of(payment()));

        mockMvc.perform(get(URL + "/proximos").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].titulo").value("Electricidad"))
                .andExpect(jsonPath("$[0].vence").value("Vence el 10 de dic."))
                .andExpect(jsonPath("$[0].monto").value(38.75))
                .andExpect(jsonPath("$[0].categoriaId").value("electricidad"))
                .andExpect(jsonPath("$[0].referencia").value("NIS-0045123"))
                .andExpect(jsonPath("$[0].fechaVencimiento").value("2026-12-10"));
    }

    @Test
    void programarDevuelve201UsandoElClienteDelToken() throws Exception {
        when(schedule.execute(any())).thenReturn(payment());

        programar(body("electricidad", "NIS-0045123", "38.75", "2026-12-10"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.vence").value("Vence el 10 de dic."));

        ArgumentCaptor<SchedulePaymentUseCase.Command> command = ArgumentCaptor.forClass(SchedulePaymentUseCase.Command.class);
        verify(schedule).execute(command.capture());
        assertThat(command.getValue().ownerId()).isEqualTo(OWNER);
        assertThat(command.getValue().categoryId()).isEqualTo("electricidad");
        assertThat(command.getValue().amount()).isEqualTo(Money.of("38.75"));
        assertThat(command.getValue().dueDate()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void unaReglaDeNegocioSeTraduceAProblemJsonConSuCodigo() throws Exception {
        when(schedule.execute(any())).thenThrow(PaymentErrors.invalidCategory());

        programar(body("zzz", "x", "1", "2026-12-10"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CATEGORIA_NO_VALIDA"));
    }

    @Test
    void datosInvalidosSonErrorDeValidacion() throws Exception {
        for (String json : List.of(
                body("", "x", "1", "2026-12-10"),
                body("electricidad", " ", "1", "2026-12-10"),
                body("electricidad", "x".repeat(41), "1", "2026-12-10"),
                body("electricidad", "x", "0", "2026-12-10"),
                body("electricidad", "x", "-3", "2026-12-10"),
                body("electricidad", "x", "1.005", "2026-12-10"),
                "{\"categoriaId\":\"electricidad\",\"referencia\":\"x\",\"monto\":1}",
                body("electricidad", "x", "1", "10/12/2026"),
                "{}", "")) {
            programar(json).andExpect(status().isBadRequest());
        }
    }

    @Test
    void pagarDevuelveElComprobanteYUsaElClienteDelToken() throws Exception {
        UUID cuenta = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
        when(pay.execute(OWNER, ID, cuenta)).thenReturn(new PaymentReceipt(
                ID, OWNER, "Electricidad", "NIS-0045123", Money.of("38.75"), cuenta, Instant.parse("2026-12-06T15:42:10Z")));

        mockMvc.perform(post(URL + "/programados/" + ID + "/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origenId\":\"" + cuenta + "\"}").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.titulo").value("Electricidad"))
                .andExpect(jsonPath("$.referencia").value("NIS-0045123"))
                .andExpect(jsonPath("$.monto").value(38.75))
                .andExpect(jsonPath("$.origenId").value(cuenta.toString()))
                .andExpect(jsonPath("$.fecha").value("2026-12-06T15:42:10Z"));
    }

    @Test
    void pagarConOrigenInvalidoOReglaDeNegocioFalla() throws Exception {
        for (String json : List.of("{}", "{\"origenId\":\"\"}", "{\"origenId\":\"" + "-".repeat(36) + "\"}",
                "{\"origenId\":\"no-es-un-uuid\"}", "")) {
            mockMvc.perform(post(URL + "/programados/" + ID + "/pagar").contentType(MediaType.APPLICATION_JSON)
                    .content(json).principal(OWNER::toString)).andExpect(status().isBadRequest());
        }
        when(pay.execute(any(), any(), any())).thenThrow(
                new com.galileobank.shared.domain.BusinessRuleException("SALDO_INSUFICIENTE", "no alcanza"));
        mockMvc.perform(post(URL + "/programados/" + ID + "/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origenId\":\"" + UUID.randomUUID() + "\"}").principal(OWNER::toString))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SALDO_INSUFICIENTE"));
    }

    @Test
    void cancelarDevuelve204YUnoAjenoEs404() throws Exception {
        mockMvc.perform(delete(URL + "/programados/" + ID).principal(OWNER::toString)).andExpect(status().isNoContent());
        verify(cancel).execute(OWNER, ID);

        org.mockito.Mockito.doThrow(PaymentErrors.notFound()).when(cancel).execute(any(), any());
        mockMvc.perform(delete(URL + "/programados/" + UUID.randomUUID()).principal(OWNER::toString))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PAGO_NO_ENCONTRADO"));
        mockMvc.perform(delete(URL + "/programados/no-es-uuid").principal(OWNER::toString))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elHistorialDevuelveLosComprobantesConElMismoContratoQueAlPagar() throws Exception {
        when(history.execute(OWNER, 50)).thenReturn(List.of(new PaymentReceipt(
                ID, OWNER, "Electricidad", "NIS-0045123", Money.of("38.75"), ID, Instant.parse("2026-12-06T15:42:10Z"))));

        mockMvc.perform(get(URL + "/historial").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].titulo").value("Electricidad"))
                .andExpect(jsonPath("$[0].monto").value(38.75))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-06T15:42:10Z"))
                .andExpect(jsonPath("$[0].propietario").doesNotExist()); // el dueño no sale en la respuesta
    }

    @Test
    void elHistorialAceptaUnLimiteYSinPagosEsUnaListaVacia() throws Exception {
        when(history.execute(OWNER, 5)).thenReturn(List.of());

        mockMvc.perform(get(URL + "/historial").param("limite", "5").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
