package com.empresa.humcomunicacao.viewmodel;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zul.Filedownload;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.Metricas;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.service.SincronizacaoEventos;
import com.empresa.humcomunicacao.service.relatorio.DadosRelatorio;
import com.empresa.humcomunicacao.service.relatorio.ExportadorRelatorio;
import com.empresa.humcomunicacao.service.relatorio.RelatorioExcel;
import com.empresa.humcomunicacao.service.relatorio.RelatorioPdf;
import com.empresa.humcomunicacao.util.Sessao;
import com.empresa.humcomunicacao.util.Util;

public class RelatoriosVM {

    private static final Locale BR = new Locale("pt", "BR");

    public static class Opcao {
        private final Long id;
        private final String rotulo;

        Opcao(Long id, String rotulo) {
            this.id = id;
            this.rotulo = rotulo;
        }

        public Long getId() { return id; }
        public String getRotulo() { return rotulo; }
    }

    public static class Kpi {
        private final String rotulo;
        private final String valor;
        private final String variacao;

        Kpi(String rotulo, String valor, String variacao) {
            this.rotulo = rotulo;
            this.valor = valor;
            this.variacao = variacao;
        }

        public String getRotulo() { return rotulo; }
        public String getValor() { return valor; }
        public String getVariacao() { return variacao; }
    }

    private final Metricas metricas = new Metricas();
    private final CampanhaService campanhas = new CampanhaService();

    private String periodo = "semestre";
    private List<Opcao> opcoes = new ArrayList<>();
    private Opcao opcao;
    private Campanha campanha;
    private ResumoMetricas resumo = new ResumoMetricas();
    private List<Kpi> kpis = new ArrayList<>();
    private List<Envio> envios = new ArrayList<>();
    private String erro;

    @Init
    public void init() {
        String id = Executions.getCurrent().getParameter("campanha");
        carregar(id != null && id.matches("\\d+") ? Long.valueOf(id) : null, true);
    }

    private int dias() {
        return "mes".equals(periodo) ? 30 : "ano".equals(periodo) ? 365 : 182;
    }

    private boolean carregar(Long idCampanha, boolean mesmoForaDoPeriodo) {
        boolean saiuDoPeriodo = false;
        try {
            LocalDateTime fim = LocalDateTime.now();
            LocalDateTime inicio = LocalDate.now().minusDays(dias() - 1L).atStartOfDay();
            List<Campanha> doPeriodo = metricas.campanhasDoPeriodo(inicio, fim);
            campanha = idCampanha == null ? null : campanhas.buscar(idCampanha);
            if (campanha != null && !mesmoForaDoPeriodo && campanha.getDataEnvio() != null
                    && doPeriodo.stream().noneMatch(c -> c.getId().equals(campanha.getId()))) {
                campanha = null;
                saiuDoPeriodo = true;
            }

            opcoes = new ArrayList<>();
            opcoes.add(new Opcao(null, "Todas as campanhas do período (" + doPeriodo.size() + ")"));
            doPeriodo.forEach(c -> opcoes.add(new Opcao(c.getId(), c.getTitulo())));
            if (campanha != null && doPeriodo.stream().noneMatch(c -> c.getId().equals(campanha.getId()))) {
                opcoes.add(new Opcao(campanha.getId(), campanha.getTitulo()));
            }
            opcao = opcoes.stream().filter(o -> Objects.equals(o.getId(), campanha == null ? null : campanha.getId())).findFirst().orElse(opcoes.get(0));

            ResumoMetricas anterior;
            String referencia;
            if (campanha != null) {
                resumo = metricas.resumoDaCampanha(campanha.getId());
                envios = new ArrayList<>(campanhas.envios(campanha.getId()));
                envios.sort(Comparator.comparing((Envio e) -> e.getStatus() != Envio.Status.FALHOU));
                Campanha antes = null;
                for (Campanha c : metricas.ultimasEnviadas(50)) {
                    if (campanha.getDataEnvio() != null && c.getDataEnvio().isBefore(campanha.getDataEnvio())) {
                        antes = c;
                    }
                }
                anterior = antes == null ? null : metricas.resumoDaCampanha(antes.getId());
                referencia = "vs campanha anterior";
            } else {
                resumo = metricas.resumoDoPeriodo(inicio, fim);
                envios = new ArrayList<>();
                anterior = metricas.resumoDoPeriodo(inicio.minusDays(dias()), inicio.minusSeconds(1));
                referencia = "vs período anterior";
            }
            montarKpis(anterior, referencia);
            erro = null;
        } catch (RuntimeException e) {
            erro = "Não foi possível carregar os relatórios: o banco de dados parece indisponível.";
        }
        return saiuDoPeriodo;
    }

