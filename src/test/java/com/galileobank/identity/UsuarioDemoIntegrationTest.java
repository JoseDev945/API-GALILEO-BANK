package com.galileobank.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** El usuario sembrado al arrancar inicia sesión de verdad, sin registro ni código por correo. */
@SpringBootTest(properties = {"galileo.dev.seed-user.username=sembrado", "galileo.dev.seed-user.password=clave-de-prueba"})
@AutoConfigureMockMvc
class UsuarioDemoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private void login(String usuario, String clave, int estado) throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"%s\",\"clave\":\"%s\"}".formatted(usuario, clave))).andExpect(status().is(estado));
    }

    @Test
    void elUsuarioSembradoIniciaSesionYRecibeToken() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"Sembrado\",\"clave\":\"clave-de-prueba\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    @Test
    void conUnaClaveIncorrectaSigueSiendo401() throws Exception {
        login("sembrado", "otra-clave", 401);
    }
}
