package com.galileobank.movements.web;

import com.galileobank.movements.domain.MovementFilter;
import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Acepta el filtro como lo usa el front ({@code todos}, {@code ingresos}, {@code gastos}), sin importar mayúsculas. */
@Component
class MovementFilterConverter implements Converter<String, MovementFilter> {

    @Override
    public MovementFilter convert(String source) {
        return MovementFilter.valueOf(source.trim().toUpperCase(Locale.ROOT)); // si no existe, Spring responde 400
    }
}
