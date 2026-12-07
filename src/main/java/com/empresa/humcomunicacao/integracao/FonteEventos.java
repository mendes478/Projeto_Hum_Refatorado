package com.empresa.humcomunicacao.integracao;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Provedor que informa o que aconteceu com as mensagens depois do envio. Nem todo canal oferece isso. */
public interface FonteEventos {

    boolean isConfigurado();

    List<Evento> eventos(TipoEvento tipo, LocalDate inicio, LocalDate fim) throws IOException;

    enum TipoEvento {
        ENTREGUE, ABERTURA, CLIQUE, REJEITADO, FALHA_TEMPORARIA, ENDERECO_INVALIDO, BLOQUEADO, ERRO
    }

    class Evento {
        public final String email;
        public final OffsetDateTime data;
        public final String messageId;
        public final String tag;
        public final String link;
        public final String motivo;

        public Evento(String email, OffsetDateTime data, String messageId, String tag, String link) {
            this(email, data, messageId, tag, link, null);
        }

        public Evento(String email, OffsetDateTime data, String messageId, String tag, String link, String motivo) {
            this.email = email;
            this.data = data;
            this.messageId = messageId;
            this.tag = tag;
            this.link = link;
            this.motivo = motivo;
        }
    }
}
