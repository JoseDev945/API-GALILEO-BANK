package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.SessionRepository;
import com.galileobank.identity.domain.DeviceInfo;
import com.galileobank.identity.domain.Session;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.spec.SecretKeySpec;

/**
 * Seguridad de extremo a extremo con la aplicación real. Todavía no existe un endpoint protegido
 * de negocio, así que se usa una ruta cualquiera fuera de la lista pública: si el token es válido
 * la petición pasa el filtro y llega al 404 del enrutador; si no, se corta antes con 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SeguridadIntegrationTest {

    private static final String RUTA_PROTEGIDA = "/api/v1/ruta-que-no-existe";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder encoder;

    private static final UUID CLIENTE = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");

    @Autowired
    private SessionRepository sessions;

    /** Abre una sesión real del cliente de prueba y devuelve su id (el que debe llevar el token). */
    private UUID sesionAbierta() {
        Instant ahora = Instant.now();
        Session sesion = Session.open(UUID.randomUUID(), CLIENTE, DeviceInfo.UNKNOWN, ahora, ahora.plus(Duration.ofHours(1)));
        sessions.save(sesion);
        return sesion.id();
    }

    private static String token(JwtEncoder encoder, Instant emitido, Duration vigencia, UUID sesion) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(CLIENTE.toString())
                .claim("sid", sesion == null ? "no-hay" : sesion.toString())
                .issuedAt(emitido)
                .expiresAt(emitido.plus(vigencia))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void sinTokenDevuelve401ConProblemJsonYWwwAuthenticate() throws Exception {
        mockMvc.perform(get(RUTA_PROTEGIDA))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, org.hamcrest.Matchers.startsWith("application/problem+json")))
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void unTokenValidoPasaElFiltroYLlegaAlEnrutador() throws Exception {
        String valido = token(encoder, Instant.now(), Duration.ofMinutes(5), sesionAbierta());

        mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + valido))
                .andExpect(status().isNotFound()); // no hay endpoint: lo importante es que NO es 401
    }

    @Test
    void unaEscrituraConTokenBearerNoNecesitaTokenCsrf() throws Exception {
        String valido = token(encoder, Instant.now(), Duration.ofMinutes(5), sesionAbierta());

        mockMvc.perform(post(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + valido)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound()); // pasó seguridad y CSRF; solo falta que exista el endpoint
    }

    @Test
    void unaEscrituraSinTokenEnRutaProtegidaSeRechazaPorCsrf() throws Exception {
        // CSRF sigue activo fuera de las exenciones: sin credencial no se llega ni a evaluar el 401.
        mockMvc.perform(post(RUTA_PROTEGIDA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESO_DENEGADO"));
    }

    @Test
    void unTokenVencidoDevuelve401() throws Exception {
        String vencido = token(encoder, Instant.now().minus(Duration.ofHours(3)), Duration.ofMinutes(5), sesionAbierta());

        mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
    }

    @Test
    void unTokenSinSesionORegistradaOCerradaDevuelve401AunqueLaFirmaYElVencimientoSeanValidos() throws Exception {
        String sinSid = token(encoder, Instant.now(), Duration.ofMinutes(5), null);
        UUID cerrada = sesionAbierta();
        String conSesionCerrada = token(encoder, Instant.now(), Duration.ofMinutes(5), cerrada);
        sessions.removeByIdAndUser(cerrada, CLIENTE);
        String deOtroCliente = token(encoder, Instant.now(), Duration.ofMinutes(5), UUID.randomUUID());

        for (String token : new String[] {sinSid, conSesionCerrada, deOtroCliente}) {
            mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("NO_AUTENTICADO"));
        }
    }

    @Test
    void unTokenFirmadoConOtraClaveDevuelve401() throws Exception {
        byte[] otraClave = "ZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZZ".getBytes();
        JwtEncoder impostor = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(otraClave, "HmacSHA256")));
        String falso = token(impostor, Instant.now(), Duration.ofMinutes(5), sesionAbierta());

        mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + falso))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unTokenBasuraDevuelve401() throws Exception {
        mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer esto-no-es-un-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lasRutasPublicasSiguenAbiertasYNoNecesitanCsrf() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()); // llegó al controlador (validación), no se cortó en seguridad
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void laDocumentacionDeclaraElEsquemaBearer() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();

        assertThat(json).contains("\"bearerAuth\"");
    }

    @Test
    void laApiNoAutorizaPorCorsANingunOrigen() throws Exception {
        // CORS lo gestiona Kong: el backend jamás debe autorizar a un navegador, ni siquiera al front conocido.
        for (String origen : new String[] {"http://localhost:4200", "http://localhost:8100", "https://sitio-malicioso.example"}) {
            mockMvc.perform(post("/api/v1/auth/login").header(HttpHeaders.ORIGIN, origen)
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
        }
    }

    @Test
    void elPreflightDelNavegadorNoRecibePermisoEnRutasPublicasNiProtegidas() throws Exception {
        for (String ruta : new String[] {"/api/v1/auth/login", "/api/v1/cuentas"}) {
            mockMvc.perform(options(ruta)
                            .header(HttpHeaders.ORIGIN, "http://localhost:4200")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS))
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS));
        }
    }

    @Test
    void unaPeticionAutenticadaConOrigenTampocoRecibeCabecerasCors() throws Exception {
        String valido = token(encoder, Instant.now(), Duration.ofMinutes(5), sesionAbierta());

        mockMvc.perform(get(RUTA_PROTEGIDA).header(HttpHeaders.AUTHORIZATION, "Bearer " + valido)
                        .header(HttpHeaders.ORIGIN, "http://localhost:4200"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS));
    }

    @Test
    void laRespuestaIncluyeCabecerasDeSeguridad() throws Exception {
        mockMvc.perform(get("/api/v1/ayuda/faqs"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists(HttpHeaders.CACHE_CONTROL));
    }
}
