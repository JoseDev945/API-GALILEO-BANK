package com.galileobank.support.application;

import com.galileobank.support.domain.Faq;
import java.util.List;

/** Puerto de salida: de dónde salen las preguntas frecuentes (archivo, base de datos o un CMS). */
public interface FaqCatalog {

    List<Faq> all();
}
