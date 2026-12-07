package com.empresa.humcomunicacao.viewmodel;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.util.media.Media;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zk.ui.event.UploadEvent;
import org.zkoss.zul.Filedownload;
import org.zkoss.zul.Messagebox;
import org.zkoss.zk.ui.event.Event;

import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.importacao.ResultadoImportacao;
import com.empresa.humcomunicacao.util.Util;

public class ContatosVM {

    public static final String ENVIO_RAPIDO = "hum.envioRapido";
    private static final int TAMANHO_PAGINA = 12;

    public static class Opcao {
        private final Object valor;
        private final String rotulo;

        Opcao(Object valor, String rotulo) {
            this.valor = valor;
            this.rotulo = rotulo;
        }

        public Object getValor() { return valor; }
        public String getRotulo() { return rotulo; }
    }

    public static class ItemEmail {
        private final String email;
        private final boolean ativo;

        ItemEmail(String email, boolean ativo) {
            this.email = email;
            this.ativo = ativo;
        }

        public String getEmail() { return email; }
        public boolean isAtivo() { return ativo; }
    }

    private final ContatoService service = new ContatoService();

    private String texto;
    private List<Opcao> filtrosSegmento = new ArrayList<>();
    private Opcao filtroSegmento;
    private final List<Opcao> filtrosSituacao = List.of(new Opcao(null, "Todas as situações"),
            new Opcao(false, "Recebendo mensagens"), new Opcao(true, "Descadastrados"));
    private Opcao filtroSituacao = filtrosSituacao.get(0);
    private List<Contato> contatos = new ArrayList<>();
    private int pagina;
    private long total;
    private List<Segmento> segmentos = new ArrayList<>();

    private Contato contato;
    private boolean novo;
    private String cpf;
    private String nome;
    private String telefone;
    private String emailNovo;
    private Segmento segmentoNovo;

    private boolean importando;
    private Media arquivo;

    private boolean gerindoSegmentos;
    private Segmento segmentoEditado;
    private String nomeSegmento;

    @Init
    public void init() {
        carregarSegmentos();
        carregar();
        importando = "1".equals(Executions.getCurrent().getParameter("importar"));
    }

    private void carregarSegmentos() {
        segmentos = service.segmentos();
        filtrosSegmento = new ArrayList<>();
        filtrosSegmento.add(new Opcao(null, "Todos os segmentos"));
        for (Segmento s : segmentos) {
            filtrosSegmento.add(new Opcao(s.getId(), s.getNome()));
        }
        Object atual = filtroSegmento == null ? null : filtroSegmento.getValor();
        filtroSegmento = filtrosSegmento.stream().filter(o -> o.getValor() == null ? atual == null : o.getValor().equals(atual))
                .findFirst().orElse(filtrosSegmento.get(0));
    }

    private void carregar() {
        Long idSegmento = (Long) filtroSegmento.getValor();
        Boolean descadastrados = (Boolean) filtroSituacao.getValor();
        total = service.contar(texto, idSegmento, descadastrados);
        int paginas = Math.max(1, (int) Math.ceil(total / (double) TAMANHO_PAGINA));
        pagina = Math.min(pagina, paginas - 1);
        List<String> marcados = contatos.stream().filter(Contato::isSelecionado).map(Contato::getCPF).collect(Collectors.toList());
        contatos = service.buscar(texto, idSegmento, descadastrados, pagina, TAMANHO_PAGINA);
        contatos.forEach(c -> c.setSelecionado(marcados.contains(c.getCPF())));
    }

    @Command
    @NotifyChange({"contatos", "total", "pagina", "existeSelecionado"})
    public void pesquisar(@BindingParam("valor") String valor) {
        texto = valor;
        pagina = 0;
        carregar();
    }

    @Command
    @NotifyChange({"contatos", "total", "pagina", "existeSelecionado"})
    public void filtrar() {
        pagina = 0;
        carregar();
    }

    @Command
    @NotifyChange({"contatos", "pagina", "existeSelecionado"})
    public void irParaPagina(@BindingParam("pagina") int pagina) {
        this.pagina = pagina;
        carregar();
    }

    @Command
    @NotifyChange("existeSelecionado")
    public void selecionar() {
    }

