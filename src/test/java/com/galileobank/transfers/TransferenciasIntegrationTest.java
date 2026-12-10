package com.galileobank.transfers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.accounts.application.AccountRepository;
import com.galileobank.accounts.domain.Account;
import com.galileobank.accounts.domain.AccountType;
import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.galileobank.shared.domain.Money;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Recorrido real entre cinco módulos: identity (sesión) → accounts (saldos) → transfers → movements.
 * Como todavía no hay depósitos, la cuenta se fondea directamente por el puerto del repositorio.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TransferenciasIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accounts;

    @MockitoBean
    private VerificationEmailSender emailSender;

    private static String registro(String usuario, String documento) {
        return """
                {"nombres":"Ana","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"%s",
                 "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Contadora","correo":"%s@correo.com","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"%s",
                 "clave":"Contraseña-123"}""".formatted(documento, usuario, usuario);
    }

    private void json(String ruta, String cuerpo, int estadoEsperado) throws Exception {
        mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().is(estadoEsperado));
    }

    /** Registra, verifica el correo e inicia sesión; devuelve el token. */
    private String abrirSesion(String usuario, String documento) throws Exception {
        json("/registro", registro(usuario, documento), 201);
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        json("/verificar", "{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue()), 200);
        String respuesta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"%s\",\"clave\":\"Contraseña-123\"}".formatted(usuario)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    private static UUID clienteDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        return UUID.fromString(JsonPath.read(payload, "$.sub"));
    }

    private Account ahorrosDe(String token) {
        return accounts.findByOwner(clienteDe(token)).stream()
                .filter(a -> a.type() == AccountType.AHORROS).findFirst().orElseThrow();
    }

    private void fondear(Account account, String monto) {
        accounts.update(account.id(), a -> a.credit(Money.of(monto)));
    }

    private Money saldo(Account account) {
        return accounts.findById(account.id()).orElseThrow().balance();
    }

    private ResultActions transferir(String token, String modo, UUID origen, String destino, String monto)
            throws Exception {
        return mockMvc.perform(post("/api/v1/transferencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"modo":"%s","origenId":"%s","destino":"%s","monto":%s,"concepto":"Pago de alquiler"}"""
                        .formatted(modo, origen, destino, monto)));
    }

    private String movimientos(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/movimientos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void unaTransferenciaATercerosMueveLosSaldosYAsientaUnMovimientoParaCadaCliente() throws Exception {
        String tokenAna = abrirSesion("transf.ana", "8-960-960");
        String tokenLuis = abrirSesion("transf.luis", "8-970-970");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        fondear(deAna, "500.00");

        transferir(tokenAna, "terceros", deAna.id(), deLuis.number(), "120.50")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modo").value("terceros"))
                .andExpect(jsonPath("$.monto").value(120.50))
                .andExpect(jsonPath("$.comision").value(0.0))
                .andExpect(jsonPath("$.total").value(120.50))
                .andExpect(jsonPath("$.referencia").value(org.hamcrest.Matchers.matchesPattern("GB\\d{8}")))
                .andExpect(jsonPath("$.destino").value("Cuenta de ahorros •••• " + deLuis.last4()));

        assertThat(saldo(deAna)).isEqualTo(Money.of("379.50"));
        assertThat(saldo(deLuis)).isEqualTo(Money.of("120.50"));

        String deAnaMov = movimientos(tokenAna);
        assertThat((String) JsonPath.read(deAnaMov, "$[0].titulo")).startsWith("Transferencia a Cuenta de ahorros");
        assertThat(JsonPath.<Number>read(deAnaMov, "$[0].monto").doubleValue()).isEqualTo(-120.50);
        assertThat(deAnaMov).doesNotContain(deLuis.number()); // el número completo del tercero nunca se asienta

        String deLuisMov = movimientos(tokenLuis);
        assertThat((String) JsonPath.read(deLuisMov, "$[0].titulo")).isEqualTo("Transferencia recibida");
        assertThat(JsonPath.<Number>read(deLuisMov, "$[0].monto").doubleValue()).isEqualTo(120.50);
        assertThat((String) JsonPath.read(deLuisMov, "$[0].categoria")).isEqualTo("Ingreso");
    }

    @Test
    void aOtroBancoSeCobraLaComisionYSinSaldoNoSeMueveNada() throws Exception {
        String token = abrirSesion("transf.otros", "8-980-980");
        Account cuenta = ahorrosDe(token);
        fondear(cuenta, "10.00");

        transferir(token, "otros", cuenta.id(), "Banco Ejemplo 0012345", "10.00")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SALDO_INSUFICIENTE")); // 10.00 + 0.25 de comisión > 10.00
        assertThat(saldo(cuenta)).isEqualTo(Money.of("10.00"));

        transferir(token, "otros", cuenta.id(), "Banco Ejemplo 0012345", "9.75")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.comision").value(0.25))
                .andExpect(jsonPath("$.total").value(10.00));
        assertThat(saldo(cuenta)).isEqualTo(Money.ZERO);
    }

    @Test
    void entreCuentasPropiasYLosDestinosInvalidosDanElMismoError() throws Exception {
        String token = abrirSesion("transf.propias", "8-990-990");
        String tokenOtro = abrirSesion("transf.ajeno", "8-991-991");
        Account ahorros = ahorrosDe(token);
        Account corriente = new Account(UUID.randomUUID(), clienteDe(token), AccountType.CORRIENTE, "5555555555",
                Money.ZERO, Instant.now());
        accounts.save(corriente);
        Account ajena = ahorrosDe(tokenOtro);
        fondear(ahorros, "50.00");

        transferir(token, "propias", ahorros.id(), corriente.id().toString(), "20.00").andExpect(status().isCreated());
        assertThat(saldo(corriente)).isEqualTo(Money.of("20.00"));

        // Inexistente, de otro cliente como "propia" y la misma cuenta: todos responden igual.
        String esperado = null;
        for (var intento : new String[][] {
                {"terceros", "9999999999"}, {"propias", ajena.id().toString()}, {"propias", ahorros.id().toString()}}) {
            String cuerpo = transferir(token, intento[0], ahorros.id(), intento[1], "1.00")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("DESTINO_NO_VALIDO"))
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            String detalle = JsonPath.read(cuerpo, "$.detail");
            assertThat(esperado == null || esperado.equals(detalle)).isTrue();
            esperado = detalle;
        }
        assertThat(saldo(ahorros)).isEqualTo(Money.of("30.00"));
    }

    @Test
    void nadieMueveElDineroDeOtroClienteNiSinTokenYLaComisionLaDaElServidor() throws Exception {
        String tokenAna = abrirSesion("transf.dueno", "8-992-992");
        String tokenMalo = abrirSesion("transf.malo", "8-993-993");
        Account deAna = ahorrosDe(tokenAna);
        fondear(deAna, "100.00");

        transferir(tokenMalo, "otros", deAna.id(), "Banco Ejemplo 0012345", "50.00")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CUENTA_ORIGEN_INVALIDA"));
        assertThat(saldo(deAna)).isEqualTo(Money.of("100.00"));

        mockMvc.perform(post("/api/v1/transferencias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"modo\":\"otros\"}"))
                // Una escritura sin token no llega ni a validarse: CSRF la corta con 403 (ver SecurityConfig).
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/transferencias/comisiones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otros").value(0.25));
    }

    @Test
    void unaTransferenciaAUnTerceroQueSuperaElMaximoPorOperacionSeRechazaYNoMueveNada() throws Exception {
        String tokenAna = abrirSesion("transf.limite1", "8-1400-1400");
        String tokenLuis = abrirSesion("transf.limite2", "8-1410-1410");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        fondear(deAna, "9000.00");

        transferir(tokenAna, "terceros", deAna.id(), deLuis.number(), "5000.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LIMITE_POR_TRANSFERENCIA"));

        assertThat(saldo(deAna)).isEqualTo(Money.of("9000.00"));
        assertThat(saldo(deLuis)).isEqualTo(Money.ZERO);
    }

    @Test
    void elLimiteDiarioSeAcumulaEntreTransferenciasPeroNoAplicaEntreCuentasPropias() throws Exception {
        String tokenAna = abrirSesion("transf.limite3", "8-1420-1420");
        String tokenLuis = abrirSesion("transf.limite4", "8-1430-1430");
        Account deAna = ahorrosDe(tokenAna);
        Account deLuis = ahorrosDe(tokenLuis);
        fondear(deAna, "20000.00");

        transferir(tokenAna, "terceros", deAna.id(), deLuis.number(), "5000.00").andExpect(status().isCreated());
        transferir(tokenAna, "terceros", deAna.id(), deLuis.number(), "5000.00").andExpect(status().isCreated());
        transferir(tokenAna, "terceros", deAna.id(), deLuis.number(), "0.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LIMITE_DIARIO"));

        assertThat(saldo(deAna)).isEqualTo(Money.of("10000.00"));
    }
}