    private void montarKpis(ResumoMetricas a, String ref) {
        long entregues = resumo.getEntregues() + resumo.getEnviadosWhatsapp();
        kpis = new ArrayList<>();
        kpis.add(new Kpi("Mensagens entregues", String.format(BR, "%,d", entregues),
                a == null ? "sem referência anterior" : variacao(entregues, a.getEntregues() + a.getEnviadosWhatsapp(), ref)));
        kpis.add(new Kpi("Taxa de leitura", String.format(BR, "%.1f%%", resumo.getTaxaAbertura()),
                a == null ? "sem referência anterior" : pontos(resumo.getTaxaAbertura(), a.getTaxaAbertura(), ref)));
        kpis.add(new Kpi("Cliques em links", String.format(BR, "%,d", resumo.getCliques()),
                a == null ? "sem referência anterior" : variacao(resumo.getCliques(), a.getCliques(), ref)));
        kpis.add(new Kpi("Taxa de cliques", String.format(BR, "%.1f%%", resumo.getTaxaCliques()),
                a == null ? "sem referência anterior" : pontos(resumo.getTaxaCliques(), a.getTaxaCliques(), ref)));
    }

    static String variacao(long atual, long anterior, String ref) {
        if (anterior == 0) {
            return atual == 0 ? "= " + ref : "↑ novo " + ref;
        }
        double v = 100.0 * (atual - anterior) / anterior;
        return seta(v) + String.format(BR, "%+.1f%% ", v) + ref;
    }

    static String pontos(double atual, double anterior, String ref) {
        double v = atual - anterior;
        return seta(v) + String.format(BR, "%+.1f p.p. ", v) + ref;
    }

    private static String seta(double v) {
        return v > 0.05 ? "↑ " : v < -0.05 ? "↓ " : "= ";
    }

    @Command
    @NotifyChange("*")
    public void periodo(@BindingParam("p") String p) {
        periodo = p;
        if (carregar(campanha == null ? null : campanha.getId(), false)) {
            Util.atencao("A campanha escolhida foi enviada fora deste período. Mostrando todas as campanhas do período.");
        }
    }

    @Command
    @NotifyChange("*")
    public void escolherCampanha() {
        carregar(opcao.getId(), true);
    }

    @Command
    @NotifyChange("*")
    public void atualizar() {
        carregar(campanha == null ? null : campanha.getId(), true);
    }

    @Command
    @NotifyChange("*")
    public void buscarMetricas() {
        SincronizacaoEventos sincronizacao = new SincronizacaoEventos();
        if (!sincronizacao.isDisponivel()) {
            Util.atencao("O Brevo não está configurado: não há métricas de e-mail para buscar.");
            return;
        }
        try {
            int novos = campanha == null ? sincronizacao.sincronizar() : sincronizacao.sincronizar(List.of(campanha));
            carregar(campanha == null ? null : campanha.getId(), true);
            Util.sucesso(novos + " atualização(ões) recebida(s) do Brevo (eventos e e-mails não entregues).");
        } catch (Exception e) {
            Util.erro("Não foi possível buscar as métricas no Brevo: " + e.getMessage());
        }
    }

    @Command
    public void exportarPdf() {
        exportar(new RelatorioPdf());
    }

    @Command
    public void exportarExcel() {
        exportar(new RelatorioExcel());
    }

    private void exportar(ExportadorRelatorio exportador) {
        DadosRelatorio dados = new DadosRelatorio(campanha, resumo);
        Filedownload.save(exportador.gerar(dados), exportador.getTipoConteudo(), exportador.nomeArquivo(dados));
    }

    @Command
    public void clonar() {
        Executions.sendRedirect("/zul/campanha.zul?id=" + campanhas.clonar(campanha.getId(), Sessao.emailUsuario()).getId());
    }

    public String classePeriodo(String p) {
        return periodo.equals(p) ? "ativo" : "";
    }

    public String classeEnvio(Envio e) {
        switch (e.getStatus()) {
            case ENVIADO: return "situacao recebendo";
            case FALHOU: return "situacao falha";
            default: return "situacao descadastrado";
        }
    }

    public String getDetalheCampanha() {
        if (campanha == null) {
            return "";
        }
        return campanha.getStatus().getDescricao() + " · " + campanha.getDescricaoCanais() + " · " + campanha.getDescricaoPublico()
                + " · " + (campanha.getDataEnvio() == null ? "ainda não enviada" : "enviada em " + Util.dataHora(campanha.getDataEnvio()));
    }

    public int getIntervalo() {
        return campanha != null && campanha.isEmAndamento() ? 4000 : 60000;
    }

    public List<Opcao> getOpcoes() { return opcoes; }
    public Opcao getOpcao() { return opcao; }
    public void setOpcao(Opcao opcao) { this.opcao = opcao; }
    public Campanha getCampanha() { return campanha; }
    public boolean isCampanhaEscolhida() { return campanha != null; }
    public ResumoMetricas getResumo() { return resumo; }
    public List<Kpi> getKpis() { return kpis; }
    public List<Envio> getEnvios() { return envios; }

    public String getResumoEnvios() {
        long falhas = envios.stream().filter(e -> e.getStatus() == Envio.Status.FALHOU).count();
        return falhas == 0 ? "" : falhas + " de " + envios.size() + " mensagem(ns) não chegaram ao destinatário.";
    }
    public String getErro() { return erro; }
}
