package com.empresa.humcomunicacao.web;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.model.ImagemEmail;
import com.empresa.humcomunicacao.service.ImagemEmailService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Sessao;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

public class ImagemEmailServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Pattern ARQUIVO = Pattern.compile("/([0-9a-fA-F-]{36})(?:\\.[a-z]+)?");
    private static final int UM_ANO = 365 * 24 * 60 * 60;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String caminho = req.getPathInfo() == null ? "/" : req.getPathInfo();
        if ("/".equals(caminho)) {
            listar(req, resp);
            return;
        }
        Matcher m = ARQUIVO.matcher(caminho);
        ImagemEmail imagem = m.matches() ? new ImagemEmailService().buscar(m.group(1).toLowerCase()) : null;
        if (imagem == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND, "Imagem não encontrada.");
            return;
        }
        resp.setHeader("Cache-Control", "public, max-age=" + UM_ANO + ", immutable");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setContentType(imagem.getTipo());
        resp.setContentLength(imagem.getConteudo().length);
        resp.getOutputStream().write(imagem.getConteudo());
    }

    private void listar(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (usuario(req) == null) {
            responderErro(resp, HttpServletResponse.SC_UNAUTHORIZED, "Sua sessão expirou. Entre de novo.");
            return;
        }
        List<Map<String, String>> imagens = new ArrayList<>();
        new ImagemEmailService().recentes().forEach(i -> imagens.add(item(i)));
        responder(resp, HttpServletResponse.SC_OK, Map.of("data", imagens));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Sessao.Usuario usuario = usuario(req);
        if (usuario == null) {
            responderErro(resp, HttpServletResponse.SC_UNAUTHORIZED, "Sua sessão expirou. Entre de novo para enviar imagens.");
            return;
        }
        // Outro site não consegue mandar este cabeçalho em nome do usuário logado (o navegador bloqueia).
        if (!"hum-editor".equals(req.getHeader("X-Requested-With"))) {
            responderErro(resp, HttpServletResponse.SC_FORBIDDEN, "Envio recusado.");
            return;
        }
        try {
            ImagemEmailService service = new ImagemEmailService();
            List<Map<String, String>> enviadas = new ArrayList<>();
            for (Part parte : req.getParts()) {
                if (parte.getSubmittedFileName() != null) {
                    byte[] conteudo = parte.getInputStream().readAllBytes();
                    enviadas.add(item(service.salvar(parte.getSubmittedFileName(), conteudo, usuario.getEmail())));
                }
            }
            if (enviadas.isEmpty()) {
                responderErro(resp, HttpServletResponse.SC_BAD_REQUEST, "Nenhum arquivo recebido.");
                return;
            }
            responder(resp, HttpServletResponse.SC_OK, Map.of("data", enviadas));
        } catch (RegraNegocioException e) {
            responderErro(resp, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            responderErro(resp, HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE, ImagemEmailService.mensagemTamanho());
        } catch (ServletException e) {
            responderErro(resp, HttpServletResponse.SC_BAD_REQUEST, "Envio recusado.");
        }
    }

    private static Sessao.Usuario usuario(HttpServletRequest req) {
        HttpSession sessao = req.getSession(false);
        Object usuario = sessao == null ? null : sessao.getAttribute(Sessao.ATRIBUTO_USUARIO);
        return usuario instanceof Sessao.Usuario ? (Sessao.Usuario) usuario : null;
    }

    private static Map<String, String> item(ImagemEmail imagem) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("type", "image");
        item.put("src", imagem.getEndereco());
        item.put("name", imagem.getNome());
        return item;
    }

    private static void responderErro(HttpServletResponse resp, int status, String mensagem) throws IOException {
        responder(resp, status, Map.of("erro", mensagem));
    }

    private static void responder(HttpServletResponse resp, int status, Object corpo) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        new ObjectMapper().writeValue(resp.getOutputStream(), corpo);
    }
}
