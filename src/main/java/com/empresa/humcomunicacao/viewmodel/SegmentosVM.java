package com.empresa.humcomunicacao.viewmodel;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zul.Filedownload;
import org.zkoss.zul.Messagebox;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Util;

public class SegmentosVM {

    private static final int TAMANHO_PAGINA = 10;
    private static final int MAX_SUGESTOES = 8;

    private final ContatoService service = new ContatoService();

    private List<Segmento> segmentos = new ArrayList<>();
    private Segmento segmento;

    private String textoMembros;
    private List<Contato> membros = new ArrayList<>();
    private int pagina;
    private long total;
    private List<Campanha> campanhas = new ArrayList<>();

    private String textoPessoa;
    private List<Contato> sugestoes = new ArrayList<>();

    private boolean editando;
    private Segmento segmentoEditado;
    private String nome;
    private String criterios;

    @Init
    public void init() {
        segmentos = service.segmentos();
        if (!segmentos.isEmpty()) {
            abrirSegmento(segmentos.get(0));
        }
    }

    private void carregarSegmentos() {
        segmentos = service.segmentos();
        if (segmento != null) {
            Long id = segmento.getId();
            segmento = segmentos.stream().filter(s -> s.getId().equals(id)).findFirst().orElse(null);
        }
    }

    private void abrirSegmento(Segmento s) {
        segmento = s;
        textoMembros = null;
        textoPessoa = null;
        sugestoes = new ArrayList<>();
        pagina = 0;
        carregarDetalhe();
    }

    private void carregarDetalhe() {
        if (segmento == null) {
            membros = new ArrayList<>();
            campanhas = new ArrayList<>();
            total = 0;
            return;
        }
        total = service.contar(textoMembros, segmento.getId(), null);
        int paginas = Math.max(1, (int) Math.ceil(total / (double) TAMANHO_PAGINA));
        pagina = Math.min(pagina, paginas - 1);
        membros = service.buscar(textoMembros, segmento.getId(), null, pagina, TAMANHO_PAGINA);
        campanhas = service.campanhasComSegmento(segmento);
    }

    private void recarregarTudo() {
        carregarSegmentos();
        carregarDetalhe();
        BindUtils.postNotifyChange(this, "*");
    }

    @Command
    @NotifyChange("*")
    public void selecionar(@BindingParam("s") Segmento s) {
        abrirSegmento(s);
    }

    public long quantidade(Segmento s) {
        return service.contatosNoSegmento(s);
    }

    public boolean aberto(Segmento s) {
        return segmento != null && segmento.getId().equals(s.getId());
    }

    @Command
    @NotifyChange({"editando", "segmentoEditado", "nome", "criterios"})
    public void novoSegmento() {
        segmentoEditado = null;
        nome = null;
        criterios = null;
        editando = true;
    }

    @Command
    @NotifyChange({"editando", "segmentoEditado", "nome", "criterios"})
    public void editarSegmento() {
        segmentoEditado = segmento;
        nome = segmento.getNome();
        criterios = segmento.getCriterios();
        editando = true;
    }

    @Command
    @NotifyChange("editando")
    public void fecharEdicao() {
        editando = false;
    }

