package com.empresa.humcomunicacao.viewmodel;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.EnvioTeste;
import com.empresa.humcomunicacao.service.Metricas;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.service.SincronizacaoEventos;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public class InicioVM {

    public static class Coluna {
        private final Long id;
        private final String titulo;
        private final long aberturas;
        private final long cliques;
        private final int alturaAberturas;
        private final int alturaCliques;

        Coluna(Long id, String titulo, long aberturas, long cliques, long eixo) {
            this.id = id;
            this.titulo = titulo;
            this.aberturas = aberturas;
            this.cliques = cliques;
            this.alturaAberturas = (int) Math.round(100.0 * aberturas / eixo);
            this.alturaCliques = (int) Math.round(100.0 * cliques / eixo);
        }

        public Long getId() { return id; }
        public String getTitulo() { return titulo; }
        public String getDica() { return titulo + ": " + aberturas + " abertura(s), " + cliques + " clique(s)"; }
        public String getEstiloAberturas() { return "height:" + alturaAberturas + "%"; }
        public String getEstiloCliques() { return "height:" + alturaCliques + "%"; }
    }

    private final Metricas metricas = new Metricas();
    private final ContatoService contatos = new ContatoService();

    private String periodo = "30";
    private long inscritos;
    private long descadastrados;
    private ResumoMetricas resumo = new ResumoMetricas();
    private List<Coluna> colunas = new ArrayList<>();
    private long eixo = 4;
    private Campanha ultima;
    private ResumoMetricas resumoUltima = new ResumoMetricas();
    private long emailsHoje;
    private long whatsappsHoje;
    private String atualizadoEm;
    private String erro;

    private String canalTeste;
    private String destinoTeste;

    @Init
    public void init() {
        carregar();
    }

    private void carregar() {
        try {
            LocalDateTime inicio = LocalDate.now().minusDays(Integer.parseInt(periodo) - 1L).atStartOfDay();
            LocalDateTime fim = LocalDateTime.now();
            inscritos = contatos.contar(null, null, false);
            descadastrados = contatos.contar(null, null, true);
            resumo = metricas.resumoDoPeriodo(inicio, fim);

            List<Campanha> campanhas = new ArrayList<>(metricas.campanhasDoPeriodo(inicio, fim));
            campanhas = campanhas.subList(0, Math.min(6, campanhas.size()));
            Collections.reverse(campanhas);
            List<ResumoMetricas> resumos = new ArrayList<>();
            long maior = 0;
            for (Campanha c : campanhas) {
                ResumoMetricas r = metricas.resumoDaCampanha(c.getId());
                resumos.add(r);
                maior = Math.max(maior, Math.max(r.getAberturasUnicas(), r.getCliques()));
            }
            eixo = Math.max(4, ResumoMetricas.eixoRedondo(maior));
            eixo += (4 - eixo % 4) % 4;
            colunas = new ArrayList<>();
            for (int i = 0; i < campanhas.size(); i++) {
                colunas.add(new Coluna(campanhas.get(i).getId(), campanhas.get(i).getTitulo(),
                        resumos.get(i).getAberturasUnicas(), resumos.get(i).getCliques(), eixo));
            }

            List<Campanha> ultimas = metricas.ultimasEnviadas(1);
            ultima = ultimas.isEmpty() ? null : ultimas.get(0);
            resumoUltima = ultima == null ? new ResumoMetricas() : metricas.resumoDaCampanha(ultima.getId());

            emailsHoje = metricas.enviadasDesde(Envio.Canal.EMAIL, LocalDate.now().atStartOfDay());
            whatsappsHoje = metricas.enviadasDesde(Envio.Canal.WHATSAPP, LocalDate.now().atStartOfDay());
            atualizadoEm = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            erro = null;
        } catch (RuntimeException e) {
            erro = "Não foi possível carregar os indicadores: o banco de dados parece indisponível.";
        }
    }

    @Command
    @NotifyChange("*")
    public void atualizar() {
        carregar();
    }

    @Command
    @NotifyChange("*")
    public void periodo(@BindingParam("p") String p) {
        periodo = p;
        carregar();
    }

    @Command
    @NotifyChange("*")
    public void buscarMetricas() {
        try {
            int novos = new SincronizacaoEventos().sincronizar();
            carregar();
            Util.sucesso(novos + " evento(s) novo(s) recebido(s) do Brevo.");
        } catch (Exception e) {
            Util.erro("Não foi possível buscar as métricas no Brevo: " + e.getMessage());
        }
    }

    @Command
    public void abrirCampanha(@BindingParam("id") Long id) {
        if (id != null) {
            Executions.sendRedirect("/zul/relatorios.zul?campanha=" + id);
        }
    }

    @Command
    public void ir(@BindingParam("pagina") String pagina) {
        Executions.sendRedirect(pagina);
    }

    @Command
    @NotifyChange({"canalTeste", "destinoTeste", "testando", "tituloTeste", "dicaTeste"})
    public void abrirTesteEmail() {
        this.canalTeste = "EMAIL";
        destinoTeste = null;
    }

    @Command
    @NotifyChange({"canalTeste", "destinoTeste", "testando", "tituloTeste", "dicaTeste"})
    public void abrirTesteWhatsapp() {
        this.canalTeste = "WHATSAPP";
        destinoTeste = null;
    }

    @Command
    @NotifyChange({"canalTeste", "destinoTeste", "testando", "tituloTeste", "dicaTeste"})
    public void fecharTeste(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        canalTeste = null;
    }


    @Command
    public void enviarTeste() {
        try {
            CanalEnvio.Resultado r = EnvioTeste.doCanal(Envio.Canal.valueOf(canalTeste), destinoTeste);
            if (!r.isSucesso()) {
                Util.erro("O provedor recusou a mensagem: " + r.getErro());
                return;
            }
            Util.sucesso(r.isSimulado() ? "Envio simulado registrado (provedor não configurado)." : "Mensagem de teste enviada.");
            canalTeste = null;
            BindUtils.postNotifyChange(null, null, this, "testando");
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    public String classePeriodo(String p) {
        return periodo.equals(p) ? "ativo" : "";
    }

    public String getEngajamento() {
        return "Total de acessos: " + resumo.getTotalAcessos() + " · Horário de pico: " + resumo.getHoraPicoFormatada();
    }

    public String getRotuloPeriodo() {
        return "7".equals(periodo) ? "nos últimos 7 dias" : "30".equals(periodo) ? "nos últimos 30 dias" : "nos últimos 12 meses";
    }

    public String getPercentualDescadastro() {
        long base = inscritos + descadastrados;
        return base == 0 ? "0% da base" : String.format("%.1f%% da base", 100.0 * descadastrados / base);
    }

    public String getUltimaTitulo() { return ultima == null ? "Nenhum envio ainda" : ultima.getTitulo(); }
    public String getUltimaData() { return ultima == null ? "-" : Util.dataHora(ultima.getDataEnvio()); }
    public String getUltimaSituacao() { return ultima == null ? "" : ultima.getStatus().getDescricao(); }
    public String getUltimaReceptores() { return resumoUltima.getContatosAlcancados() + " receptores"; }
    public String getUltimaImpacto() { return String.format("%.0f%% de cliques", resumoUltima.getTaxaCliques()); }
    public Long getUltimaId() { return ultima == null ? null : ultima.getId(); }

    public String getStatusEmail() {
        CanalEnvio canal = Config.canalEmail();
        return canal.isReal() ? "Conectado ao Brevo (" + Config.brevo().getRemetente() + ")" : "Simulado: falta configurar a chave do Brevo";
    }

    public String getStatusWhatsapp() {
        return Config.canalWhatsapp().isReal() ? "Conectado à InChats (ZapSac)" : "Simulado: falta o token da InChats";
    }

    public boolean isEmailReal() { return Config.canalEmail().isReal(); }
    public boolean isWhatsappReal() { return Config.canalWhatsapp().isReal(); }

    public String getCota() {
        int cota = Config.lerInteiro("HUM_COTA_DIARIA_EMAIL", 300);
        return emailsHoje + " de " + cota + " e-mails hoje (" + Math.min(100, Math.round(100.0 * emailsHoje / Math.max(1, cota)))
                + "%) · " + whatsappsHoje + " WhatsApp(s)";
    }

    public long getInscritos() { return inscritos; }
    public long getDescadastrados() { return descadastrados; }
    public ResumoMetricas getResumo() { return resumo; }
    public List<Coluna> getColunas() { return colunas; }
    public long getEixo() { return eixo; }
    public long getEixoMeio() { return eixo / 2; }
    public String getAtualizadoEm() { return atualizadoEm; }
    public String getErro() { return erro; }
    public boolean isTestando() { return canalTeste != null; }
    public String getTituloTeste() { return "EMAIL".equals(canalTeste) ? "Testar envio por e-mail" : "Testar envio por WhatsApp"; }
    public String getDicaTeste() { return "EMAIL".equals(canalTeste) ? "e-mail de destino" : "celular com DDD"; }
    public String getDestinoTeste() { return destinoTeste; }
    public void setDestinoTeste(String destinoTeste) { this.destinoTeste = destinoTeste; }
}
