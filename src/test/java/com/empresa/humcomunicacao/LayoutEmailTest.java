package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.ImagemEmail;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.EnvioTeste;
import com.empresa.humcomunicacao.service.ImagemEmailService;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.mensagem.MontadorEmail;
import com.empresa.humcomunicacao.util.Config;

class LayoutEmailTest extends BancoDeTeste {

    private static final String LAYOUT = "<style>@media (max-width:620px){.hum-coluna{display:block}}</style>"
            + "<table><tr><td>Vacina da <b>gripe</b><img src=\"/imagens-email/abc.png\"/>"
            + "<a href=\"https://hum.uem.br/vacina\">Saiba mais</a></td></tr>"
            + "<tr><td>" + LayoutEmail.MARCA_RODAPE + "</td></tr></table>";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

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
        contatos.cadastrar("52998224725", "Ana", null, "ana@uem.br", null);
        contatos.cadastrar("11144477735", "Bruno", null, "bruno@uem.br", null);
        contatos.cadastrar("39053344705", "Carla", "(44) 98888-0002", null, null);
    }

    private Campanha comLayout(boolean whats) {
        Campanha c = new Campanha();
        c.setTitulo("Vacinação");
        c.setAssunto("Vacina da gripe");
        c.setTodosSegmentos(true);
        c.setCanalWhatsapp(whats);
        service.definirLayoutEmail(c, LAYOUT, "{\"pages\":[]}");
        return c;
    }

    @Test
    void emailSaiComOLayoutEORodapeNoLugarDaMarca() {
        service.enviarAgora(comLayout(false), "t");
        assertEquals(2, email.recebidas.size());
        String html = email.recebidas.get(0).getHtml();
        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.contains("<title>Vacina da gripe</title>"));
        assertTrue(html.contains("Vacina da <b>gripe</b>"));
        assertFalse(html.contains(LayoutEmail.MARCA_RODAPE));
        assertTrue(html.contains("<td>Você recebe esta mensagem"));
        assertTrue(html.contains("descadastro.zul?t="));
    }

    @Test
    void cadaDestinatarioRecebeOProprioDescadastro() {
        service.enviarAgora(comLayout(false), "t");
        String primeiro = email.recebidas.get(0).getHtml();
        String segundo = email.recebidas.get(1).getHtml();
        assertNotEquals(token(primeiro), token(segundo));
    }

    private static String token(String html) {
        return html.replaceAll("(?s).*descadastro\\.zul\\?t=([^\"]+)\".*", "$1");
    }

    @Test
    void imagensDoSistemaGanhamEnderecoCompleto() {
        String base = Config.urlBase();
        String html = LayoutEmail.documento("<img src=\"/imagens-email/a.png\"/><img src=\"/img/logo-hum.png\"/>"
                + "<td style=\"background-image:url(&quot;/imagens-email/b.png&quot;)\"></td>"
                + "<img src=\"https://site.com/imagens-email/c.png\"/><p>Veja /img/ aqui</p>", "T", "#");
        assertTrue(html.contains("src=\"" + base + "/imagens-email/a.png\""));
        assertTrue(html.contains("src=\"" + base + "/img/logo-hum.png\""));
        assertTrue(html.contains("url(&quot;" + base + "/imagens-email/b.png&quot;)"));
        assertTrue(html.contains("src=\"https://site.com/imagens-email/c.png\""));
        assertTrue(html.contains("<p>Veja /img/ aqui</p>"));
    }

    @Test
    void previaNaTelaNaoDependeDoEnderecoPublico() {
        String html = LayoutEmail.previa(LAYOUT, "T");
        assertTrue(html.contains("src=\"/imagens-email/abc.png\""));
        assertTrue(html.contains("Não quero mais receber estas mensagens"));
    }

    @Test
    void semAMarcaORodapeEntraMesmoAssim() {
        String html = LayoutEmail.documento("<p>Sem marca</p>", "T", "https://hum/d?t=1");
        assertTrue(html.contains("Sem marca"));
        assertTrue(html.contains("href=\"https://hum/d?t=1\""));
        assertTrue(html.indexOf("Sem marca") < html.indexOf("href=\"https://hum/d?t=1\""));
    }

    @Test
    void documentoCompletoRecebeORodapeAntesDoFimDoCorpo() {
        String html = LayoutEmail.documento("<html><body><p>Oi</p></BODY></html>", "T", "#");
        assertTrue(html.startsWith("<html>"));
        assertEquals(1, html.split("<html", -1).length - 1);
        assertTrue(html.indexOf("Não quero mais receber") < html.indexOf("</BODY>"));
    }

    @Test
    void estilosDoLayoutVaoParaOCabecalho() {
        String html = LayoutEmail.documento(LAYOUT, "T", "#");
        assertTrue(html.indexOf("@media") < html.indexOf("</head>"));
        assertEquals(1, html.split("@media", -1).length - 1);
    }

    @Test
    void assuntoEscapadoNoTitulo() {
        assertTrue(LayoutEmail.documento("<p>x</p>", "A & <B>", "#").contains("<title>A &amp; &lt;B&gt;</title>"));
    }

    @Test
    void semLayoutContinuaOLayoutPadrao() {
        Campanha c = comLayout(false);
        service.removerLayoutEmail(c);
        assertFalse(c.isTemLayoutEmail());
        c.setConteudo("Começa segunda.");
        c.setLinkNoticia("https://hum.uem.br/vacina");
        String html = MontadorEmail.html(c, "https://hum/d");
        assertTrue(html.contains("Começa segunda."));
        assertTrue(html.contains("Ler a notícia completa"));
        assertTrue(html.contains("Não quero mais receber estas mensagens"));
    }

    @Test
    void versaoEmTextoSemMensagemVemDoLayout() {
        String texto = MontadorEmail.texto(comLayout(false), "https://hum/d");
        assertTrue(texto.contains("Vacina da *gripe*"));
        assertTrue(texto.contains("Saiba mais (https://hum.uem.br/vacina)"));
        assertTrue(texto.endsWith("Para não receber mais estas mensagens: https://hum/d"));
        assertFalse(texto.contains("@media"));
        assertFalse(texto.contains("HUM_RODAPE"));
    }

    @Test
    void versaoEmTextoUsaAMensagemQuandoExiste() {
        Campanha c = comLayout(false);
        c.setConteudo("Resumo escrito à mão.");
        String texto = MontadorEmail.texto(c, "https://hum/d");
        assertTrue(texto.contains("Resumo escrito à mão."));
        assertFalse(texto.contains("gripe*"));
    }

    @Test
    void whatsappRecebeOTextoENaoOLayout() {
        Campanha c = comLayout(true);
        c.setConteudo("Resumo para o WhatsApp.");
        service.enviarAgora(c, "t");
        CanalEnvio.Mensagem m = whatsapp.recebidas.get(0);
        assertTrue(m.getTexto().contains("Resumo para o WhatsApp."));
        assertFalse(m.getTexto().contains("Saiba mais"));
        assertNull(m.getHtml());
    }

    @Test
    void layoutDispensaMensagemSoSemWhatsapp() {
        assertEquals(Campanha.Status.AGENDADA, service.enviarAgora(comLayout(false), "t").getStatus());
        RegraNegocioException erro = assertThrows(RegraNegocioException.class, () -> service.enviarAgora(comLayout(true), "t"));
        assertTrue(erro.getMessage().contains("WhatsApp"));
    }

    @Test
    void layoutInvalidoNaoEntraNaCampanha() {
        Campanha c = new Campanha();
        assertThrows(RegraNegocioException.class, () -> service.definirLayoutEmail(c, "   ", "{}"));
        assertThrows(RegraNegocioException.class, () -> service.definirLayoutEmail(c, "<img alt=\"x\" src=\"data:image/png;base64,AAAA\"/>", "{}"));
        assertThrows(RegraNegocioException.class, () -> service.definirLayoutEmail(c, "<p>" + "x".repeat(1_000_001) + "</p>", "{}"));
        assertThrows(RegraNegocioException.class, () -> service.definirLayoutEmail(c, "<p>x</p>", "x".repeat(2_000_001)));
        assertFalse(c.isTemLayoutEmail());
    }

    @Test
    void avisaQuandoOGmailPodeCortar() {
        assertFalse(LayoutEmail.grandeParaGmail(LAYOUT));
        assertTrue(LayoutEmail.grandeParaGmail("x".repeat(102_401)));
    }

    @Test
    void rascunhoGuardaLayoutEProjetoGrandes() {
        String html = "<p>Acentuação çãé</p>" + "x".repeat(300_000);
        String projeto = "{\"a\":\"" + "é".repeat(300_000) + "\"}";
        Campanha c = new Campanha();
        c.setTitulo("Grande");
        service.definirLayoutEmail(c, html, projeto);
        Long id = service.salvarRascunho(c, "t").getId();
        Campanha lida = service.buscar(id);
        assertEquals(html, lida.getEmailHtml());
        assertEquals(projeto, lida.getEmailProjeto());
    }

    @Test
    void cloneLevaOLayout() {
        Campanha enviada = service.enviarAgora(comLayout(false), "t");
        Campanha copia = service.clonar(enviada.getId(), "t");
        assertEquals(LAYOUT, copia.getEmailHtml());
        assertEquals("{\"pages\":[]}", copia.getEmailProjeto());
    }

    @Test
    void emailDeTesteMandaOQueEstaNaTelaSemSalvarNada() {
        Campanha c = comLayout(false);
        assertTrue(EnvioTeste.porEmail(c, " kawa@uem.br ").isSucesso());
        CanalEnvio.Mensagem m = email.recebidas.get(0);
        assertEquals("kawa@uem.br", m.getDestino());
        assertEquals("[Teste] Vacina da gripe", m.getAssunto());
        assertTrue(m.getHtml().contains("Vacina da <b>gripe</b>"));
        assertTrue(m.getHtml().contains("descadastro.zul?t=teste"));
        assertNull(c.getId());
        assertTrue(service.listar(null, null).isEmpty());
    }

    @Test
    void emailDeTesteValida() {
        assertThrows(RegraNegocioException.class, () -> EnvioTeste.porEmail(comLayout(false), "x"));
        Campanha vazia = new Campanha();
        assertThrows(RegraNegocioException.class, () -> EnvioTeste.porEmail(vazia, "kawa@uem.br"));
        assertTrue(email.recebidas.isEmpty());
    }

    @Test
    void imagemFicaGuardadaEApareceNaGaleria() {
        ImagemEmailService imagens = new ImagemEmailService();
        ImagemEmail salva = imagens.salvar("C:\\fotos\\<vacina>.png", PNG, "kawa@uem.br");
        assertTrue(salva.getEndereco().matches("/imagens-email/[0-9a-f-]{36}\\.png"));
        ImagemEmail lida = imagens.buscar(salva.getId());
        assertArrayEquals(PNG, lida.getConteudo());
        assertEquals("image/png", lida.getTipo());
        assertEquals("_vacina_.png", lida.getNome());
        assertEquals("kawa@uem.br", lida.getCriadoPor());
        assertNotNull(lida.getDataCriacao());
        ImagemEmail daGaleria = imagens.recentes().get(0);
        assertEquals(salva.getEndereco(), daGaleria.getEndereco());
        assertNull(daGaleria.getConteudo());
    }

    @ParameterizedTest
    @CsvSource({"foto.jpg,FF D8 FF E0,.jpg", "anim.gif,47 49 46 38 39 61,.gif"})
    void outrosFormatosAceitos(String nome, String assinatura, String extensao) {
        List<Byte> bytes = new ArrayList<>();
        for (String b : assinatura.split(" ")) {
            bytes.add((byte) Integer.parseInt(b, 16));
        }
        byte[] arquivo = new byte[bytes.size()];
        for (int i = 0; i < arquivo.length; i++) {
            arquivo[i] = bytes.get(i);
        }
        assertTrue(new ImagemEmailService().salvar(nome, arquivo, "t").getEndereco().endsWith(extensao));
    }

    @Test
    void arquivoQueNaoEImagemEhRecusado() {
        ImagemEmailService imagens = new ImagemEmailService();
        assertThrows(RegraNegocioException.class, () -> imagens.salvar("a.png", new byte[0], "t"));
        assertThrows(RegraNegocioException.class, () -> imagens.salvar("a.png", null, "t"));
        assertThrows(RegraNegocioException.class, () -> imagens.salvar("a.png", "<svg onload=\"x\"/>".getBytes(), "t"));
        byte[] grande = new byte[ImagemEmail.TAMANHO_MAXIMO + 1];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);
        assertThrows(RegraNegocioException.class, () -> imagens.salvar("a.png", grande, "t"));
        assertTrue(imagens.recentes().isEmpty());
    }

    @Test
    void brevoDivideOLotePelaQuantidadeEPeloTamanho() {
        HttpFalso http = new HttpFalso();
        Brevo brevo = new Brevo(http, "xkeysib-teste", "hum@uem.br", "HUM");
        List<CanalEnvio.Mensagem> poucas = new ArrayList<>();
        for (long i = 0; i < 120; i++) {
            poucas.add(new CanalEnvio.Mensagem(i, "a" + i + "@b.com", "A", "Assunto", "<p>oi</p>", "oi"));
        }
        assertEquals(120, brevo.enviar(poucas, "t").size());
        assertEquals(3, http.pedidos.size());

        http.pedidos.clear();
        String grande = "x".repeat(3_000_000);
        List<CanalEnvio.Mensagem> grandes = new ArrayList<>();
        for (long i = 0; i < 3; i++) {
            grandes.add(new CanalEnvio.Mensagem(i, "a" + i + "@b.com", "A", "Assunto", grande, "oi"));
        }
        assertEquals(3, brevo.enviar(grandes, "t").size());
        assertEquals(3, http.pedidos.size());
    }

    @ParameterizedTest
    @CsvSource({
        "http://localhost:8080,false", "http://127.0.0.1:8080,false", "http://192.168.0.10,false", "http://10.1.2.3:8080,false",
        "http://172.20.0.1,false", "https://hum.uem.br,true", "https://abc.trycloudflare.com,true", "http://172.32.0.1,true"
    })
    void reconheceEnderecoPublico(String url, boolean publico) {
        String anterior = System.getProperty("HUM_URL_BASE");
        System.setProperty("HUM_URL_BASE", url);
        try {
            assertEquals(publico, Config.urlBasePublica());
        } finally {
            if (anterior == null) {
                System.clearProperty("HUM_URL_BASE");
            } else {
                System.setProperty("HUM_URL_BASE", anterior);
            }
        }
    }
}
