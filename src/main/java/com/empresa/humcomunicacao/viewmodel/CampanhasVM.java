package com.empresa.humcomunicacao.viewmodel;

import java.util.ArrayList;
import java.util.List;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zul.Messagebox;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Sessao;
import com.empresa.humcomunicacao.util.Util;

public class CampanhasVM {

    private final CampanhaService service = new CampanhaService();

    private String texto;
    private final List<String> situacoes = new ArrayList<>();
    private String situacao = "Todas as situações";
    private List<Campanha> campanhas = new ArrayList<>();

    @Init
    public void init() {
        situacoes.add(situacao);
        for (Campanha.Status s : Campanha.Status.values()) {
            situacoes.add(s.getDescricao());
        }
        carregar();
    }

    private void carregar() {
        Campanha.Status status = null;
        for (Campanha.Status s : Campanha.Status.values()) {
            if (s.getDescricao().equals(situacao)) {
                status = s;
            }
        }
        campanhas = service.listar(texto, status);
    }

    @Command
    @NotifyChange("campanhas")
    public void atualizar() {
        carregar();
    }

    @Command
    @NotifyChange("campanhas")
    public void pesquisar(@BindingParam("valor") String valor) {
        texto = valor;
        carregar();
    }

    @Command
    public void nova() {
        Executions.sendRedirect("/zul/campanha.zul");
    }

    @Command
    public void abrir(@BindingParam("c") Campanha c) {
        Executions.sendRedirect(c.getStatus().isEditavel() ? "/zul/campanha.zul?id=" + c.getId() : "/zul/relatorios.zul?campanha=" + c.getId());
    }

    @Command
    public void clonar(@BindingParam("c") Campanha c) {
        Executions.sendRedirect("/zul/campanha.zul?id=" + service.clonar(c.getId(), Sessao.emailUsuario()).getId());
    }

    @Command
    public void excluir(@BindingParam("c") Campanha c) {
        Messagebox.show("Excluir a campanha \"" + c.getTitulo() + "\"?", "Confirmar exclusão", Messagebox.YES | Messagebox.NO,
                Messagebox.QUESTION, evento -> {
                    if (Messagebox.ON_YES.equals(evento.getName())) {
                        try {
                            service.excluir(c.getId());
                            carregar();
                            BindUtils.postNotifyChange(null, null, this, "campanhas");
                        } catch (RegraNegocioException e) {
                            Util.erro(e.getMessage());
                        }
                    }
                });
    }

    public String data(Campanha c) {
        if (c.getDataEnvio() != null) {
            return "Enviada " + Util.dataHora(c.getDataEnvio());
        }
        if (c.getDataAgendamento() != null) {
            return "Agendada " + Util.dataHora(c.getDataAgendamento());
        }
        return "Criada " + Util.dataHora(c.getDataCriacao());
    }

    public String classe(Campanha c) {
        switch (c.getStatus()) {
            case ENVIADA: return "situacao recebendo";
            case ENVIADA_COM_FALHAS: return "situacao alerta";
            case FALHOU: return "situacao falha";
            case AGENDADA: case ENVIANDO: return "situacao andamento";
            default: return "situacao descadastrado";
        }
    }

    public List<String> getSituacoes() { return situacoes; }
    public String getSituacao() { return situacao; }
    public void setSituacao(String situacao) { this.situacao = situacao; }
    public List<Campanha> getCampanhas() { return campanhas; }
}
