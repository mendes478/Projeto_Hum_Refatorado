package com.empresa.humcomunicacao.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.util.Util;

/** Encontra a falha de cada envio, primeiro pelo id da mensagem e depois pelo endereço. */
class IndiceFalhas {

    private final Map<String, FalhaEntrega> porMessageId = new HashMap<>();
    private final Map<String, FalhaEntrega> porEmail = new HashMap<>();
    private final Set<String> idsDaCampanha = new HashSet<>();
    private final Set<String> entregues;

    IndiceFalhas(List<FalhaEntrega> falhas, Set<String> entregues, List<Envio> envios) {
        this.entregues = entregues;
        envios.forEach(e -> idsDaCampanha.add(FalhaEntrega.normalizarMessageId(e.getMessageId())));
        for (FalhaEntrega f : falhas) {
            if (!f.isTemporaria() || !entregues.contains(f.getMessageId())) {
                incluir(f);
            }
        }
    }

    private void incluir(FalhaEntrega f) {
        if (f.getMessageId() != null) {
            porMessageId.merge(f.getMessageId(), f, FalhaEntrega::maisImportante);
        }
        if (f.getEmail() != null) {
            porEmail.merge(f.getEmail(), f, FalhaEntrega::maisImportante);
        }
    }

    FalhaEntrega falhaDe(Envio envio) {
        FalhaEntrega falha = porMessageId.get(FalhaEntrega.normalizarMessageId(envio.getMessageId()));
        if (falha != null || envio.getDestino() == null) {
            return falha;
        }
        FalhaEntrega peloEmail = porEmail.get(Util.normalizarEmail(envio.getDestino()));
        boolean deOutroEnvio = peloEmail != null && peloEmail.getMessageId() != null && idsDaCampanha.contains(peloEmail.getMessageId());
        return deOutroEnvio ? null : peloEmail;
    }

    boolean foiEntregue(Envio envio) {
        return entregues.contains(FalhaEntrega.normalizarMessageId(envio.getMessageId()));
    }
}
