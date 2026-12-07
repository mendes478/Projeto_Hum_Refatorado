package com.empresa.humcomunicacao.service.mensagem;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.util.Util;

public class MontadorEmail implements MontadorMensagem {

    @Override
    public CanalEnvio.Mensagem montar(Campanha campanha, Envio envio, Contato contato) {
        String descadastro = LinksPublicos.descadastro(contato.getTokenDescadastro());
        return new CanalEnvio.Mensagem(envio.getId(), envio.getDestino(), contato.getNome(), ConteudoCampanha.assunto(campanha),
                html(campanha, descadastro), texto(campanha, descadastro));
    }

    public static String html(Campanha c, String descadastro) {
        if (c.isTemLayoutEmail()) {
            return LayoutEmail.documento(c.getEmailHtml(), ConteudoCampanha.assunto(c), descadastro);
        }
        return cabecalho(ConteudoCampanha.assunto(c)) + paragrafos(c.getConteudo()) + botaoNoticia(c.getLinkNoticia())
                + "<hr style=\"border:none;border-top:1px solid #d8efe8;margin:24px 0 12px 0;\"/>"
                + "<p style=\"font-size:11px;color:#6c757d;\">" + LayoutEmail.rodape(descadastro) + "</p></div></body></html>";
    }

    private static String cabecalho(String assunto) {
        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#f4f7f6;\">"
                + "<div style=\"max-width:600px;margin:0 auto;padding:24px;font-family:Arial,sans-serif;color:#1d1b20;background:#fff;\">"
                + "<div style=\"border-bottom:3px solid #33a26b;padding-bottom:8px;margin-bottom:16px;font-size:13px;"
                + "color:#33a26b;font-weight:bold;\">HUM Comunicação</div>"
                + "<h2 style=\"margin:0 0 16px 0;font-size:22px;\">" + Util.escaparHtml(assunto) + "</h2>";
    }

    private static String paragrafos(String conteudo) {
        StringBuilder html = new StringBuilder();
        for (String paragrafo : (conteudo == null ? "" : conteudo.trim()).split("\\r?\\n\\s*\\r?\\n")) {
            if (!paragrafo.isBlank()) {
                html.append("<p style=\"font-size:15px;line-height:1.5;margin:0 0 12px 0;\">")
                    .append(Util.escaparHtml(paragrafo.trim()).replaceAll("\\r?\\n", "<br/>")).append("</p>");
            }
        }
        return html.toString();
    }

    private static String botaoNoticia(String link) {
        if (!Util.linkValido(link)) {
            return "";
        }
        return "<p style=\"margin:24px 0;\"><a href=\"" + Util.escaparHtml(link.trim())
                + "\" style=\"background:#33a26b;color:#fff;padding:12px 20px;border-radius:8px;"
                + "text-decoration:none;font-weight:bold;\">Ler a notícia completa</a></p>";
    }

    public static String texto(Campanha c, String descadastro) {
        String corpo = Util.vazio(c.getConteudo()) && c.isTemLayoutEmail() ? ConteudoCampanha.textoSimples(c.getEmailHtml()) : c.getConteudo();
        String texto = ConteudoCampanha.assunto(c) + "\n\n" + (corpo == null ? "" : corpo.trim() + "\n\n");
        if (Util.linkValido(c.getLinkNoticia())) {
            texto += "Leia a notícia completa: " + c.getLinkNoticia().trim() + "\n\n";
        }
        return texto + LayoutEmail.AVISO_DADOS + "\n" + "Para não receber mais estas mensagens: " + descadastro;
    }
}
