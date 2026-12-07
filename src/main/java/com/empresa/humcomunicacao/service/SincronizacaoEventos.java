package com.empresa.humcomunicacao.service;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.integracao.FonteEventos;
import com.empresa.humcomunicacao.integracao.FonteEventos.Evento;
import com.empresa.humcomunicacao.integracao.FonteEventos.TipoEvento;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

/** Traz do provedor de e-mail as entregas, aberturas, cliques e falhas das campanhas enviadas. */
public class SincronizacaoEventos {

    private static final int DIAS_CONSULTADOS = 90;

    private static final Map<TipoEvento, EventoEnvio.Tipo> ENGAJAMENTO = new EnumMap<>(Map.of(
            TipoEvento.ENTREGUE, EventoEnvio.Tipo.ENTREGUE,
            TipoEvento.ABERTURA, EventoEnvio.Tipo.ABERTURA,
            TipoEvento.CLIQUE, EventoEnvio.Tipo.CLIQUE));

    private final FonteEventos fonte;

    public SincronizacaoEventos() {
        this(Config.brevo());
    }

    public SincronizacaoEventos(FonteEventos fonte) {
        this.fonte = fonte;
    }

    public boolean isDisponivel() {
        return fonte.isConfigurado();
    }

    public int sincronizar() throws IOException {
        return sincronizar(CampanhaDAO.enviadasEntre(LocalDateTime.now().minusDays(DIAS_CONSULTADOS), LocalDateTime.now()));
    }

    public int sincronizar(List<Campanha> campanhas) throws IOException {
        if (!fonte.isConfigurado() || campanhas.isEmpty()) {
            return 0;
        }
        Map<String, Campanha> porTag = new HashMap<>();
        campanhas.forEach(c -> porTag.put(c.getTag(), c));
        Map<TipoEvento, List<Evento>> eventos = buscarEventos(porTag, primeiroEnvio(campanhas));

        Set<String> entregues = eventos.get(TipoEvento.ENTREGUE).stream()
                .map(e -> FalhaEntrega.normalizarMessageId(e.messageId)).collect(Collectors.toSet());
        Map<Long, List<FalhaEntrega>> falhas = agruparFalhas(eventos, porTag);
        int atualizados = CampanhaDAO.registrarEventos(engajamento(eventos, porTag));
        for (Campanha c : porTag.values()) {
            int naoEntregues = aplicarFalhas(c.getId(), falhas.getOrDefault(c.getId(), List.of()), entregues);
            registrarSincronizacao(c.getId(), naoEntregues);
            atualizados += naoEntregues;
        }
        return atualizados;
    }

    private static LocalDate primeiroEnvio(List<Campanha> campanhas) {
        LocalDate primeiro = LocalDate.now(Util.FUSO);
        for (Campanha c : campanhas) {
            if (c.getDataEnvio() != null && c.getDataEnvio().toLocalDate().isBefore(primeiro)) {
                primeiro = c.getDataEnvio().toLocalDate();
            }
        }
        return primeiro;
    }

    private Map<TipoEvento, List<Evento>> buscarEventos(Map<String, Campanha> porTag, LocalDate inicio) throws IOException {
        LocalDate hoje = LocalDate.now(Util.FUSO);
        Map<TipoEvento, List<Evento>> eventos = new EnumMap<>(TipoEvento.class);
        for (TipoEvento tipo : TipoEvento.values()) {
            eventos.put(tipo, fonte.eventos(tipo, inicio, hoje).stream()
                    .filter(e -> porTag.containsKey(e.tag)).collect(Collectors.toList()));
        }
        return eventos;
    }

    private static List<EventoEnvio> engajamento(Map<TipoEvento, List<Evento>> eventos, Map<String, Campanha> porTag) {
        List<EventoEnvio> novos = new ArrayList<>();
        ENGAJAMENTO.forEach((tipoNaFonte, tipo) -> {
            for (Evento e : eventos.get(tipoNaFonte)) {
                novos.add(new EventoEnvio(porTag.get(e.tag).getId(), Envio.Canal.EMAIL, tipo, Util.normalizarEmail(e.email),
                        e.data.atZoneSameInstant(Util.FUSO).toLocalDateTime(), Util.limitar(e.link, 1000), chaveUnica(tipo, e)));
            }
        });
        return novos;
    }

    // A chave impede que o mesmo evento seja gravado duas vezes. Mudar o formato duplicaria os eventos já salvos.
    private static String chaveUnica(EventoEnvio.Tipo tipo, Evento e) {
        return "b-" + Util.sha256(tipo.name() + "|" + e.messageId + "|" + e.email + "|" + e.data + "|" + e.link).substring(0, 60);
    }

    private static Map<Long, List<FalhaEntrega>> agruparFalhas(Map<TipoEvento, List<Evento>> eventos, Map<String, Campanha> porTag) {
        Map<Long, List<FalhaEntrega>> falhas = new HashMap<>();
        eventos.forEach((tipo, lista) -> {
            if (FalhaEntrega.representa(tipo)) {
                lista.forEach(e -> falhas.computeIfAbsent(porTag.get(e.tag).getId(), k -> new ArrayList<>()).add(new FalhaEntrega(tipo, e)));
            }
        });
        return falhas;
    }

    private static void registrarSincronizacao(Long idCampanha, int naoEntregues) {
        Campanha atual = CampanhaDAO.buscar(idCampanha);
        atual.setDataUltimaSincronizacao(LocalDateTime.now());
        if (naoEntregues > 0 && atual.getStatus() == Campanha.Status.ENVIADA) {
            atual.setStatus(Campanha.Status.ENVIADA_COM_FALHAS);
            atual.setErro(naoEntregues + " e-mail(s) não foram entregues pelo Brevo. Veja o motivo em \"Mensagens da campanha\".");
        }
        CampanhaDAO.salvar(atual);
    }

    private static int aplicarFalhas(Long idCampanha, List<FalhaEntrega> falhas, Set<String> entregues) {
        if (falhas.isEmpty() && entregues.isEmpty()) {
            return 0;
        }
        List<Envio> envios = CampanhaDAO.envios(idCampanha);
        IndiceFalhas indice = new IndiceFalhas(falhas, entregues, envios);
        List<Envio> alterados = new ArrayList<>();
        int naoEntregues = 0;
        for (Envio envio : envios) {
            if (!podeMudarDeSituacao(envio)) {
                continue;
            }
            FalhaEntrega falha = indice.falhaDe(envio);
            if (falha != null && envio.getStatus() == Envio.Status.ENVIADO) {
                envio.setStatus(Envio.Status.FALHOU);
                envio.setErro(Util.limitar(falha.getMotivo(), 500));
                alterados.add(envio);
                naoEntregues++;
            } else if (falha == null && envio.isNaoEntregue() && indice.foiEntregue(envio)) {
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

    private static boolean podeMudarDeSituacao(Envio envio) {
        return envio.getCanal() == Envio.Canal.EMAIL && envio.getMessageId() != null
                && (envio.getStatus() == Envio.Status.ENVIADO || envio.isNaoEntregue());
    }
}
