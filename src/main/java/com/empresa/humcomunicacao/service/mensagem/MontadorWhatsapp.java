package com.empresa.humcomunicacao.service.mensagem;

import java.util.List;
import java.util.regex.Matcher;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public class MontadorWhatsapp implements MontadorMensagem {

    @Override
    public CanalEnvio.Mensagem montar(Campanha campanha, Envio envio, Contato contato) {
        String texto = texto(campanha, LinksPublicos.rastreado(envio.getTokenRastreio()),
                LinksPublicos.newsletter(envio.getTokenRastreio()), LinksPublicos.descadastro(contato.getTokenDescadastro()));
        return new CanalEnvio.Mensagem(envio.getId(), envio.getDestino(), contato.getNome(), ConteudoCampanha.assunto(campanha),
                null, texto, urlImagem(campanha));
    }

    // O link de descadastro fica fora do itálico: o "_" grudado no fim quebraria o link.
    public static String texto(Campanha c, String linkRastreado, String linkNewsletter, String descadastro) {
        StringBuilder texto = new StringBuilder();
        String assunto = ConteudoCampanha.assunto(c);
        if (!Util.vazio(assunto)) {
            texto.append("*").append(assunto.trim()).append("*\n\n");
        }
        String corpo = ConteudoCampanha.textoSimples(c.getConteudo());
        if (!corpo.isEmpty()) {
            texto.append(comLinksRastreados(corpo, ConteudoCampanha.links(c), linkRastreado)).append("\n\n");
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

    private static String comLinksRastreados(String corpo, List<String> links, String linkRastreado) {
        Matcher m = ConteudoCampanha.URL.matcher(corpo);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String url = ConteudoCampanha.semPontuacaoFinal(m.group());
            int indice = links.indexOf(url);
            String troca = indice < 0 || linkRastreado == null ? url : linkRastreado(linkRastreado, indice);
            m.appendReplacement(sb, Matcher.quoteReplacement(troca + m.group().substring(url.length())));
        }
        return m.appendTail(sb).toString();
    }

    private static String linkRastreado(String base, int indice) {
        return indice == 0 ? base : base + "/" + indice;
    }

    public static String emHtml(String texto) {
        return Util.escaparHtml(texto)
            .replaceAll("(?<![\\w*])\\*([^*\\n]+)\\*(?![\\w*])", "<b>$1</b>")
            .replaceAll("(?<![\\w_])_([^_\\n]+)_(?![\\w_])", "<i>$1</i>")
            .replaceAll("(?<![\\w~])~([^~\\n]+)~(?![\\w~])", "<s>$1</s>")
            .replaceAll("https?://[^\\s<]+", "<span class=\"link\">$0</span>")
            .replace("\n", "<br/>");
    }

    public static String urlImagem(Campanha c) {
        String imagem = c.getImagemWhatsapp();
        if (Util.vazio(imagem)) {
            return null;
        }
        if (!imagem.startsWith("/")) {
            return imagem;
        }
        return Config.urlBasePublica() ? Config.urlBase() + imagem : null;
    }
}
