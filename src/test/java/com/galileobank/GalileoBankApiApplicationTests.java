package com.galileobank;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Prueba de arranque: confirma que el contexto de Spring levanta y que los dos
 * endpoints de infraestructura (salud y documentación) responden.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GalileoBankApiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void elEndpointDeSaludResponde() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void laDocumentacionOpenApiSePublica() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Galileo BANK API"));
    }

    @Test
    void laDocumentacionIncluyeElEndpointDeRegistro() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/auth/registro'].post.summary").value("Crear una cuenta"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/registro'].post.responses['409']").exists());
    }
}
