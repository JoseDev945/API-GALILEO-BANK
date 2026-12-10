package com.galileobank.movements;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.accounts.api.AccountsApi;
import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.galileobank.movements.application.RecordMovementUseCase;
import com.galileobank.shared.domain.Money;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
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

/**
 * Recorrido real: el cliente se registra y activa (identity), sus cuentas existen (accounts), otro módulo
 * asienta movimientos (RecordMovementUseCase) y cada cliente ve solo los suyos con su token.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MovimientosIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecordMovementUseCase recordMovement;

    @Autowired
    private AccountsApi accountsApi;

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

    /** El id del cliente es el {@code sub} del JWT: se lee del payload, sin validar la firma (solo para la prueba). */
    private static UUID clienteDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        return UUID.fromString(JsonPath.read(payload, "$.sub"));
    }

    private UUID cuentaDe(String token) throws Exception {
        String cuentas = mockMvc.perform(get("/api/v1/cuentas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(cuentas, "$[0].id"));
    }

    private String movimientos(String token, String consulta) throws Exception {
        return mockMvc.perform(get("/api/v1/movimientos" + consulta).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void elClienteVeSusMovimientosFiltradosYCadaUnoVeSoloLosSuyos() throws Exception {
        String tokenAna = abrirSesion("mov.ana", "8-940-940");
        String tokenLuis = abrirSesion("mov.luis", "8-950-950");
        UUID ana = clienteDe(tokenAna);
        UUID cuentaAna = cuentaDe(tokenAna);
        UUID cuentaLuis = cuentaDe(tokenLuis);

        recordMovement.execute(ana, cuentaAna, "Depósito de salario", "Ingreso", Money.of("1250"));
        recordMovement.execute(ana, cuentaAna, "Compra en supermercado", "Débito", Money.of("-54.20"));
        recordMovement.execute(clienteDe(tokenLuis), cuentaLuis, "Pago de electricidad", "Servicios", Money.of("-38.75"));

        // Ana ve los suyos, el más reciente primero, con el contrato del front.
        String deAna = movimientos(tokenAna, "");
        assertThat((Integer) JsonPath.read(deAna, "$.length()")).isEqualTo(2);
        assertThat((String) JsonPath.read(deAna, "$[0].titulo")).isEqualTo("Compra en supermercado");
        assertThat(JsonPath.<Number>read(deAna, "$[0].monto").doubleValue()).isEqualTo(-54.20);
        assertThat((String) JsonPath.read(deAna, "$[0].categoria")).isEqualTo("Débito");
        assertThat((String) JsonPath.read(deAna, "$[0].grupo")).isIn("Hoy", "Ayer");
        assertThat((String) JsonPath.read(deAna, "$[0].cuentaId")).isEqualTo(cuentaAna.toString());
        assertThat(deAna).doesNotContain("Pago de electricidad").doesNotContain(ana.toString());

        // Filtros de la pantalla.
        assertThat((Integer) JsonPath.read(movimientos(tokenAna, "?filtro=gastos"), "$.length()")).isEqualTo(1);
        assertThat((String) JsonPath.read(movimientos(tokenAna, "?filtro=ingresos"), "$[0].titulo"))
                .isEqualTo("Depósito de salario");
        assertThat((Integer) JsonPath.read(movimientos(tokenAna, "?cuentaId=" + cuentaAna), "$.length()")).isEqualTo(2);

        // Pedir la cuenta de otro cliente no devuelve nada ni delata que existe.
        assertThat((Integer) JsonPath.read(movimientos(tokenAna, "?cuentaId=" + cuentaLuis), "$.length()")).isZero();

        // Luis solo ve el suyo.
        assertThat((String) JsonPath.read(movimientos(tokenLuis, ""), "$[0].titulo")).isEqualTo("Pago de electricidad");
    }

    @Test
    void sinTokenNoSeVeNadaYUnClienteNuevoNoTieneMovimientos() throws Exception {
        mockMvc.perform(get("/api/v1/movimientos")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));

        String token = abrirSesion("mov.nuevo", "8-930-930");
        assertThat((Integer) JsonPath.read(movimientos(token, ""), "$.length()")).isZero();
    }

    @Test
    void unDepositoSubeElSaldoYApareceComoIngresoEnElEstadoDeCuenta() throws Exception {
        String token = abrirSesion("mov.deposito", "8-777-123");
        UUID cuenta = cuentaDe(token);

        accountsApi.deposit(cuenta, Money.of("250.50"), "Depósito en ventanilla");

        String lista = movimientos(token, "?filtro=ingresos");
        assertThat((Integer) JsonPath.read(lista, "$.length()")).isEqualTo(1);
        assertThat((String) JsonPath.read(lista, "$[0].titulo")).isEqualTo("Depósito en ventanilla");
        assertThat((String) JsonPath.read(lista, "$[0].categoria")).isEqualTo("Ingreso");
        assertThat(JsonPath.<Number>read(lista, "$[0].monto").doubleValue()).isEqualTo(250.50);
        String cuentas = mockMvc.perform(get("/api/v1/cuentas").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Number>read(cuentas, "$[0].saldo").doubleValue()).isEqualTo(250.50);
    }
}
