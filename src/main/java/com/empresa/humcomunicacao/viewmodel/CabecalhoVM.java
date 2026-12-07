package com.empresa.humcomunicacao.viewmodel;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.GlobalCommand;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zul.Messagebox;
import org.zkoss.zk.ui.event.Event;

import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.model.Notificacao;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Sessao;
import com.empresa.humcomunicacao.util.Util;

import jakarta.servlet.http.HttpSession;

public class CabecalhoVM {

    private final ContaService service = new ContaService();

    private List<Notificacao> notificacoes = new ArrayList<>();
    private long naoLidas;
    private String ultimoAcesso = "-";

    private String modo;
    private String valor;
    private String senhaAtual;
    private String novaSenha;
    private String confirmacao;

    private boolean gerindoContas;
    private List<Conta> contas = new ArrayList<>();
    private String nomeNova;
    private String emailNova;
    private String senhaNova;

    @Init
    public void init() {
        carregarNotificacoes();
        try {
            Conta conta = service.buscar(Sessao.idUsuario());
            ultimoAcesso = conta == null ? "-" : Util.dataHora(conta.getDataUltimoAcesso());
        } catch (RuntimeException e) {
            ultimoAcesso = "-";
        }
    }

    private void carregarNotificacoes() {
        try {
            notificacoes = ContaService.notificacoes();
            naoLidas = ContaService.notificacoesNaoLidas();
        } catch (RuntimeException e) {
            notificacoes = new ArrayList<>();
            naoLidas = 0;
        }
    }

    @Command
    @NotifyChange({"notificacoes", "naoLidas"})
    public void atualizarNotificacoes() {
        carregarNotificacoes();
    }

    @GlobalCommand
    @NotifyChange({"notificacoes", "naoLidas"})
    public void novaNotificacao() {
        carregarNotificacoes();
    }

    @Command
    @NotifyChange({"notificacoes", "naoLidas"})
    public void abrirNotificacoes() {
        carregarNotificacoes();
        if (naoLidas > 0) {
            ContaService.marcarNotificacoesLidas();
            naoLidas = 0;
        }
    }

    public String quando(Notificacao n) {
        long minutos = Duration.between(n.getData(), LocalDateTime.now()).toMinutes();
        if (minutos < 1) {
            return "agora";
        }
        if (minutos < 60) {
            return "há " + minutos + " min";
        }
        return minutos < 24 * 60 ? "há " + (minutos / 60) + " h" : Util.dataHora(n.getData());
    }

    public String getNome() {
        return Sessao.usuario() == null ? "Usuário" : Sessao.usuario().getNome();
    }

    public String getPrimeiroNome() {
        return getNome().trim().split(" ")[0];
    }

    public String getEmail() {
        return Sessao.usuario() == null ? "" : Sessao.usuario().getEmail();
    }

    public String getDuracaoSessao() {
        Object sessao = Sessions.getCurrent() == null ? null : Sessions.getCurrent().getNativeSession();
        if (!(sessao instanceof HttpSession)) {
            return "-";
        }
        Duration d = Duration.ofMillis(System.currentTimeMillis() - ((HttpSession) sessao).getCreationTime());
        return d.toHours() > 0 ? d.toHours() + "h " + d.toMinutesPart() + "m" : d.toMinutesPart() + "m " + d.toSecondsPart() + "s";
    }

    @Command
    @NotifyChange("duracaoSessao")
    public void abrirPainel() {
    }

    @Command
    public void sair() {
        Sessao.sair();
    }

    @Command
    @NotifyChange({"modo", "valor", "senhaAtual", "novaSenha", "confirmacao", "editando", "tituloEdicao"})
    public void editarContaNome() {
        this.modo = "nome";
        valor = "email".equals(modo) ? getEmail() : getNome();
        senhaAtual = null;
        novaSenha = null;
        confirmacao = null;
    }

    @Command
    @NotifyChange({"modo", "valor", "senhaAtual", "novaSenha", "confirmacao", "editando", "tituloEdicao"})
    public void editarContaEmail() {
        this.modo = "email";
        valor = "email".equals(modo) ? getEmail() : getNome();
        senhaAtual = null;
        novaSenha = null;
        confirmacao = null;
    }

