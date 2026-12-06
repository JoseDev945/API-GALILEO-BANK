package com.galileobank.support.application;

import com.galileobank.support.domain.Faq;
import java.util.List;

/** Caso de uso: preguntas frecuentes para la pantalla de ayuda. */
public class ListFaqsUseCase {

    private final FaqCatalog catalog;

    public ListFaqsUseCase(FaqCatalog catalog) {
        this.catalog = catalog;
    }

    public List<Faq> execute() {
        return catalog.all();
    }
}
