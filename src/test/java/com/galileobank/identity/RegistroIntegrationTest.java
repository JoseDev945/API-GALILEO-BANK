package com.galileobank.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Recorrido completo con la aplicación real (caso de uso, BCrypt, repositorios en memoria,
 * manejo de errores). Solo se sustituye el envío del correo para poder leer el código.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RegistroIntegrationTest {

    private static final String CUERPO = """
            {"nombres":"Ana","apellidos":"Morales","tipoDocumento":"CEDULA","numeroDocumento":"8-100-100",
             "fechaNacimiento":"1992-03-14","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
             "ocupacion":"Contadora","correo":"integracion@correo.com","codigoPais":"+507","celular":"6123-4567",
             "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"integracion",
             "clave":"Contraseña-123"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VerificationEmailSender emailSender;

    @Test
    void registraUnaCuentaYEnviaElCodigoYRechazaElSegundoIntentoDuplicado() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correoOculto").value("int•••@correo.com"))
                .andExpect(jsonPath("$.expiraEnSegundos").value(600))
                .andExpect(jsonPath("$.reenvioEnSegundos").value(60));

        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email("integracion@correo.com")), codigo.capture(), eq(Duration.ofMinutes(10)));
        assertThat(codigo.getValue()).matches("\\d{6}");

        // Segundo intento con los mismos datos: el usuario ya existe.
        mockMvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USUARIO_YA_REGISTRADO"));
        verify(emailSender, org.mockito.Mockito.times(1)).send(any(), any(), any()); // no se reenvió nada
    }
}
