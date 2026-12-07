package com.empresa.humcomunicacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public final class Disparo {

    private static final Logger LOG = Logger.getLogger(Disparo.class.getName());
    private static ScheduledExecutorService agendador;

    private Disparo() {
    }

    public static synchronized void iniciar() {
        if (agendador != null) {
            return;
        }
        agendador = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "hum-agendador");
            t.setDaemon(true);
            return t;
        });
        agendador.scheduleWithFixedDelay(Disparo::verificarAgendadas, 20, 60, TimeUnit.SECONDS);
        agendador.scheduleWithFixedDelay(Disparo::buscarMetricas, 1, 10, TimeUnit.MINUTES);
    }

    public static synchronized void parar() {
        if (agendador != null) {
            agendador.shutdownNow();
            agendador = null;
        }
    }

    public static synchronized void dispararAgora(Long id) {
        if (agendador != null) {
            agendador.execute(() -> disparar(id));
        } else {
            disparar(id);
        }
    }

    private static void verificarAgendadas() {
        try {
            for (Campanha c : CampanhaDAO.agendadasVencidas()) {
                disparar(c.getId());
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Falha ao verificar campanhas agendadas", e);
        }
    }

    private static void buscarMetricas() {
        try {
            new Metricas().sincronizarBrevo();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Falha ao buscar métricas do Brevo", e);
        }
    }

    public static boolean disparar(Long id) {
        if (!CampanhaDAO.reservarParaEnvio(id)) {
            return false;
        }
        Campanha campanha = CampanhaDAO.buscar(id);
        try {
            executar(campanha);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Falha no disparo da campanha " + id, e);
            concluir(id, Campanha.Status.FALHOU, Util.limitar("Erro inesperado no disparo: " + e.getMessage(), 1000));
        }
        return true;
    }

    private static void executar(Campanha campanha) {
        List<Contato> contatos = ContatoDAO.destinatarios(campanha);
        ContatoDAO.garantirTokens(contatos);
        CampanhaService.Plano plano = CampanhaService.planejar(campanha, contatos);
        if (plano.getEnvios().isEmpty()) {
            concluir(campanha.getId(), Campanha.Status.FALHOU, "Nenhum destinatário com meio de contato compatível com os canais escolhidos.");
            ContaService.notificar("O envio de \"" + campanha.getTitulo() + "\" falhou: nenhum destinatário compatível");
            return;
        }
        List<Envio> envios = CampanhaDAO.salvarEnvios(plano.getEnvios());

        Map<String, Contato> porCpf = new HashMap<>();
        contatos.forEach(c -> porCpf.put(c.getCPF(), c));
        Map<Long, Envio> porId = new HashMap<>();
        List<CanalEnvio.Mensagem> emails = new ArrayList<>();
        List<CanalEnvio.Mensagem> whatsapps = new ArrayList<>();
        for (Envio envio : envios) {
            porId.put(envio.getId(), envio);
            Contato contato = porCpf.get(envio.getCpf());
            String descadastro = linkDescadastro(contato.getTokenDescadastro());
            if (envio.getCanal() == Envio.Canal.EMAIL) {
                emails.add(new CanalEnvio.Mensagem(envio.getId(), envio.getDestino(), contato.getNome(), assunto(campanha),
                        emailHtml(campanha, descadastro), emailTexto(campanha, descadastro)));
            } else {
                whatsapps.add(new CanalEnvio.Mensagem(envio.getId(), envio.getDestino(), contato.getNome(), assunto(campanha), null,
                        whatsapp(campanha, linkRastreado(envio.getTokenRastreio()), linkNewsletter(envio.getTokenRastreio()), descadastro),
                        urlImagemWhatsapp(campanha)));
            }
        }

        List<CanalEnvio.Resultado> resultados = new ArrayList<>();
        if (!emails.isEmpty()) {
            resultados.addAll(Config.canalEmail().enviar(emails, campanha.getTag()));
        }
        if (!whatsapps.isEmpty()) {
            resultados.addAll(Config.canalWhatsapp().enviar(whatsapps, campanha.getTag()));
        }

        LocalDateTime agora = LocalDateTime.now();
        int sucessos = 0;
        int falhas = 0;
        String primeiroErro = null;
        for (CanalEnvio.Resultado r : resultados) {
            Envio envio = porId.get(r.getReferencia());
            envio.setDataEnvio(agora);
            if (r.isSucesso()) {
                envio.setStatus(r.isSimulado() ? Envio.Status.SIMULADO : Envio.Status.ENVIADO);
                envio.setMessageId(Util.limitar(r.getMessageId(), 200));
                sucessos++;
            } else {
                envio.setStatus(Envio.Status.FALHOU);
                envio.setErro(Util.limitar(r.getErro(), 500));
                falhas++;
                primeiroErro = primeiroErro == null ? r.getErro() : primeiroErro;
            }
        }
        CampanhaDAO.salvarEnvios(envios);

        if (falhas == 0) {
            concluir(campanha.getId(), Campanha.Status.ENVIADA, null);
            ContaService.notificar("Envio realizado com sucesso: \"" + campanha.getTitulo() + "\" (" + sucessos + " mensagens)");
        } else if (sucessos > 0) {
            concluir(campanha.getId(), Campanha.Status.ENVIADA_COM_FALHAS, Util.limitar(falhas + " mensagem(ns) falharam. Ex.: " + primeiroErro, 1000));
            ContaService.notificar("Envio de \"" + campanha.getTitulo() + "\" concluído com " + falhas + " falha(s)");
        } else {
            concluir(campanha.getId(), Campanha.Status.FALHOU, Util.limitar("Nenhuma mensagem saiu. " + primeiroErro, 1000));
            ContaService.notificar("O envio de \"" + campanha.getTitulo() + "\" falhou");
        }
    }

    private static void concluir(Long id, Campanha.Status status, String erro) {
        Campanha c = CampanhaDAO.buscar(id);
        c.setPublicoEnviado(Util.limitar(c.getDescricaoPublico(), 500));
        c.setStatus(status);
        c.setDataEnvio(LocalDateTime.now());
        c.setErro(erro);
        CampanhaDAO.salvar(c);
    }

    public static CanalEnvio.Resultado enviarTeste(Envio.Canal canal, String destino) {
        if (canal == Envio.Canal.EMAIL && !Util.emailValido(destino)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        if (canal == Envio.Canal.WHATSAPP && !Util.telefoneValido(destino)) {
            throw new RegraNegocioException("Informe um celular com DDD.");
        }
        String texto = "Teste do Painel de Comunicação do HUM: se você recebeu esta mensagem, o envio por "
                + canal.getDescricao() + " está funcionando.";
        String html = "<p>" + texto + "</p>";
        CanalEnvio.Mensagem m = new CanalEnvio.Mensagem(0L, canal == Envio.Canal.EMAIL ? destino : Util.formatarTelefone(destino),
                "Teste", "Teste de envio - HUM Comunicação", html, texto);
        CanalEnvio canalEnvio = canal == Envio.Canal.EMAIL ? Config.canalEmail() : Config.canalWhatsapp();
        return canalEnvio.enviar(List.of(m), "hum-teste").get(0);
    }

    public static CanalEnvio.Resultado enviarTesteEmail(Campanha c, String destino) {
        if (!Util.emailValido(destino)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        if (Util.vazio(c.getConteudo()) && !c.isTemLayoutEmail()) {
            throw new RegraNegocioException("Escreva a mensagem ou monte o layout antes de enviar o teste.");
        }
        String descadastro = linkDescadastro("teste");
        String assunto = "[Teste] " + (Util.vazio(assunto(c)) ? "Newsletter" : assunto(c));
        CanalEnvio.Mensagem m = new CanalEnvio.Mensagem(0L, destino.trim(), "Teste", assunto,
                emailHtml(c, descadastro), emailTexto(c, descadastro));
        return Config.canalEmail().enviar(List.of(m), "hum-teste").get(0);
    }

    public static CanalEnvio.Resultado enviarTesteWhatsapp(Campanha c, String destino) {
        if (!Util.telefoneValido(destino)) {
            throw new RegraNegocioException("Informe um celular com DDD.");
        }
        if (Util.vazio(c.getConteudo())) {
            throw new RegraNegocioException("Escreva o texto da mensagem antes de enviar o teste.");
        }
        String newsletter = c.isTemLayoutEmail() ? linkNewsletter(NewsletterWeb.guardarTeste(c)) : null;
        CanalEnvio.Mensagem m = new CanalEnvio.Mensagem(0L, Util.formatarTelefone(destino), "Teste", assunto(c), null,
                whatsapp(c, null, newsletter, linkDescadastro("teste")), urlImagemWhatsapp(c));
        return Config.canalWhatsapp().enviar(List.of(m), "hum-teste").get(0);
    }

    public static String linkDescadastro(String token) {
        return Config.urlBase() + "/descadastro.zul?t=" + token;
    }

    public static String linkRastreado(String token) {
        return Config.urlBase() + "/r/" + token;
    }

    public static String linkNewsletter(String token) {
        return Config.urlBase() + "/newsletter/" + token;
    }

    public static String urlImagemWhatsapp(Campanha c) {
        String imagem = c.getImagemWhatsapp();
        if (Util.vazio(imagem)) {
            return null;
        }
        if (!imagem.startsWith("/")) {
            return imagem;
        }
        return Config.urlBasePublica() ? Config.urlBase() + imagem : null;
    }

    public static String assunto(Campanha c) {
        return Util.vazio(c.getAssunto()) ? c.getTitulo() : c.getAssunto();
    }

    public static String emailHtml(Campanha c, String descadastro) {
        if (c.isTemLayoutEmail()) {
            return LayoutEmail.documento(c.getEmailHtml(), assunto(c), descadastro);
        }
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#f4f7f6;\">")
            .append("<div style=\"max-width:600px;margin:0 auto;padding:24px;font-family:Arial,sans-serif;color:#1d1b20;background:#fff;\">")
            .append("<div style=\"border-bottom:3px solid #33a26b;padding-bottom:8px;margin-bottom:16px;font-size:13px;")
            .append("color:#33a26b;font-weight:bold;\">HUM Comunicação</div>")
            .append("<h2 style=\"margin:0 0 16px 0;font-size:22px;\">").append(Util.escaparHtml(assunto(c))).append("</h2>");
        for (String paragrafo : (c.getConteudo() == null ? "" : c.getConteudo().trim()).split("\\r?\\n\\s*\\r?\\n")) {
            if (!paragrafo.isBlank()) {
                html.append("<p style=\"font-size:15px;line-height:1.5;margin:0 0 12px 0;\">")
                    .append(Util.escaparHtml(paragrafo.trim()).replaceAll("\\r?\\n", "<br/>")).append("</p>");
            }
        }
        if (Util.linkValido(c.getLinkNoticia())) {
            html.append("<p style=\"margin:24px 0;\"><a href=\"").append(Util.escaparHtml(c.getLinkNoticia().trim()))
                .append("\" style=\"background:#33a26b;color:#fff;padding:12px 20px;border-radius:8px;")
                .append("text-decoration:none;font-weight:bold;\">Ler a notícia completa</a></p>");
        }
        html.append("<hr style=\"border:none;border-top:1px solid #d8efe8;margin:24px 0 12px 0;\"/>")
            .append("<p style=\"font-size:11px;color:#6c757d;\">").append(LayoutEmail.rodape(descadastro))
            .append("</p></div></body></html>");
        return html.toString();
    }

    public static String emailTexto(Campanha c, String descadastro) {
        String corpo = Util.vazio(c.getConteudo()) && c.isTemLayoutEmail() ? textoWhatsapp(c.getEmailHtml()) : c.getConteudo();
        String texto = assunto(c) + "\n\n" + (corpo == null ? "" : corpo.trim() + "\n\n");
        if (Util.linkValido(c.getLinkNoticia())) {
            texto += "Leia a notícia completa: " + c.getLinkNoticia().trim() + "\n\n";
        }
        return texto + LayoutEmail.AVISO_DADOS + "\n" + "Para não receber mais estas mensagens: " + descadastro;
    }

    // O link de descadastro fica fora do itálico: o "_" grudado no fim quebraria o link.
    public static String whatsapp(Campanha c, String linkRastreado, String linkNewsletter, String descadastro) {
        List<String> links = links(c);
        StringBuilder texto = new StringBuilder();
        if (!Util.vazio(assunto(c))) {
            texto.append("*").append(assunto(c).trim()).append("*\n\n");
        }
        String corpo = textoWhatsapp(c.getConteudo());
        if (!corpo.isEmpty()) {
            Matcher m = URL.matcher(corpo);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String url = semPontuacaoFinal(m.group());
                int indice = links.indexOf(url);
                String troca = indice < 0 || linkRastreado == null ? url : linkRastreado(linkRastreado, indice);
                m.appendReplacement(sb, Matcher.quoteReplacement(troca + m.group().substring(url.length())));
            }
            m.appendTail(sb);
            texto.append(sb).append("\n\n");
        }
        if (c.isTemLayoutEmail() && linkNewsletter != null) {
            texto.append("Ver a newsletter completa: ").append(linkNewsletter).append("\n\n");
        }
        if (Util.linkValido(c.getLinkNoticia())) {
            texto.append("Leia a notícia completa: ").append(linkRastreado == null ? c.getLinkNoticia().trim() : linkRastreado).append("\n\n");
        }
        return texto.append("_HUM Comunicação · Hospital Universitário Regional de Maringá_\n")
            .append(LayoutEmail.AVISO_DADOS).append("\n")
            .append("Para não receber mais estas mensagens: ").append(descadastro).toString();
    }

    public static String whatsappEmHtml(String texto) {
        return Util.escaparHtml(texto)
            .replaceAll("(?<![\\w*])\\*([^*\\n]+)\\*(?![\\w*])", "<b>$1</b>")
            .replaceAll("(?<![\\w_])_([^_\\n]+)_(?![\\w_])", "<i>$1</i>")
            .replaceAll("(?<![\\w~])~([^~\\n]+)~(?![\\w~])", "<s>$1</s>")
            .replaceAll("https?://[^\\s<]+", "<span class=\"link\">$0</span>")
            .replace("\n", "<br/>");
    }

    private static String linkRastreado(String base, int indice) {
        return indice == 0 ? base : base + "/" + indice;
    }

    // Links da campanha na ordem usada pelo rastreio: o link da notícia (se houver) e depois os do conteúdo.
    public static List<String> links(Campanha c) {
        List<String> links = new ArrayList<>();
        if (Util.linkValido(c.getLinkNoticia())) {
            links.add(c.getLinkNoticia().trim());
        }
        Matcher m = URL.matcher(textoWhatsapp(c.getConteudo()));
        while (m.find()) {
            String url = semPontuacaoFinal(m.group());
            if (Util.linkValido(url) && !links.contains(url)) {
                links.add(url);
            }
        }
        return links;
    }

    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_HTML = Pattern.compile(
            "<a\\s[^>]*href\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>(.*?)</a\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static String semPontuacaoFinal(String url) {
        int fim = url.length();
        while (fim > 0 && ".,;:!?)]}*_~".indexOf(url.charAt(fim - 1)) >= 0) {
            fim--;
        }
        return url.substring(0, fim);
    }

    public static String textoWhatsapp(String conteudo) {
        if (Util.vazio(conteudo)) {
            return "";
        }
        String t = conteudo.replace("\r\n", "\n").trim();
        if (!t.matches("(?s).*<\\s*/?\\s*[a-zA-Z][^>]*>.*")) {
            return t;
        }
        t = t.replaceAll("(?s)<!--.*?-->", "").replaceAll("(?is)<(head|style|script)\\b.*?</\\1\\s*>", "");
        Matcher a = LINK_HTML.matcher(t);
        StringBuffer sb = new StringBuffer();
        while (a.find()) {
            String href = a.group(1).trim().replace("&amp;", "&");
            String rotulo = a.group(2).replaceAll("<[^>]*>", "").trim();
            String troca = rotulo.isEmpty() || rotulo.equals(href) ? href : rotulo + " (" + href + ")";
            a.appendReplacement(sb, Matcher.quoteReplacement(troca));
        }
        a.appendTail(sb);
        t = sb.toString()
            .replaceAll("\\s*\\n\\s*", " ")
            .replaceAll("(?i)<br\\s*/?>", "\n")
            .replaceAll("(?i)<li[^>]*>", "\n• ")
            .replaceAll("(?i)</(p|div|h[1-6]|ul|ol|table|tr|td|th|blockquote)\\s*>", "\n\n")
            .replaceAll("(?i)</?(b|strong)(\\s[^>]*)?>", "*")
            .replaceAll("(?i)</?(i|em)(\\s[^>]*)?>", "_")
            .replaceAll("<[^>]*>", "")
            .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
            .replaceAll("[ \\t]+\\n", "\n").replaceAll("\\n[ \\t]+", "\n")
            .replaceAll("\\n{3,}", "\n\n");
        return t.trim();
    }
}
