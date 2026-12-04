package com.galileobank.support.web;

import com.galileobank.support.domain.PlaceType;
import java.util.Locale;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Acepta el tipo como lo usa el front ({@code atm}, {@code sucursal}), sin importar mayúsculas. */
@Component
class PlaceTypeConverter implements Converter<String, PlaceType> {

    @Override
    public PlaceType convert(String source) {
        return PlaceType.valueOf(source.trim().toUpperCase(Locale.ROOT)); // si no existe, Spring responde 400
    }
}
