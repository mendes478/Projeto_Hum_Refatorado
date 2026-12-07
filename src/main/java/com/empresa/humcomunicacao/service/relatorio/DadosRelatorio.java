package com.empresa.humcomunicacao.service.relatorio;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.util.Util;

/** Conteúdo do relatório, igual para todos os formatos. Sem campanha, o relatório é do período. */
public class DadosRelatorio {

    private final Campanha campanha;
    private final ResumoMetricas resumo;

    public DadosRelatorio(Campanha campanha, ResumoMetricas resumo) {
        this.campanha = campanha;
        this.resumo = resumo;
    }

    public ResumoMetricas getResumo() { return resumo; }

    public String getTitulo() {
        return campanha != null ? campanha.getTitulo() : "Visão geral do período";
    }

    public String getIdentificacao() {
        return campanha != null ? "campanha-" + campanha.getId() : "periodo";
    }

    public List<Indicador> getIndicadores() {
        List<Indicador> indicadores = new ArrayList<>();
        if (campanha != null) {
            indicadores.add(new Indicador("Campanha", campanha.getTitulo()));
            indicadores.add(new Indicador("Canais", campanha.getDescricaoCanais()));
            indicadores.add(new Indicador("Público", campanha.getDescricaoPublico()));
            indicadores.add(new Indicador("Situação", campanha.getStatus().getDescricao()));
            indicadores.add(new Indicador("Enviada em", Util.dataHora(campanha.getDataEnvio())));
        } else {
            indicadores.add(new Indicador("Campanhas no período", resumo.getCampanhas()));
        }
        indicadores.add(new Indicador("Contatos alcançados", resumo.getContatosAlcancados()));
        indicadores.add(new Indicador("E-mails enviados", resumo.getEnviadosEmail()));
        indicadores.add(new Indicador("WhatsApps enviados", resumo.getEnviadosWhatsapp()));
        indicadores.add(new Indicador("Falhas de envio", resumo.getFalhas()));
        indicadores.add(new Indicador("E-mails entregues", resumo.getEntregues()));
        indicadores.add(new Indicador("Aberturas únicas de e-mail", resumo.getAberturasUnicas()));
        indicadores.add(new Indicador("Taxa de abertura", resumo.getTaxaAberturaFormatada()));
        indicadores.add(new Indicador("Cliques", resumo.getCliques()));
        indicadores.add(new Indicador("Cliques vindos do WhatsApp", resumo.getCliquesWhatsapp()));
        indicadores.add(new Indicador("Taxa de cliques", resumo.getTaxaCliquesFormatada()));
        indicadores.add(new Indicador("Horário de maior engajamento", resumo.getHoraPicoFormatada()));
        indicadores.add(new Indicador("Relatório gerado em", Util.dataHora(LocalDateTime.now())));
        return indicadores;
    }
}
