package com.galileobank.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.RegisterUserCommand;
import com.galileobank.identity.application.RegisterUserUseCase;
import com.galileobank.identity.application.RegistrationResult;
import com.galileobank.identity.domain.IdentityErrors;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Prueba de la capa web aislada: el caso de uso está simulado, aquí solo importa el contrato HTTP. */
@WebMvcTest(AuthController.class)
class AuthControllerTest {

    private static final String URL = "/api/v1/auth/registro";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegisterUserUseCase registerUser;

    @MockitoBean
    private Tracer tracer; // lo necesita el manejador global de errores

    /** Cuerpo válido; cada prueba de validación reemplaza un fragmento para romper un solo campo. */
    private static String cuerpo(String reemplazarDe, String reemplazarPor) {
        return """
                {
                  "nombres": "Ana María",
                  "apellidos": "Morales Pérez",
                  "tipoDocumento": "CEDULA",
                  "numeroDocumento": "8-812-1904",
                  "fechaNacimiento": "1992-03-14",
                  "sexo": "FEMENINO",
                  "nacionalidad": "Panameña",
                  "estadoCivil": "SOLTERO",
                  "ocupacion": "Contadora",
                  "correo": "Ana.Morales@Correo.com",
                  "codigoPais": "+507",
                  "celular": "6123-4567",
                  "provincia": "Panamá",
                  "distrito": "San Miguelito",
                  "direccion": "Calle 50, Edificio Torre Sol",
                  "usuario": "Ana.Morales",
                  "clave": "Contraseña-123"
                }
                """.replace(reemplazarDe, reemplazarPor);
    }

    private ResultActions registrar(String json) throws Exception {
        return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void registroValidoDevuelve201ConLosDatosParaLaPantallaDeConfirmacion() throws Exception {
        when(registerUser.execute(any())).thenReturn(new RegistrationResult("ana•••@correo.com", 600, 60));

        registrar(cuerpo("x", "x"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correoOculto").value("ana•••@correo.com"))
                .andExpect(jsonPath("$.expiraEnSegundos").value(600))
                .andExpect(jsonPath("$.reenvioEnSegundos").value(60));
    }

    @Test
    void normalizaUsuarioYCorreoAntesDeLlamarAlCasoDeUso() throws Exception {
        when(registerUser.execute(any())).thenReturn(new RegistrationResult("ana•••@correo.com", 600, 60));

        registrar(cuerpo("x", "x")).andExpect(status().isCreated());

        ArgumentCaptor<RegisterUserCommand> comando = ArgumentCaptor.forClass(RegisterUserCommand.class);
        verify(registerUser).execute(comando.capture());
        org.assertj.core.api.Assertions.assertThat(comando.getValue().username()).isEqualTo("ana.morales");
        org.assertj.core.api.Assertions.assertThat(comando.getValue().contact().correo().value())
                .isEqualTo("ana.morales@correo.com");
        org.assertj.core.api.Assertions.assertThat(comando.getValue().personal().numeroDocumento()).isEqualTo("8-812-1904");
    }

    @Test
    void camposObligatoriosVaciosDevuelven400ConLaListaDeErrores() throws Exception {
        registrar(cuerpo("\"nombres\": \"Ana María\"", "\"nombres\": \"\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"))
                .andExpect(jsonPath("$.errors[0].field").value("nombres"));

        verify(registerUser, never()).execute(any());
    }

    @Test
    void claveCortaDevuelve400() throws Exception {
        registrar(cuerpo("Contraseña-123", "corta"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("clave"));
    }

    @Test
    void correoInvalidoDevuelve400() throws Exception {
        registrar(cuerpo("Ana.Morales@Correo.com", "no-es-un-correo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("correo"));
    }

    @Test
    void usuarioConCaracteresNoPermitidosDevuelve400() throws Exception {
        registrar(cuerpo("\"usuario\": \"Ana.Morales\"", "\"usuario\": \"ana morales!\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("usuario"));
    }

    @Test
    void fechaDeNacimientoFuturaDevuelve400() throws Exception {
        registrar(cuerpo("1992-03-14", "2999-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("fechaNacimiento"));
    }

    @Test
    void valorDeEnumDesconocidoDevuelve400() throws Exception {
        registrar(cuerpo("\"sexo\": \"FEMENINO\"", "\"sexo\": \"OTRO_VALOR\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PETICION_INVALIDA"));
    }

    @Test
    void usuarioDuplicadoDevuelve409ConSuCodigo() throws Exception {
        when(registerUser.execute(any())).thenThrow(IdentityErrors.usernameTaken());

        registrar(cuerpo("x", "x"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USUARIO_YA_REGISTRADO"));
    }

    @Test
    void menorDeEdadDevuelve422() throws Exception {
        when(registerUser.execute(any())).thenThrow(IdentityErrors.underage());

        registrar(cuerpo("x", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("MENOR_DE_EDAD"));
    }

    @Test
    void laRespuestaDeErrorNuncaIncluyeLaClave() throws Exception {
        registrar(cuerpo("Contraseña-123", "corta"))
                .andExpect(status().isBadRequest())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("corta"))));
    }
}
