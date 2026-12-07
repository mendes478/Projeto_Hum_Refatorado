package com.empresa.humcomunicacao.service;

import java.util.List;
import java.util.UUID;

import com.empresa.humcomunicacao.dao.ImagemEmailDAO;
import com.empresa.humcomunicacao.model.ImagemEmail;
import com.empresa.humcomunicacao.util.Util;

public class ImagemEmailService {

    private static final int TAMANHO_GALERIA = 60;
    private static final String MENSAGEM_TAMANHO = "A imagem passa de 5 MB. Reduza o tamanho dela: imagens grandes demoram a abrir no e-mail.";

    public ImagemEmail salvar(String nomeArquivo, byte[] conteudo, String usuario) {
        if (conteudo == null || conteudo.length == 0) {
            throw new RegraNegocioException("O arquivo está vazio.");
        }
        if (conteudo.length > ImagemEmail.TAMANHO_MAXIMO) {
            throw new RegraNegocioException(MENSAGEM_TAMANHO);
        }
        String tipo = tipoDaImagem(conteudo);
        if (tipo == null) {
            throw new RegraNegocioException("Envie uma imagem PNG, JPG ou GIF: são os formatos que todos os programas de e-mail mostram.");
        }
        ImagemEmail imagem = new ImagemEmail();
        imagem.setId(UUID.randomUUID().toString());
        imagem.setNome(nomeLimpo(nomeArquivo));
        imagem.setTipo(tipo);
        imagem.setConteudo(conteudo);
        imagem.setCriadoPor(usuario);
        return ImagemEmailDAO.salvar(imagem);
    }

    public ImagemEmail salvarParaWhatsapp(String nomeArquivo, byte[] conteudo, String usuario) {
        String tipo = conteudo == null ? null : tipoDaImagem(conteudo);
        if (!"image/png".equals(tipo) && !"image/jpeg".equals(tipo)) {
            throw new RegraNegocioException("Envie uma imagem PNG ou JPG: são os formatos que o WhatsApp aceita nesta mensagem.");
        }
        return salvar(nomeArquivo, conteudo, usuario);
    }

    public ImagemEmail buscar(String id) {
        return ImagemEmailDAO.buscar(id);
    }

    public List<ImagemEmail> recentes() {
        return ImagemEmailDAO.recentes(TAMANHO_GALERIA);
    }

    public static String mensagemTamanho() {
        return MENSAGEM_TAMANHO;
    }

    static String tipoDaImagem(byte[] b) {
        if (comeca(b, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        if (comeca(b, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (comeca(b, 'G', 'I', 'F', '8')) {
            return "image/gif";
        }
        return null;
    }

    private static boolean comeca(byte[] arquivo, int... assinatura) {
        if (arquivo.length < assinatura.length) {
            return false;
        }
        for (int i = 0; i < assinatura.length; i++) {
            if ((arquivo[i] & 0xFF) != assinatura[i]) {
                return false;
            }
        }
        return true;
    }

    private static String nomeLimpo(String nome) {
        String limpo = nome == null ? "" : nome.replaceAll(".*[/\\\\]", "").replaceAll("[<>\"'&]", "_").trim();
        return limpo.isEmpty() ? "imagem" : Util.limitar(limpo, 200);
    }
}