    @Command
    public void salvarSegmento() {
        try {
            boolean novo = segmentoEditado == null;
            Segmento salvo = service.salvarSegmento(segmentoEditado, nome, criterios);
            editando = false;
            carregarSegmentos();
            abrirSegmento(segmentos.stream().filter(s -> s.getId().equals(salvo.getId())).findFirst().orElse(salvo));
            BindUtils.postNotifyChange(this, "*");
            Util.sucesso(novo ? "Segmento criado. Ele já aparece no público das campanhas." : "Segmento atualizado.");
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    public void excluirSegmento() {
        Segmento s = segmento;
        long qtd = service.contatosNoSegmento(s);
        long pendentes = campanhas.stream().filter(c -> c.getStatus().isEditavel()).count();
        String pergunta = "Excluir o segmento \"" + s.getNome() + "\"?";
        if (qtd > 0) {
            pergunta += "\n" + qtd + " contato(s) continuam cadastrados, só deixam de pertencer a ele.";
        }
        if (pendentes > 0) {
            pergunta += "\nAtenção: ele está no público de " + pendentes + " campanha(s) em rascunho ou agendada(s), "
                    + "que deixarão de enviar para este segmento.";
        }
        Messagebox.show(pergunta, "Confirmar exclusão", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
            if (Messagebox.ON_YES.equals(evento.getName())) {
                service.removerSegmento(s);
                carregarSegmentos();
                abrirSegmento(segmentos.isEmpty() ? null : segmentos.get(0));
                BindUtils.postNotifyChange(this, "*");
                Util.sucesso("Segmento excluído.");
            }
        });
    }

    @Command
    @NotifyChange({"membros", "total", "pagina"})
    public void pesquisarMembros(@BindingParam("valor") String valor) {
        textoMembros = valor;
        pagina = 0;
        carregarDetalhe();
    }

    @Command
    @NotifyChange({"membros", "pagina"})
    public void irParaPagina(@BindingParam("pagina") int pagina) {
        this.pagina = pagina;
        carregarDetalhe();
    }

    @Command
    public void removerMembro(@BindingParam("c") Contato c) {
        service.removerSegmento(c.getCPF(), segmento);
        recarregarTudo();
        Util.sucesso(c.getNome() + " saiu de \"" + segmento.getNome() + "\".");
    }

    @Command
    public void exportar() {
        String arquivo = "segmento-" + slug(segmento.getNome()) + ".csv";
        Filedownload.save(service.membrosCsv(segmento), "text/csv", arquivo);
    }

    @Command
    @NotifyChange("sugestoes")
    public void buscarPessoa(@BindingParam("valor") String valor) {
        textoPessoa = valor;
        if (Util.vazio(valor) || valor.trim().length() < 2) {
            sugestoes = new ArrayList<>();
            return;
        }
        sugestoes = service.buscar(valor, null, null, 0, MAX_SUGESTOES + 10).stream()
                .filter(c -> !c.getSegmentos().contains(segmento))
                .limit(MAX_SUGESTOES)
                .collect(Collectors.toList());
    }

    @Command
    public void adicionarPessoa(@BindingParam("c") Contato c) {
        try {
            service.adicionarSegmento(c.getCPF(), segmento);
            textoPessoa = null;
            sugestoes = new ArrayList<>();
            recarregarTudo();
            Util.sucesso(c.getNome() + " entrou em \"" + segmento.getNome() + "\".");
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    public void novoContato() {
        Executions.sendRedirect("/zul/contatos.zul");
    }

    @Command
    public void abrirCampanha(@BindingParam("c") Campanha c) {
        Executions.sendRedirect(c.getStatus().isEditavel() ? "/zul/campanha.zul?id=" + c.getId() : "/zul/relatorios.zul?campanha=" + c.getId());
    }

    public String dataCampanha(Campanha c) {
        if (c.getDataEnvio() != null) {
            return "Enviada " + Util.dataHora(c.getDataEnvio());
        }
        if (c.getDataAgendamento() != null) {
            return "Agendada " + Util.dataHora(c.getDataAgendamento());
        }
        return "Criada " + Util.dataHora(c.getDataCriacao());
    }

    public String cpfFormatado(Contato c) {
        return Util.formatarCpf(c.getCPF());
    }

    public String contatoResumo(Contato c) {
        String meio = !c.getEmails().isEmpty() ? c.getEmails().get(0) : (Util.vazio(c.getTelefone()) ? "" : c.getTelefone());
        return meio.isEmpty() ? c.getNome() : c.getNome() + " · " + meio;
    }

    private static String slug(String texto) {
        String s = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isEmpty() ? "membros" : s;
    }

    public List<Segmento> getSegmentos() { return segmentos; }
    public Segmento getSegmento() { return segmento; }
    public List<Contato> getMembros() { return membros; }
    public int getPagina() { return pagina; }
    public long getTotal() { return total; }
    public int getTamanhoPagina() { return TAMANHO_PAGINA; }
    public List<Campanha> getCampanhas() { return campanhas; }
    public String getTextoPessoa() { return textoPessoa; }
    public List<Contato> getSugestoes() { return sugestoes; }
    public boolean isEditando() { return editando; }
    public Segmento getSegmentoEditado() { return segmentoEditado; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getCriterios() { return criterios; }
    public void setCriterios(String criterios) { this.criterios = criterios; }
}
