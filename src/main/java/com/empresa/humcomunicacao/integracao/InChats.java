package com.empresa.humcomunicacao.integracao;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class InChats implements CanalEnvio {

    private static final String API = "https://us-central1-was-07.cloudfunctions.net/mcp";
    private static final Logger LOG = Logger.getLogger(InChats.class.getName());
    // Limite da legenda de imagem na API do WhatsApp.
    private static final int LIMITE_LEGENDA = 1024;

    private final Http http;
    private final String token;
    private final ObjectMapper json = new ObjectMapper();
    private int proximoId = 1;

    public InChats() {
        this(Http.padrao(), Config.ler("HUM_INCHATS_TOKEN", null));
    }

    public InChats(Http http, String token) {
        this.http = http;
        this.token = token;
    }

    public boolean isConfigurado() {
        return token != null && !token.isBlank();
    }

    public String getNome() { return "InChats (ZapSac)"; }
    public boolean isReal() { return true; }

    public List<Resultado> enviar(List<Mensagem> mensagens, String tag) {
        List<Resultado> resultados = new ArrayList<>();
        for (Mensagem m : mensagens) {
            resultados.add(enviarUma(m));
        }
        return resultados;
    }

    private Resultado enviarUma(Mensagem m) {
        String celular = Util.normalizarTelefone(m.getDestino());
        if (celular == null) {
            return Resultado.falha(m.getReferencia(), "Telefone inválido.");
        }
        try {
            String resposta = Util.vazio(m.getImagem()) ? enviarTexto(celular, m) : enviarComImagem(celular, m);
            return Resultado.enviado(m.getReferencia(), Util.limitar(resposta, 200));
        } catch (IOException | RuntimeException e) {
            return Resultado.falha(m.getReferencia(), "InChats: " + e.getMessage());
        }
    }

    private String enviarTexto(String celular, Mensagem m) throws IOException {
        return chamar("send_text_message", argumentos(celular, m).put("message", m.getTexto()));
    }

    private String enviarComImagem(String celular, Mensagem m) throws IOException {
        boolean cabeNaLegenda = cabeNaLegenda(m.getTexto());
        ObjectNode argumentos = argumentos(celular, m).put("url", m.getImagem()).put("filename", nomeDoArquivo(m.getImagem()));
        if (cabeNaLegenda) {
            argumentos.put("caption", m.getTexto());
        }
        String resposta;
        try {
            resposta = chamar("send_media_url_message", argumentos);
        } catch (IOException | RuntimeException e) {
            LOG.warning("Imagem não enviada pelo WhatsApp, enviando só o texto: " + e.getMessage());
            return enviarTexto(celular, m);
        }
        return cabeNaLegenda ? resposta : enviarTexto(celular, m);
    }

    public static boolean cabeNaLegenda(String texto) {
        return texto == null || texto.length() <= LIMITE_LEGENDA;
    }

    private ObjectNode argumentos(String celular, Mensagem m) {
        ObjectNode argumentos = json.createObjectNode().put("phone", celular);
        if (!Util.vazio(m.getNome())) {
            argumentos.put("name", m.getNome());
        }
        return argumentos;
    }

    private static String nomeDoArquivo(String url) {
        String caminho = url.replaceAll("[?#].*", "");
        String nome = caminho.substring(caminho.lastIndexOf('/') + 1);
        return nome.isEmpty() ? "imagem.png" : nome;
    }

    String chamar(String ferramenta, ObjectNode argumentos) throws IOException {
        ObjectNode pedido = json.createObjectNode().put("jsonrpc", "2.0").put("id", proximoId++).put("method", "tools/call");
        pedido.putObject("params").put("name", ferramenta).set("arguments", argumentos);
        Map<String, String> cabecalhos = new LinkedHashMap<>();
        cabecalhos.put("Content-Type", "application/json");
        cabecalhos.put("Accept", "application/json, text/event-stream");
        cabecalhos.put("mcptoken", token);
        Resposta resposta = http.enviar("POST", API, cabecalhos, json.writeValueAsString(pedido));
        if (!resposta.isSucesso()) {
            throw new IOException("respondeu " + resposta.getStatus());
        }
        JsonNode raiz = json.readTree(semEventos(resposta.getCorpo()));
        if (raiz.has("error")) {
            throw new IOException(raiz.path("error").path("message").asText("erro desconhecido"));
        }
        String texto = raiz.path("result").path("content").path(0).path("text").asText("");
        if (raiz.path("result").path("isError").asBoolean(false) || texto.contains("SERVICE_WINDOW_CLOSED")) {
            throw new IOException(Util.limitar(texto, 300));
        }
        String recusa = recusa(texto);
        if (recusa != null) {
            throw new IOException(Util.limitar(recusa, 300));
        }
        return texto;
    }

    // A ferramenta pode responder normalmente com {"success": false, "status": "..."}
    // (ex.: CHANNEL_NOT_CONNECTED quando não há número de WhatsApp conectado).
    private String recusa(String texto) {
        JsonNode no;
        try {
            no = json.readTree(texto);
        } catch (IOException e) {
            return null;
        }
        if (no == null || !no.isObject() || !no.has("success") || no.path("success").asBoolean(true)) {
            return null;
        }
        String status = no.path("status").asText("");
        String mensagem = no.path("message").asText(no.path("error").asText(""));
        String erro = (status + " " + mensagem).trim();
        return erro.isEmpty() ? "envio recusado" : erro;
    }

    private static String semEventos(String corpo) {
        if (corpo == null || !corpo.trim().startsWith("event:") && !corpo.trim().startsWith("data:")) {
            return corpo == null || corpo.isBlank() ? "{}" : corpo;
        }
        StringBuilder dados = new StringBuilder();
        for (String linha : corpo.split("\\r?\\n")) {
            if (linha.startsWith("data:")) {
                dados.append(linha.substring(5).trim());
            }
        }
        return dados.toString();
    }
}
