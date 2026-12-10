package com.galileobank.shared.domain;

import java.util.Locale;

/**
 * Cómo se muestra el nombre de una persona en pantalla. Identidad entrega el nombre «como va impreso en la
 * tarjeta» ({@code LUIS PÉREZ}); las listas del front lo quieren en formato título y con dos letras de iniciales.
 */
public final class PersonName {

    private PersonName() {
    }

    /** {@code ANA DE LA CRUZ} → {@code Ana De La Cruz}. */
    public static String titleCase(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }

    /** Inicial del primer nombre y del último apellido: {@code Ana De La Cruz} → {@code AC}. */
    public static String initials(String name) {
        String[] words = name.strip().split("\\s+");
        String first = words[0].substring(0, 1);
        String last = words.length > 1 ? words[words.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.ROOT);
    }
}