    @Command
    public void remover() {
        List<Contato> selecionados = contatos.stream().filter(Contato::isSelecionado).collect(Collectors.toList());
        Messagebox.show("Excluir definitivamente " + selecionados.size() + " contato(s)?\nPara só parar de enviar mensagens, use o descadastro.",
                "Confirmar exclusão", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
                    if (Messagebox.ON_YES.equals(evento.getName())) {
                        service.remover(selecionados);
                        recarregar();
                        Util.sucesso(selecionados.size() + " contato(s) excluído(s).");
                    }
                });
    }

    @Command
    public void alternarDescadastro(@BindingParam("c") Contato c) {
        String pergunta = c.isDescadastrado()
                ? "Reativar " + c.getNome() + "? A pessoa volta a receber as campanhas."
                : "Descadastrar " + c.getNome() + "? A pessoa deixa de receber as campanhas.";
        Messagebox.show(pergunta, "Confirmar", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
            if (Messagebox.ON_YES.equals(evento.getName())) {
                if (c.isDescadastrado()) {
                    service.reativar(c.getCPF());
                } else {
                    service.descadastrar(c.getCPF());
                }
                if (contato != null) {
                    contato = service.buscarPorCpf(contato.getCPF());
                }
                recarregar();
            }
        });
    }

    @Command
    public void novoEnvio() {
        List<String> cpfs = contatos.stream().filter(c -> c.isSelecionado() && !c.isDescadastrado())
                .map(Contato::getCPF).collect(Collectors.toList());
        if (cpfs.isEmpty()) {
            Executions.sendRedirect("/zul/campanha.zul");
            return;
        }
        Sessions.getCurrent().setAttribute(ENVIO_RAPIDO, new LinkedHashSet<>(cpfs));
        Executions.sendRedirect("/zul/campanha.zul?rapido=1");
    }

    private void recarregar() {
        carregarSegmentos();
        carregar();
        BindUtils.postNotifyChange(null, null, this, "*");
        BindUtils.postGlobalCommand(null, null, "novaNotificacao", null);
    }

    public String resumoEmails(Contato c) {
        List<String> emails = c.getEmails();
        if (emails.isEmpty()) {
            return "Adicionar e-mail";
        }
        return emails.size() == 1 ? emails.get(0) : emails.get(0) + " (+" + (emails.size() - 1) + ")";
    }

    public String resumoSegmentos(Contato c) {
        String nomes = c.getSegmentos().stream().map(Segmento::getNome).collect(Collectors.joining(", "));
        return nomes.isEmpty() ? "Adicionar segmento" : nomes;
    }

    public String cpfFormatado(Contato c) {
        return Util.formatarCpf(c.getCPF());
    }

    @Command
    @NotifyChange({"contato", "novo", "cpf", "nome", "telefone", "emailNovo", "segmentoNovo", "abertoContato"})
    public void novoContato() {
        contato = new Contato();
        novo = true;
        cpf = null;
        nome = null;
        telefone = null;
        emailNovo = null;
        segmentoNovo = null;
    }

    @Command
    @NotifyChange({"contato", "novo", "cpf", "nome", "telefone", "emailNovo", "segmentoNovo", "abertoContato", "emails", "segmentosDisponiveis"})
    public void abrirContato(@BindingParam("c") Contato c) {
        contato = service.buscarPorCpf(c.getCPF());
        novo = false;
        cpf = Util.formatarCpf(contato.getCPF());
        nome = contato.getNome();
        telefone = contato.getTelefone();
        emailNovo = null;
        segmentoNovo = null;
    }

    @Command
    @NotifyChange("abertoContato")
    public void fecharContato(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        contato = null;
    }

    @Command
    @NotifyChange("abertoContato")
    public void salvarContato() {
        try {
            if (novo) {
                service.cadastrar(cpf, nome, telefone, emailNovo, segmentoNovo);
                Util.sucesso("Contato adicionado.");
            } else {
                service.atualizar(contato.getCPF(), nome, telefone);
                Util.sucesso("Contato atualizado.");
            }
            contato = null;
            recarregar();
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    @NotifyChange({"contato", "emails", "emailNovo"})
    public void adicionarEmail() {
        try {
            contato = service.adicionarEmail(contato.getCPF(), emailNovo);
            emailNovo = null;
            recarregar();
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    @NotifyChange({"contato", "emails"})
    public void removerEmail(@BindingParam("e") String email) {
        contato = service.removerEmail(contato.getCPF(), email);
        recarregar();
    }

    @Command
    @NotifyChange({"contato", "emails"})
    public void alternarEmail(@BindingParam("e") String email) {
        contato = service.alternarEmail(contato.getCPF(), email);
        recarregar();
    }

    @Command
    @NotifyChange({"contato", "segmentoNovo", "segmentosDisponiveis"})
    public void adicionarSegmento() {
        try {
            contato = service.adicionarSegmento(contato.getCPF(), segmentoNovo);
            segmentoNovo = null;
            recarregar();
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    @NotifyChange({"contato", "segmentosDisponiveis"})
    public void removerSegmento(@BindingParam("s") Segmento s) {
        contato = service.removerSegmento(contato.getCPF(), s);
        recarregar();
    }

    public List<ItemEmail> getEmails() {
        List<ItemEmail> itens = new ArrayList<>();
        for (int i = 0; contato != null && i < contato.getEmails().size(); i++) {
            itens.add(new ItemEmail(contato.getEmails().get(i), contato.isEmailAtivo(i)));
        }
        return itens;
    }

    public List<Segmento> getSegmentosDisponiveis() {
        if (contato == null) {
            return segmentos;
        }
        return segmentos.stream().filter(s -> !contato.getSegmentos().contains(s)).collect(Collectors.toList());
    }

    @Command
    @NotifyChange({"importando", "nomeArquivo"})
    public void abrirImportacao() {
        importando = true;
        arquivo = null;
    }

    @Command
    @NotifyChange("importando")
    public void fecharImportacao(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        importando = false;
    }

    @Command
    @NotifyChange("nomeArquivo")
    public void receberArquivo(@BindingParam("evento") UploadEvent evento) {
        arquivo = evento.getMedia();
    }

    @Command
    public void importar(@BindingParam("substituir") boolean substituir) {
        if (arquivo == null) {
            Util.erro("Selecione um arquivo antes de continuar.");
            return;
        }
        if (!substituir) {
            executarImportacao(false);
            return;
        }
        Messagebox.show("A lista do arquivo vai SUBSTITUIR todos os contatos atuais.\nQuem se descadastrou continua sem receber. Continuar?",
                "Substituir contatos", Messagebox.YES | Messagebox.NO, Messagebox.EXCLAMATION, evento -> {
                    if (Messagebox.ON_YES.equals(evento.getName())) {
                        executarImportacao(true);
                    }
                });
    }

    private void executarImportacao(boolean substituir) {
        try {
            byte[] conteudo = arquivo.isBinary() ? arquivo.getByteData() : arquivo.getStringData().getBytes(StandardCharsets.UTF_8);
            ResultadoImportacao r = service.importar(conteudo, arquivo.getName(), substituir);
            importando = false;
            recarregar();
            String avisos = r.getAvisos().isEmpty() ? "" : "\n\nAvisos:\n" + String.join("\n", r.getAvisos());
            if (!r.isTemRecusadas()) {
                Messagebox.show(r.getMensagem() + avisos, "Importação concluída", Messagebox.OK, Messagebox.INFORMATION);
                return;
            }
            byte[] recusadas = r.getPlanilhaRecusadas();
            String nome = "linhas-recusadas-" + arquivo.getName().replaceFirst("\\.[^.]*$", "") + ".xlsx";
            Messagebox.show(r.getMensagem() + avisos + "\n\nBaixe a planilha das linhas recusadas para ver o erro de cada uma, "
                    + "corrigir e importar de novo.", "Importação concluída",
                    new Messagebox.Button[]{Messagebox.Button.OK, Messagebox.Button.CANCEL},
                    new String[]{"Baixar linhas recusadas", "Fechar"}, Messagebox.EXCLAMATION, Messagebox.Button.OK, evento -> {
                        if (evento.getButton() == Messagebox.Button.OK) {
                            Filedownload.save(recusadas, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", nome);
                        }
                    });
        } catch (RegraNegocioException e) {
            Messagebox.show(e.getMessage(), "Arquivo não importado", Messagebox.OK, Messagebox.ERROR);
        }
    }

    @Command
    @NotifyChange({"gerindoSegmentos", "segmentoEditado", "nomeSegmento"})
    public void abrirSegmentos() {
        gerindoSegmentos = true;
        segmentoEditado = null;
        nomeSegmento = null;
    }

    @Command
    @NotifyChange("gerindoSegmentos")
    public void fecharSegmentos(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        gerindoSegmentos = false;
    }

    @Command
    @NotifyChange({"segmentoEditado", "nomeSegmento"})
    public void editarSegmento(@BindingParam("s") Segmento s) {
        segmentoEditado = s;
        nomeSegmento = s.getNome();
    }

    @Command
    @NotifyChange({"segmentoEditado", "nomeSegmento"})
    public void salvarSegmento() {
        try {
            service.salvarSegmento(segmentoEditado, nomeSegmento);
            segmentoEditado = null;
            nomeSegmento = null;
            recarregar();
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    public void incluirMarcados(@BindingParam("s") Segmento s) {
        List<Contato> marcados = contatos.stream().filter(Contato::isSelecionado).collect(Collectors.toList());
        if (marcados.isEmpty()) {
            Util.atencao("Marque contatos na lista para incluí-los no segmento.");
            return;
        }
        for (Contato c : marcados) {
            service.adicionarSegmento(c.getCPF(), s);
        }
        recarregar();
        Util.sucesso(marcados.size() + " contato(s) incluído(s) em \"" + s.getNome() + "\".");
    }

    @Command
    public void excluirSegmento(@BindingParam("s") Segmento s) {
        long qtd = service.contatosNoSegmento(s);
        String pergunta = qtd > 0 ? "O segmento \"" + s.getNome() + "\" tem " + qtd + " contato(s). Eles continuam cadastrados, "
                + "só deixam de pertencer a ele. Excluir?" : "Excluir o segmento \"" + s.getNome() + "\"?";
        Messagebox.show(pergunta, "Confirmar exclusão", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
            if (Messagebox.ON_YES.equals(evento.getName())) {
                service.removerSegmento(s);
                if (filtroSegmento.getValor() != null && filtroSegmento.getValor().equals(s.getId())) {
                    filtroSegmento = null;
                }
                recarregar();
            }
        });
    }

    public long quantidade(Segmento s) {
        return service.contatosNoSegmento(s);
    }

    public String getTexto() { return texto; }
    public List<Opcao> getFiltrosSegmento() { return filtrosSegmento; }
    public Opcao getFiltroSegmento() { return filtroSegmento; }
    public void setFiltroSegmento(Opcao o) { this.filtroSegmento = o; }
    public List<Opcao> getFiltrosSituacao() { return filtrosSituacao; }
    public Opcao getFiltroSituacao() { return filtroSituacao; }
    public void setFiltroSituacao(Opcao o) { this.filtroSituacao = o; }
    public List<Contato> getContatos() { return contatos; }
    public int getPagina() { return pagina; }
    public long getTotal() { return total; }
    public int getTamanhoPagina() { return TAMANHO_PAGINA; }
    public boolean isExisteSelecionado() { return contatos.stream().anyMatch(Contato::isSelecionado); }
    public List<Segmento> getSegmentos() { return segmentos; }

    public Contato getContato() { return contato; }
    public boolean isAbertoContato() { return contato != null; }
    public boolean isNovo() { return novo; }
    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getEmailNovo() { return emailNovo; }
    public void setEmailNovo(String emailNovo) { this.emailNovo = emailNovo; }
    public Segmento getSegmentoNovo() { return segmentoNovo; }
    public void setSegmentoNovo(Segmento segmentoNovo) { this.segmentoNovo = segmentoNovo; }

    public boolean isImportando() { return importando; }
    public String getNomeArquivo() { return arquivo == null ? null : arquivo.getName(); }

    public boolean isGerindoSegmentos() { return gerindoSegmentos; }
    public Segmento getSegmentoEditado() { return segmentoEditado; }
    public String getNomeSegmento() { return nomeSegmento; }
    public void setNomeSegmento(String nomeSegmento) { this.nomeSegmento = nomeSegmento; }
}
