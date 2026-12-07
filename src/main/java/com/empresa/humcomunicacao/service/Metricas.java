package com.empresa.humcomunicacao.service;

import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public class Metricas {

    private static final List<Envio.Status> SAIU = List.of(Envio.Status.ENVIADO, Envio.Status.SIMULADO);

    public boolean isBrevoConfigurado() {
        return Config.brevo().isConfigurado();
    }

    public int sincronizarBrevo() throws IOException {
        return sincronizarBrevo(CampanhaDAO.enviadasEntre(LocalDateTime.now().minusDays(90), LocalDateTime.now()));
    }

    public int sincronizarBrevo(List<Campanha> campanhas) throws IOException {
        Brevo brevo = Config.brevo();
        if (!brevo.isConfigurado() || campanhas.isEmpty()) {
            return 0;
        }
        Map<String, Campanha> porTag = new HashMap<>();
        LocalDate inicio = LocalDate.now(Util.FUSO);
        for (Campanha c : campanhas) {
            porTag.put(c.getTag(), c);
            if (c.getDataEnvio() != null && c.getDataEnvio().toLocalDate().isBefore(inicio)) {
                inicio = c.getDataEnvio().toLocalDate();
            }
        }
        String[][] tipos = {{"delivered", "ENTREGUE"}, {"opened", "ABERTURA"}, {"clicks", "CLIQUE"}};
        LocalDate hoje = LocalDate.now(Util.FUSO);
        List<EventoEnvio> novos = new ArrayList<>();
        Set<String> entregues = new HashSet<>();
        for (String[] tipo : tipos) {
            for (Brevo.Evento e : brevo.eventos(tipo[0], inicio, hoje)) {
                Campanha c = porTag.get(e.tag);
                if (c != null) {
                    String chave = "b-" + Util.sha256(tipo[1] + "|" + e.messageId + "|" + e.email + "|" + e.data + "|" + e.link).substring(0, 60);
                    novos.add(new EventoEnvio(c.getId(), Envio.Canal.EMAIL, EventoEnvio.Tipo.valueOf(tipo[1]),
                            Util.normalizarEmail(e.email), e.data.atZoneSameInstant(Util.FUSO).toLocalDateTime(),
                            Util.limitar(e.link, 1000), chave));
                    if ("delivered".equals(tipo[0])) {
                        entregues.add(semSinais(e.messageId));
                    }
                }
            }
        }
        Map<Long, List<Falha>> falhas = new HashMap<>();
        for (String[] tipo : FALHAS_BREVO) {
            for (Brevo.Evento e : brevo.eventos(tipo[0], inicio, hoje)) {
                Campanha c = porTag.get(e.tag);
                if (c != null) {
                    falhas.computeIfAbsent(c.getId(), k -> new ArrayList<>()).add(new Falha(tipo[0], tipo[1], e));
                }
            }
        }
        int gravados = CampanhaDAO.registrarEventos(novos);
        for (Campanha c : porTag.values()) {
            int naoEntregues = aplicarFalhas(c.getId(), falhas.getOrDefault(c.getId(), List.of()), entregues);
            Campanha atual = CampanhaDAO.buscar(c.getId());
            atual.setDataUltimaSincronizacao(LocalDateTime.now());
            if (naoEntregues > 0 && atual.getStatus() == Campanha.Status.ENVIADA) {
                atual.setStatus(Campanha.Status.ENVIADA_COM_FALHAS);
                atual.setErro(naoEntregues + " e-mail(s) não foram entregues pelo Brevo. Veja o motivo em \"Mensagens da campanha\".");
            }
            CampanhaDAO.salvar(atual);
            gravados += naoEntregues;
        }
        return gravados;
    }

    static final String[][] FALHAS_BREVO = {
        {"hardBounces", "E-mail inexistente ou recusado pelo servidor do destinatário (hard bounce)"},
        {"softBounces", "Falha temporária: caixa cheia ou servidor do destinatário indisponível (soft bounce)"},
        {"invalid", "Endereço de e-mail inválido"},
        {"blocked", "Bloqueado pelo Brevo (endereço com falhas anteriores ou descadastrado no Brevo)"},
        {"error", "Erro do Brevo ao enviar"}
    };

    private static class Falha {
        final boolean temporaria;
        final String motivo;
        final String messageId;
        final String email;
        final OffsetDateTime data;

        Falha(String tipo, String descricao, Brevo.Evento e) {
            this.temporaria = "softBounces".equals(tipo);
            this.motivo = Util.vazio(e.motivo) ? descricao : descricao + ": " + e.motivo.trim();
            this.messageId = semSinais(e.messageId);
            this.email = Util.normalizarEmail(e.email);
            this.data = e.data;
        }

        boolean maisImportanteQue(Falha outra) {
            if (temporaria != outra.temporaria) {
                return !temporaria;
            }
            return data != null && (outra.data == null || data.isAfter(outra.data));
        }
    }

    private int aplicarFalhas(Long idCampanha, List<Falha> falhas, Set<String> entregues) {
        if (falhas.isEmpty() && entregues.isEmpty()) {
            return 0;
        }
        List<Envio> envios = CampanhaDAO.envios(idCampanha);
        Map<String, Falha> porMessageId = new HashMap<>();
        Map<String, Falha> porEmail = new HashMap<>();
        for (Falha f : falhas) {
            if (f.temporaria && entregues.contains(f.messageId)) {
                continue;
            }
            if (f.messageId != null) {
                porMessageId.merge(f.messageId, f, (a, b) -> b.maisImportanteQue(a) ? b : a);
            }
            if (f.email != null) {
                porEmail.merge(f.email, f, (a, b) -> b.maisImportanteQue(a) ? b : a);
            }
        }
        Set<String> idsDaCampanha = new HashSet<>();
        envios.forEach(e -> idsDaCampanha.add(semSinais(e.getMessageId())));
        List<Envio> alterados = new ArrayList<>();
        int naoEntregues = 0;
        for (Envio envio : envios) {
            if (envio.getCanal() != Envio.Canal.EMAIL || envio.getMessageId() == null
                    || (envio.getStatus() != Envio.Status.ENVIADO && !envio.isNaoEntregue())) {
                continue;
            }
            String id = semSinais(envio.getMessageId());
            Falha f = porMessageId.get(id);
            if (f == null && envio.getDestino() != null) {
                Falha peloEmail = porEmail.get(Util.normalizarEmail(envio.getDestino()));
                if (peloEmail != null && (peloEmail.messageId == null || !idsDaCampanha.contains(peloEmail.messageId))) {
                    f = peloEmail;
                }
            }
            if (f != null && envio.getStatus() == Envio.Status.ENVIADO) {
                envio.setStatus(Envio.Status.FALHOU);
                envio.setErro(Util.limitar(f.motivo, 500));
                alterados.add(envio);
                naoEntregues++;
            } else if (f == null && envio.isNaoEntregue() && entregues.contains(id)) {
                envio.setStatus(Envio.Status.ENVIADO);
                envio.setErro(null);
                alterados.add(envio);
            }
        }
        if (!alterados.isEmpty()) {
            CampanhaDAO.salvarEnvios(alterados);
        }
        return naoEntregues;
    }

    static String semSinais(String messageId) {
        if (messageId == null) {
            return null;
        }
        String id = messageId.trim();
        if (id.startsWith("<") && id.endsWith(">")) {
            id = id.substring(1, id.length() - 1).trim();
        }
        return id.isEmpty() ? null : id;
    }

    public String registrarClique(String token) {
        return registrarClique(token, 0);
    }

    public String registrarClique(String token, int indice) {
        Envio envio = CampanhaDAO.envioPorToken(token);
        if (envio == null) {
            return null;
        }
        List<String> links = Disparo.links(envio.getCampanha());
        if (indice < 0 || indice >= links.size()) {
            return null;
        }
        String link = links.get(indice);
        CampanhaDAO.registrarEventos(List.of(new EventoEnvio(envio.getCampanha().getId(), envio.getCanal(),
                EventoEnvio.Tipo.CLIQUE, envio.getDestino(), LocalDateTime.now(Util.FUSO), Util.limitar(link, 1000),
                "r-" + UUID.randomUUID())));
        return link;
    }

    public void registrarVisitaNewsletter(Envio envio) {
        CampanhaDAO.registrarEventos(List.of(new EventoEnvio(envio.getCampanha().getId(), envio.getCanal(),
                EventoEnvio.Tipo.CLIQUE, envio.getDestino(), LocalDateTime.now(Util.FUSO), Config.urlBase() + "/newsletter",
                "r-" + UUID.randomUUID())));
    }

    public Resumo resumoDaCampanha(Long id) {
        Campanha c = CampanhaDAO.buscar(id);
        return c == null ? new Resumo() : calcular(List.of(c), null, null);
    }

    public Resumo resumoDoPeriodo(LocalDateTime de, LocalDateTime ate) {
        return calcular(CampanhaDAO.enviadasEntre(de, ate), de, ate);
    }

    public List<Campanha> campanhasDoPeriodo(LocalDateTime de, LocalDateTime ate) {
        return CampanhaDAO.enviadasEntre(de, ate);
    }

    public List<Campanha> ultimasEnviadas(int quantidade) {
        List<Campanha> lista = new ArrayList<>(CampanhaDAO.ultimasEnviadas(quantidade));
        Collections.reverse(lista);
        return lista;
    }

    public long enviadasDesde(Envio.Canal canal, LocalDateTime desde) {
        return CampanhaDAO.contarSaidasDesde(canal, desde);
    }

    Resumo calcular(Collection<Campanha> campanhas, LocalDateTime de, LocalDateTime ate) {
        Resumo r = new Resumo();
        List<Long> ids = campanhas.stream().map(Campanha::getId).collect(Collectors.toList());
        r.campanhas = ids.size();
        if (ids.isEmpty()) {
            return r;
        }
        r.enviadosEmail = CampanhaDAO.contarEnvios(ids, Envio.Canal.EMAIL, SAIU);
        r.enviadosWhatsapp = CampanhaDAO.contarEnvios(ids, Envio.Canal.WHATSAPP, SAIU);
        r.simulados = CampanhaDAO.contarEnvios(ids, null, List.of(Envio.Status.SIMULADO));
        r.falhas = CampanhaDAO.contarEnvios(ids, null, List.of(Envio.Status.FALHOU));
        r.contatosAlcancados = CampanhaDAO.contarPessoasAlcancadas(ids);

        Set<String> entregues = new HashSet<>();
        Set<String> abriram = new HashSet<>();
        Set<String> clicaram = new HashSet<>();
        Map<String, Long> cliquesPorLink = new HashMap<>();
        for (EventoEnvio e : CampanhaDAO.eventos(ids, de, ate)) {
            String quem = e.getIdCampanha() + "|" + e.getDestino();
            int hora = e.getData().getHour();
            if (e.getTipo() == EventoEnvio.Tipo.ENTREGUE) {
                entregues.add(quem);
            } else if (e.getTipo() == EventoEnvio.Tipo.ABERTURA) {
                r.aberturas++;
                abriram.add(quem);
                r.porHora[hora]++;
            } else {
                r.cliques++;
                clicaram.add(quem);
                r.porHora[hora]++;
                if (e.getCanal() == Envio.Canal.WHATSAPP) {
                    r.cliquesWhatsapp++;
                }
                if (e.getLink() != null) {
                    cliquesPorLink.merge(e.getLink(), 1L, Long::sum);
                    r.cliquesPorLinkEDia.computeIfAbsent(e.getLink(), k -> new long[7])[e.getData().getDayOfWeek().getValue() - 1]++;
                }
            }
        }
        r.entregues = entregues.size();
        r.aberturasUnicas = abriram.size();
        r.cliquesUnicos = clicaram.size();
        long total = cliquesPorLink.values().stream().mapToLong(Long::longValue).sum();
        cliquesPorLink.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())).limit(15)
                .forEach(en -> r.links.add(new LinkClicado(en.getKey(), en.getValue(), 100.0 * en.getValue() / total)));
        return r;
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

    public static class Resumo {
        static final String[] DIAS = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};

        long campanhas;
        long contatosAlcancados;
        long enviadosEmail;
        long enviadosWhatsapp;
        long simulados;
        long falhas;
        long entregues;
        long aberturas;
        long aberturasUnicas;
        long cliques;
        long cliquesUnicos;
        long cliquesWhatsapp;
        long[] porHora = new long[24];
        List<LinkClicado> links = new ArrayList<>();
        Map<String, long[]> cliquesPorLinkEDia = new LinkedHashMap<>();

        public long getCampanhas() { return campanhas; }
        public long getContatosAlcancados() { return contatosAlcancados; }
        public long getEnviadosEmail() { return enviadosEmail; }
        public long getEnviadosWhatsapp() { return enviadosWhatsapp; }
        public long getTotalEnviados() { return enviadosEmail + enviadosWhatsapp; }
        public long getSimulados() { return simulados; }
        public long getFalhas() { return falhas; }
        public long getEntregues() { return entregues; }
        public long getAberturas() { return aberturas; }
        public long getAberturasUnicas() { return aberturasUnicas; }
        public long getCliques() { return cliques; }
        public long getCliquesUnicos() { return cliquesUnicos; }
        public long getCliquesWhatsapp() { return cliquesWhatsapp; }
        public long getTotalAcessos() { return aberturas + cliques; }
        public long[] getPorHora() { return porHora.clone(); }
        public List<LinkClicado> getLinks() { return links; }
        public boolean isTemEngajamento() { return getTotalAcessos() > 0; }

        public double getTaxaAbertura() {
            return enviadosEmail == 0 ? 0 : 100.0 * aberturasUnicas / enviadosEmail;
        }

        public double getTaxaCliques() {
            return getTotalEnviados() == 0 ? 0 : 100.0 * cliquesUnicos / getTotalEnviados();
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
                barras.add(new Barra(String.format("%02dh", i * 3), faixas[i], eixo == 0 ? 0 : (int) Math.round(100.0 * faixas[i] / eixo)));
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
                barras.add(new Barra(String.format("%02dh", h), porHora[h], maior == 0 ? 0 : (int) Math.round(100.0 * porHora[h] / maior)));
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
}
