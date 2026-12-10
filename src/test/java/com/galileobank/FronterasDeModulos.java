package com.galileobank;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;

/**
 * Regla única de fronteras entre módulos: un módulo solo puede depender de otro a través de sus paquetes
 * {@code api} (contrato síncrono) y {@code events} (eventos de dominio). Todo lo demás (dominio, casos de uso,
 * adaptadores, web) es privado.
 *
 * <p>Es una sola regla para <b>todos</b> los módulos, presentes y futuros: al crear {@code loans} o
 * {@code savings} queda protegido sin escribir nada más. Lo que sale de {@code shared} (dinero, ids, eventos,
 * excepciones) es el núcleo común y no cuenta como otro módulo.
 */
final class FronterasDeModulos {

    private static final String BASE = "com.galileobank.";
    private static final String COMPARTIDO = "shared";

    /**
     * Deuda transitoria: {@code transfers} y {@code payments} aún llaman al caso de uso de {@code movements}.
     * La siguiente tarea lo reemplaza por un evento y esta lista debe quedar vacía.
     */
    static final Set<String> EXCEPCIONES_TRANSITORIAS = Set.of("com.galileobank.movements.application");

    private FronterasDeModulos() {
    }

    static ArchRule soloPorApiOEventos() {
        return classes()
                .should(soloDependerDeOtrosModulosPorApiOEventos(EXCEPCIONES_TRANSITORIAS))
                .because("un módulo solo expone su api y sus eventos; así puede separarse como microservicio");
    }

    static ArchCondition<JavaClass> soloDependerDeOtrosModulosPorApiOEventos(Set<String> excepciones) {
        return new ArchCondition<>("depender de otros módulos solo por sus paquetes api o events") {
            @Override
            public void check(JavaClass origen, ConditionEvents eventos) {
                String moduloOrigen = moduloDe(origen.getPackageName());
                if (moduloOrigen == null) {
                    return;
                }
                for (Dependency dependencia : origen.getDirectDependenciesFromSelf()) {
                    String paqueteDestino = dependencia.getTargetClass().getPackageName();
                    String moduloDestino = moduloDe(paqueteDestino);
                    if (moduloDestino != null && !moduloDestino.equals(moduloOrigen)
                            && !esPublico(paqueteDestino, moduloDestino) && !excepciones.contains(paqueteDestino)) {
                        eventos.add(SimpleConditionEvent.violated(dependencia, dependencia.getDescription()));
                    }
                }
            }
        };
    }

    /** El módulo es el primer paquete bajo {@code com.galileobank}; {@code shared} y la raíz no cuentan. */
    private static String moduloDe(String paquete) {
        if (!paquete.startsWith(BASE)) {
            return null;
        }
        String resto = paquete.substring(BASE.length());
        int punto = resto.indexOf('.');
        String modulo = punto < 0 ? resto : resto.substring(0, punto);
        return modulo.equals(COMPARTIDO) ? null : modulo;
    }

    private static boolean esPublico(String paquete, String modulo) {
        String dentro = paquete.substring((BASE + modulo).length());
        return dentro.equals(".api") || dentro.startsWith(".api.")
                || dentro.equals(".events") || dentro.startsWith(".events.");
    }
}
