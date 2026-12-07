package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.EventoEnvio;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.Metricas;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.service.SincronizacaoEventos;
import com.empresa.humcomunicacao.service.relatorio.DadosRelatorio;
import com.empresa.humcomunicacao.service.relatorio.RelatorioExcel;
import com.empresa.humcomunicacao.service.relatorio.RelatorioPdf;
import com.empresa.humcomunicacao.util.Config;

class MetricasTest extends BancoDeTeste {

    private final Metricas metricas = new Metricas();
    private Campanha campanha;

    @BeforeEach
    void preparar() {
        limparTabelas();
        ContatoService contatos = new ContatoService();
        contatos.cadastrar("52998224725", "Ana", "(44) 99999-0001", "ana@uem.br", null);
        contatos.cadastrar("11144477735", "Bruno", null, "bruno@uem.br", null);
        Campanha c = new Campanha();
        c.setTitulo("Boletim");
        c.setAssunto("Boletim");
        c.setConteudo("Notícias");
        c.setLinkNoticia("https://hum.uem.br/boletim");
        c.setTodosSegmentos(true);
        c.setCanalWhatsapp(true);
        campanha = new CampanhaService().enviarAgora(c, "t");
    }

    @Test
    void cliqueRastreadoEntraNasMetricas() {
        Envio whats = CampanhaDAO.envios(campanha.getId()).stream().filter(e -> e.getCanal() == Envio.Canal.WHATSAPP).findFirst().get();
        assertEquals("https://hum.uem.br/boletim", metricas.registrarClique(whats.getTokenRastreio()));
        assertNull(metricas.registrarClique("inexistente"));
        ResumoMetricas r = metricas.resumoDaCampanha(campanha.getId());
        assertEquals(1, r.getCliques());
        assertEquals(1, r.getCliquesWhatsapp());
        assertEquals(2, r.getContatosAlcancados());
        assertFalse(r.getMapaCalor().isEmpty());
    }

    @Test
    void sincronizaEventosDoBrevoSemDuplicar() throws Exception {
        HttpFalso http = new HttpFalso();
        String data = LocalDateTime.now().withNano(0) + "-03:00";
        http.responder = url -> {
            String tipo = url.contains("event=opened") ? "opened" : url.contains("event=clicks") ? "clicks" : "delivered";
            return new CanalEnvio.Resposta(200, "{\"events\":[{\"email\":\"bruno@uem.br\",\"date\":\"" + data
                    + "\",\"messageId\":\"<1>\",\"event\":\"" + tipo + "\",\"tag\":\"" + campanha.getTag()
                    + "\",\"link\":\"https://hum.uem.br/boletim\"},{\"email\":\"x@y.z\",\"date\":\"" + data + "\",\"tag\":\"outra\"}]}");
        };
        Config.usarBrevo(new Brevo(http, "xkeysib-x", "hum@uem.br", "HUM"));
        assertEquals(3, new SincronizacaoEventos().sincronizar());
        assertEquals(0, new SincronizacaoEventos().sincronizar());
        ResumoMetricas r = metricas.resumoDaCampanha(campanha.getId());
        assertEquals(1, r.getEntregues());
        assertEquals(1, r.getAberturas());
        assertEquals(100.0, r.getTaxaAbertura(), 0.01);
    }

    @Test
    void resumoDoPeriodoSomaCampanhas() {
        CampanhaDAO.registrarEventos(List.of(new EventoEnvio(campanha.getId(), Envio.Canal.EMAIL, EventoEnvio.Tipo.ABERTURA,
                "bruno@uem.br", LocalDateTime.now().minusDays(1).withHour(9), null, "k1")));
        ResumoMetricas r = metricas.resumoDoPeriodo(LocalDateTime.now().minusDays(7), LocalDateTime.now().plusMinutes(1));
        assertEquals(1, r.getCampanhas());
        assertEquals(2, r.getTotalEnviados());
        assertEquals(9, r.getHoraPico());
        assertEquals(8, r.getFaixasTresHoras().size());
        assertEquals(1, metricas.ultimasEnviadas(5).size());
    }

    private List<Envio> emailsComoEnviadosPeloBrevo() {
        List<Envio> emails = new java.util.ArrayList<>();
        for (Envio e : CampanhaDAO.envios(campanha.getId())) {
            if (e.getCanal() == Envio.Canal.EMAIL) {
                e.setStatus(Envio.Status.ENVIADO);
                e.setMessageId("<m" + e.getId() + "@smtp-relay.mailin.fr>");
                emails.add(e);
            }
        }
        CampanhaDAO.salvarEnvios(emails);
        Campanha c = CampanhaDAO.buscar(campanha.getId());
        c.setStatus(Campanha.Status.ENVIADA);
        CampanhaDAO.salvar(c);
        return emails;
    }

    private void brevoResponde(java.util.Map<String, String> eventosPorTipo) {
        HttpFalso http = new HttpFalso();
        http.responder = url -> {
            String tipo = url.replaceAll(".*[?&]event=([A-Za-z]+).*", "$1");
            return new CanalEnvio.Resposta(200, "{\"events\":[" + eventosPorTipo.getOrDefault(tipo, "") + "]}");
        };
        Config.usarBrevo(new Brevo(http, "xkeysib-x", "hum@uem.br", "HUM"));
    }

