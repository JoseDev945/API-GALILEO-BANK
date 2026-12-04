package com.galileobank.support.infrastructure;

import static com.galileobank.support.domain.FaqCategory.CUENTA;
import static com.galileobank.support.domain.FaqCategory.SEGURIDAD;
import static com.galileobank.support.domain.FaqCategory.TARJETAS;
import static com.galileobank.support.domain.FaqCategory.TRANSFERENCIAS;

import com.galileobank.support.application.FaqCatalog;
import com.galileobank.support.domain.Faq;
import java.util.List;

/**
 * Preguntas frecuentes fijas en el código: es contenido editorial, no datos de clientes, así que
 * no necesita base de datos. Si el banco quiere editarlas sin desplegar, se cambia este adaptador
 * por uno que lea de un CMS; el resto de la aplicación no se entera.
 */
class StaticFaqCatalog implements FaqCatalog {

    private static final List<Faq> FAQS = List.of(
            new Faq("f1", CUENTA, "¿Cómo cambio mi correo o celular?",
                    "Ve a Más → Mi perfil → Editar en la sección Contacto. Para otros datos personales comunícate con soporte."),
            new Faq("f2", CUENTA, "¿Dónde veo mi estado de cuenta?",
                    "En la pestaña Movimientos puedes revisar y filtrar tus transacciones por cuenta."),
            new Faq("f3", TRANSFERENCIAS, "¿Cuánto tarda una transferencia?",
                    "Entre cuentas Galileo BANK es inmediata. A otros bancos puede tardar hasta un día hábil y puede tener una comisión que verás antes de confirmar."),
            new Faq("f4", TRANSFERENCIAS, "¿Puedo cancelar una transferencia?",
                    "Una vez confirmada no se puede revertir. Si te equivocaste, escríbenos de inmediato por el chat de soporte."),
            new Faq("f5", TARJETAS, "¿Cómo bloqueo mi tarjeta?",
                    "Entra a Más → Mis tarjetas, elige la tarjeta y activa Bloquear tarjeta. Puedes reactivarla cuando quieras."),
            new Faq("f6", TARJETAS, "Perdí mi tarjeta, ¿qué hago?",
                    "Bloquéala desde la app y luego reporta la pérdida llamando a nuestra línea de atención para solicitar una nueva."),
            new Faq("f7", SEGURIDAD, "Olvidé mi contraseña",
                    "En la pantalla de inicio toca ¿Olvidaste tu contraseña? y sigue los pasos con el código que enviamos a tu correo."),
            new Faq("f8", SEGURIDAD, "¿Galileo BANK me pedirá mi clave por teléfono?",
                    "Nunca. No compartas tu contraseña ni los códigos de verificación con nadie, ni siquiera con personal del banco."));

    @Override
    public List<Faq> all() {
        return FAQS;
    }
}
