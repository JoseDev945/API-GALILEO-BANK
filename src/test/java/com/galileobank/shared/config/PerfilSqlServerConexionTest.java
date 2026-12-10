package com.galileobank.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * La conexión del perfil sqlserver llega solo por entorno (Infisical). Los secretos del dueño se llaman
 * {@code DB_*}; el nombre estándar de Spring también debe funcionar. Sin Docker ni contexto de Spring.
 */
class PerfilSqlServerConexionTest {

    private static StandardEnvironment entornoCon(Map<String, Object> variables) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        // Variables de entorno ficticias: así la prueba no depende de la máquina donde corra.
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addFirst(new MapPropertySource("variables", variables));
        for (PropertySource<?> fuente : new YamlPropertySourceLoader()
                .load("sqlserver", new ClassPathResource("application-sqlserver.yml"))) {
            env.getPropertySources().addLast(fuente);
        }
        return env;
    }

    @Test
    void aceptaLosSecretosDB() throws IOException {
        StandardEnvironment env = entornoCon(Map.of(
                "DB_URL", "jdbc:sqlserver://h:1433;databaseName=X",
                "DB_USERNAME", "app", "DB_PASSWORD", "clave"));

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:sqlserver://h:1433;databaseName=X");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("app");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("clave");
    }

    @Test
    void elNombreEstandarDeSpringGanaSobreDB() throws IOException {
        StandardEnvironment env = entornoCon(Map.of(
                "SPRING_DATASOURCE_URL", "jdbc:sqlserver://forzada",
                "DB_URL", "jdbc:sqlserver://infisical",
                "SPRING_DATASOURCE_USERNAME", "forzado", "DB_USERNAME", "app",
                "SPRING_DATASOURCE_PASSWORD", "f", "DB_PASSWORD", "i"));

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:sqlserver://forzada");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("forzado");
        assertThat(env.getProperty("spring.datasource.password")).isEqualTo("f");
    }

    @Test
    void sinConexionFallaNombrandoLaVariableQueFalta() throws IOException {
        StandardEnvironment env = entornoCon(Map.of());

        assertThatThrownBy(() -> env.getProperty("spring.datasource.url"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DB_URL");
    }
}
