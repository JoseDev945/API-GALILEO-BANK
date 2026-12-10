package com.galileobank.shared.secrets;

import java.util.Map;
import org.apache.commons.logging.Log;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

/**
 * Trae los secretos de Infisical al arrancar y los expone como si fueran variables de entorno.
 *
 * <p>Así el resto de la aplicación no cambia: {@code ${JWT_SECRET}}, {@code SPRING_MAIL_PASSWORD},
 * etc. se resuelven igual que antes, solo que el valor viene del gestor de secretos y no del
 * orquestador. Es una puerta de entrada de configuración, no una dependencia de ningún módulo.
 *
 * <p>Reglas:
 * <ul>
 *   <li><b>Opcional:</b> sin {@code INFISICAL_ENABLED=true} no hace nada (ni una llamada de red),
 *       así desarrollo y pruebas no necesitan Infisical.</li>
 *   <li><b>Falla cerrado:</b> si está activado y no se puede leer, la aplicación no arranca. Un
 *       banco no debe levantar con secretos a medias ni con una clave improvisada.</li>
 *   <li><b>Una variable de entorno real gana</b> sobre Infisical, para poder forzar un valor en un
 *       despliegue concreto sin editar el gestor.</li>
 * </ul>
 */
public class InfisicalEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String NOMBRE_FUENTE = "infisical";

    private final Log log;

    public InfisicalEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        // El log del arranque se difiere: todavía no se inicializó el sistema de logging.
        this.log = logFactory.getLog(InfisicalEnvironmentPostProcessor.class);
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        InfisicalSettings settings = InfisicalSettings.from(environment);
        if (!settings.enabled()) {
            return;
        }
        settings.validate();

        Map<String, Object> secrets = new InfisicalClient(settings, InfisicalClient.INTENTOS_POR_DEFECTO, InfisicalClient.PAUSA_POR_DEFECTO, log::warn)
                .fetchSecrets();

        // SystemEnvironmentPropertySource: aplica las mismas reglas que las variables de entorno,
        // de modo que SPRING_MAIL_HOST también llena spring.mail.host.
        SystemEnvironmentPropertySource fuente = new SystemEnvironmentPropertySource(NOMBRE_FUENTE, secrets);
        if (environment.getPropertySources().contains(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME)) {
            environment.getPropertySources()
                    .addAfter(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, fuente);
        } else {
            environment.getPropertySources().addLast(fuente);
        }
        // Solo cantidades y ubicación; nunca nombres ni valores de secretos.
        log.info("Infisical: " + secrets.size() + " secretos cargados (ambiente '" + settings.environment()
                + "', ruta '" + settings.secretPath() + "')");
    }
}
