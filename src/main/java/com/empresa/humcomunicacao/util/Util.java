package com.empresa.humcomunicacao.util;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Set;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Messagebox;

public final class Util {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    // Parte local sem ponto no início, no fim ou repetido (ana..paula, .ana e ana. são recusados pelo Brevo)
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9_%+'-]+(\\.[A-Za-z0-9_%+'-]+)*@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    // DDDs em uso no Brasil (Anatel)
    private static final Set<String> DDDS = Set.of(
            "11", "12", "13", "14", "15", "16", "17", "18", "19",
            "21", "22", "24", "27", "28",
            "31", "32", "33", "34", "35", "37", "38",
            "41", "42", "43", "44", "45", "46", "47", "48", "49",
            "51", "53", "54", "55",
            "61", "62", "63", "64", "65", "66", "67", "68", "69",
            "71", "73", "74", "75", "77", "79",
            "81", "82", "83", "84", "85", "86", "87", "88", "89",
            "91", "92", "93", "94", "95", "96", "97", "98", "99");
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Util() {
    }

    public static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    public static String limitar(String texto, int tamanho) {
        return texto == null || texto.length() <= tamanho ? texto : texto.substring(0, tamanho);
    }

    public static String somenteDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    public static boolean emailValido(String email) {
        return email != null && EMAIL.matcher(email.trim()).matches();
    }

    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    public static String normalizarTelefone(String telefone) {
        String d = somenteDigitos(telefone);
        // "+" ou "00" na frente = código de país informado; só aceita o do Brasil (55)
        boolean comCodigoPais = telefone != null && telefone.trim().startsWith("+") || d.startsWith("00");
        if (d.startsWith("00")) {
            d = d.substring(2);
        }
        String n = null;
        if (!comCodigoPais && (d.length() == 10 || d.length() == 11)) {
            n = "55" + d;
        } else if ((d.length() == 12 || d.length() == 13) && d.startsWith("55")) {
            n = d;
        }
        return n != null && DDDS.contains(n.substring(2, 4)) ? n : null;
    }

    public static boolean telefoneValido(String telefone) {
        return normalizarTelefone(telefone) != null;
    }

    public static String formatarTelefone(String telefone) {
        String n = normalizarTelefone(telefone);
        if (n == null) {
            return null;
        }
        String ddd = n.substring(2, 4);
        String numero = n.substring(4);
        int corte = numero.length() - 4;
        return "(" + ddd + ") " + numero.substring(0, corte) + "-" + numero.substring(corte);
    }

    public static boolean cpfValido(String cpf) {
        String d = somenteDigitos(cpf);
        if (d.length() != 11 || d.chars().distinct().count() == 1) {
            return false;
        }
        return digitoCpf(d, 9) == d.charAt(9) - '0' && digitoCpf(d, 10) == d.charAt(10) - '0';
    }

    private static int digitoCpf(String d, int posicao) {
        int soma = 0;
        for (int i = 0; i < posicao; i++) {
            soma += (d.charAt(i) - '0') * (posicao + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    public static String formatarCpf(String cpf) {
        String d = somenteDigitos(cpf);
        if (d.length() != 11 || isChaveSintetica(cpf)) {
            return isChaveSintetica(cpf) ? "não informado" : cpf;
        }
        return d.substring(0, 3) + "." + d.substring(3, 6) + "." + d.substring(6, 9) + "-" + d.substring(9);
    }

    public static String chaveSintetica(String email, String telefone) {
        String base = (email == null ? "" : normalizarEmail(email)) + "|"
                + (normalizarTelefone(telefone) == null ? "" : normalizarTelefone(telefone));
        return "X" + sha256(base).substring(0, 10);
    }

    public static boolean isChaveSintetica(String chave) {
        return chave != null && chave.startsWith("X");
    }

    public static boolean linkValido(String link) {
        if (vazio(link)) {
            return false;
        }
        try {
            URI uri = URI.create(link.trim());
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String escaparHtml(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static String sha256(String texto) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return hex(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String tokenAleatorio() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return hex(bytes);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public static byte[] gerarSal() {
        byte[] sal = new byte[16];
        ALEATORIO.nextBytes(sal);
        return sal;
    }

    public static byte[] hashSenha(String senha, byte[] sal) {
        try {
            PBEKeySpec spec = new PBEKeySpec(senha.toCharArray(), sal, 210_000, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean senhaConfere(String senha, byte[] sal, byte[] hash) {
        return senha != null && sal != null && hash != null && MessageDigest.isEqual(hashSenha(senha, sal), hash);
    }

    public static String dataHora(LocalDateTime d) {
        return d == null ? "-" : d.format(DATA_HORA);
    }

    public static Date paraDate(LocalDateTime d) {
        return d == null ? null : Date.from(d.atZone(FUSO).toInstant());
    }

    public static LocalDateTime paraLocalDateTime(Date d) {
        return d == null ? null : LocalDateTime.ofInstant(d.toInstant(), FUSO);
    }

    public static void sucesso(String mensagem) {
        Clients.showNotification(mensagem, Clients.NOTIFICATION_TYPE_INFO, null, "top_center", 3500);
    }

    public static void atencao(String mensagem) {
        Clients.showNotification(mensagem, Clients.NOTIFICATION_TYPE_WARNING, null, "top_center", 5000);
    }

    public static void erro(String mensagem) {
        Messagebox.show(mensagem, "Atenção", Messagebox.OK, Messagebox.EXCLAMATION);
    }
}
