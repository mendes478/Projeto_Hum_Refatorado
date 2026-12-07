package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.integracao.InChats;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.Disparo;
import com.empresa.humcomunicacao.service.EnvioTeste;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.mensagem.ConteudoCampanha;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;
import com.empresa.humcomunicacao.util.Config;

class CampanhasTest extends BancoDeTeste {

    private final CampanhaService service = new CampanhaService();
    private CanalFalso email;
    private CanalFalso whatsapp;

    @BeforeEach
    void preparar() {
        limparTabelas();
        email = new CanalFalso();
        whatsapp = new CanalFalso();
        Config.usarCanais(email, whatsapp);
        ContatoService contatos = new ContatoService();
        contatos.cadastrar("52998224725", "Ana", "(44) 99999-0001", "ana@uem.br", null);
        contatos.cadastrar("11144477735", "Bruno", null, "bruno@uem.br", null);
        contatos.cadastrar("39053344705", "Carla", "(44) 98888-0002", null, null);
    }

    private Campanha nova(boolean whats) {
        Campanha c = new Campanha();
        c.setTitulo("Vacinação");
        c.setAssunto("Vacina da gripe");
        c.setConteudo("Começa segunda.");
        c.setLinkNoticia("https://hum.uem.br/vacina");
        c.setTodosSegmentos(true);
        c.setCanalWhatsapp(whats);
        return c;
    }

    @Test
    void enviaCadaContatoPorUmCanal() {
        Campanha c = service.enviarAgora(nova(true), "teste");
        Campanha enviada = service.buscar(c.getId());
        assertEquals(Campanha.Status.ENVIADA, enviada.getStatus());
        assertEquals(1, email.recebidas.size());
        assertEquals(2, whatsapp.recebidas.size());
        assertTrue(whatsapp.recebidas.get(0).getTexto().contains("/r/"));
        assertTrue(email.recebidas.get(0).getHtml().contains("descadastro.zul"));
    }

    @Test
    void mensagemDoWhatsappTemAssuntoLinksRastreadosEDescadastro() {
        Campanha c = nova(true);
        c.setConteudo("<p>Começa <b>segunda</b>.</p><p>Inscrições: <a href=\"https://hum.uem.br/inscricao\">formulário</a>"
                + "<br/>Mapa: https://hum.uem.br/mapa.</p><p>Mais em https://hum.uem.br/vacina</p>");
        String texto = MontadorWhatsapp.texto(c, "https://hum.local/r/TOKEN", null, "https://hum.local/descadastro.zul?t=ABC");
        assertEquals("*Vacina da gripe*\n\n"
                + "Começa *segunda*.\n\n"
                + "Inscrições: formulário (https://hum.local/r/TOKEN/1)\n"
                + "Mapa: https://hum.local/r/TOKEN/2.\n\n"
                + "Mais em https://hum.local/r/TOKEN\n\n"
                + "Leia a notícia completa: https://hum.local/r/TOKEN\n\n"
                + "_HUM Comunicação · Hospital Universitário Regional de Maringá_\n"
                + LayoutEmail.AVISO_DADOS + "\n"
                + "Para não receber mais estas mensagens: https://hum.local/descadastro.zul?t=ABC", texto);
        assertEquals(List.of("https://hum.uem.br/vacina", "https://hum.uem.br/inscricao", "https://hum.uem.br/mapa"),
                ConteudoCampanha.links(c));
    }

    @Test
    void cliqueEmLinkDoConteudoDoWhatsappRedirecionaEContaNasMetricas() {
        Campanha c = nova(true);
        c.setConteudo("Começa segunda. Inscrições em https://hum.uem.br/inscricao");
        c = service.enviarAgora(c, "teste");
        CanalEnvio.Mensagem m = whatsapp.recebidas.get(0);
        assertTrue(m.getTexto().startsWith("*Vacina da gripe*\n\n"));
        assertTrue(m.getTexto().contains("descadastro.zul?t="));
        assertFalse(m.getTexto().contains("https://hum.uem.br/inscricao"));
        String token = m.getTexto().replaceAll("(?s).*/r/([0-9a-f-]{36})/1.*", "$1");
        com.empresa.humcomunicacao.service.Metricas metricas = new com.empresa.humcomunicacao.service.Metricas();
        assertEquals("https://hum.uem.br/inscricao", metricas.registrarClique(token, 1));
        assertEquals("https://hum.uem.br/vacina", metricas.registrarClique(token, 0));
        assertNull(metricas.registrarClique(token, 5));
        assertEquals(2, metricas.resumoDaCampanha(c.getId()).getCliquesWhatsapp());
    }

    @Test
    void conteudoEmTextoPuroNaoMuda() {
        assertEquals("Linha 1\nLinha 2 < 3", ConteudoCampanha.textoSimples("  Linha 1\r\nLinha 2 < 3 "));
    }

    @Test
    void preferirEmailMudaODivisao() {
        Campanha c = nova(true);
        c.setCanalPrioritario(Envio.Canal.EMAIL);
        service.enviarAgora(c, "teste");
        assertEquals(2, email.recebidas.size());
        assertEquals(1, whatsapp.recebidas.size());
    }

