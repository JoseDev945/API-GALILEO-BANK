package com.galileobank;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Reglas de arquitectura (Clean Architecture) que se verifican en cada build: si alguien
 * rompe la separación de capas, el pipeline falla.
 *
 * <p>La dependencia siempre apunta hacia adentro: web / infraestructura → aplicación → dominio.
 * El dominio y la aplicación no conocen Spring, así que pueden probarse y moverse a otro
 * servicio (microservicio) sin arrastrar el framework.
 */
@AnalyzeClasses(packages = "com.galileobank", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule dominioNoDependeDeSpringNiDeCapasExternas = noClasses()
            .that().resideInAnyPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "..application..", "..infrastructure..", "..web..")
            .because("el dominio contiene solo reglas de negocio puras");

    @ArchTest
    static final ArchRule aplicacionNoDependeDeSpringNiDeAdaptadores = noClasses()
            .that().resideInAnyPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "..infrastructure..", "..web..")
            .because("los casos de uso hablan con el exterior solo mediante puertos (interfaces)");

    @ArchTest
    static final ArchRule laWebNoConoceLaInfraestructura = noClasses()
            .that().resideInAnyPackage("..identity.web..")
            .should().dependOnClassesThat().resideInAnyPackage("..identity.infrastructure..")
            .because("los controladores usan casos de uso, no adaptadores concretos");

    @ArchTest
    static final ArchRule losModulosNoSeAccedenPorSusEntranas = noClasses()
            .that().resideOutsideOfPackages("..identity..", "com.galileobank")
            .should().dependOnClassesThat().resideInAnyPackage("..identity.domain..", "..identity.infrastructure..")
            .because("un módulo solo expone sus casos de uso; así puede separarse como microservicio");
}
