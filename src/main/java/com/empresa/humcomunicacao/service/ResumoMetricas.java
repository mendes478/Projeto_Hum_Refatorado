package com.empresa.humcomunicacao.service;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;

/** Indicadores de uma ou mais campanhas, prontos para a tela e para os relatórios. */
public class ResumoMetricas {

    private static final int MAXIMO_LINKS = 15;
    private static final String[] DIAS = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};

    long campanhas;
    long contatosAlcancados;
    long enviadosEmail;
    long enviadosWhatsapp;
    long simulados;
    long falhas;

    private long aberturas;
    private long cliques;
    private long cliquesWhatsapp;
    private final long[] porHora = new long[24];
    private final Set<String> entregues = new HashSet<>();
    private final Set<String> abriram = new HashSet<>();
    private final Set<String> clicaram = new HashSet<>();
    private final Map<String, Long> cliquesPorLink = new HashMap<>();
    private final Map<String, long[]> cliquesPorLinkEDia = new LinkedHashMap<>();

    void registrar(EventoEnvio evento) {
        String quem = evento.getIdCampanha() + "|" + evento.getDestino();
        switch (evento.getTipo()) {
            case ENTREGUE:
                entregues.add(quem);
                break;
            case ABERTURA:
                aberturas++;
                abriram.add(quem);
                porHora[evento.getData().getHour()]++;
                break;
            default:
                clicaram.add(quem);
                registrarClique(evento);
        }
    }

    private void registrarClique(EventoEnvio evento) {
        cliques++;
        porHora[evento.getData().getHour()]++;
        if (evento.getCanal() == Envio.Canal.WHATSAPP) {
            cliquesWhatsapp++;
        }
        if (evento.getLink() != null) {
            int dia = evento.getData().getDayOfWeek().getValue() - 1;
            cliquesPorLink.merge(evento.getLink(), 1L, Long::sum);
            cliquesPorLinkEDia.computeIfAbsent(evento.getLink(), k -> new long[DIAS.length])[dia]++;
        }
    }

    public long getCampanhas() { return campanhas; }
    public long getContatosAlcancados() { return contatosAlcancados; }
    public long getEnviadosEmail() { return enviadosEmail; }
    public long getEnviadosWhatsapp() { return enviadosWhatsapp; }
    public long getTotalEnviados() { return enviadosEmail + enviadosWhatsapp; }
    public long getSimulados() { return simulados; }
    public long getFalhas() { return falhas; }
    public long getEntregues() { return entregues.size(); }
    public long getAberturas() { return aberturas; }
    public long getAberturasUnicas() { return abriram.size(); }
    public long getCliques() { return cliques; }
    public long getCliquesUnicos() { return clicaram.size(); }
    public long getCliquesWhatsapp() { return cliquesWhatsapp; }
    public long getTotalAcessos() { return aberturas + cliques; }
    public long[] getPorHora() { return porHora.clone(); }
    public boolean isTemEngajamento() { return getTotalAcessos() > 0; }

    public List<LinkClicado> getLinks() {
        long total = cliquesPorLink.values().stream().mapToLong(Long::longValue).sum();
        return cliquesPorLink.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())).limit(MAXIMO_LINKS)
                .map(e -> new LinkClicado(e.getKey(), e.getValue(), 100.0 * e.getValue() / total))
                .collect(Collectors.toList());
    }

    public double getTaxaAbertura() {
        return enviadosEmail == 0 ? 0 : 100.0 * abriram.size() / enviadosEmail;
    }

    public double getTaxaCliques() {
        return getTotalEnviados() == 0 ? 0 : 100.0 * clicaram.size() / getTotalEnviados();
    }

    public String getTaxaAberturaFormatada() { return String.format("%.1f%%", getTaxaAbertura()); }
    public String getTaxaCliquesFormatada() { return String.format("%.1f%%", getTaxaCliques()); }

    public int getHoraPico() {
        int pico = -1;
        for (int h = 0; h < 24; h++) {
            if (porHora[h] > 0 && (pico < 0 || porHora[h] > porHora[pico])) {
                pico = h;
            }
        }
        return pico;
    }

    public String getHoraPicoFormatada() {
        int h = getHoraPico();
        return h < 0 ? "sem dados" : String.format("%02dh–%02dh", h, (h + 1) % 24);
    }

    public List<Barra> getFaixasTresHoras() {
        long[] faixas = new long[8];
        for (int h = 0; h < 24; h++) {
            faixas[h / 3] += porHora[h];
        }
        long eixo = getEixoFaixas();
        List<Barra> barras = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            barras.add(Barra.proporcional(i * 3, faixas[i], eixo));
        }
        return barras;
    }

    public List<Barra> getFaixasHorarias() {
        long maior = 0;
        for (long v : porHora) {
            maior = Math.max(maior, v);
        }
        List<Barra> barras = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            barras.add(Barra.proporcional(h, porHora[h], maior));
        }
        return barras;
    }

    public long getEixoFaixas() {
        long maior = 0;
        for (int i = 0; i < 8; i++) {
            maior = Math.max(maior, porHora[3 * i] + porHora[3 * i + 1] + porHora[3 * i + 2]);
        }
        long eixo = Math.max(2, eixoRedondo(maior));
        return eixo + eixo % 2;
    }

    public long getEixoMeioFaixas() { return getEixoFaixas() / 2; }

    public List<String> getDias() { return List.of(DIAS); }

    public List<LinhaMapa> getMapaCalor() {
        long maior = 1;
        for (long[] dias : cliquesPorLinkEDia.values()) {
            for (long v : dias) {
                maior = Math.max(maior, v);
            }
        }
        List<LinhaMapa> linhas = new ArrayList<>();
        List<Map.Entry<String, long[]>> ordenadas = new ArrayList<>(cliquesPorLinkEDia.entrySet());
        ordenadas.sort(Comparator.comparingLong(e -> -soma(e.getValue())));
        for (Map.Entry<String, long[]> e : ordenadas.subList(0, Math.min(6, ordenadas.size()))) {
            String rotulo = rotuloLink(e.getKey());
            List<Integer> niveis = new ArrayList<>();
            List<String> dicas = new ArrayList<>();
            for (int d = 0; d < 7; d++) {
                long v = e.getValue()[d];
                niveis.add(v == 0 ? 0 : (int) Math.min(4, Math.ceil(4.0 * v / maior)));
                dicas.add(rotulo + " · " + DIAS[d] + ": " + v + " clique(s)");
            }
            linhas.add(new LinhaMapa(e.getKey(), rotulo, niveis, dicas));
        }
        return linhas;
    }

    public static long eixoRedondo(long valor) {
        if (valor <= 0) {
            return 0;
        }
        long passo = Math.max(1, (long) Math.pow(10, String.valueOf(valor).length() - 1) / 2);
        return (valor + passo - 1) / passo * passo;
    }

    static String rotuloLink(String link) {
        String nome = link;
        try {
            URI uri = URI.create(link.trim());
            String caminho = uri.getPath() == null ? "" : uri.getPath().replaceAll("/+$", "");
            nome = caminho.isEmpty() ? uri.getHost() : caminho.substring(caminho.lastIndexOf('/') + 1);
            if (uri.getFragment() != null) {
                nome += " #" + uri.getFragment();
            }
            nome = nome.replace('-', ' ').replace('_', ' ');
        } catch (RuntimeException e) {
            nome = link;
        }
        return nome.length() > 28 ? nome.substring(0, 27) + "…" : nome;
    }

    private static long soma(long[] valores) {
        long t = 0;
        for (long v : valores) {
            t += v;
        }
        return t;
    }

    public static class LinkClicado {
        private final String link;
        private final long cliques;
        private final double percentual;

        LinkClicado(String link, long cliques, double percentual) {
            this.link = link;
            this.cliques = cliques;
            this.percentual = percentual;
        }

        public String getLink() { return link; }
        public long getCliques() { return cliques; }
        public double getPercentual() { return percentual; }
    }

    public static class Barra {
        private final String rotulo;
        private final long valor;
        private final int altura;

        Barra(String rotulo, long valor, int altura) {
            this.rotulo = rotulo;
            this.valor = valor;
            this.altura = altura;
        }

        static Barra proporcional(int hora, long valor, long eixo) {
            return new Barra(String.format("%02dh", hora), valor, eixo == 0 ? 0 : (int) Math.round(100.0 * valor / eixo));
        }

        public String getRotulo() { return rotulo; }
        public long getValor() { return valor; }
        public int getAltura() { return altura; }
        public String getEstilo() { return "height:" + altura + "%"; }
    }

    public static class LinhaMapa {
        private final String link;
        private final String rotulo;
        private final List<Integer> niveis;
        private final List<String> dicas;

        LinhaMapa(String link, String rotulo, List<Integer> niveis, List<String> dicas) {
            this.link = link;
            this.rotulo = rotulo;
            this.niveis = niveis;
            this.dicas = dicas;
        }

        public String getLink() { return link; }
        public String getRotulo() { return rotulo; }
        public List<Integer> getNiveis() { return niveis; }
        public List<String> getDicas() { return dicas; }
    }
}
