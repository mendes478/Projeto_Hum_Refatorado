package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.integracao.InChats;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.EnvioTeste;
import com.empresa.humcomunicacao.service.ImagemEmailService;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.service.Metricas;
import com.empresa.humcomunicacao.service.NewsletterWeb;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;
import com.empresa.humcomunicacao.util.Config;

class WhatsappImagemTest extends BancoDeTeste {

    private static final String ARTE = "/imagens-email/11111111-1111-1111-1111-111111111111.png";
    private static final String LAYOUT = "<table><tr><td><img src=\"/img/logo-hum.png\"/><img src=\"" + ARTE + "\"/>"
            + "<p>Vacina da <b>gripe</b></p></td></tr><tr><td>" + LayoutEmail.MARCA_RODAPE + "</td></tr></table>";
    private static final String ENDERECO = "https://hum.uem.br";

    private final CampanhaService service = new CampanhaService();
    private CanalFalso email;
    private CanalFalso whatsapp;

    @BeforeEach
    void preparar() {
        limparTabelas();
        System.setProperty("HUM_URL_BASE", ENDERECO);
        email = new CanalFalso();
        whatsapp = new CanalFalso();
        Config.usarCanais(email, whatsapp);
        new ContatoService().cadastrar("39053344705", "Carla", "(44) 98888-0002", null, null);
    }

    @AfterEach
    void restaurar() {
        System.clearProperty("HUM_URL_BASE");
    }

    private Campanha campanha() {
        Campanha c = new Campanha();
        c.setTitulo("Vacinação");
        c.setAssunto("Vacina da gripe");
        c.setConteudo("Começa segunda.");
        c.setTodosSegmentos(true);
        c.setCanalEmail(false);
        c.setCanalWhatsapp(true);
        return c;
    }

    private Campanha comLayout() {
        Campanha c = campanha();
        service.definirLayoutEmail(c, LAYOUT, "{}");
        return c;
    }

    private String[] enviadaA(HttpFalso http, int pedido) {
        return http.pedidos.get(pedido);
    }

    @Test
    void arteVemDaPrimeiraImagemDoLayoutMenosOLogo() {
        assertEquals(ARTE, comLayout().getImagemWhatsapp());
    }

    @Test
    void imagemEscolhidaNaoETrocadaPeloLayout() {
        Campanha c = campanha();
        c.setImagemWhatsapp("/imagens-email/escolhida.jpg");
        service.definirLayoutEmail(c, LAYOUT, "{}");
        assertEquals("/imagens-email/escolhida.jpg", c.getImagemWhatsapp());
    }

    @Test
    void reconheceSoOQueServeDeArte() {
        assertNull(LayoutEmail.primeiraArte(null));
        assertNull(LayoutEmail.primeiraArte("<p>sem imagem</p>"));
        assertNull(LayoutEmail.primeiraArte("<img src=\"/img/logo-hum.png\"/>"));
        assertNull(LayoutEmail.primeiraArte("<img src=\"/imagens-email/animada.gif\"/>"));
        assertNull(LayoutEmail.primeiraArte("<img src=\"data:image/png;base64,AAAA\"/>"));
        assertEquals("/imagens-email/a.jpeg", LayoutEmail.primeiraArte("<img alt='x' src='/imagens-email/a.jpeg'/>"));
        assertEquals("https://site.com/b.png?v=2", LayoutEmail.primeiraArte("<img src=\"https://site.com/b.png?v=2\"/>"));
    }

    @Test
    void imagemDoSistemaSoVaiComEnderecoPublico() {
        Campanha c = comLayout();
        assertEquals(ENDERECO + ARTE, MontadorWhatsapp.urlImagem(c));

        System.setProperty("HUM_URL_BASE", "http://localhost:8080");
        assertNull(MontadorWhatsapp.urlImagem(c));

        c.setImagemWhatsapp("https://site.com/arte.png");
        assertEquals("https://site.com/arte.png", MontadorWhatsapp.urlImagem(c));

        c.setImagemWhatsapp(null);
        assertNull(MontadorWhatsapp.urlImagem(c));
    }

