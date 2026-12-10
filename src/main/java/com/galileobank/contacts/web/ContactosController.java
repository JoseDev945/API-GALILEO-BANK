package com.galileobank.contacts.web;

import com.galileobank.contacts.application.ListFrequentContactsUseCase;
import com.galileobank.shared.web.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.security.Principal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador web de «Contactos frecuentes» de la pantalla de transferencias. */
@RestController
@RequestMapping("/api/v1/contactos")
@Tag(name = "Contactos", description = "Personas a las que el cliente ya le envió dinero")
public class ContactosController {

    private static final String PROBLEM_JSON = "application/problem+json";

    private final ListFrequentContactsUseCase list;

    public ContactosController(ListFrequentContactsUseCase list) {
        this.list = list;
    }

    @GetMapping("/frecuentes")
    @Operation(summary = "Contactos frecuentes",
            description = "Clientes de Galileo BANK a los que el cliente autenticado ya les envió dinero (transferencias "
                    + "a terceros), los más frecuentes primero. Se arma sola: no hay que agregar contactos. "
                    + "Las transferencias a otros bancos y entre cuentas propias no cuentan.")
    @ApiResponse(responseCode = "200", description = "Lista de contactos (vacía si aún no ha enviado a nadie)")
    @ApiResponse(responseCode = "401", description = "Sin token o token vencido (`NO_AUTENTICADO`)",
            content = @Content(mediaType = PROBLEM_JSON, schema = @Schema(implementation = ProblemDetail.class)))
    public List<ContactoResponse> frecuentes(
            Principal principal,
            @Parameter(description = "Cuántos devolver (1 a 20)") @RequestParam(defaultValue = "8") int limite) {
        return list.execute(AuthenticatedUser.idOf(principal), limite).stream().map(ContactoResponse::from).toList();
    }
}
