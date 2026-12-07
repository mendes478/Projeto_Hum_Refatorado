package com.empresa.humcomunicacao.service;

import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.Map;

import com.empresa.humcomunicacao.integracao.FonteEventos.Evento;
import com.empresa.humcomunicacao.integracao.FonteEventos.TipoEvento;
import com.empresa.humcomunicacao.util.Util;

/** E-mail que o provedor aceitou, mas não conseguiu entregar. */
class FalhaEntrega {

    private static final Map<TipoEvento, String> DESCRICOES = new EnumMap<>(Map.of(
            TipoEvento.REJEITADO, "E-mail inexistente ou recusado pelo servidor do destinatário (hard bounce)",
            TipoEvento.FALHA_TEMPORARIA, "Falha temporária: caixa cheia ou servidor do destinatário indisponível (soft bounce)",
            TipoEvento.ENDERECO_INVALIDO, "Endereço de e-mail inválido",
            TipoEvento.BLOQUEADO, "Bloqueado pelo Brevo (endereço com falhas anteriores ou descadastrado no Brevo)",
            TipoEvento.ERRO, "Erro do Brevo ao enviar"));

    private final boolean temporaria;
    private final String motivo;
    private final String messageId;
    private final String email;
    private final OffsetDateTime data;

    FalhaEntrega(TipoEvento tipo, Evento e) {
        String descricao = DESCRICOES.get(tipo);
        this.temporaria = tipo == TipoEvento.FALHA_TEMPORARIA;
        this.motivo = Util.vazio(e.motivo) ? descricao : descricao + ": " + e.motivo.trim();
        this.messageId = normalizarMessageId(e.messageId);
        this.email = Util.normalizarEmail(e.email);
        this.data = e.data;
    }

    static boolean representa(TipoEvento tipo) {
        return DESCRICOES.containsKey(tipo);
    }

    static FalhaEntrega maisImportante(FalhaEntrega a, FalhaEntrega b) {
        return b.maisImportanteQue(a) ? b : a;
    }

    private boolean maisImportanteQue(FalhaEntrega outra) {
        if (temporaria != outra.temporaria) {
            return !temporaria;
        }
        return data != null && (outra.data == null || data.isAfter(outra.data));
    }

    // O mesmo id chega ora como <abc@servidor>, ora sem os sinais.
    static String normalizarMessageId(String messageId) {
        if (messageId == null) {
            return null;
        }
        String id = messageId.trim();
        if (id.startsWith("<") && id.endsWith(">")) {
            id = id.substring(1, id.length() - 1).trim();
        }
        return id.isEmpty() ? null : id;
    }

    boolean isTemporaria() { return temporaria; }
    String getMotivo() { return motivo; }
    String getMessageId() { return messageId; }
    String getEmail() { return email; }
}