    @Test
    void falhaParcialFicaRegistrada() {
        whatsapp.falhar = true;
        Campanha c = service.enviarAgora(nova(true), "teste");
        Campanha r = service.buscar(c.getId());
        assertEquals(Campanha.Status.ENVIADA_COM_FALHAS, r.getStatus());
        assertEquals(2, service.envios(c.getId()).stream().filter(e -> e.getStatus() == Envio.Status.FALHOU).count());
    }

    @Test
    void descadastradoNaoRecebe() {
        new ContatoService().descadastrar("11144477735");
        service.enviarAgora(nova(false), "teste");
        assertEquals(1, email.recebidas.size());
    }

    @Test
    void agendaCancelaClonaEExclui() {
        assertThrows(RegraNegocioException.class, () -> service.agendar(nova(false), LocalDateTime.now().minusHours(1), "t"));
        Campanha c = service.agendar(nova(false), LocalDateTime.now().plusDays(1), "t");
        assertEquals(Campanha.Status.AGENDADA, c.getStatus());
        assertEquals(Campanha.Status.RASCUNHO, service.cancelarAgendamento(c.getId()).getStatus());
        Campanha copia = service.clonar(c.getId(), "t");
        assertNotEquals(c.getId(), copia.getId());
        service.excluir(copia.getId());
        assertNull(service.buscar(copia.getId()));
    }

    @Test
    void agendadaSaiSozinhaNoHorario() {
        Campanha c = service.agendar(nova(false), LocalDateTime.now().plusMinutes(5), "t");
        assertTrue(CampanhaDAO.agendadasVencidas().isEmpty());
        c = CampanhaDAO.buscar(c.getId());
        c.setDataAgendamento(LocalDateTime.now().minusMinutes(1));
        CampanhaDAO.salvar(c);
        for (Campanha vencida : CampanhaDAO.agendadasVencidas()) {
            Disparo.disparar(vencida.getId());
        }
        assertEquals(Campanha.Status.ENVIADA, service.buscar(c.getId()).getStatus());
        assertEquals(2, email.recebidas.size());
    }

    @Test
    void cloneViraRascunhoSemData() {
        Campanha original = nova(true);
        Campanha enviada = service.enviarAgora(original, "t");
        Campanha copia = service.clonar(enviada.getId(), "t");
        assertEquals(Campanha.Status.RASCUNHO, copia.getStatus());
        assertNull(copia.getDataEnvio());
        assertNull(copia.getDataAgendamento());
        assertEquals(enviada.getTitulo(), copia.getTitulo());
        assertEquals("Vacina da gripe", copia.getAssunto());
        assertEquals("https://hum.uem.br/vacina", copia.getLinkNoticia());
        assertTrue(copia.isUsaWhatsapp());
    }

    @Test
    void mudarSegmentoNaoAlteraCampanhaEnviada() {
        ContatoService contatos = new ContatoService();
        Segmento enfermagem = contatos.salvarSegmento(null, "Enfermagem");
        contatos.adicionarSegmento("52998224725", enfermagem);
        Campanha c = nova(false);
        c.setTodosSegmentos(false);
        c.getSegmentos().add(enfermagem);
        Long id = service.enviarAgora(c, "t").getId();
        assertEquals(1, email.recebidas.size());
        assertEquals(List.of(id), contatos.campanhasComSegmento(enfermagem).stream().map(Campanha::getId).collect(Collectors.toList()));
        contatos.salvarSegmento(enfermagem, "Enfermagem UTI");
        contatos.removerSegmento(contatos.segmentos().get(0));
        Campanha depois = service.buscar(id);
        assertEquals("Enfermagem", depois.getDescricaoPublico());
        assertEquals(Campanha.Status.ENVIADA, depois.getStatus());
        assertEquals(1, service.envios(id).size());
    }

    @Test
    void naoEnviaSemConteudo() {
        Campanha c = nova(false);
        c.setConteudo("");
        assertThrows(RegraNegocioException.class, () -> service.enviarAgora(c, "t"));
    }

    @Test
    void previaContaMensagens() {
        CampanhaService.Plano p = service.previa(nova(true));
        assertEquals(3, p.getContatosAlcancados());
        assertEquals(1, p.getMensagensEmail());
        assertEquals(2, p.getMensagensWhatsapp());
    }

