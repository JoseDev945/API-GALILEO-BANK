package com.galileobank.identity.infrastructure.sqlserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.galileobank.identity.application.UserRepository;
import com.galileobank.identity.application.VerificationEmailSender;
import com.galileobank.identity.domain.Email;
import com.galileobank.identity.domain.User;
import com.galileobank.identity.domain.UserStatus;
import com.github.dockerjava.api.exception.NotFoundException;
import com.jayway.jsonpath.JsonPath;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.DockerClientFactory;

import org.testcontainers.mssqlserver.MSSQLServerContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * La API contra la <b>base real</b>: levanta la imagen Docker del dueño (que aplica sus migraciones V*.sql) y recorre
 * registro, verificación de correo e inicio de sesión guardando todo en SQL Server.
 *
 * <p>La API se conecta con un login de {@code rol_app_auth}, no con {@code sa}: así también se prueba que los
 * permisos por columna de la base alcanzan para lo que la API hace.
 *
 * <p>Si no hay Docker o la imagen ({@code galileobank-db:dev}, o la de {@code -Dgalileo.test.db-image}) no existe en
 * esta máquina, las pruebas se <b>omiten</b> (no fallan): así el build no depende de una imagen privada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("sqlserver")
class SqlServerUsuariosIntegrationTest {

    private static final String IMAGEN = System.getProperty("galileo.test.db-image", "galileobank-db:dev");
    private static final String BASE = "GalileoBank_Dev";
    private static final String LOGIN_API = "galileo_api_test";
    private static final String CLAVE_API = "Api-" + UUID.randomUUID();
    private static final AtomicInteger SECUENCIA = new AtomicInteger(1000);

    private static MSSQLServerContainer base;

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;
    @MockitoBean private VerificationEmailSender emailSender;

    @BeforeAll
    static void levantarLaBase() throws Exception {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker no está disponible");
        assumeTrue(existeLaImagen(), "No existe la imagen " + IMAGEN + " en esta máquina");
        base = arrancarBaseConSuEsquema();
        try (Connection c = conexion(null, base.getUsername(), base.getPassword()); Statement s = c.createStatement()) {
            s.execute("CREATE LOGIN [" + LOGIN_API + "] WITH PASSWORD = '" + CLAVE_API + "', CHECK_POLICY = OFF");
            s.execute("USE " + BASE + "; CREATE USER [" + LOGIN_API + "] FOR LOGIN [" + LOGIN_API + "]");
            s.execute("USE " + BASE + "; ALTER ROLE rol_app_auth ADD MEMBER [" + LOGIN_API + "]");
        }
    }

    /**
     * Levanta la imagen del dueño y espera a que termine de crear la base y aplicar sus migraciones.
     *
     * <p>No basta con {@code start()}: {@code MSSQLServerContainer} da el contenedor por listo en cuanto SQL Server
     * acepta una consulta, y la imagen crea la base y aplica las migraciones <i>después</i>. Se espera, por eso, al
     * mensaje {@code [galileo] LISTO} que escribe su script de arranque.
     */
    private static MSSQLServerContainer arrancarBaseConSuEsquema() throws Exception {
        MSSQLServerContainer candidata = new MSSQLServerContainer(
                        DockerImageName.parse(IMAGEN).asCompatibleSubstituteFor("mcr.microsoft.com/mssql/server"))
                .acceptLicense()
                .withEnv("SEED_DEMO", "false"); // sin la cuenta de demostración: la base arranca vacía
        candidata.start();
        Instant limite = Instant.now().plus(Duration.ofMinutes(5));
        while (!candidata.getLogs().contains("[galileo] LISTO")) {
            String logs = candidata.getLogs();
            if (logs.contains("[galileo] FALLÓ") || logs.contains("falló la creación") || Instant.now().isAfter(limite)) {
                String resumen = logs.lines().filter(l -> l.contains("[galileo]")).collect(Collectors.joining("\n"));
                candidata.stop();
                throw new IllegalStateException("La imagen " + IMAGEN + " no terminó de preparar " + BASE + ":\n" + resumen);
            }
            Thread.sleep(1000);
        }
        return candidata;
    }

    @AfterAll
    static void apagarLaBase() {
        if (base != null) {
            base.stop();
        }
    }

