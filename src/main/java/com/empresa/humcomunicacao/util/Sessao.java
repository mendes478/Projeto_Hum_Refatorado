package com.empresa.humcomunicacao.util;

import java.io.Serializable;

import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;

import com.empresa.humcomunicacao.model.Conta;

public final class Sessao {

    public static final String ATRIBUTO_USUARIO = "hum.usuarioLogado";

    private Sessao() {
    }

    public static final class Usuario implements Serializable {
        private static final long serialVersionUID = 1L;
        private final Long id;
        private final String nome;
        private final String email;

        public Usuario(Conta conta) {
            this.id = conta.getId();
            this.nome = conta.getNome();
            this.email = conta.getEmail();
        }

        public Long getId() { return id; }
        public String getNome() { return nome; }
        public String getEmail() { return email; }
    }

    public static Usuario usuario() {
        if (Sessions.getCurrent() == null) {
            return null;
        }
        Object u = Sessions.getCurrent().getAttribute(ATRIBUTO_USUARIO);
        return u instanceof Usuario ? (Usuario) u : null;
    }

    public static Long idUsuario() {
        Usuario u = usuario();
        return u == null ? null : u.getId();
    }

    public static String emailUsuario() {
        Usuario u = usuario();
        return u == null ? "sistema" : u.getEmail();
    }

    public static void entrar(Conta conta) {
        Sessions.getCurrent().setAttribute(ATRIBUTO_USUARIO, new Usuario(conta));
    }

    public static void sair() {
        if (Sessions.getCurrent() != null) {
            Sessions.getCurrent().invalidate();
        }
        if (Executions.getCurrent() != null) {
            Executions.sendRedirect("/login.zul");
        }
    }
}
