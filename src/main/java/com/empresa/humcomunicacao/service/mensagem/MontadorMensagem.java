package com.empresa.humcomunicacao.service.mensagem;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;

/** Transforma a campanha na mensagem de um destinatário. Cada canal tem a sua implementação. */
public interface MontadorMensagem {

    CanalEnvio.Mensagem montar(Campanha campanha, Envio envio, Contato contato);
}
