package com.galileobank.payments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import java.time.LocalDate;
import java.time.ZoneId;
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

/** Recorrido real: sesión (identity) → programar, listar y cancelar pagos (payments). */
@SpringBootTest
@AutoConfigureMockMvc
class PagosIntegrationTest {

    private static final String URL = "/api/v1/pagos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private com.galileobank.payments.application.RemindDuePaymentsUseCase recordatorio;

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

    private static String hoyEnPanama(int dias) {
        return LocalDate.now(ZoneId.of("America/Panama")).plusDays(dias).toString();
    }

    private ResultActions programar(String token, String categoria, String monto, String vence) throws Exception {
        return mockMvc.perform(post(URL + "/programados").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoriaId":"%s","referencia":"NIS-0045123","monto":%s,"vence":"%s"}"""
                        .formatted(categoria, monto, vence)));
    }

    private ResultActions proximos(String token) throws Exception {
        return mockMvc.perform(get(URL + "/proximos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    @Test
    void lasCategoriasSonLasSeisDelFront() throws Exception {
        String token = abrirSesion("pagos.cat", "8-1120-1120");

        mockMvc.perform(get(URL + "/categorias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].nombre").value("Electricidad"))
                .andExpect(jsonPath("$[5].nombre").value("Préstamos"));
    }

    @Test
    void programarListarEnOrdenDeVencimientoYCancelar() throws Exception {
        String token = abrirSesion("pagos.ana", "8-1130-1130");
        proximos(token).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        programar(token, "internet-tv", "29.99", hoyEnPanama(20)).andExpect(status().isCreated());
        String creado = programar(token, "electricidad", "38.75", hoyEnPanama(0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titulo").value("Electricidad"))
                .andExpect(jsonPath("$.vence").value("Vence hoy"))
                .andExpect(jsonPath("$.monto").value(38.75))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        proximos(token).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].titulo").value("Electricidad")) // vence primero
                .andExpect(jsonPath("$[1].titulo").value("Internet y TV"));

        mockMvc.perform(delete(URL + "/programados/" + (String) JsonPath.read(creado, "$.id"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        proximos(token).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].titulo").value("Internet y TV"));
    }

    @Test
    void cadaClienteVeYCancelaSoloLoSuyo() throws Exception {
        String tokenAna = abrirSesion("pagos.dueno", "8-1140-1140");
        String tokenLuis = abrirSesion("pagos.otro", "8-1150-1150");
        String creado = programar(tokenAna, "agua", "12.00", hoyEnPanama(5)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String id = JsonPath.read(creado, "$.id");

        proximos(tokenLuis).andExpect(jsonPath("$.length()").value(0));
        String ajeno = mockMvc.perform(delete(URL + "/programados/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PAGO_NO_ENCONTRADO"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String inexistente = mockMvc.perform(delete(URL + "/programados/" + java.util.UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenLuis))
                .andExpect(status().isNotFound()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // No se puede distinguir «no es tuyo» de «no existe».
        assertThat((String) JsonPath.read(ajeno, "$.detail")).isEqualTo(JsonPath.read(inexistente, "$.detail"));
        proximos(tokenAna).andExpect(jsonPath("$.length()").value(1)); // el de Ana sigue ahí
    }

    private Account ahorrosDe(String token) {
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        UUID cliente = UUID.fromString(JsonPath.read(payload, "$.sub"));
        return accounts.findByOwner(cliente).stream()
                .filter(a -> a.type() == AccountType.AHORROS).findFirst().orElseThrow();
    }

    private ResultActions pagar(String token, String pagoId, UUID origen) throws Exception {
        return mockMvc.perform(post(URL + "/programados/" + pagoId + "/pagar")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"origenId\":\"" + origen + "\"}"));
    }

    private String programarYDevolverId(String token) throws Exception {
        String creado = programar(token, "electricidad", "38.75", hoyEnPanama(3)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(creado, "$.id");
    }

    @Test
    void pagarDescuentaElSaldoAsientaElMovimientoYSoloCobraUnaVez() throws Exception {
        String token = abrirSesion("pagos.cobra", "8-1170-1170");
        Account cuenta = ahorrosDe(token);
        accounts.update(cuenta.id(), a -> a.credit(Money.of("100.00")));
        String id = programarYDevolverId(token);

        pagar(token, id, cuenta.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Electricidad"))
                .andExpect(jsonPath("$.monto").value(38.75))
                .andExpect(jsonPath("$.origenId").value(cuenta.id().toString()));

        assertThat(accounts.findById(cuenta.id()).orElseThrow().balance()).isEqualTo(Money.of("61.25"));
        proximos(token).andExpect(jsonPath("$.length()").value(0));
        String movimientos = mockMvc.perform(get("/api/v1/movimientos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat((String) JsonPath.read(movimientos, "$[0].titulo")).isEqualTo("Pago de Electricidad");
        assertThat((String) JsonPath.read(movimientos, "$[0].categoria")).isEqualTo("Servicios");
        assertThat(JsonPath.<Number>read(movimientos, "$[0].monto").doubleValue()).isEqualTo(-38.75);
        mockMvc.perform(get("/api/v1/notificaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$[0].titulo").value("Cargo en tu cuenta"));

        // El historial recuerda lo que ya se pagó (y «Próximos pagos» ya no lo tiene).
        mockMvc.perform(get(URL + "/historial").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].titulo").value("Electricidad"))
                .andExpect(jsonPath("$[0].monto").value(38.75))
                .andExpect(jsonPath("$[0].origenId").value(cuenta.id().toString()));

        // El segundo toque del botón no vuelve a cobrar.
        pagar(token, id, cuenta.id()).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PAGO_NO_ENCONTRADO"));
        assertThat(accounts.findById(cuenta.id()).orElseThrow().balance()).isEqualTo(Money.of("61.25"));
        mockMvc.perform(get(URL + "/historial").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(1)); // el segundo toque no duplicó el historial
    }

    @Test
    void sinSaldoOConOrigenAjenoNoSeCobraYElPagoSigueEnLaLista() throws Exception {
        String token = abrirSesion("pagos.sinsaldo", "8-1180-1180");
        String tokenOtro = abrirSesion("pagos.ajena", "8-1190-1190");
        Account cuenta = ahorrosDe(token);
        Account ajena = ahorrosDe(tokenOtro);
        accounts.update(ajena.id(), a -> a.credit(Money.of("500.00")));
        String id = programarYDevolverId(token);

        pagar(token, id, cuenta.id()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SALDO_INSUFICIENTE"));
        pagar(token, id, ajena.id()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CUENTA_ORIGEN_INVALIDA"));

        assertThat(accounts.findById(ajena.id()).orElseThrow().balance()).isEqualTo(Money.of("500.00"));
        // Un cobro rechazado no deja rastro en el historial de nadie.
        mockMvc.perform(get(URL + "/historial").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(URL + "/historial").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOtro))
                .andExpect(jsonPath("$.length()").value(0));
        proximos(token).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id));
        // Y el pago de otro cliente no se puede cobrar aunque se tenga saldo.
        pagar(tokenOtro, id, ajena.id()).andExpect(status().isNotFound());
        assertThat(accounts.findById(ajena.id()).orElseThrow().balance()).isEqualTo(Money.of("500.00"));
    }

    @Test
    void lasReglasDeNegocioSeResponden422() throws Exception {
        String token = abrirSesion("pagos.reglas", "8-1160-1160");

        programar(token, "no-existe", "10.00", hoyEnPanama(1))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("CATEGORIA_NO_VALIDA"));
        programar(token, "agua", "10.00", hoyEnPanama(-1))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("FECHA_VENCIMIENTO_INVALIDA"));
        programar(token, "agua", "10.00", hoyEnPanama(400))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("FECHA_VENCIMIENTO_INVALIDA"));
        programar(token, "agua", "0", hoyEnPanama(1)).andExpect(status().isBadRequest());
        proximos(token).andExpect(jsonPath("$.length()").value(0)); // nada se guardó
    }

    @Test
    void sinTokenNoSeVeNiSeProgramaNada() throws Exception {
        mockMvc.perform(get(URL + "/categorias")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL + "/proximos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL + "/historial")).andExpect(status().isUnauthorized());
        // Una escritura sin token la corta CSRF con 403 antes de llegar a autenticar (ver SecurityConfig).
        mockMvc.perform(post(URL + "/programados").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(URL + "/programados/" + java.util.UUID.randomUUID())).andExpect(status().isForbidden());
    }

    private ResultActions programarConClave(String token, String clave, String monto) throws Exception {
        return mockMvc.perform(post(URL + "/programados").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("Idempotency-Key", clave).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoriaId":"electricidad","referencia":"NIS-0045123","monto":%s,"vence":"%s"}"""
                        .formatted(monto, hoyEnPanama(5))));
    }

    @Test
    void conLaMismaClaveUnReintentoRepiteLaRespuestaYNoDuplicaElPago() throws Exception {
        String token = abrirSesion("pagos.idem1", "8-1310-1310");

        String primera = programarConClave(token, "intento-0001-abcd", "38.75").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        var reintento = programarConClave(token, "intento-0001-abcd", "38.75").andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "true")).andReturn();

        assertThat(reintento.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEqualTo(primera);
        proximos(token).andExpect(jsonPath("$.length()").value(1)); // el doble toque no creó un segundo pago
    }

    @Test
    void laMismaClaveConOtroMontoEsUnConflictoYNoCreaNada() throws Exception {
        String token = abrirSesion("pagos.idem2", "8-1320-1320");
        programarConClave(token, "intento-0002-abcd", "38.75").andExpect(status().isCreated());

        programarConClave(token, "intento-0002-abcd", "99.99").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CLAVE_IDEMPOTENCIA_REUTILIZADA"));

        proximos(token).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unErrorNoConsumeLaClaveYSePuedeReintentarCorregido() throws Exception {
        String token = abrirSesion("pagos.idem3", "8-1330-1330");

        programarConClave(token, "intento-0003-abcd", "-5").andExpect(status().isBadRequest());
        programarConClave(token, "intento-0003-abcd", "38.75").andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotency-Replayed"));

        proximos(token).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void laClaveEsDeCadaClienteYUnaMalFormadaSeRechaza() throws Exception {
        String ana = abrirSesion("pagos.idem4", "8-1340-1340");
        String luis = abrirSesion("pagos.idem5", "8-1350-1350");

        programarConClave(ana, "intento-0004-abcd", "10").andExpect(status().isCreated());
        programarConClave(luis, "intento-0004-abcd", "10").andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotency-Replayed")); // no ve la respuesta de Ana

        programarConClave(ana, "corta", "10").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CLAVE_IDEMPOTENCIA_INVALIDA"));
        programar(ana, "electricidad", "10", hoyEnPanama(3)).andExpect(status().isCreated()); // sin clave, como antes
    }

    @Test
    void unPagoPorVencerLlegaUnaSolaVezALaBandejaDeSuDuenoYNoAlDeOtro() throws Exception {
        String token = abrirSesion("pagos.recuerda", "8-1500-1500");
        String tokenOtro = abrirSesion("pagos.sinaviso", "8-1510-1510");
        programar(token, "electricidad", "38.75", hoyEnPanama(2)).andExpect(status().isCreated());
        programar(token, "agua", "12.00", hoyEnPanama(30)).andExpect(status().isCreated()); // lejano: no avisa

        recordatorio.execute();
        recordatorio.execute(); // una segunda corrida no repite el aviso

        String bandeja = mockMvc.perform(get("/api/v1/notificaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<java.util.List<Object>>read(bandeja, "$[?(@.titulo == 'Pago por vencer')]")).hasSize(1);
        assertThat(bandeja).contains("Electricidad · $38.75 · vence en 2 días").doesNotContain("NIS-0045123");
        mockMvc.perform(get("/api/v1/notificaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenOtro))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
