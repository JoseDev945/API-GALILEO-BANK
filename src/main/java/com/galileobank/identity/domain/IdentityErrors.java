package com.galileobank.identity.domain;

import com.galileobank.shared.domain.BusinessRuleException;
import com.galileobank.shared.domain.ConflictException;
import com.galileobank.shared.domain.ForbiddenException;
import com.galileobank.shared.domain.NotFoundException;
import com.galileobank.shared.domain.RateLimitedException;
import com.galileobank.shared.domain.UnauthorizedException;
import java.time.Duration;

/**
 * Catálogo de errores del módulo de identidad. Centralizar aquí los códigos y mensajes
 * evita textos repetidos y deja claro qué {@code code} puede recibir el front.
 */
public final class IdentityErrors {

    private IdentityErrors() {
    }

    public static ConflictException usernameTaken() {
        return new ConflictException("USUARIO_YA_REGISTRADO", "Ese nombre de usuario ya está en uso.");
    }

    public static ConflictException emailTaken() {
        return new ConflictException("CORREO_YA_REGISTRADO", "Ya existe una cuenta con ese correo.");
    }

    public static ConflictException documentTaken() {
        return new ConflictException("DOCUMENTO_YA_REGISTRADO", "Ya existe una cuenta con ese documento.");
    }

    /** Mismo error para usuario inexistente y contraseña incorrecta: no revela qué usuarios existen. */
    public static UnauthorizedException invalidCredentials() {
        return new UnauthorizedException("CREDENCIALES_INVALIDAS", "Usuario o contraseña incorrectos.");
    }

    public static NotFoundException profileNotFound() {
        return new NotFoundException("PERFIL_NO_ENCONTRADO", "No encontramos tu perfil.");
    }

    /**
     * Demasiados intentos de inicio de sesión para ese usuario. El mensaje es idéntico exista o no el
     * usuario, para que el bloqueo no sirva para enumerar cuentas.
     */
    public static RateLimitedException tooManyLoginAttempts(Duration wait) {
        return new RateLimitedException("DEMASIADOS_INTENTOS_LOGIN",
                "Demasiados intentos de inicio de sesión. Espera " + Math.max(1, wait.toSeconds())
                        + " segundos antes de volver a intentarlo.", wait);
    }

    /**
     * Demasiados intentos de cambiar la contraseña. Es un código aparte del de inicio de sesión para que el front
     * no muestre «inicio de sesión» en la pantalla de cambiar clave.
     */
    public static RateLimitedException tooManyPasswordAttempts(Duration wait) {
        return new RateLimitedException("DEMASIADOS_INTENTOS_CLAVE",
                "Demasiados intentos de cambiar la contraseña. Espera " + Math.max(1, wait.toSeconds())
                        + " segundos antes de volver a intentarlo.", wait);
    }

    /**
     * Se responde 422 y no 401: el cliente sí está autenticado (tiene token) y el front trata un 401 como sesión
     * vencida y lo saca de la app.
     */
    public static BusinessRuleException wrongCurrentPassword() {
        return new BusinessRuleException("CLAVE_ACTUAL_INCORRECTA", "La contraseña actual no es correcta.");
    }

    public static BusinessRuleException samePassword() {
        return new BusinessRuleException("CLAVE_NUEVA_IGUAL", "La contraseña nueva debe ser distinta de la actual.");
    }

    public static ForbiddenException accountNotVerified() {
        return new ForbiddenException("CUENTA_NO_VERIFICADA", "Debes confirmar tu correo antes de iniciar sesión.");
    }

    /** La base solo tiene el catálogo de nacionalidades de Panamá; otra no se puede guardar todavía. */
    public static BusinessRuleException unsupportedNationality() {
        return new BusinessRuleException("NACIONALIDAD_NO_SOPORTADA", "Por ahora solo se admite la nacionalidad panameña.");
    }

    /** La provincia no está en el catálogo de la base (se compara sin tildes ni mayúsculas). */
    public static BusinessRuleException unknownProvince() {
        return new BusinessRuleException("PROVINCIA_INVALIDA", "La provincia indicada no existe.");
    }

    /** El celular debe tener al menos 6 dígitos: es la regla de la base de datos. */
    public static BusinessRuleException invalidPhone() {
        return new BusinessRuleException("CELULAR_INVALIDO", "El número de celular no es válido.");
    }

    public static BusinessRuleException underage() {
        return new BusinessRuleException("MENOR_DE_EDAD", "Debes tener al menos 18 años para abrir una cuenta.");
    }

    /**
     * Mensaje deliberadamente igual para "código equivocado", "no hay código pendiente" y
     * "cuenta ya verificada": así nadie puede averiguar qué correos están registrados.
     * No lleva el número de intentos restantes: ese dato solo existe cuando el correo tiene un código
     * pendiente, y mostrarlo delataría qué correos están registrados (hallazgo H-01).
     */
    public static BusinessRuleException invalidCode() {
        return new BusinessRuleException("CODIGO_INVALIDO", "El código es incorrecto.");
    }

    public static BusinessRuleException expiredCode() {
        return new BusinessRuleException("CODIGO_EXPIRADO", "El código venció. Solicita uno nuevo.");
    }

    public static BusinessRuleException lockedCode() {
        return new BusinessRuleException("CODIGO_BLOQUEADO",
                "Superaste el número de intentos. Solicita un código nuevo.");
    }

    public static RateLimitedException resendTooSoon(Duration wait) {
        return new RateLimitedException("REENVIO_MUY_PRONTO",
                "Espera " + Math.max(1, wait.toSeconds()) + " segundos antes de pedir otro código.", wait);
    }

    /** Mismo error si el dispositivo no existe o es de otro cliente: no revela qué sesiones existen. */
    public static NotFoundException deviceNotFound() {
        return new NotFoundException("DISPOSITIVO_NO_ENCONTRADO", "No encontramos ese dispositivo.");
    }

    /** La sesión del propio dispositivo no se cierra desde la lista: para eso está «cerrar sesión». */
    public static BusinessRuleException currentDevice() {
        return new BusinessRuleException("DISPOSITIVO_ACTUAL",
                "Este es el dispositivo que estás usando. Para salir, cierra sesión.");
    }
}