    @Test
    void imagemDoWhatsappSoPodeSerPngOuJpg() {
        ImagemEmailService imagens = new ImagemEmailService();
        byte[] gif = {'G', 'I', 'F', '8', '9', 'a', 0, 0};
        assertThrows(RegraNegocioException.class, () -> imagens.salvarParaWhatsapp("a.gif", gif, "t"));
        assertThrows(RegraNegocioException.class, () -> imagens.salvarParaWhatsapp("a.png", "texto".getBytes(), "t"));
        assertThrows(RegraNegocioException.class, () -> imagens.salvarParaWhatsapp("a.png", null, "t"));
        assertTrue(imagens.recentes().isEmpty());
        byte[] jpg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        assertTrue(imagens.salvarParaWhatsapp("a.jpg", jpg, "t").getEndereco().endsWith(".jpg"));
    }

    @Test
    void campanhaGuardaEClonaAImagem() {
        Campanha c = campanha();
        c.setImagemWhatsapp(ARTE);
        Long id = service.salvarRascunho(c, "t").getId();
        assertEquals(ARTE, service.buscar(id).getImagemWhatsapp());
        assertEquals(ARTE, service.clonar(id, "t").getImagemWhatsapp());
    }

    @Test
    void comLayoutAMensagemApontaParaAVersaoWeb() {
        Campanha c = comLayout();
        String texto = MontadorWhatsapp.texto(c, "https://h/r/T", "https://h/newsletter/T", "https://h/d");
        assertEquals("*Vacina da gripe*\n\nComeça segunda.\n\nVer a newsletter completa: https://h/newsletter/T\n\n"
                + "_HUM Comunicação · Hospital Universitário Regional de Maringá_\n" + LayoutEmail.AVISO_DADOS
                + "\nPara não receber mais estas mensagens: https://h/d", texto);
    }

    @Test
    void semLayoutNaoHaVersaoWeb() {
        String texto = MontadorWhatsapp.texto(campanha(), "https://h/r/T", "https://h/newsletter/T", "https://h/d");
        assertFalse(texto.contains("newsletter"));
    }

    @Test
    void semAssuntoNaoQuebraAPrevia() {
        Campanha c = new Campanha();
        c.setConteudo("Só o texto.");
        assertTrue(MontadorWhatsapp.texto(c, null, null, "https://h/d").startsWith("Só o texto."));
    }

    @Test
    void semRastreioOsLinksFicamComoEstao() {
        Campanha c = campanha();
        c.setLinkNoticia("https://hum.uem.br/vacina");
        c.setConteudo("Veja https://hum.uem.br/mapa.");
        String texto = MontadorWhatsapp.texto(c, null, null, "https://h/d");
        assertTrue(texto.contains("Veja https://hum.uem.br/mapa."));
        assertTrue(texto.contains("Leia a notícia completa: https://hum.uem.br/vacina"));
    }

    @Test
    void disparoLevaImagemELinkDaVersaoWeb() {
        service.enviarAgora(comLayout(), "t");
        CanalEnvio.Mensagem m = whatsapp.recebidas.get(0);
        assertEquals(ENDERECO + ARTE, m.getImagem());
        assertTrue(m.getTexto().matches("(?s).*Ver a newsletter completa: https://hum\\.uem\\.br/newsletter/[0-9a-f-]{36}.*"));
    }

    @Test
    void disparoSemEnderecoPublicoSaiSoComTexto() {
        System.setProperty("HUM_URL_BASE", "http://localhost:8080");
        service.enviarAgora(comLayout(), "t");
        CanalEnvio.Mensagem m = whatsapp.recebidas.get(0);
        assertNull(m.getImagem());
        assertTrue(m.getTexto().contains("Começa segunda."));
    }

    @Test
    void previaFormataComoOWhatsappESemDeixarHtmlPassar() {
        String html = MontadorWhatsapp.emHtml("*Título*\n_itálico_ ~riscado~ <script>x</script>\nhttps://h/d?t=a_b_c");
        assertTrue(html.startsWith("<b>Título</b><br/><i>itálico</i> <s>riscado</s> &lt;script&gt;"));
        assertFalse(html.contains("<script"));
        assertTrue(html.contains("<span class=\"link\">https://h/d?t=a_b_c</span>"));
    }

    private static String pedidoFerramenta(String[] pedido) {
        return pedido[2];
    }

