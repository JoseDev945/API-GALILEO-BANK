package com.galileobank.transfers.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.Money;
import com.galileobank.transfers.application.MakeTransferCommand;
import com.galileobank.transfers.application.MakeTransferUseCase;
import com.galileobank.transfers.domain.Transfer;
import com.galileobank.transfers.domain.TransferMode;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TransferenciasController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class TransferenciasControllerTest {

    private static final UUID OWNER = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");
    private static final UUID FROM = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-0000000000a1");
    private static final String URL = "/api/v1/transferencias";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MakeTransferUseCase makeTransfer;

    @MockitoBean
    private Tracer tracer;

    private static String body(String modo, String origen, String destino, String monto, String concepto) {
        return """
                {"modo":"%s","origenId":"%s","destino":"%s","monto":%s,"concepto":"%s"}"""
                .formatted(modo, origen, destino, monto, concepto);
    }

    private org.springframework.test.web.servlet.ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json).principal(OWNER::toString));
    }

    @Test
    void transferirDevuelve201ConElComprobanteYUsaElClienteDelToken() throws Exception {
        Transfer transfer = new Transfer(UUID.randomUUID(), OWNER, TransferMode.OTROS, FROM, "Banco Ejemplo 0012345",
                Money.of("100.00"), Money.of("0.25"), "alquiler", "GB48210397", Instant.parse("2026-12-06T15:42:10Z"));
        when(makeTransfer.execute(any())).thenReturn(transfer);

        enviar(body("Otros", FROM.toString(), "Banco Ejemplo 0012345", "100.00", "alquiler"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modo").value("otros"))
                .andExpect(jsonPath("$.origenId").value(FROM.toString()))
                .andExpect(jsonPath("$.destino").value("Banco Ejemplo 0012345"))
                .andExpect(jsonPath("$.monto").value(100.00))
                .andExpect(jsonPath("$.concepto").value("alquiler"))
                .andExpect(jsonPath("$.comision").value(0.25))
                .andExpect(jsonPath("$.total").value(100.25))
                .andExpect(jsonPath("$.referencia").value("GB48210397"))
                .andExpect(jsonPath("$.fecha").value("2026-12-06T15:42:10Z"));

        ArgumentCaptor<MakeTransferCommand> command = ArgumentCaptor.forClass(MakeTransferCommand.class);
        verify(makeTransfer).execute(command.capture());
        org.assertj.core.api.Assertions.assertThat(command.getValue().ownerId()).isEqualTo(OWNER);
        org.assertj.core.api.Assertions.assertThat(command.getValue().mode()).isEqualTo(TransferMode.OTROS);
        org.assertj.core.api.Assertions.assertThat(command.getValue().amount()).isEqualTo(Money.of("100.00"));
    }

    @Test
    void unaReglaDeNegocioSeTraduceAProblemJsonConSuCodigo() throws Exception {
        when(makeTransfer.execute(any())).thenThrow(new BusinessRuleException("SALDO_INSUFICIENTE", "no alcanza"));

        enviar(body("terceros", FROM.toString(), "4444444444", "100", ""))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SALDO_INSUFICIENTE"));
    }

    @Test
    void datosInvalidosDevuelven400SinLlamarAlCasoDeUso() throws Exception {
        String ok = FROM.toString();
        String[] invalidos = {
                body("rapido", ok, "4444444444", "10", ""),                       // modo desconocido
                body("terceros", "no-es-un-id", "4444444444", "10", ""),           // origen que no es id
                body("terceros", "-".repeat(36), "4444444444", "10", ""),          // 36 caracteres pero no es UUID
                body("terceros", ok, "", "10", ""),                                // destino vacío
                body("terceros", ok, "x".repeat(61), "10", ""),                    // destino demasiado largo
                body("terceros", ok, "4444444444", "0", ""),                       // monto cero
                body("terceros", ok, "4444444444", "-5", ""),                      // monto negativo
                body("terceros", ok, "4444444444", "10.005", ""),                  // más de 2 decimales
                body("terceros", ok, "4444444444", "99999999999", ""),             // demasiado grande
                body("terceros", ok, "4444444444", "10", "x".repeat(141)),         // concepto largo
                """
                {"modo":"terceros","origenId":"%s","destino":"4444444444"}""".formatted(ok), // falta el monto
                "{}"};

        for (String json : invalidos) {
            enviar(json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));
        }
        verifyNoInteractions(makeTransfer);
    }

    @Test
    void laComisionNoSePuedeMandarEnLaPeticion() throws Exception {
        Transfer transfer = new Transfer(UUID.randomUUID(), OWNER, TransferMode.TERCEROS, FROM, "Cuenta de ahorros •••• 4444",
                Money.of("10"), Money.ZERO, "", "GB00000001", Instant.parse("2026-12-06T15:42:10Z"));
        when(makeTransfer.execute(any())).thenReturn(transfer);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).principal(OWNER::toString)
                        .content("""
                                {"modo":"terceros","origenId":"%s","destino":"4444444444","monto":10,"comision":-5}"""
                                .formatted(FROM)))
                .andExpect(status().isCreated());

        // El comando no tiene campo de comisión: la fija el modo en el servidor.
        verify(makeTransfer).execute(any());
    }

    @Test
    void sinClienteAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content(body("terceros", FROM.toString(), "4444444444", "10", "")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
        verifyNoInteractions(makeTransfer);
    }

    @Test
    void lasComisionesPorModoLasDaElServidor() throws Exception {
        mockMvc.perform(get(URL + "/comisiones").principal(OWNER::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.propias").value(0.00))
                .andExpect(jsonPath("$.terceros").value(0.00))
                .andExpect(jsonPath("$.otros").value(0.25));
    }
}
