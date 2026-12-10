package com.galileobank.fixturea.application;

import com.galileobank.fixtureb.api.Contrato;
import com.galileobank.fixtureb.events.Evento;
import com.galileobank.shared.domain.Money;

/** Dependencias válidas: api y eventos de otro módulo, y el núcleo común {@code shared}. */
public class UsaApiYEventos {

    Contrato contrato;
    Evento evento;
    Money dinero;
}