    @Test
    void inChatsAcusaRecusaComSuccessFalse() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200,
                "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"content\":[{\"type\":\"text\",\"text\":"
                        + "\"{\\n  \\\"success\\\": false,\\n  \\\"status\\\": \\\"CHANNEL_NOT_CONNECTED\\\"\\n}\"}]}}");
        InChats canal = new InChats(http, "mcp_teste");
        List<CanalEnvio.Resultado> r = canal.enviar(List.of(
                new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null, "x")), null);
        assertFalse(r.get(0).isSucesso());
        assertTrue(r.get(0).getErro().contains("CHANNEL_NOT_CONNECTED"));
    }

    @Test
    void inChatsChamaFerramentaDeEnvioEAcusaJanelaFechada() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200, http.pedidos.size() == 1
                ? "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"content\":[{\"type\":\"text\",\"text\":\"{\\\"ok\\\":true}\"}]}}"
                : "event: message\ndata: {\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"isError\":true,\"content\":[{\"type\":\"text\",\"text\":\"SERVICE_WINDOW_CLOSED\"}]}}\n");
        InChats canal = new InChats(http, "mcp_teste");
        List<CanalEnvio.Resultado> r = canal.enviar(List.of(
                new CanalEnvio.Mensagem(1L, "+55 44 9998-1318", "Kawã", null, null, "Olá"),
                new CanalEnvio.Mensagem(2L, "(44) 99999-0001", "Bia", null, null, "x"),
                new CanalEnvio.Mensagem(3L, "123", "Caio", null, null, "x")), null);
        assertTrue(r.get(0).isSucesso());
        assertFalse(r.get(1).isSucesso());
        assertTrue(r.get(1).getErro().contains("SERVICE_WINDOW_CLOSED"));
        assertFalse(r.get(2).isSucesso());
        assertEquals(2, http.pedidos.size());
        assertTrue(http.pedidos.get(0)[2].contains("\"phone\":\"554499981318\""));
        assertTrue(http.pedidos.get(0)[2].contains("send_text_message"));
        assertTrue(http.pedidos.get(0)[3].contains("mcptoken=mcp_teste"));
    }

    @Test
    void brevoEnviaEmLoteComTag() throws Exception {
        HttpFalso http = new HttpFalso();
        Brevo b = new Brevo(http, "xkeysib-teste", "hum@uem.br", "HUM");
        List<CanalEnvio.Resultado> r = b.enviar(List.of(
                new CanalEnvio.Mensagem(1L, "a@b.com", "A", "Assunto", "<p>oi</p>", "oi"),
                new CanalEnvio.Mensagem(2L, "c@d.com", "C", "Assunto", "<p>oi</p>", "oi")), "hum-campanha-9");
        assertEquals("<b@brevo>", r.get(1).getMessageId());
        assertTrue(http.pedidos.get(0)[2].contains("hum-campanha-9"));
        assertTrue(http.pedidos.get(0)[3].contains("xkeysib-teste"));
    }

    @Test
    void brevoReenviaUmAUmQuandoUmEnderecoDerrubaOLote() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> {
            String corpo = http.pedidos.get(http.pedidos.size() - 1)[2];
            return corpo.contains("ruim@") ? new CanalEnvio.Resposta(400, "{\"message\":\"email is not valid in to\"}")
                    : new CanalEnvio.Resposta(201, "{\"messageId\":\"<ok@brevo>\"}");
        };
        Brevo b = new Brevo(http, "xkeysib-teste", "hum@uem.br", "HUM");
        List<CanalEnvio.Resultado> r = b.enviar(List.of(
                new CanalEnvio.Mensagem(1L, "a@b.com", "A", "Assunto", "<p>oi</p>", "oi"),
                new CanalEnvio.Mensagem(2L, "ruim@d.com", "R", "Assunto", "<p>oi</p>", "oi"),
                new CanalEnvio.Mensagem(3L, "c@d.com", "C", "Assunto", "<p>oi</p>", "oi")), "hum-campanha-9");
        assertEquals(4, http.pedidos.size(), "lote recusado + 3 reenvios individuais");
        assertTrue(r.get(0).isSucesso());
        assertFalse(r.get(1).isSucesso());
        assertTrue(r.get(1).getErro().contains("400"));
        assertTrue(r.get(2).isSucesso());
    }

    @Test
    void validaPontosDoEmailEDddDoCelular() {
        assertFalse(com.empresa.humcomunicacao.util.Util.emailValido("ana..paula@uem.br"));
        assertFalse(com.empresa.humcomunicacao.util.Util.emailValido("ana.@uem.br"));
        assertTrue(com.empresa.humcomunicacao.util.Util.emailValido("ana.paula@uem.br"));
        assertFalse(com.empresa.humcomunicacao.util.Util.telefoneValido("(10) 99999-1234"));
        assertNull(com.empresa.humcomunicacao.util.Util.normalizarTelefone("+1 415 555 2671"));
        assertEquals("5544999991234", com.empresa.humcomunicacao.util.Util.normalizarTelefone("+55 44 99999-1234"));
    }

    @Test
    void brevoRecusaChaveSmtp() {
        Brevo b = new Brevo(new HttpFalso(), "xsmtpsib-abc", "hum@uem.br", "HUM");
        assertThrows(java.io.IOException.class, b::testarConexao);
    }

    @Test
    void mensagemDeTesteUsaOCanal() {
        assertTrue(EnvioTeste.doCanal(Envio.Canal.WHATSAPP, "(44) 99999-0001").isSucesso());
        assertEquals(1, whatsapp.recebidas.size());
        assertThrows(RegraNegocioException.class, () -> EnvioTeste.doCanal(Envio.Canal.EMAIL, "x"));
    }
}
