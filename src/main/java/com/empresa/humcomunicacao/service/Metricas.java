package com.empresa.humcomunicacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;
import com.empresa.humcomunicacao.service.mensagem.ConteudoCampanha;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public class Metricas {

    private static final List<Envio.Status> STATUS_QUE_SAIRAM = List.of(Envio.Status.ENVIADO, Envio.Status.SIMULADO);

    public String registrarClique(String token) {
        return registrarClique(token, 0);
    }

    public String registrarClique(String token, int indice) {
        Envio envio = CampanhaDAO.envioPorToken(token);
        if (envio == null) {
            return null;
        }
        List<String> links = ConteudoCampanha.links(envio.getCampanha());
        if (indice < 0 || indice >= links.size()) {
            return null;
        }
        String link = links.get(indice);
        registrarAcesso(envio, link);
        return link;
    }

    public void registrarVisitaNewsletter(Envio envio) {
        registrarAcesso(envio, Config.urlBase() + "/newsletter");
    }

    private void registrarAcesso(Envio envio, String link) {
        CampanhaDAO.registrarEventos(List.of(new EventoEnvio(envio.getCampanha().getId(), envio.getCanal(),
                EventoEnvio.Tipo.CLIQUE, envio.getDestino(), LocalDateTime.now(Util.FUSO), Util.limitar(link, 1000),
                "r-" + UUID.randomUUID())));
    }

    public ResumoMetricas resumoDaCampanha(Long id) {
        Campanha c = CampanhaDAO.buscar(id);
        return c == null ? new ResumoMetricas() : calcular(List.of(c), null, null);
    }

    public ResumoMetricas resumoDoPeriodo(LocalDateTime de, LocalDateTime ate) {
        return calcular(CampanhaDAO.enviadasEntre(de, ate), de, ate);
    }

    public List<Campanha> campanhasDoPeriodo(LocalDateTime de, LocalDateTime ate) {
        return CampanhaDAO.enviadasEntre(de, ate);
    }

    public List<Campanha> ultimasEnviadas(int quantidade) {
        List<Campanha> lista = new ArrayList<>(CampanhaDAO.ultimasEnviadas(quantidade));
        Collections.reverse(lista);
        return lista;
    }

    public long enviadasDesde(Envio.Canal canal, LocalDateTime desde) {
        return CampanhaDAO.contarSaidasDesde(canal, desde);
    }

    private ResumoMetricas calcular(Collection<Campanha> campanhas, LocalDateTime de, LocalDateTime ate) {
        ResumoMetricas r = new ResumoMetricas();
        List<Long> ids = campanhas.stream().map(Campanha::getId).collect(Collectors.toList());
        r.campanhas = ids.size();
        if (ids.isEmpty()) {
            return r;
        }
        r.enviadosEmail = CampanhaDAO.contarEnvios(ids, Envio.Canal.EMAIL, STATUS_QUE_SAIRAM);
        r.enviadosWhatsapp = CampanhaDAO.contarEnvios(ids, Envio.Canal.WHATSAPP, STATUS_QUE_SAIRAM);
        r.simulados = CampanhaDAO.contarEnvios(ids, null, List.of(Envio.Status.SIMULADO));
        r.falhas = CampanhaDAO.contarEnvios(ids, null, List.of(Envio.Status.FALHOU));
        r.contatosAlcancados = CampanhaDAO.contarPessoasAlcancadas(ids);
        CampanhaDAO.eventos(ids, de, ate).forEach(r::registrar);
        return r;
    }
}
