package com.galileobank.identity.application;

import com.galileobank.identity.domain.SecurityProfile;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Puerto de salida: cómo el módulo guarda los ajustes de seguridad de cada cliente. */
public interface SecurityProfileRepository {

    /** El perfil guardado o, si el cliente nunca cambió nada, el inicial. */
    SecurityProfile get(UUID userId);

    /**
     * Cambia el perfil de forma <b>atómica</b> (lectura, cambio y guardado sin que otra petición se cuele): un
     * cambio de interruptores y uno de contraseña simultáneos no se pisan. Parte del perfil inicial si no hay uno.
     */
    SecurityProfile update(UUID userId, UnaryOperator<SecurityProfile> change);
}
