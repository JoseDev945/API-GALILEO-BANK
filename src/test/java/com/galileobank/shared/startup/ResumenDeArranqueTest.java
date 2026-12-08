package com.galileobank.shared.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.galileobank.shared.startup.ComprobacionDeArranque.Estado;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.mock.env.MockEnvironment;

class ResumenDeArranqueTest {

    private static final ObjectProvider<DataSource> SIN_BASE = new StaticListableBeanFactory().getBeanProvider(DataSource.class);

    private static ObjectProvider<DataSource> con(DataSource ds) {
        return new StaticListableBeanFactory(Map.of("dataSource", ds)).getBeanProvider(DataSource.class);
    }

    private static DataSource baseQueResponde(String catalogo) throws SQLException {
        DataSource ds = mock(DataSource.class);
        Connection conexion = mock(Connection.class);
        DatabaseMetaData meta = mock(DatabaseMetaData.class);
        when(ds.getConnection()).thenReturn(conexion);
        when(conexion.isValid(3)).thenReturn(true);
        when(conexion.getCatalog()).thenReturn(catalogo);
        when(conexion.getMetaData()).thenReturn(meta);
        when(meta.getDatabaseProductName()).thenReturn("Microsoft SQL Server");
        return ds;
    }

    private static ComprobacionDeArranque buscar(List<ComprobacionDeArranque> lista, String nombre) {
        return lista.stream().filter(c -> c.nombre().equals(nombre)).findFirst().orElseThrow();
    }

    private static MockEnvironment entornoLocal() {
        return new MockEnvironment().withProperty("galileo.persistence", "memory");
    }

    // --- Base de datos -----------------------------------------------------------------

    @Test
    void baseDeDatosQueRespondeSeMarcaOkConElNombreDeLaBase() throws SQLException {
        var resumen = new ResumenDeArranque(entornoLocal(), con(baseQueResponde("GalileoBank_Dev")));

        var bd = buscar(resumen.comprobar(), "Base de datos");

        assertThat(bd.estado()).isEqualTo(Estado.OK);
        assertThat(bd.detalle()).contains("Microsoft SQL Server").contains("GalileoBank_Dev");
    }

    @Test
    void baseDeDatosCaidaSeMarcaFalloSinLanzarLaExcepcion() throws SQLException {
        DataSource ds = mock(DataSource.class);
        when(ds.getConnection()).thenThrow(new SQLException("Connection refused"));
        var resumen = new ResumenDeArranque(entornoLocal(), con(ds));

        var bd = buscar(resumen.comprobar(), "Base de datos");

        assertThat(bd.estado()).isEqualTo(Estado.FALLO);
        assertThat(bd.detalle()).contains("Connection refused");
    }

    @Test
    void conexionInvalidaSeMarcaFallo() throws SQLException {
        DataSource ds = mock(DataSource.class);
        Connection conexion = mock(Connection.class);
        when(ds.getConnection()).thenReturn(conexion);
        when(conexion.isValid(3)).thenReturn(false);
        var resumen = new ResumenDeArranque(entornoLocal(), con(ds));

        assertThat(buscar(resumen.comprobar(), "Base de datos").estado()).isEqualTo(Estado.FALLO);
    }

    @Test
    void sinDataSourceEnModoMemoriaEsUnAvisoNoUnFallo() {
        var resumen = new ResumenDeArranque(entornoLocal(), SIN_BASE);

        var bd = buscar(resumen.comprobar(), "Base de datos");

        assertThat(bd.estado()).isEqualTo(Estado.AVISO);
        assertThat(bd.detalle()).containsIgnoringCase("memoria");
    }

    @Test
    void sinDataSourceCuandoSeExigeBaseRealEsUnFallo() {
        var entorno = new MockEnvironment().withProperty("galileo.persistence", "sqlserver");

        var bd = buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Base de datos");

        assertThat(bd.estado()).isEqualTo(Estado.FALLO);
    }

