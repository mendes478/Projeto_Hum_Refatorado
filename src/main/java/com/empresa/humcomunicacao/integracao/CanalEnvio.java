package com.empresa.humcomunicacao.integracao;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public interface CanalEnvio {

    String getNome();

    boolean isReal();

    List<Resultado> enviar(List<Mensagem> mensagens, String tag);

    class Mensagem {
        private final Long referencia;
        private final String destino;
        private final String nome;
        private final String assunto;
        private final String html;
        private final String texto;
        private final String imagem;

        public Mensagem(Long referencia, String destino, String nome, String assunto, String html, String texto) {
            this(referencia, destino, nome, assunto, html, texto, null);
        }

        public Mensagem(Long referencia, String destino, String nome, String assunto, String html, String texto, String imagem) {
            this.referencia = referencia;
            this.destino = destino;
            this.nome = nome;
            this.assunto = assunto;
            this.html = html;
            this.texto = texto;
            this.imagem = imagem;
        }

        public Long getReferencia() { return referencia; }
        public String getDestino() { return destino; }
        public String getNome() { return nome; }
        public String getAssunto() { return assunto; }
        public String getHtml() { return html; }
        public String getTexto() { return texto; }
        public String getImagem() { return imagem; }
    }

    class Resultado {
        private final Long referencia;
        private final boolean sucesso;
        private final boolean simulado;
        private final String messageId;
        private final String erro;

        private Resultado(Long referencia, boolean sucesso, boolean simulado, String messageId, String erro) {
            this.referencia = referencia;
            this.sucesso = sucesso;
            this.simulado = simulado;
            this.messageId = messageId;
            this.erro = erro;
        }

        public static Resultado enviado(Long referencia, String messageId) {
            return new Resultado(referencia, true, false, messageId, null);
        }

        public static Resultado simulado(Long referencia) {
            return new Resultado(referencia, true, true, null, null);
        }

        public static Resultado falha(Long referencia, String erro) {
            return new Resultado(referencia, false, false, null, erro);
        }

        public Long getReferencia() { return referencia; }
        public boolean isSucesso() { return sucesso; }
        public boolean isSimulado() { return simulado; }
        public String getMessageId() { return messageId; }
        public String getErro() { return erro; }
    }

    class Simulado implements CanalEnvio {
        private final String nome;

        public Simulado(String nome) {
            this.nome = nome;
        }

        public String getNome() { return nome + " (simulado)"; }
        public boolean isReal() { return false; }

        public List<Resultado> enviar(List<Mensagem> mensagens, String tag) {
            List<Resultado> resultados = new ArrayList<>();
            for (Mensagem m : mensagens) {
                resultados.add(Resultado.simulado(m.getReferencia()));
            }
            return resultados;
        }
    }

    interface Http {

        Resposta enviar(String metodo, String url, Map<String, String> cabecalhos, String corpo) throws IOException;

        static Http padrao() {
            HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            return (metodo, url, cabecalhos, corpo) -> {
                HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60));
                cabecalhos.forEach(req::header);
                req.method(metodo, corpo == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(corpo));
                try {
                    HttpResponse<String> resp = cliente.send(req.build(), HttpResponse.BodyHandlers.ofString());
                    return new Resposta(resp.statusCode(), resp.body());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Requisição interrompida", e);
                }
            };
        }
    }

    class Resposta {
        private final int status;
        private final String corpo;

        public Resposta(int status, String corpo) {
            this.status = status;
            this.corpo = corpo == null ? "" : corpo;
        }

        public int getStatus() { return status; }
        public String getCorpo() { return corpo; }
        public boolean isSucesso() { return status >= 200 && status < 300; }
    }
}
