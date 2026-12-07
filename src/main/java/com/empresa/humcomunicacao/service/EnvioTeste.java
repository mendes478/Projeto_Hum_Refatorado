package com.empresa.humcomunicacao.service;

import java.util.List;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.mensagem.ConteudoCampanha;
import com.empresa.humcomunicacao.service.mensagem.LinksPublicos;
import com.empresa.humcomunicacao.service.mensagem.MontadorEmail;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

/** Mensagens de teste pedidas pelo gestor. Não criam envios nem entram nas métricas. */
public final class EnvioTeste {

    private static final Long SEM_REFERENCIA = 0L;
    private static final String NOME = "Teste";
    private static final String TAG = "hum-teste";
    private static final String TOKEN_DESCADASTRO = "teste";

    private EnvioTeste() {
    }

    public static CanalEnvio.Resultado doCanal(Envio.Canal canal, String destino) {
        validarDestino(canal, destino);
        String texto = "Teste do Painel de Comunicação do HUM: se você recebeu esta mensagem, o envio por "
                + canal.getDescricao() + " está funcionando.";
        return enviar(canal, new CanalEnvio.Mensagem(SEM_REFERENCIA,
                canal == Envio.Canal.EMAIL ? destino : Util.formatarTelefone(destino),
                NOME, "Teste de envio - HUM Comunicação", "<p>" + texto + "</p>", texto));
    }

    public static CanalEnvio.Resultado porEmail(Campanha c, String destino) {
        validarDestino(Envio.Canal.EMAIL, destino);
        if (Util.vazio(c.getConteudo()) && !c.isTemLayoutEmail()) {
            throw new RegraNegocioException("Escreva a mensagem ou monte o layout antes de enviar o teste.");
        }
        String descadastro = LinksPublicos.descadastro(TOKEN_DESCADASTRO);
        String assunto = ConteudoCampanha.assunto(c);
        return enviar(Envio.Canal.EMAIL, new CanalEnvio.Mensagem(SEM_REFERENCIA, destino.trim(), NOME,
                "[Teste] " + (Util.vazio(assunto) ? "Newsletter" : assunto),
                MontadorEmail.html(c, descadastro), MontadorEmail.texto(c, descadastro)));
    }

    public static CanalEnvio.Resultado porWhatsapp(Campanha c, String destino) {
        validarDestino(Envio.Canal.WHATSAPP, destino);
        if (Util.vazio(c.getConteudo())) {
            throw new RegraNegocioException("Escreva o texto da mensagem antes de enviar o teste.");
        }
        String newsletter = c.isTemLayoutEmail() ? LinksPublicos.newsletter(NewsletterWeb.guardarTeste(c)) : null;
        return enviar(Envio.Canal.WHATSAPP, new CanalEnvio.Mensagem(SEM_REFERENCIA, Util.formatarTelefone(destino), NOME,
                ConteudoCampanha.assunto(c), null,
                MontadorWhatsapp.texto(c, null, newsletter, LinksPublicos.descadastro(TOKEN_DESCADASTRO)),
                MontadorWhatsapp.urlImagem(c)));
    }

    private static void validarDestino(Envio.Canal canal, String destino) {
        if (canal == Envio.Canal.EMAIL && !Util.emailValido(destino)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        if (canal == Envio.Canal.WHATSAPP && !Util.telefoneValido(destino)) {
            throw new RegraNegocioException("Informe um celular com DDD.");
        }
    }

    private static CanalEnvio.Resultado enviar(Envio.Canal canal, CanalEnvio.Mensagem mensagem) {
        return Config.canal(canal).enviar(List.of(mensagem), TAG).get(0);
    }
}