    @Test
    void inChatsEnviaImagemComLegenda() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200, "{\"result\":{\"content\":[{\"type\":\"text\",\"text\":\"{\\\"ok\\\":true}\"}]}}");
        InChats canal = new InChats(http, "mcp_teste");
        List<CanalEnvio.Resultado> r = canal.enviar(List.of(new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null,
                "Olá", "https://hum.uem.br/imagens-email/a.png?x=1")), null);
        assertTrue(r.get(0).isSucesso());
        assertEquals(1, http.pedidos.size());
        String corpo = pedidoFerramenta(enviadaA(http, 0));
        assertTrue(corpo.contains("send_media_url_message"));
        assertTrue(corpo.contains("\"url\":\"https://hum.uem.br/imagens-email/a.png?x=1\""));
        assertTrue(corpo.contains("\"filename\":\"a.png\""));
        assertTrue(corpo.contains("\"caption\":\"Olá\""));
    }

    @Test
    void inChatsMandaTextoLongoEmSegundaMensagem() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200, "{\"result\":{\"content\":[{\"type\":\"text\",\"text\":\"{\\\"ok\\\":true}\"}]}}");
        InChats canal = new InChats(http, "mcp_teste");
        String longo = "x".repeat(1025);
        assertTrue(canal.enviar(List.of(new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null, longo, "https://h/a.jpg")), null).get(0).isSucesso());
        assertEquals(2, http.pedidos.size());
        assertTrue(pedidoFerramenta(enviadaA(http, 0)).contains("send_media_url_message"));
        assertFalse(pedidoFerramenta(enviadaA(http, 0)).contains("caption"));
        assertTrue(pedidoFerramenta(enviadaA(http, 1)).contains("send_text_message"));
        assertTrue(pedidoFerramenta(enviadaA(http, 1)).contains(longo));
    }

    @Test
    void inChatsMandaLegendaNoLimiteExato() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200, "{\"result\":{\"content\":[{\"type\":\"text\",\"text\":\"{\\\"ok\\\":true}\"}]}}");
        InChats canal = new InChats(http, "mcp_teste");
        canal.enviar(List.of(new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null, "x".repeat(1024), "https://h/a.jpg")), null);
        assertEquals(1, http.pedidos.size());
        assertTrue(pedidoFerramenta(enviadaA(http, 0)).contains("caption"));
    }

    @Test
    void imagemRecusadaNaoImpedeOTexto() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> {
            String corpo = http.pedidos.get(http.pedidos.size() - 1)[2];
            return new CanalEnvio.Resposta(200, corpo.contains("send_media_url_message")
                    ? "{\"result\":{\"isError\":true,\"content\":[{\"type\":\"text\",\"text\":\"URL_NOT_REACHABLE\"}]}}"
                    : "{\"result\":{\"content\":[{\"type\":\"text\",\"text\":\"{\\\"ok\\\":true}\"}]}}");
        };
        InChats canal = new InChats(http, "mcp_teste");
        CanalEnvio.Resultado r = canal.enviar(List.of(new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null, "Olá", "https://h/a.png")), null).get(0);
        assertTrue(r.isSucesso());
        assertEquals(2, http.pedidos.size());
        assertTrue(pedidoFerramenta(enviadaA(http, 1)).contains("send_text_message"));
    }

    @Test
    void janelaFechadaContinuaSendoFalha() {
        HttpFalso http = new HttpFalso();
        http.responder = url -> new CanalEnvio.Resposta(200, "{\"result\":{\"isError\":true,\"content\":[{\"type\":\"text\",\"text\":\"SERVICE_WINDOW_CLOSED\"}]}}");
        InChats canal = new InChats(http, "mcp_teste");
        CanalEnvio.Resultado r = canal.enviar(List.of(new CanalEnvio.Mensagem(1L, "(44) 99999-0001", "Bia", null, null, "Olá", "https://h/a.png")), null).get(0);
        assertFalse(r.isSucesso());
        assertTrue(r.getErro().contains("SERVICE_WINDOW_CLOSED"));
    }

    private Envio envioDe(Campanha c) {
        return CampanhaDAO.envios(c.getId()).get(0);
    }

    @Test
    void paginaMostraOLayoutEODescadastroDoDestinatario() {
        Campanha c = service.enviarAgora(comLayout(), "t");
        String token = envioDe(c).getTokenRastreio();
        String pagina = NewsletterWeb.pagina(token, true);
        assertTrue(pagina.contains("Vacina da <b>gripe</b>"));
        String descadastro = new ContatoService().buscarPorCpf("39053344705").getTokenDescadastro();
        assertTrue(pagina.contains("descadastro.zul?t=" + descadastro));
        assertTrue(pagina.contains("<meta property=\"og:title\" content=\"Vacina da gripe\"/>"));
        assertTrue(pagina.contains("<meta property=\"og:image\" content=\"" + ENDERECO + ARTE + "\"/>"));
        assertTrue(pagina.indexOf("og:title") < pagina.indexOf("</head>"));
    }

    @Test
    void abrirAPaginaEntraNasMetricasComoCliqueDoWhatsapp() {
        Campanha c = service.enviarAgora(comLayout(), "t");
        String token = envioDe(c).getTokenRastreio();
        NewsletterWeb.pagina(token, true);
        ResumoMetricas resumo = new Metricas().resumoDaCampanha(c.getId());
        assertEquals(1, resumo.getCliquesWhatsapp());
        assertEquals(List.of(ENDERECO + "/newsletter"), resumo.getLinks().stream().map(ResumoMetricas.LinkClicado::getLink).collect(Collectors.toList()));
        assertEquals(0, resumo.getAberturas());
    }

    @Test
    void roboNaoContaComoVisita() {
        Campanha c = service.enviarAgora(comLayout(), "t");
        assertNotNull(NewsletterWeb.pagina(envioDe(c).getTokenRastreio(), false));
        assertEquals(0, new Metricas().resumoDaCampanha(c.getId()).getCliques());
    }

    @Test
    void paginaSoExisteParaEnvioComLayout() {
        assertNull(NewsletterWeb.pagina("00000000-0000-0000-0000-000000000000", true));
        assertNull(NewsletterWeb.pagina("teste-00000000-0000-0000-0000-000000000000", true));
        Campanha semLayout = service.enviarAgora(campanha(), "t");
        assertNull(NewsletterWeb.pagina(envioDe(semLayout).getTokenRastreio(), true));
    }

    @Test
    void whatsappDeTesteMandaOQueEstaNaTelaComVersaoWebQueAbre() {
        Campanha c = comLayout();
        c.setLinkNoticia("https://hum.uem.br/vacina");
        assertTrue(EnvioTeste.porWhatsapp(c, "(44) 99999-0001").isSucesso());
        CanalEnvio.Mensagem m = whatsapp.recebidas.get(0);
        assertEquals(ENDERECO + ARTE, m.getImagem());
        assertTrue(m.getTexto().contains("Leia a notícia completa: https://hum.uem.br/vacina"));
        assertFalse(m.getTexto().contains("/r/"));
        assertNull(c.getId());
        assertTrue(service.listar(null, null).isEmpty());

        String token = m.getTexto().replaceAll("(?s).*/newsletter/(teste-[0-9a-f-]{36}).*", "$1");
        String pagina = NewsletterWeb.pagina(token, true);
        assertTrue(pagina.contains("Vacina da <b>gripe</b>"));
        assertTrue(pagina.contains("descadastro.zul?t=teste"));
    }

    @Test
    void whatsappDeTesteSemLayoutNaoTemVersaoWeb() {
        assertTrue(EnvioTeste.porWhatsapp(campanha(), "(44) 99999-0001").isSucesso());
        assertFalse(whatsapp.recebidas.get(0).getTexto().contains("newsletter"));
    }

    @Test
    void whatsappDeTesteValida() {
        assertThrows(RegraNegocioException.class, () -> EnvioTeste.porWhatsapp(campanha(), "123"));
        Campanha semTexto = campanha();
        semTexto.setConteudo(" ");
        assertThrows(RegraNegocioException.class, () -> EnvioTeste.porWhatsapp(semTexto, "(44) 99999-0001"));
        assertTrue(whatsapp.recebidas.isEmpty());
    }

    @Test
    void paginasDeTesteAntigasSaemDaMemoria() {
        Campanha c = comLayout();
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            tokens.add(NewsletterWeb.guardarTeste(c));
        }
        assertNull(NewsletterWeb.pagina(tokens.get(0), true));
        assertNotNull(NewsletterWeb.pagina(tokens.get(20), true));
    }
}
