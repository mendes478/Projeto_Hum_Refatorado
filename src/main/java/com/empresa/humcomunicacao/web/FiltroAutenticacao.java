package com.empresa.humcomunicacao.web;

import java.io.IOException;
import java.util.Set;

import com.empresa.humcomunicacao.util.Sessao;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class FiltroAutenticacao implements Filter {

    private static final Set<String> PUBLICAS = Set.of("/login.zul", "/descadastro.zul", "/redefinirSenha.zul");

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        HttpSession sessao = request.getSession(false);
        boolean logado = sessao != null && sessao.getAttribute(Sessao.ATRIBUTO_USUARIO) != null;
        if (logado || PUBLICAS.contains(caminho)) {
            chain.doFilter(req, resp);
        } else {
            ((HttpServletResponse) resp).sendRedirect(request.getContextPath() + "/login.zul");
        }
    }
}