    private String evento(Envio envio, String messageId, String motivo, int minutos) {
        return "{\"email\":\"" + envio.getDestino().toUpperCase() + "\",\"date\":\""
                + LocalDateTime.now().withNano(0).plusMinutes(minutos) + "-03:00\",\"messageId\":\"" + messageId
                + "\",\"tag\":\"" + campanha.getTag() + "\"" + (motivo == null ? "" : ",\"reason\":\"" + motivo + "\"") + "}";
    }

    @Test
    void hardBounceMarcaEnvioComoNaoEntregueComMotivo() throws Exception {
        List<Envio> emails = emailsComoEnviadosPeloBrevo();
        Envio bruno = emails.stream().filter(e -> e.getDestino().equals("bruno@uem.br")).findFirst().get();
        long enviadosAntes = metricas.resumoDaCampanha(campanha.getId()).getEnviadosEmail();
        brevoResponde(java.util.Map.of("hardBounces", evento(bruno, bruno.getMessageId(), "550 5.1.1 User unknown", 0)));

        assertEquals(1, new SincronizacaoEventos().sincronizar());
        assertEquals(0, new SincronizacaoEventos().sincronizar(), "não deve contar o mesmo bounce duas vezes");

        Envio depois = CampanhaDAO.envios(campanha.getId()).stream().filter(e -> e.getId().equals(bruno.getId())).findFirst().get();
        assertEquals(Envio.Status.FALHOU, depois.getStatus());
        assertTrue(depois.isNaoEntregue());
        assertEquals("Não entregue", depois.getSituacao());
        assertTrue(depois.getErro().contains("hard bounce"));
        assertTrue(depois.getErro().contains("550 5.1.1 User unknown"));

        ResumoMetricas r = metricas.resumoDaCampanha(campanha.getId());
        assertEquals(1, r.getFalhas());
        assertEquals(enviadosAntes - 1, r.getEnviadosEmail(), "não entregue não conta como enviado nas taxas");
        assertEquals(Campanha.Status.ENVIADA_COM_FALHAS, CampanhaDAO.buscar(campanha.getId()).getStatus());
        emails.stream().filter(e -> !e.getId().equals(bruno.getId())).forEach(e ->
                assertEquals(Envio.Status.ENVIADO, CampanhaDAO.envios(campanha.getId()).stream()
                        .filter(x -> x.getId().equals(e.getId())).findFirst().get().getStatus()));
    }

    @Test
    void eventoSemMessageIdConhecidoUsaOEmailDaCampanha() throws Exception {
        Envio bruno = emailsComoEnviadosPeloBrevo().stream().filter(e -> e.getDestino().equals("bruno@uem.br")).findFirst().get();
        brevoResponde(java.util.Map.of("blocked", evento(bruno, "<outro@brevo>", null, 0)));
        assertEquals(1, new SincronizacaoEventos().sincronizar());
        Envio depois = CampanhaDAO.envios(campanha.getId()).stream().filter(e -> e.getId().equals(bruno.getId())).findFirst().get();
        assertTrue(depois.isNaoEntregue());
        assertTrue(depois.getErro().startsWith("Bloqueado pelo Brevo"));
    }

    @Test
    void softBounceSeguidoDeEntregaContinuaEnviado() throws Exception {
        Envio bruno = emailsComoEnviadosPeloBrevo().stream().filter(e -> e.getDestino().equals("bruno@uem.br")).findFirst().get();
        String semSinais = bruno.getMessageId().substring(1, bruno.getMessageId().length() - 1);
        brevoResponde(java.util.Map.of("softBounces", evento(bruno, bruno.getMessageId(), "mailbox full", 0)));
        new SincronizacaoEventos().sincronizar();
        assertTrue(CampanhaDAO.envios(campanha.getId()).stream().anyMatch(e -> e.getId().equals(bruno.getId()) && e.isNaoEntregue()));

        brevoResponde(java.util.Map.of("softBounces", evento(bruno, bruno.getMessageId(), "mailbox full", 0),
                "delivered", evento(bruno, semSinais, null, 5)));
        new SincronizacaoEventos().sincronizar();
        Envio depois = CampanhaDAO.envios(campanha.getId()).stream().filter(e -> e.getId().equals(bruno.getId())).findFirst().get();
        assertEquals(Envio.Status.ENVIADO, depois.getStatus());
        assertNull(depois.getErro());
        assertEquals("Enviado", depois.getSituacao());
    }

    @Test
    void falhaNoEnvioSemMessageIdContinuaComoFalhou() {
        Envio e = new Envio();
        e.setStatus(Envio.Status.FALHOU);
        e.setErro("Brevo respondeu 400");
        assertFalse(e.isNaoEntregue());
        assertEquals("Falhou", e.getSituacao());
    }

    @Test
    void exportaPdfEExcel() {
        ResumoMetricas r = metricas.resumoDaCampanha(campanha.getId());
        byte[] pdf = new RelatorioPdf().gerar(new DadosRelatorio(campanha, r));
        byte[] xlsx = new RelatorioExcel().gerar(new DadosRelatorio(null, r));
        assertEquals("%PDF", new String(pdf, 0, 4));
        assertEquals('P', xlsx[0]);
        assertTrue(new RelatorioPdf().nomeArquivo(new DadosRelatorio(campanha, r)).endsWith(".pdf"));
        assertTrue(ResumoMetricas.eixoRedondo(430) >= 430);
    }
}
