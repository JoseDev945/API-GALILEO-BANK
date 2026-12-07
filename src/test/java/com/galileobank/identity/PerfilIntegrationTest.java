package com.galileobank.identity;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Con la aplicación real: el perfil sale del token y el correo duplicado entre clientes se rechaza. */
@SpringBootTest
@AutoConfigureMockMvc
class PerfilIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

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

    private String abrirSesion(String usuario, String documento) throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                .content(registro(usuario, documento))).andExpect(status().isCreated());
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(usuario + "@correo.com")), codigo.capture(), any());
        mockMvc.perform(post("/api/v1/auth/verificar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"%s@correo.com\",\"codigo\":\"%s\"}".formatted(usuario, codigo.getValue())))
                .andExpect(status().isOk());
        String respuesta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"%s\",\"clave\":\"Contraseña-123\"}".formatted(usuario)))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(respuesta, "$.token");
    }

    @Test
    void elClienteVeYEditaSuPerfilYNoPuedeTomarElCorreoDeOtro() throws Exception {
        String ana = abrirSesion("perfil.ana", "8-910-910");
        abrirSesion("perfil.luis", "8-920-920");

        mockMvc.perform(get("/api/v1/perfil").header(HttpHeaders.AUTHORIZATION, ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("perfil.ana"))
                .andExpect(jsonPath("$.correo").value("perfil.ana@correo.com"));

        mockMvc.perform(patch("/api/v1/perfil").header(HttpHeaders.AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"celular\":\"6999-0000\",\"direccion\":\"Otra calle\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.celular").value("+507 6999-0000"));
        mockMvc.perform(get("/api/v1/perfil").header(HttpHeaders.AUTHORIZATION, ana))
                .andExpect(jsonPath("$.direccion").value("Otra calle"));

        mockMvc.perform(patch("/api/v1/perfil").header(HttpHeaders.AUTHORIZATION, ana)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"perfil.luis@correo.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CORREO_YA_REGISTRADO"));

        mockMvc.perform(get("/api/v1/perfil")).andExpect(status().isUnauthorized());
    }
}
