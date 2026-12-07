package com.empresa.humcomunicacao.integracao;

import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.empresa.humcomunicacao.util.Config;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class Brevo implements CanalEnvio {

    private static final String API = "https://api.brevo.com/v3";
    static final int LOTE = 50;
    static final long TAMANHO_LOTE = 5_000_000;
    private static final int LIMITE_EVENTOS = 2500;

    private final Http http;
    private final String chave;
    private final String remetente;
    private final String nomeRemetente;
    private final ObjectMapper json = new ObjectMapper();

    public Brevo() {
        this(Http.padrao(), Config.ler("HUM_BREVO_API_KEY", null), Config.ler("HUM_BREVO_REMETENTE_EMAIL", null),
                Config.ler("HUM_BREVO_REMETENTE_NOME", "HUM Comunicação"));
    }

    public Brevo(Http http, String chave, String remetente, String nomeRemetente) {
        this.http = http;
        this.chave = chave;
        this.remetente = remetente;
        this.nomeRemetente = nomeRemetente;
    }

    public boolean isConfigurado() {
        return chave != null && !chave.isBlank() && remetente != null && !remetente.isBlank();
    }

    public String getNome() { return "Brevo"; }
    public boolean isReal() { return true; }
    public String getRemetente() { return remetente; }

    public List<Resultado> enviar(List<Mensagem> mensagens, String tag) {
        List<Resultado> resultados = new ArrayList<>();
        List<Mensagem> lote = new ArrayList<>();
        long tamanhoLote = 0;
        for (Mensagem m : mensagens) {
            long tamanho = tamanho(m);
            if (lote.size() == LOTE || (!lote.isEmpty() && tamanhoLote + tamanho > TAMANHO_LOTE)) {
                resultados.addAll(enviarLote(lote, tag));
                lote = new ArrayList<>();
                tamanhoLote = 0;
            }
            lote.add(m);
            tamanhoLote += tamanho;
        }
        if (!lote.isEmpty()) {
            resultados.addAll(enviarLote(lote, tag));
        }
        return resultados;
    }

    private static long tamanho(Mensagem m) {
        return (m.getHtml() == null ? 0 : m.getHtml().length()) + (m.getTexto() == null ? 0 : m.getTexto().length());
    }

    private List<Resultado> enviarLote(List<Mensagem> lote, String tag) {
        List<Resultado> resultados = new ArrayList<>();
        String erro;
        try {
            Resposta resposta = http.enviar("POST", API + "/smtp/email", cabecalhos(), corpo(lote, tag));
            if (resposta.isSucesso()) {
                List<String> ids = idsDasMensagens(resposta.getCorpo());
                for (int i = 0; i < lote.size(); i++) {
                    resultados.add(Resultado.enviado(lote.get(i).getReferencia(), i < ids.size() ? ids.get(i) : null));
                }
                return resultados;
            }
            if (resposta.getStatus() == 400 && lote.size() > 1) {
                // O Brevo recusa o lote inteiro por um endereço inválido: reenvia um a um para só ele falhar
                for (Mensagem m : lote) {
                    resultados.addAll(enviarLote(List.of(m), tag));
                }
                return resultados;
            }
            erro = "Brevo respondeu " + resposta.getStatus() + ": " + resumir(resposta.getCorpo());
        } catch (IOException | RuntimeException e) {
            erro = "Falha de comunicação com o Brevo: " + e.getMessage();
        }
        for (Mensagem m : lote) {
            resultados.add(Resultado.falha(m.getReferencia(), erro));
        }
        return resultados;
    }

    String corpo(List<Mensagem> lote, String tag) throws IOException {
        ObjectNode raiz = json.createObjectNode();
        raiz.putObject("sender").put("name", nomeRemetente).put("email", remetente);
        raiz.put("subject", lote.get(0).getAssunto());
        raiz.put("htmlContent", lote.get(0).getHtml());
        if (tag != null) {
            raiz.putArray("tags").add(tag);
        }
        ArrayNode versoes = raiz.putArray("messageVersions");
        for (Mensagem m : lote) {
            ObjectNode versao = versoes.addObject();
            ObjectNode para = versao.putArray("to").addObject().put("email", m.getDestino());
            if (m.getNome() != null && !m.getNome().isBlank()) {
                para.put("name", m.getNome());
            }
            versao.put("subject", m.getAssunto());
            versao.put("htmlContent", m.getHtml());
            if (m.getTexto() != null) {
                versao.put("textContent", m.getTexto());
            }
        }
        return json.writeValueAsString(raiz);
    }

    private List<String> idsDasMensagens(String corpo) {
        List<String> ids = new ArrayList<>();
        try {
            JsonNode no = json.readTree(corpo);
            if (no.has("messageIds")) {
                no.get("messageIds").forEach(id -> ids.add(id.asText()));
            } else if (no.has("messageId")) {
                ids.add(no.get("messageId").asText());
            }
        } catch (IOException e) {
            return ids;
        }
        return ids;
    }

    public String testarConexao() throws IOException {
        if (chave != null && chave.startsWith("xsmtpsib-")) {
            throw new IOException("A chave informada é de SMTP. Use uma chave de API do Brevo (começa com xkeysib-).");
        }
        Resposta resposta = http.enviar("GET", API + "/account", cabecalhos(), null);
        if (!resposta.isSucesso()) {
            throw new IOException("Brevo respondeu " + resposta.getStatus() + ": " + resumir(resposta.getCorpo()));
        }
        JsonNode conta = json.readTree(resposta.getCorpo());
        return conta.path("email").asText("conta conectada");
    }

    public static class Evento {
        public final String email;
        public final OffsetDateTime data;
        public final String messageId;
        public final String tag;
        public final String link;
        public final String motivo;

        public Evento(String email, OffsetDateTime data, String messageId, String tag, String link) {
            this(email, data, messageId, tag, link, null);
        }

        public Evento(String email, OffsetDateTime data, String messageId, String tag, String link, String motivo) {
            this.email = email;
            this.data = data;
            this.messageId = messageId;
            this.tag = tag;
            this.link = link;
            this.motivo = motivo;
        }
    }

    public List<Evento> eventos(String tipo, LocalDate inicio, LocalDate fim) throws IOException {
        List<Evento> eventos = new ArrayList<>();
        LocalDate de = inicio.isBefore(fim.minusDays(89)) ? fim.minusDays(89) : inicio;
        for (int offset = 0; ; offset += LIMITE_EVENTOS) {
            String url = API + "/smtp/statistics/events?limit=" + LIMITE_EVENTOS + "&offset=" + offset
                    + "&startDate=" + de + "&endDate=" + fim + "&event=" + tipo + "&sort=asc";
            Resposta resposta = http.enviar("GET", url, cabecalhos(), null);
            if (!resposta.isSucesso()) {
                throw new IOException("Brevo respondeu " + resposta.getStatus() + ": " + resumir(resposta.getCorpo()));
            }
            List<Evento> pagina = lerEventos(resposta.getCorpo());
            eventos.addAll(pagina);
            if (pagina.size() < LIMITE_EVENTOS) {
                return eventos;
            }
        }
    }

    List<Evento> lerEventos(String corpo) throws IOException {
        List<Evento> eventos = new ArrayList<>();
        for (JsonNode e : json.readTree(corpo.isBlank() ? "{}" : corpo).path("events")) {
            try {
                eventos.add(new Evento(texto(e, "email"), OffsetDateTime.parse(texto(e, "date")),
                        texto(e, "messageId"), texto(e, "tag"), texto(e, "link"), texto(e, "reason")));
            } catch (RuntimeException ignorado) {
                continue;
            }
        }
        return eventos;
    }

    private static String texto(JsonNode no, String campo) {
        return no.hasNonNull(campo) ? no.get(campo).asText() : null;
    }

    private Map<String, String> cabecalhos() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Content-Type", "application/json");
        h.put("api-key", chave == null ? "" : chave);
        return h;
    }

    private static String resumir(String texto) {
        return texto.length() > 300 ? texto.substring(0, 300) + "…" : texto;
    }
}
