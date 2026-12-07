package com.empresa.humcomunicacao.web;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.service.NewsletterWeb;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class NewsletterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(NewsletterServlet.class.getName());
    private static final Pattern CAMINHO = Pattern.compile("/([0-9a-zA-Z-]{36,42})/?");
    private static final Pattern ROBO = Pattern.compile("(?i)whatsapp|facebookexternalhit|bot|crawler|spider|preview");
    private static final String SEGURANCA = "default-src 'none'; img-src http: https: data:; style-src 'unsafe-inline'; "
            + "font-src http: https: data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String caminho = req.getPathInfo() == null ? "" : req.getPathInfo();
        Matcher m = CAMINHO.matcher(caminho);
        String pagina = null;
        if (m.matches()) {
            try {
                pagina = NewsletterWeb.pagina(m.group(1), ehPessoa(req));
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Falha ao abrir a versão web da newsletter", e);
            }
        }
        if (pagina == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Newsletter não encontrada.");
            return;
        }
        resp.setHeader("Content-Security-Policy", SEGURANCA);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "no-store");
        resp.setHeader("Referrer-Policy", "no-referrer");
        resp.setHeader("X-Robots-Tag", "noindex");
        resp.setContentType("text/html;charset=UTF-8");
        resp.getWriter().write(pagina);
    }

    private static boolean ehPessoa(HttpServletRequest req) {
        String navegador = req.getHeader("User-Agent");
        return "GET".equals(req.getMethod()) && (navegador == null || !ROBO.matcher(navegador).find());
    }
}
