package com.empresa.humcomunicacao.service.mensagem;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.util.Util;

/** Partes do conteúdo que não dependem do canal: assunto, links e versão em texto. */
public final class ConteudoCampanha {

    static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);
    private static final Pattern LINK_HTML = Pattern.compile(
            "<a\\s[^>]*href\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>(.*?)</a\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private ConteudoCampanha() {
    }

    public static String assunto(Campanha c) {
        return Util.vazio(c.getAssunto()) ? c.getTitulo() : c.getAssunto();
    }

    // Links da campanha na ordem usada pelo rastreio: o link da notícia (se houver) e depois os do conteúdo.
    public static List<String> links(Campanha c) {
        List<String> links = new ArrayList<>();
        if (Util.linkValido(c.getLinkNoticia())) {
            links.add(c.getLinkNoticia().trim());
        }
        Matcher m = URL.matcher(textoSimples(c.getConteudo()));
        while (m.find()) {
            String url = semPontuacaoFinal(m.group());
            if (Util.linkValido(url) && !links.contains(url)) {
                links.add(url);
            }
        }
        return links;
    }

    static String semPontuacaoFinal(String url) {
        int fim = url.length();
        while (fim > 0 && ".,;:!?)]}*_~".indexOf(url.charAt(fim - 1)) >= 0) {
            fim--;
        }
        return url.substring(0, fim);
    }

    public static String textoSimples(String conteudo) {
        if (Util.vazio(conteudo)) {
            return "";
        }
        String t = conteudo.replace("\r\n", "\n").trim();
        if (!t.matches("(?s).*<\\s*/?\\s*[a-zA-Z][^>]*>.*")) {
            return t;
        }
        t = t.replaceAll("(?s)<!--.*?-->", "").replaceAll("(?is)<(head|style|script)\\b.*?</\\1\\s*>", "");
        t = comLinksPorExtenso(t)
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

    private static String comLinksPorExtenso(String html) {
        Matcher a = LINK_HTML.matcher(html);
        StringBuffer sb = new StringBuffer();
        while (a.find()) {
            String href = a.group(1).trim().replace("&amp;", "&");
            String rotulo = a.group(2).replaceAll("<[^>]*>", "").trim();
            String troca = rotulo.isEmpty() || rotulo.equals(href) ? href : rotulo + " (" + href + ")";
            a.appendReplacement(sb, Matcher.quoteReplacement(troca));
        }
        return a.appendTail(sb).toString();
    }
}