    @Command
    @NotifyChange({"modo", "valor", "senhaAtual", "novaSenha", "confirmacao", "editando", "tituloEdicao"})
    public void editarContaSenha() {
        this.modo = "senha";
        valor = "email".equals(modo) ? getEmail() : getNome();
        senhaAtual = null;
        novaSenha = null;
        confirmacao = null;
    }

    @Command
    @NotifyChange({"modo", "editando"})
    public void fecharEdicao(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        modo = null;
    }

    @Command
    @NotifyChange({"modo", "nome", "primeiroNome", "email"})
    public void confirmarEdicao() {
        try {
            if ("senha".equals(modo)) {
                service.alterarSenha(Sessao.idUsuario(), senhaAtual, novaSenha, confirmacao);
                Util.sucesso("Senha alterada.");
            } else if ("email".equals(modo)) {
                Sessao.entrar(service.alterarEmail(Sessao.idUsuario(), valor));
                Util.sucesso("E-mail vinculado alterado.");
            } else {
                Sessao.entrar(service.alterarNome(Sessao.idUsuario(), valor));
                Util.sucesso("Nome de usuário alterado.");
            }
            modo = null;
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    public String getTituloEdicao() {
        return "senha".equals(modo) ? "Alterar a senha" : "email".equals(modo) ? "Alterar e-mail vinculado" : "Alterar nome de usuário";
    }

    @Command
    @NotifyChange({"gerindoContas", "contas"})
    public void abrirContas() {
        contas = service.listar();
        gerindoContas = true;
    }

    @Command
    @NotifyChange("gerindoContas")
    public void fecharContas(@BindingParam("evento") Event evento) {
        evento.stopPropagation();
        gerindoContas = false;
    }

    @Command
    @NotifyChange({"contas", "nomeNova", "emailNova", "senhaNova"})
    public void criarConta() {
        try {
            service.criar(nomeNova, emailNova, senhaNova);
            contas = service.listar();
            nomeNova = null;
            emailNova = null;
            senhaNova = null;
            Util.sucesso("Conta criada.");
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    public void excluirConta(@BindingParam("c") Conta conta) {
        Messagebox.show("Excluir a conta de " + conta.getNome() + "?", "Confirmar", Messagebox.YES | Messagebox.NO,
                Messagebox.QUESTION, evento -> {
                    if (Messagebox.ON_YES.equals(evento.getName())) {
                        try {
                            service.remover(conta.getId(), Sessao.idUsuario());
                            contas = service.listar();
                            BindUtils.postNotifyChange(null, null, this, "contas");
                        } catch (RegraNegocioException e) {
                            Util.erro(e.getMessage());
                        }
                    }
                });
    }

    public boolean isPropria(Conta c) {
        return c.getId().equals(Sessao.idUsuario());
    }

    public String acesso(Conta c) {
        return Util.dataHora(c.getDataUltimoAcesso());
    }

    public List<Notificacao> getNotificacoes() { return notificacoes; }
    public long getNaoLidas() { return naoLidas; }
    public String getUltimoAcesso() { return ultimoAcesso; }
    public String getModo() { return modo; }
    public boolean isEditando() { return modo != null; }
    public boolean isModoSenha() { return "senha".equals(modo); }
    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }
    public String getSenhaAtual() { return senhaAtual; }
    public void setSenhaAtual(String senhaAtual) { this.senhaAtual = senhaAtual; }
    public String getNovaSenha() { return novaSenha; }
    public void setNovaSenha(String novaSenha) { this.novaSenha = novaSenha; }
    public String getConfirmacao() { return confirmacao; }
    public void setConfirmacao(String confirmacao) { this.confirmacao = confirmacao; }
    public boolean isGerindoContas() { return gerindoContas; }
    public List<Conta> getContas() { return contas; }
    public String getNomeNova() { return nomeNova; }
    public void setNomeNova(String nomeNova) { this.nomeNova = nomeNova; }
    public String getEmailNova() { return emailNova; }
    public void setEmailNova(String emailNova) { this.emailNova = emailNova; }
    public String getSenhaNova() { return senhaNova; }
    public void setSenhaNova(String senhaNova) { this.senhaNova = senhaNova; }
}
