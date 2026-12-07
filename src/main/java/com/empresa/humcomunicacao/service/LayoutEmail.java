package com.empresa.humcomunicacao.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public final class LayoutEmail {

    public static final String MARCA_RODAPE = "<!--HUM_RODAPE-->";

    public static final String AVISO_DADOS = "Ao continuar recebendo, você concorda com o uso do seu contato "
            + "apenas para a comunicação interna do HUM (LGPD).";

    private static final int LIMITE_HTML = 1_000_000;
    private static final int LIMITE_PROJETO = 2_000_000;
    private static final int LIMITE_GMAIL = 100 * 1024;

    private static final Pattern IMAGEM_SEM_ARQUIVO = Pattern.compile("<img\\b[^>]*\\bsrc\\s*=\\s*[\"']?data:", Pattern.CASE_INSENSITIVE);
    private static final Pattern ENDERECO_DO_SISTEMA = Pattern.compile("(?<=[\"'(;])/(imagens-email|img)/");
    private static final Pattern ESTILO = Pattern.compile("<style\\b[^>]*>.*?</style\\s*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern FIM_DO_CORPO = Pattern.compile("</body\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern DOCUMENTO = Pattern.compile("<html\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMAGEM = Pattern.compile("<img\\b[^>]*\\bsrc\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    // O WhatsApp só aceita PNG e JPG como imagem; o logo em /img/ fica de fora de propósito, porque não serve de arte.
    private static final Pattern ARTE_PARA_WHATSAPP = Pattern.compile("(/imagens-email/|https?://).{1,900}\\.(png|jpe?g)(\\?.*)?", Pattern.CASE_INSENSITIVE);

    private LayoutEmail() {
    }

    public static void validar(String html, String projeto) {
        if (Util.vazio(html)) {
            throw new RegraNegocioException("O layout está vazio.");
        }
        if (IMAGEM_SEM_ARQUIVO.matcher(html).find()) {
            throw new RegraNegocioException("Há uma imagem sem arquivo enviado ou colada direto no texto, e ela não apareceria no e-mail. "
                    + "Clique duas vezes nela e escolha um arquivo.");
        }
        if (html.length() > LIMITE_HTML || (projeto != null && projeto.length() > LIMITE_PROJETO)) {
            throw new RegraNegocioException("O layout ficou grande demais. Divida o conteúdo ou remova blocos.");
        }
    }

    public static boolean grandeParaGmail(String html) {
        return html != null && html.length() > LIMITE_GMAIL;
    }

    public static String documento(String html, String titulo, String descadastro) {
        return montar(comEnderecosPublicos(html.trim()), titulo, descadastro);
    }

    public static String previa(String html, String titulo) {
        return montar(html.trim(), titulo, "#");
    }

    private static String montar(String html, String titulo, String descadastro) {
        String corpo = html.contains(MARCA_RODAPE) ? html.replace(MARCA_RODAPE, rodape(descadastro)) : comRodapeNoFim(html, descadastro);
        if (DOCUMENTO.matcher(corpo).find()) {
            return corpo;
        }
        StringBuilder estilos = new StringBuilder();
        Matcher estilo = ESTILO.matcher(corpo);
        while (estilo.find()) {
            estilos.append(estilo.group());
        }
        return "<!DOCTYPE html><html lang=\"pt-BR\"><head><meta charset=\"UTF-8\"/>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"/>"
                + "<title>" + Util.escaparHtml(titulo) + "</title>" + estilos + "</head>"
                + "<body style=\"margin:0;padding:0;\">" + ESTILO.matcher(corpo).replaceAll("") + "</body></html>";
    }

    public static String primeiraArte(String html) {
        Matcher imagem = IMAGEM.matcher(html == null ? "" : html);
        while (imagem.find()) {
            if (ARTE_PARA_WHATSAPP.matcher(imagem.group(1)).matches()) {
                return imagem.group(1);
            }
        }
        return null;
    }

    public static String paginaWeb(String documento, String titulo, String imagem) {
        String resumo = "<meta property=\"og:type\" content=\"article\"/>"
                + "<meta property=\"og:title\" content=\"" + Util.escaparHtml(titulo) + "\"/>"
                + (imagem == null ? "" : "<meta property=\"og:image\" content=\"" + Util.escaparHtml(imagem) + "\"/>");
        return documento.replaceFirst("(?i)</head>", Matcher.quoteReplacement(resumo) + "</head>");
    }

    public static String rodape(String descadastro) {
        return "Você recebe esta mensagem porque faz parte da lista de comunicação interna do Hospital Universitário "
                + "Regional de Maringá. " + AVISO_DADOS + " <a href=\"" + Util.escaparHtml(descadastro) + "\" style=\"color:#6c757d;\">"
                + "Não quero mais receber estas mensagens</a>.";
    }

    private static String comEnderecosPublicos(String html) {
        return ENDERECO_DO_SISTEMA.matcher(html).replaceAll(Matcher.quoteReplacement(Config.urlBase()) + "/$1/");
    }

    private static String comRodapeNoFim(String html, String descadastro) {
        String bloco = "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                + "<td align=\"center\" style=\"padding:16px 24px;font-family:Arial,sans-serif;font-size:11px;"
                + "line-height:1.5;color:#6c757d;\">" + rodape(descadastro) + "</td></tr></table>";
        Matcher fim = FIM_DO_CORPO.matcher(html);
        int posicao = -1;
        while (fim.find()) {
            posicao = fim.start();
        }
        return posicao < 0 ? html + bloco : html.substring(0, posicao) + bloco + html.substring(posicao);
    }
}
