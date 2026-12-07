package com.empresa.humcomunicacao.web;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.service.Metricas;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class RedirecionamentoServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String caminho = req.getPathInfo() == null ? "" : req.getPathInfo();
        String destino = null;
        Matcher m = Pattern.compile("/([0-9a-fA-F-]{36})(?:/(\\d{1,3}))?/?").matcher(caminho);
        if (m.matches()) {
            try {
                destino = new Metricas().registrarClique(m.group(1), m.group(2) == null ? 0 : Integer.parseInt(m.group(2)));
            } catch (RuntimeException e) {
                destino = null;
            }
        }
        if (destino == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Link não encontrado ou expirado.");
            return;
        }
        resp.setHeader("Cache-Control", "no-store");
        resp.sendRedirect(destino);
    }
}
