package com.galileobank.identity.infrastructure.sqlserver;

import com.galileobank.identity.domain.IdentityErrors;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Catálogo de provincias en memoria (son 13 y casi nunca cambian), para pasar de nombre a id y al revés sin una
 * consulta por cuenta. Se compara sin tildes ni mayúsculas: «panama» encuentra «Panamá».
 */
final class Provinces {

    private final Map<String, Short> idByName = new HashMap<>();
    private final Map<Short, String> nameById = new HashMap<>();

    Provinces(List<ProvinceRef> rows) {
        for (ProvinceRef row : rows) {
            idByName.put(normalize(row.name), row.id);
            nameById.put(row.id, row.name);
        }
    }

    /** @throws com.galileobank.shared.domain.BusinessRuleException {@code PROVINCIA_INVALIDA} si no está en el catálogo */
    short idOf(String name) {
        Short id = idByName.get(normalize(name));
        if (id == null) {
            throw IdentityErrors.unknownProvince();
        }
        return id;
    }

    String nameOf(short id) {
        return nameById.getOrDefault(id, "");
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
