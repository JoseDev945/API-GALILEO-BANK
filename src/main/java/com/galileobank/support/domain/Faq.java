package com.galileobank.support.domain;

/** Pregunta frecuente con su respuesta. */
public record Faq(String id, FaqCategory category, String question, String answer) {
}
