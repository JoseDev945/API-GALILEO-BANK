package com.galileobank.support.infrastructure;

import com.galileobank.support.application.FaqCatalog;
import com.galileobank.support.application.FindPlacesUseCase;
import com.galileobank.support.application.ListFaqsUseCase;
import com.galileobank.support.application.PlaceCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cablea el módulo de soporte: catálogos y casos de uso (clases Java puras). */
@Configuration
class SupportConfig {

    @Bean
    FaqCatalog faqCatalog() {
        return new StaticFaqCatalog();
    }

    @Bean
    PlaceCatalog placeCatalog() {
        return new StaticPlaceCatalog();
    }

    @Bean
    ListFaqsUseCase listFaqsUseCase(FaqCatalog catalog) {
        return new ListFaqsUseCase(catalog);
    }

    @Bean
    FindPlacesUseCase findPlacesUseCase(PlaceCatalog catalog) {
        return new FindPlacesUseCase(catalog);
    }
}
