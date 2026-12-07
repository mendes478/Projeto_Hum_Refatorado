package com.empresa.humcomunicacao.viewmodel;

import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zul.Messagebox;

import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Sessao;

public class PublicoVM {

    private final ContaService contas = new ContaService();
    private final ContatoService contatos = new ContatoService();

    private String email;
    private String senha;
    private String erro;
    private boolean recuperando;
    private String emailRecuperacao;

    private String token;
    private boolean tokenValido;
    private String novaSenha;
    private String confirmacao;
    private boolean senhaAlterada;

    private String estadoDescadastro = "invalido";

    @Init
    public void init() {
        String pagina = Executions.getCurrent().getDesktop().getRequestPath();
        token = Executions.getCurrent().getParameter("t");
        try {
            if (pagina.endsWith("login.zul")) {
                if (Sessao.usuario() != null) {
                    Executions.sendRedirect("/index.zul");
                }
                contas.garantirContaInicial();
            } else if (pagina.endsWith("redefinirSenha.zul")) {
                tokenValido = contas.tokenRecuperacaoValido(token);
            } else {
                Contato contato = contatos.buscarPorToken(token);
                if (contato != null) {
                    estadoDescadastro = contato.isDescadastrado() ? "jaDescadastrado" : "valido";
                }
            }
        } catch (RuntimeException e) {
            erro = "O banco de dados ainda está iniciando. Aguarde alguns segundos e tente de novo.";
            estadoDescadastro = "erro";
        }
    }

    @Command
    @NotifyChange({"erro", "senha"})
    public void entrar() {
        int tentativas = Sessions.getCurrent().getAttribute("tentativas") instanceof Integer
                ? (Integer) Sessions.getCurrent().getAttribute("tentativas") : 0;
        if (tentativas >= 5) {
            esperar(Math.min(10, tentativas - 3) * 1000L);
        }
        Conta conta;
        try {
            conta = contas.autenticar(email, senha);
        } catch (RuntimeException e) {
            erro = "Não foi possível acessar o banco de dados agora. Tente novamente.";
            return;
        }
        if (conta == null) {
            Sessions.getCurrent().setAttribute("tentativas", tentativas + 1);
            erro = "E-mail ou senha incorretos.";
            senha = null;
            return;
        }
        Sessions.getCurrent().removeAttribute("tentativas");
        Sessao.entrar(conta);
        Executions.sendRedirect("/index.zul");
    }

    private void esperar(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Command
    @NotifyChange({"recuperando", "emailRecuperacao"})
    public void abrirRecuperacao() {
        recuperando = true;
        emailRecuperacao = email;
    }

    @Command
    @NotifyChange("recuperando")
    public void fecharRecuperacao() {
        recuperando = false;
    }

    @Command
    @NotifyChange("recuperando")
    public void enviarRecuperacao() {
        try {
            contas.solicitarRecuperacao(emailRecuperacao);
            recuperando = false;
            Messagebox.show("Mensagem de recuperação de senha enviada com sucesso para o e-mail vinculado.",
                    "Recuperar conta", Messagebox.OK, Messagebox.NONE);
        } catch (RegraNegocioException e) {
            Messagebox.show(e.getMessage(), "Recuperar conta", Messagebox.OK, Messagebox.EXCLAMATION);
        }
    }

    @Command
    @NotifyChange({"senhaAlterada", "erro", "novaSenha", "confirmacao"})
    public void confirmarNovaSenha() {
        try {
            contas.redefinirSenha(token, novaSenha, confirmacao);
            senhaAlterada = true;
            erro = null;
        } catch (RegraNegocioException e) {
            erro = e.getMessage();
            novaSenha = null;
            confirmacao = null;
        }
    }

    @Command
    public void irLogin() {
        Executions.sendRedirect("/login.zul");
    }

    @Command
    @NotifyChange("estadoDescadastro")
    public void confirmarDescadastro() {
        try {
            estadoDescadastro = contatos.descadastrarPorToken(token) ? "concluido" : "invalido";
        } catch (RuntimeException e) {
            estadoDescadastro = "erro";
        }
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getSenha() { return senha; }
    public void setSenha(String senha) { this.senha = senha; }
    public String getErro() { return erro; }
    public boolean isRecuperando() { return recuperando; }
    public String getEmailRecuperacao() { return emailRecuperacao; }
    public void setEmailRecuperacao(String emailRecuperacao) { this.emailRecuperacao = emailRecuperacao; }
    public boolean isTokenValido() { return tokenValido; }
    public String getNovaSenha() { return novaSenha; }
    public void setNovaSenha(String novaSenha) { this.novaSenha = novaSenha; }
    public String getConfirmacao() { return confirmacao; }
    public void setConfirmacao(String confirmacao) { this.confirmacao = confirmacao; }
    public boolean isSenhaAlterada() { return senhaAlterada; }
    public String getEstadoDescadastro() { return estadoDescadastro; }
}
