package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.NewsletterWeb;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Sessao;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class TelasTest extends BancoDeTeste {

    private static Tomcat tomcat;
    private static String base;
    private static HttpClient semLogin;
    private static HttpClient logado;
    private static Long idEnviada;
    private static Long idRascunho;
    private static Long idComLayout;
    private static Long idComWhatsapp;
    private static String tokenComLayout;
    private static String tokenDescadastro;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    public static class LoginDeTeste extends HttpServlet {
        private static final long serialVersionUID = 1L;

        @Override
        protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
            req.getSession(true).setAttribute(Sessao.ATRIBUTO_USUARIO,
                    new Sessao.Usuario(new ContaService().autenticar("teste@hum.br", "senhaForte1")));
            resp.getWriter().write("ok");
        }
    }

    @BeforeAll
    static void subir() throws Exception {
        Config.usarCanais(new CanalEnvio.Simulado("E-mail"), new CanalEnvio.Simulado("WhatsApp"));
        limparTabelas();
        new ContaService().criar("Teste", "teste@hum.br", "senhaForte1");
        ContatoService contatos = new ContatoService();
        contatos.cadastrar("52998224725", "Ana", "(44) 99999-0001", "ana@uem.br", null);
        tokenDescadastro = contatos.buscarPorCpf("52998224725").getTokenDescadastro();
        CampanhaService campanhas = new CampanhaService();
        Campanha c = new Campanha();
        c.setTitulo("Teste de fumaça");
        c.setAssunto("Assunto");
        c.setConteudo("Conteúdo");
        c.setLinkNoticia("https://hum.uem.br/noticia");
        c.setTodosSegmentos(true);
        idEnviada = campanhas.enviarAgora(c, "teste").getId();
        Campanha r = new Campanha();
        r.setTitulo("Rascunho");
        idRascunho = campanhas.salvarRascunho(r, "teste").getId();
        Campanha comLayout = new Campanha();
        comLayout.setTitulo("Com layout");
        campanhas.definirLayoutEmail(comLayout, "<p>Layout de teste</p>", "{}");
        idComLayout = campanhas.salvarRascunho(comLayout, "teste").getId();
        Campanha enviadaComLayout = new Campanha();
        enviadaComLayout.setTitulo("Enviada com layout");
        enviadaComLayout.setAssunto("Assunto");
        enviadaComLayout.setTodosSegmentos(true);
        campanhas.definirLayoutEmail(enviadaComLayout, "<p>Layout enviado</p>", "{}");
        tokenComLayout = campanhas.envios(campanhas.enviarAgora(enviadaComLayout, "teste").getId()).get(0).getTokenRastreio();
        Campanha comWhatsapp = new Campanha();
        comWhatsapp.setTitulo("Com WhatsApp");
        comWhatsapp.setConteudo("Texto <b>do WhatsApp</b>");
        comWhatsapp.setCanalWhatsapp(true);
        comWhatsapp.setImagemWhatsapp("/imagens-email/arte.png");
        idComWhatsapp = campanhas.salvarRascunho(comWhatsapp, "teste").getId();

        tomcat = new Tomcat();
        tomcat.setBaseDir(Files.createTempDirectory("tomcat-hum").toFile().getAbsolutePath());
        tomcat.setPort(0);
        Context ctx = tomcat.addWebapp("", new File("src/main/webapp").getAbsolutePath());
        Tomcat.addServlet(ctx, "loginDeTeste", new LoginDeTeste());
        ctx.addServletMappingDecoded("/teste-login", "loginDeTeste");
        tomcat.getConnector();
        tomcat.start();
        base = "http://localhost:" + tomcat.getConnector().getLocalPort();

        semLogin = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        logado = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        assertEquals("ok", get(logado, "/teste-login").body());
    }

    @AfterAll
    static void derrubar() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    private static HttpResponse<String> get(HttpClient cliente, String caminho) throws Exception {
        return cliente.send(HttpRequest.newBuilder(URI.create(base + caminho)).timeout(Duration.ofSeconds(60)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String abrir(HttpClient cliente, String caminho) throws Exception {
        HttpResponse<String> resp = get(cliente, caminho);
        assertEquals(200, resp.statusCode(), caminho);
        for (String erro : new String[]{"Exception", "PropertyNotFound", "MethodNotFound", "zk.error", "Unable to"}) {
            int i = resp.body().indexOf(erro);
            assertTrue(i < 0, caminho + ": " + (i < 0 ? "" : resp.body().substring(Math.max(0, i - 300), Math.min(resp.body().length(), i + 1500))));
        }
        return resp.body();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/index.zul", "/zul/contatos.zul", "/zul/segmentos.zul", "/zul/campanha.zul", "/zul/campanhas.zul",
            "/zul/relatorios.zul"})
    void telasInternasExigemLogin(String caminho) throws Exception {
        HttpResponse<String> resp = get(semLogin, caminho);
        assertEquals(302, resp.statusCode());
        assertTrue(resp.headers().firstValue("Location").orElse("").endsWith("/login.zul"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/index.zul", "/zul/contatos.zul", "/zul/contatos.zul?importar=1", "/zul/segmentos.zul", "/zul/campanha.zul",
            "/zul/campanhas.zul", "/zul/relatorios.zul"})
    void telasInternasAbrem(String caminho) throws Exception {
        abrir(logado, caminho);
    }

    @Test
    void campanhaERelatorio() throws Exception {
        abrir(logado, "/zul/campanha.zul?id=" + idRascunho);
        assertTrue(abrir(logado, "/zul/relatorios.zul?campanha=" + idEnviada).contains("Teste de fumaça"));
    }

    @Test
    void paginasPublicas() throws Exception {
        assertTrue(abrir(semLogin, "/login.zul").contains("Entrar"));
        abrir(semLogin, "/redefinirSenha.zul?t=invalido");
        String descadastro = abrir(semLogin, "/descadastro.zul?t=" + tokenDescadastro);
        assertFalse(descadastro.contains("ana@uem.br"));
        abrir(semLogin, "/descadastro.zul?t=invalido");
    }

    @Test
    void linkRastreadoInvalidoDa404() throws Exception {
        assertEquals(404, get(semLogin, "/r/nao-existe").statusCode());
    }

    @Test
    void campanhaComLayoutMostraAPreviaIsolada() throws Exception {
        String tela = abrir(logado, "/zul/campanha.zul?id=" + idComLayout);
        assertTrue(tela.contains("sandbox="));
        assertTrue(tela.contains("Layout de teste"));
    }

    @Test
    void editorEBibliotecasCarregam() throws Exception {
        for (String arquivo : new String[]{"/editor/email.js", "/editor/email.css", "/js/editor-email.js"}) {
            assertEquals(200, get(semLogin, arquivo).statusCode(), arquivo);
        }
        HttpResponse<String> pagina = get(semLogin, "/editor/email.html");
        assertEquals(200, pagina.statusCode());
        Matcher bibliotecas = Pattern.compile("/webjars/[^\"]+").matcher(pagina.body());
        int encontradas = 0;
        while (bibliotecas.find()) {
            assertEquals(200, get(semLogin, bibliotecas.group()).statusCode(), bibliotecas.group());
            encontradas++;
        }
        assertEquals(4, encontradas);
    }

    @Test
    void versaoWebDaNewsletterAbreSemLoginESemRodarScript() throws Exception {
        HttpResponse<String> pagina = get(semLogin, "/newsletter/" + tokenComLayout);
        assertEquals(200, pagina.statusCode());
        assertTrue(pagina.body().contains("Layout enviado"));
        assertTrue(pagina.body().contains("descadastro.zul?t=" + tokenDescadastro));
        String seguranca = pagina.headers().firstValue("Content-Security-Policy").orElse("");
        assertTrue(seguranca.contains("default-src 'none'"), seguranca);
        assertFalse(seguranca.contains("script"), seguranca);
        assertEquals("no-store", pagina.headers().firstValue("Cache-Control").orElse(""));
        assertEquals("no-referrer", pagina.headers().firstValue("Referrer-Policy").orElse(""));
    }

    @Test
    void paginaDoWhatsappDeTesteAbre() throws Exception {
        Campanha c = new Campanha();
        c.setAssunto("Assunto do teste");
        new CampanhaService().definirLayoutEmail(c, "<p>Layout ainda sem salvar</p>", "{}");
        HttpResponse<String> pagina = get(semLogin, "/newsletter/" + NewsletterWeb.guardarTeste(c));
        assertEquals(200, pagina.statusCode());
        assertTrue(pagina.body().contains("Layout ainda sem salvar"));
    }

    @Test
    void versaoWebInexistenteDa404() throws Exception {
        assertEquals(404, get(semLogin, "/newsletter/").statusCode());
        assertEquals(404, get(semLogin, "/newsletter/nao-existe").statusCode());
        assertEquals(404, get(semLogin, "/newsletter/00000000-0000-0000-0000-000000000000").statusCode());
    }

    @Test
    void campanhaComImagemDoWhatsappAbre() throws Exception {
        abrir(logado, "/zul/campanha.zul?id=" + idComWhatsapp);
    }

    @Test
    void envioDeImagemExigeLoginEVemDoEditor() throws Exception {
        assertEquals(401, enviarImagem(semLogin, PNG, true).statusCode());
        assertEquals(403, enviarImagem(logado, PNG, false).statusCode());
        assertEquals(401, get(semLogin, "/imagens-email/").statusCode());
    }

    @Test
    void imagemEnviadaFicaPublicaEApareceNaGaleria() throws Exception {
        HttpResponse<String> envio = enviarImagem(logado, PNG, true);
        assertEquals(200, envio.statusCode(), envio.body());
        Matcher src = Pattern.compile("\"src\":\"(/imagens-email/[^\"]+)\"").matcher(envio.body());
        assertTrue(src.find(), envio.body());

        HttpResponse<byte[]> imagem = semLogin.send(HttpRequest.newBuilder(URI.create(base + src.group(1))).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, imagem.statusCode());
        assertArrayEquals(PNG, imagem.body());
        assertEquals("image/png", imagem.headers().firstValue("Content-Type").orElse(""));
        assertTrue(imagem.headers().firstValue("Cache-Control").orElse("").contains("immutable"));

        assertTrue(get(logado, "/imagens-email/").body().contains(src.group(1)));
    }

    @Test
    void imagemRecusadaExplicaOMotivo() throws Exception {
        HttpResponse<String> texto = enviarImagem(logado, "<svg/>".getBytes(StandardCharsets.UTF_8), true);
        assertEquals(400, texto.statusCode());
        assertTrue(texto.body().contains("PNG, JPG ou GIF"));

        byte[] grande = new byte[5_400_000];
        System.arraycopy(PNG, 0, grande, 0, PNG.length);
        HttpResponse<String> excesso = enviarImagem(logado, grande, true);
        assertEquals(413, excesso.statusCode());
        assertTrue(excesso.body().contains("5 MB"));
    }

    @Test
    void imagemInexistenteDa404() throws Exception {
        assertEquals(404, get(semLogin, "/imagens-email/nao-existe.png").statusCode());
        assertEquals(404, get(semLogin, "/imagens-email/00000000-0000-0000-0000-000000000000.png").statusCode());
    }

    private static HttpResponse<String> enviarImagem(HttpClient cliente, byte[] arquivo, boolean doEditor) throws Exception {
        String fronteira = "----hum-teste";
        ByteArrayOutputStream corpo = new ByteArrayOutputStream();
        corpo.write(("--" + fronteira + "\r\nContent-Disposition: form-data; name=\"arquivo\"; filename=\"foto.png\"\r\n"
                + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corpo.write(arquivo);
        corpo.write(("\r\n--" + fronteira + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + "/imagens-email/"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "multipart/form-data; boundary=" + fronteira)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo.toByteArray()));
        if (doEditor) {
            pedido.header("X-Requested-With", "hum-editor");
        }
        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }
}