    // --- Persistencia ------------------------------------------------------------------

    @Test
    void todoEnMemoriaAvisaQueLosDatosSePierdenAlReiniciar() {
        var p = buscar(new ResumenDeArranque(entornoLocal(), SIN_BASE).comprobar(), "Persistencia");

        assertThat(p.estado()).isEqualTo(Estado.AVISO);
        assertThat(p.detalle()).containsIgnoringCase("reiniciar");
    }

    @Test
    void conPerfilSqlserverAvisaQueSoloIdentidadUsaLaBase() {
        var entorno = entornoLocal();
        entorno.setActiveProfiles("sqlserver");

        var p = buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Persistencia");

        assertThat(p.estado()).isEqualTo(Estado.AVISO);
        assertThat(p.detalle()).contains("identidad");
    }

    @Test
    void persistenciaRealSeMarcaOk() {
        var entorno = new MockEnvironment().withProperty("galileo.persistence", "sqlserver");

        assertThat(buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Persistencia").estado())
                .isEqualTo(Estado.OK);
    }

    // --- JWT ---------------------------------------------------------------------------

    @Test
    void jwtSinClaveAvisaQueLosTokensMuerenAlReiniciar() {
        var jwt = buscar(new ResumenDeArranque(entornoLocal(), SIN_BASE).comprobar(), "Clave JWT");

        assertThat(jwt.estado()).isEqualTo(Estado.AVISO);
    }

    @Test
    void jwtConClaveSeMarcaOkYNuncaMuestraElValor() {
        var entorno = entornoLocal().withProperty("galileo.security.jwt.secret", "VALOR-SECRETO-NO-DEBE-SALIR");

        var jwt = buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Clave JWT");

        assertThat(jwt.estado()).isEqualTo(Estado.OK);
        assertThat(jwt.detalle()).doesNotContain("VALOR-SECRETO");
    }

    // --- Correo ------------------------------------------------------------------------

    @Test
    void correoEnModoLogAvisaQueSoloEsParaDesarrollo() {
        var correo = buscar(new ResumenDeArranque(entornoLocal(), SIN_BASE).comprobar(), "Correo");

        assertThat(correo.estado()).isEqualTo(Estado.AVISO);
    }

    @Test
    void correoSmtpConHostSeMarcaOk() {
        var entorno = entornoLocal().withProperty("galileo.mail.mode", "smtp").withProperty("spring.mail.host", "smtp.ejemplo.com");

        var correo = buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Correo");

        assertThat(correo.estado()).isEqualTo(Estado.OK);
        assertThat(correo.detalle()).contains("smtp.ejemplo.com");
    }

    @Test
    void correoSmtpSinHostSeMarcaFallo() {
        var entorno = entornoLocal().withProperty("galileo.mail.mode", "smtp");

        assertThat(buscar(new ResumenDeArranque(entorno, SIN_BASE).comprobar(), "Correo").estado())
                .isEqualTo(Estado.FALLO);
    }

    // --- Secretos y observabilidad -----------------------------------------------------

    @Test
    void infisicalActivadoSeMarcaOkYApagadoEsOmitido() {
        var activo = entornoLocal().withProperty("infisical.enabled", "true");

        assertThat(buscar(new ResumenDeArranque(activo, SIN_BASE).comprobar(), "Secretos").estado()).isEqualTo(Estado.OK);
        assertThat(buscar(new ResumenDeArranque(entornoLocal(), SIN_BASE).comprobar(), "Secretos").estado())
                .isEqualTo(Estado.OMITIDO);
    }

    @Test
    void observabilidadConDestinoOtlpSeMarcaOkYSinDestinoEsOmitida() {
        var con = entornoLocal().withProperty("OTEL_EXPORTER_OTLP_ENDPOINT", "http://otel:4318");

        assertThat(buscar(new ResumenDeArranque(con, SIN_BASE).comprobar(), "Observabilidad").estado())
                .isEqualTo(Estado.OK);
        assertThat(buscar(new ResumenDeArranque(entornoLocal(), SIN_BASE).comprobar(), "Observabilidad").estado())
                .isEqualTo(Estado.OMITIDO);
    }

    // --- Formato -----------------------------------------------------------------------

    @Test
    void lasLineasLlevanUnaMarcaPorEstadoYUnTotalAlFinal() {
        var lista = List.of(
                new ComprobacionDeArranque(Estado.OK, "Base de datos", "responde"),
                new ComprobacionDeArranque(Estado.AVISO, "Correo", "al log"),
                new ComprobacionDeArranque(Estado.FALLO, "Clave JWT", "mala"));

        List<String> lineas = ResumenDeArranque.lineas(lista, "9090");

        assertThat(lineas.get(0)).contains("Base de datos").contains("responde").contains("✅");
        assertThat(lineas.get(1)).contains("⚠");
        assertThat(lineas.get(2)).contains("❌");
        assertThat(lineas.get(lineas.size() - 1)).contains("9090").contains("1 ✅").contains("1 ⚠").contains("1 ❌");
    }

    // --- Consolas sin emojis (PowerShell de Windows usa Cp1252) ------------------------

    @Test
    void unaConsolaUtf8AceptaEmojisPeroCp1252yCp850No() {
        assertThat(ResumenDeArranque.aceptaEmojis(StandardCharsets.UTF_8)).isTrue();
        assertThat(ResumenDeArranque.aceptaEmojis(Charset.forName("windows-1252"))).isFalse();
        assertThat(ResumenDeArranque.aceptaEmojis(Charset.forName("IBM850"))).isFalse();
        assertThat(ResumenDeArranque.aceptaEmojis(StandardCharsets.US_ASCII)).isFalse();
    }

    @Test
    void sinEmojisLasMarcasSonTextoPlanoYSeEntiendenSinSimbolos() {
        var lista = List.of(
                new ComprobacionDeArranque(Estado.OK, "Base de datos", "responde"),
                new ComprobacionDeArranque(Estado.AVISO, "Correo", "al log"),
                new ComprobacionDeArranque(Estado.FALLO, "Clave JWT", "mala"),
                new ComprobacionDeArranque(Estado.OMITIDO, "Secretos", "apagado"));

        List<String> lineas = ResumenDeArranque.lineas(lista, "9090", false);

        assertThat(lineas.get(0)).startsWith("[OK]").contains("Base de datos");
        assertThat(lineas.get(1)).startsWith("[AVISO]");
        assertThat(lineas.get(2)).startsWith("[FALLO]");
        assertThat(lineas.get(3)).startsWith("[--]");
        // Todo el texto de las marcas y los totales cabe en ASCII: nada se vuelve '?'.
        assertThat(lineas.getLast()).contains("1 OK").contains("1 AVISO").contains("1 FALLO").contains("9090");
        assertThat(lineas.get(0) + lineas.get(1) + lineas.get(2) + lineas.get(3)).matches("\\A\\p{ASCII}*\\z");
    }

    @Test
    void conEmojisLasMarcasSiguenSiendoLasDeSiempre() {
        var lista = List.of(new ComprobacionDeArranque(Estado.OK, "Base de datos", "responde"));

        assertThat(ResumenDeArranque.lineas(lista, "9090", true).get(0)).startsWith("✅");
    }

    @Test
    void sinFallosElCierreNoPidaRevisarNada() {
        var lista = List.of(new ComprobacionDeArranque(Estado.OK, "Base de datos", "responde"));

        String cierre = ResumenDeArranque.lineas(lista, "8080").getLast();

        assertThat(cierre).doesNotContainIgnoringCase("revisa");
    }

    @Test
    void conFallosElCierreLosSenala() {
        var lista = List.of(new ComprobacionDeArranque(Estado.FALLO, "Base de datos", "caída"));

        assertThat(ResumenDeArranque.lineas(lista, "8080").getLast()).containsIgnoringCase("revisa");
    }
}
