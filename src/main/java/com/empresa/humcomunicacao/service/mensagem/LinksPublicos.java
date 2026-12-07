package com.empresa.humcomunicacao.service.mensagem;

import com.empresa.humcomunicacao.util.Config;

/** Endereços do sistema que vão dentro das mensagens e abrem sem login. */
public final class LinksPublicos {

    private LinksPublicos() {
    }

    public static String descadastro(String token) {
        return Config.urlBase() + "/descadastro.zul?t=" + token;
    }

    public static String rastreado(String token) {
        return Config.urlBase() + "/r/" + token;
    }

    public static String newsletter(String token) {
        return Config.urlBase() + "/newsletter/" + token;
    }
}