    @DynamicPropertySource
    static void conexion(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> url(BASE));
        registry.add("spring.datasource.username", () -> LOGIN_API);
        registry.add("spring.datasource.password", () -> CLAVE_API);
    }

    private static boolean existeLaImagen() {
        try {
            DockerClientFactory.lazyClient().inspectImageCmd(IMAGEN).exec();
            return true;
        } catch (NotFoundException e) {
            return false;
        }
    }

    private static String url(String baseDeDatos) {
        return "jdbc:sqlserver://" + base.getHost() + ":" + base.getMappedPort(MSSQLServerContainer.MS_SQL_SERVER_PORT)
                + ";encrypt=true;trustServerCertificate=true" + (baseDeDatos == null ? "" : ";databaseName=" + baseDeDatos);
    }

    private static Connection conexion(String baseDeDatos, String usuario, String clave) throws SQLException {
        return DriverManager.getConnection(url(baseDeDatos), usuario, clave);
    }

    /** Consulta como administrador (sa) para comprobar lo que la API dejó realmente en las tablas. */
    private static String consulta(String sql) throws SQLException {
        try (Connection c = conexion(BASE, base.getUsername(), base.getPassword());
                Statement s = c.createStatement();
                ResultSet r = s.executeQuery(sql)) {
            return r.next() ? r.getString(1) : null;
        }
    }

    private static void ejecutar(String sql) throws SQLException {
        try (Connection c = conexion(BASE, base.getUsername(), base.getPassword()); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private ResultActions auth(String ruta, String json) throws Exception {
        return mockMvc.perform(post("/api/v1/auth" + ruta).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String registro(String usuario, String correo, String documento) {
        return """
                {"nombres":"Nova","apellidos":"Prueba","tipoDocumento":"CEDULA","numeroDocumento":"%s",
                 "fechaNacimiento":"1990-01-01","sexo":"FEMENINO","nacionalidad":"Panameña","estadoCivil":"SOLTERO",
                 "ocupacion":"Cuenta de prueba","correo":"%s","codigoPais":"+507","celular":"6123-4567",
                 "provincia":"Panamá","distrito":"San Miguelito","direccion":"Calle 50","usuario":"%s",
                 "clave":"73920418"}""".formatted(documento, correo, usuario);
    }

    private static String login(String usuario, String clave) {
        return "{\"usuario\":\"%s\",\"clave\":\"%s\"}".formatted(usuario, clave);
    }

    /** Registra y confirma el correo; devuelve el usuario listo para iniciar sesión. */
    private String cuentaActiva() throws Exception {
        int n = SECUENCIA.incrementAndGet();
        String usuario = "nova" + n;
        String correo = usuario + "@galileobank.example";
        auth("/registro", registro(usuario, correo, "E-8-" + n)).andExpect(status().isCreated());
        ArgumentCaptor<String> codigo = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(eq(new Email(correo)), codigo.capture(), any());
        auth("/verificar", "{\"correo\":\"%s\",\"codigo\":\"%s\"}".formatted(correo, codigo.getValue()))
                .andExpect(status().isOk());
        return usuario;
    }

    @Test
    void registrarseVerificarElCorreoEIniciarSesionDejaLaCuentaEnSqlServer() throws Exception {
        String usuario = cuentaActiva();

        auth("/login", login(usuario, "73920418"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"));
        auth("/login", login(usuario, "otra-clave"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));

        // Está de verdad en las tablas de la base, con la clave solo como hash y el correo verificado.
        assertThat(consulta("SELECT PasswordHash FROM idn.UserLogin WHERE Username = N'" + usuario + "'"))
                .startsWith("$2").doesNotContain("73920418");
        assertThat(consulta("SELECT c.Status FROM idn.Customer c JOIN idn.UserLogin u ON u.CustomerId = c.CustomerId "
                + "WHERE u.Username = N'" + usuario + "'")).isEqualTo("ACTIVE");
        assertThat(consulta("SELECT CAST(cc.EmailVerifiedAtUtc AS NVARCHAR(30)) FROM idn.CustomerContact cc "
                + "JOIN idn.UserLogin u ON u.CustomerId = cc.CustomerId WHERE u.Username = N'" + usuario + "'")).isNotNull();
        assertThat(consulta("SELECT PhoneNumber FROM idn.CustomerContact cc JOIN idn.UserLogin u "
                + "ON u.CustomerId = cc.CustomerId WHERE u.Username = N'" + usuario + "'")).isEqualTo("61234567");
    }

    @Test
    void elRepositorioDevuelveLaCuentaComoLaDelModelo() throws Exception {
        String usuario = cuentaActiva();

        User user = users.findByUsername(usuario).orElseThrow();

        assertThat(user.status()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.contact().celular()).isEqualTo("6123-4567");
        assertThat(user.contact().provincia()).isEqualTo("Panamá");
        assertThat(user.personal().nacionalidad()).isEqualTo("Panameña");
        assertThat(users.findById(user.id())).contains(user);
        assertThat(users.findByEmail(user.contact().correo())).contains(user);
    }

    @Test
    void usuarioCorreoYDocumentoRepetidosDan409() throws Exception {
        String usuario = cuentaActiva();
        String correo = usuario + "@galileobank.example";
        String documento = consulta("SELECT DocumentNumber FROM idn.Customer c JOIN idn.UserLogin u "
                + "ON u.CustomerId = c.CustomerId WHERE u.Username = N'" + usuario + "'");

        auth("/registro", registro(usuario, "otro@galileobank.example", "E-9-1"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("USUARIO_YA_REGISTRADO"));
        auth("/registro", registro("otro.usuario", correo, "E-9-2"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CORREO_YA_REGISTRADO"));
        auth("/registro", registro("otro.usuario", "otro@galileobank.example", documento))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOCUMENTO_YA_REGISTRADO"));
    }

    @Test
    void cambiarLaClaveFuncionaConLosPermisosPorColumnaDeRolAppAuth() throws Exception {
        String usuario = cuentaActiva();
        User user = users.findByUsername(usuario).orElseThrow();

        users.update(user.id(), actual -> actual.withPasswordHash("$2a$10$" + "n".repeat(53)));

        assertThat(users.findById(user.id()).orElseThrow().passwordHash()).startsWith("$2a$10$nnnn");
        assertThat(consulta("SELECT CASE WHEN PasswordChangedAtUtc > CreatedAtUtc THEN 'si' ELSE 'no' END "
                + "FROM idn.UserLogin WHERE Username = N'" + usuario + "'")).isEqualTo("si");
    }

    @Test
    void unaCuentaSuspendidaSeComportaComoInexistente() throws Exception {
        String usuario = cuentaActiva();
        ejecutar("UPDATE c SET Status = 'SUSPENDED' FROM idn.Customer c JOIN idn.UserLogin u "
                + "ON u.CustomerId = c.CustomerId WHERE u.Username = N'" + usuario + "'");

        auth("/login", login(usuario, "73920418"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"));
        assertThat(users.findByUsername(usuario)).isEmpty();
    }

    @Test
    void losIdsDeLosCatalogosSonLosQueAsumeElMapeo() throws Exception {
        assertThat(consulta("SELECT STRING_AGG(Code + '=' + CAST(DocumentTypeId AS VARCHAR), ',') "
                + "WITHIN GROUP (ORDER BY DocumentTypeId) FROM ref.DocumentType")).isEqualTo("CEDULA=1,PASAPORTE=2");
        assertThat(consulta("SELECT STRING_AGG(Code + '=' + CAST(SexId AS VARCHAR), ',') WITHIN GROUP (ORDER BY SexId) "
                + "FROM ref.Sex")).isEqualTo("F=1,M=2");
        assertThat(consulta("SELECT STRING_AGG(Code + '=' + CAST(MaritalStatusId AS VARCHAR), ',') "
                + "WITHIN GROUP (ORDER BY MaritalStatusId) FROM ref.MaritalStatus")).isEqualTo("SOLTERO=1,CASADO=2,OTRO=3");
        assertThat(consulta("SELECT Iso2 + '=' + CAST(CountryId AS VARCHAR) FROM ref.Country WHERE Iso2 = 'PA'"))
                .isEqualTo("PA=1");
        assertThat(JsonPath.<Integer>read("{\"n\":" + consulta("SELECT COUNT(*) FROM ref.Province") + "}", "$.n"))
                .isGreaterThanOrEqualTo(13);
    }
}
