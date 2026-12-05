package com.galileobank.identity.web;

import static com.galileobank.identity.IdentityFixtures.NOW;
import static com.galileobank.identity.IdentityFixtures.contact;
import static com.galileobank.identity.IdentityFixtures.personal;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.GetProfileUseCase;
import com.galileobank.identity.application.UpdateContactCommand;
import com.galileobank.identity.application.UpdateContactUseCase;
import com.galileobank.identity.domain.IdentityErrors;
import com.galileobank.identity.domain.User;
import io.micrometer.tracing.Tracer;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(PerfilController.class)
// La seguridad se prueba aparte (SeguridadIntegrationTest); aquí solo importa el contrato del controlador.
@AutoConfigureMockMvc(addFilters = false)
class PerfilControllerTest {

    private static final UUID ID = UUID.fromString("0192b1c2-3d4e-7f50-8a6b-7c8d9e0f1a2b");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetProfileUseCase getProfile;

    @MockitoBean
    private UpdateContactUseCase updateContact;

    @MockitoBean
    private Tracer tracer;

    private final User ana = User.register(ID, "ana.morales", "hash", personal(), contact(), NOW).activate();

    private ResultActions patchPerfil(String json) throws Exception {
        return mockMvc.perform(patch("/api/v1/perfil").principal(ID::toString)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void devuelveElPerfilConIncialesYCelularConCodigoDePais() throws Exception {
        when(getProfile.execute(ID)).thenReturn(ana);

        mockMvc.perform(get("/api/v1/perfil").principal(ID::toString))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("ana.morales"))
                .andExpect(jsonPath("$.iniciales").value("AM"))
                .andExpect(jsonPath("$.tipoDocumento").value("CEDULA"))
                .andExpect(jsonPath("$.fechaNacimiento").value("1992-03-14"))
                .andExpect(jsonPath("$.estadoCivil").value("SOLTERO"))
                .andExpect(jsonPath("$.correo").value("ana.morales@correo.com"))
                .andExpect(jsonPath("$.celular").value("+507 6123-4567"))
                .andExpect(jsonPath("$.direccion").value("Calle 50, Edificio Torre Sol"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.clave").doesNotExist());
    }

    @Test
    void sinClienteAutenticadoDevuelve401() throws Exception {
        mockMvc.perform(get("/api/v1/perfil")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/perfil").contentType(MediaType.APPLICATION_JSON).content("{\"celular\":\"6000-0000\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elPatchUsaElIdDelTokenYNormalizaLosCampos() throws Exception {
        when(updateContact.execute(any())).thenReturn(ana);

        patchPerfil("{\"correo\":\"Ana.Nueva@Correo.com\",\"celular\":\" 6999-0000 \",\"direccion\":\" Otra calle \"}")
                .andExpect(status().isOk());

        ArgumentCaptor<UpdateContactCommand> comando = ArgumentCaptor.forClass(UpdateContactCommand.class);
        verify(updateContact).execute(comando.capture());
        org.assertj.core.api.Assertions.assertThat(comando.getValue().userId()).isEqualTo(ID);
        org.assertj.core.api.Assertions.assertThat(comando.getValue().correo().value()).isEqualTo("ana.nueva@correo.com");
        org.assertj.core.api.Assertions.assertThat(comando.getValue().celular()).isEqualTo("6999-0000");
        org.assertj.core.api.Assertions.assertThat(comando.getValue().direccion()).isEqualTo("Otra calle");
        org.assertj.core.api.Assertions.assertThat(comando.getValue().codigoPais()).isNull();
    }

    @Test
    void unPatchVacioDevuelve400() throws Exception {
        patchPerfil("{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));

        verify(updateContact, never()).execute(any());
    }

    @Test
    void datosInvalidosDevuelven400ConElCampo() throws Exception {
        patchPerfil("{\"correo\":\"no-es-correo\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("correo"));
        patchPerfil("{\"celular\":\"abc\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("celular"));
        patchPerfil("{\"direccion\":\"\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("direccion"));
    }

    @Test
    void unCorreoDeOtraCuentaDevuelve409() throws Exception {
        when(updateContact.execute(any())).thenThrow(IdentityErrors.emailTaken());

        patchPerfil("{\"correo\":\"otro@correo.com\"}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CORREO_YA_REGISTRADO"));
    }

    @Test
    void sinPerfilDevuelve404() throws Exception {
        when(getProfile.execute(ID)).thenThrow(IdentityErrors.profileNotFound());

        mockMvc.perform(get("/api/v1/perfil").principal(ID::toString))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERFIL_NO_ENCONTRADO"));
    }
}
