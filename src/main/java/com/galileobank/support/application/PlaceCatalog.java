package com.galileobank.support.application;

import com.galileobank.support.domain.Place;
import java.util.List;

/** Puerto de salida: de dónde salen las sucursales y cajeros. */
public interface PlaceCatalog {

    List<Place> all();
}
