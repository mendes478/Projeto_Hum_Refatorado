package com.empresa.humcomunicacao.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.mensagem.ConteudoCampanha;
import com.empresa.humcomunicacao.service.mensagem.LinksPublicos;
import com.empresa.humcomunicacao.service.mensagem.MontadorEmail;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;

public final class NewsletterWeb {

    private static final String PREFIXO_TESTE = "teste-";
    private static final int TESTES_GUARDADOS = 20;

    private static final Map<String, String> TESTES = Collections.synchronizedMap(new LinkedHashMap<>() {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> maisAntiga) {
            return size() > TESTES_GUARDADOS;
        }
    });

    private NewsletterWeb() {
    }

    public static String pagina(String token, boolean contarVisita) {
        if (token.startsWith(PREFIXO_TESTE)) {
            return TESTES.get(token);
        }
        Envio envio = CampanhaDAO.envioPorToken(token);
        if (envio == null || !envio.getCampanha().isTemLayoutEmail()) {
            return null;
        }
        if (contarVisita) {
            new Metricas().registrarVisitaNewsletter(envio);
        }
        Campanha campanha = envio.getCampanha();
        Contato contato = envio.getCpf() == null ? null : ContatoDAO.buscarPorCpf(envio.getCpf());
        String descadastro = contato == null ? "#" : LinksPublicos.descadastro(contato.getTokenDescadastro());
        return paginaDe(campanha, descadastro);
    }

    public static String guardarTeste(Campanha campanha) {
        String token = PREFIXO_TESTE + UUID.randomUUID();
        TESTES.put(token, paginaDe(campanha, LinksPublicos.descadastro("teste")));
        return token;
    }

    private static String paginaDe(Campanha campanha, String descadastro) {
        return LayoutEmail.paginaWeb(MontadorEmail.html(campanha, descadastro), ConteudoCampanha.assunto(campanha), MontadorWhatsapp.urlImagem(campanha));
    }
}
