package com.empresa.humcomunicacao.util;

import java.net.URI;
import java.util.Optional;

import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.integracao.InChats;
import com.empresa.humcomunicacao.model.Envio;

public final class Config {

    private static CanalEnvio emailDeTeste;
    private static CanalEnvio whatsappDeTeste;
    private static Brevo brevoDeTeste;

    private Config() {
    }

    public static Optional<String> ler(String chave) {
        String valor = System.getProperty(chave);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(chave);
        }
        return valor == null || valor.isBlank() ? Optional.empty() : Optional.of(valor.trim());
    }

    public static String ler(String chave, String padrao) {
        return ler(chave).orElse(padrao);
    }

    public static int lerInteiro(String chave, int padrao) {
        try {
            return ler(chave).map(Integer::parseInt).orElse(padrao);
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    public static boolean lerBooleano(String chave, boolean padrao) {
        return ler(chave).map(v -> v.equalsIgnoreCase("true") || v.equals("1")).orElse(padrao);
    }

    public static String urlBase() {
        String url = ler("HUM_URL_BASE", "http://localhost:8080");
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    // Imagens de e-mail são baixadas pelo programa de quem recebe: localhost e rede interna não servem.
    public static boolean urlBasePublica() {
        String host;
        try {
            host = URI.create(urlBase()).getHost();
        } catch (IllegalArgumentException e) {
            return false;
        }
        return host != null && !host.matches("(?i)localhost|\\[::1]|0\\.0\\.0\\.0|127\\..*|10\\..*|192\\.168\\..*|172\\.(1[6-9]|2\\d|3[01])\\..*");
    }

    public static Brevo brevo() {
        return brevoDeTeste != null ? brevoDeTeste : new Brevo();
    }

    public static CanalEnvio canal(Envio.Canal canal) {
        return canal == Envio.Canal.EMAIL ? canalEmail() : canalWhatsapp();
    }

    public static CanalEnvio canalEmail() {
        if (emailDeTeste != null) {
            return emailDeTeste;
        }
        Brevo brevo = brevo();
        return brevo.isConfigurado() ? brevo : new CanalEnvio.Simulado("E-mail");
    }

    public static CanalEnvio canalWhatsapp() {
        if (whatsappDeTeste != null) {
            return whatsappDeTeste;
        }
        InChats inChats = new InChats();
        return inChats.isConfigurado() ? inChats : new CanalEnvio.Simulado("WhatsApp");
    }

    public static void usarCanais(CanalEnvio email, CanalEnvio whatsapp) {
        emailDeTeste = email;
        whatsappDeTeste = whatsapp;
    }

    public static void usarBrevo(Brevo brevo) {
        brevoDeTeste = brevo;
    }
}
