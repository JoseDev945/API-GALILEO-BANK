package com.galileobank;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Prueba la propia regla de fronteras con módulos ficticios ({@code fixturea} y {@code fixtureb}): una regla
 * de arquitectura que nunca falla podría estar mal escrita sin que nadie se entere.
 */
class FronterasDeModulosTest {

    private static final JavaClasses CLASES = new ClassFileImporter()
            .importPackages("com.galileobank.fixturea", "com.galileobank.fixtureb");

    private static List<String> violaciones(Set<String> excepciones) {
        EvaluationResult resultado = com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes()
                .should(FronterasDeModulos.soloDependerDeOtrosModulosPorApiOEventos(excepciones))
                .evaluate(CLASES);
        return resultado.getFailureReport().getDetails();
    }

    @Test
    void permiteDependerDeLaApiYLosEventosDeOtroModuloYDelNucleoComun() {
        assertThat(violaciones(Set.of())).noneMatch(d -> d.contains("UsaApiYEventos"));
    }

    @Test
    void permiteQueUnModuloUseSusPropiasCapasInternas() {
        // «<...Interno.» es un miembro de Interno como origen; «<...Interno>» sería solo un tipo referenciado.
        assertThat(violaciones(Set.of())).noneMatch(d -> d.contains("<com.galileobank.fixtureb.application.Interno."));
    }

    @Test
    void prohibeUsarElCasoDeUsoDeOtroModulo() {
        assertThat(violaciones(Set.of())).anyMatch(d -> d.contains("UsaCasoDeUsoAjeno"));
    }

    @Test
    void prohibeUsarElDominioDeOtroModulo() {
        assertThat(violaciones(Set.of())).anyMatch(d -> d.contains("UsaDominioAjeno"));
    }

    @Test
    void unaExcepcionTransitoriaPermiteSoloEsePaquete() {
        List<String> conExcepcion = violaciones(Set.of("com.galileobank.fixtureb.application"));

        assertThat(conExcepcion).noneMatch(d -> d.contains("UsaCasoDeUsoAjeno"));
        assertThat(conExcepcion).anyMatch(d -> d.contains("UsaDominioAjeno"));
    }

    @Test
    void laListaDeExcepcionesTransitoriasSoloContieneLaDeudaConocida() {
        // Cuando movements pase a eventos esta lista debe quedar vacía; si crece, es deuda nueva.
        assertThat(FronterasDeModulos.EXCEPCIONES_TRANSITORIAS)
                .containsExactly("com.galileobank.movements.application");
    }
}
