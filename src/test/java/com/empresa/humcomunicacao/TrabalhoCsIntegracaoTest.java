package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.dao.ContaDAO;
import com.empresa.humcomunicacao.integracao.Brevo;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.util.Config;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@DisplayName("CT_003 - Integração: disparo de e-mail pelo Brevo com registro dos envios")
class TrabalhoCsIntegracaoTest extends BancoDeTeste {

    private final ObjectMapper json = new ObjectMapper();
    private final CampanhaService campanhas = new CampanhaService();
    private final ContatoService contatos = new ContatoService();
    private HttpFalso http;
    private CanalFalso whatsapp;

    @BeforeEach
    void preparar() {
        limparTabelas();
        http = new HttpFalso();
        whatsapp = new CanalFalso();
        Config.usarCanais(new Brevo(http, "xkeysib-chave-de-teste", "comunicacao@hum.local", "HUM Comunicação"), whatsapp);
        contatos.cadastrar("52998224725", "Maria Teste", null, "maria.teste@exemplo.com", null);
        contatos.cadastrar("11144477735", "João Teste", null, "joao.teste@exemplo.com", null);
    }

    private Campanha campanha() {
        Campanha c = new Campanha();
        c.setTitulo("Vacinação contra Influenza 2026");
        c.setAssunto("Comunicado Interno – Campanha de Vacinação contra Influenza 2026");
        c.setConteudo("Prezados colaboradores, a campanha de vacinação ocorrerá de 03/11 a 14/11 no ambulatório do HUM.");
        c.setLinkNoticia("https://hum.uem.br/vacinacao");
        c.setCanalEmail(true);
        c.setCanalWhatsapp(false);
        c.setTodosSegmentos(true);
        return c;
    }

    @Test
    void enviaPeloBrevoERegistraEnvios() throws Exception {
        Campanha c = campanhas.enviarAgora(campanha(), "teste");

        assertEquals(1, http.pedidos.size(), "2 destinatários cabem em um lote");
        String[] pedido = http.pedidos.get(0);
        assertEquals("POST", pedido[0]);
        assertEquals("https://api.brevo.com/v3/smtp/email", pedido[1]);
        assertTrue(pedido[3].contains("api-key=xkeysib-chave-de-teste"));

        JsonNode corpo = json.readTree(pedido[2]);
        assertEquals("comunicacao@hum.local", corpo.path("sender").path("email").asText());
        assertEquals("hum-campanha-" + c.getId(), corpo.path("tags").get(0).asText());
        JsonNode versoes = corpo.path("messageVersions");
        assertEquals(2, versoes.size());
        for (JsonNode v : versoes) {
            assertEquals(1, v.path("to").size(), "LGPD: cada mensagem tem um único destinatário");
            assertTrue(v.path("htmlContent").asText().contains("descadastro.zul?t="));
            assertTrue(v.path("textContent").asText().contains("descadastro.zul?t="));
            assertEquals("Comunicado Interno – Campanha de Vacinação contra Influenza 2026", v.path("subject").asText());
        }
        assertNotEquals(versoes.get(0).path("htmlContent").asText(), versoes.get(1).path("htmlContent").asText(),
                "cada destinatário tem o próprio link de descadastro");

        Campanha enviada = campanhas.buscar(c.getId());
        assertEquals(Campanha.Status.ENVIADA, enviada.getStatus());
        assertNotNull(enviada.getDataEnvio());
        List<Envio> envios = campanhas.envios(c.getId());
        assertEquals(2, envios.size());
        assertTrue(envios.stream().allMatch(e -> e.getStatus() == Envio.Status.ENVIADO && e.getCanal() == Envio.Canal.EMAIL));
        assertEquals(List.of("<a@brevo>", "<b@brevo>"),
                envios.stream().map(Envio::getMessageId).sorted().collect(Collectors.toList()));
    }

    @Test
    void brevoRecusaRequisicao400() {
        http.responder = url -> new CanalEnvio.Resposta(400, "{\"code\":\"invalid_parameter\",\"message\":\"email is not valid in to\"}");
        Campanha c = campanhas.enviarAgora(campanha(), "teste");

        Campanha r = campanhas.buscar(c.getId());
        assertEquals(Campanha.Status.FALHOU, r.getStatus());
        assertTrue(r.getErro().contains("Brevo respondeu 400"));
        assertTrue(campanhas.envios(c.getId()).stream().allMatch(e -> e.getStatus() == Envio.Status.FALHOU));
        assertTrue(ContaDAO.notificacoes(5).stream().anyMatch(n -> n.getMensagem().contains("falhou")));
    }

    @Test
    void chaveInvalida401() {
        http.responder = url -> new CanalEnvio.Resposta(401, "{\"code\":\"unauthorized\",\"message\":\"Key not found\"}");
        Campanha c = campanhas.enviarAgora(campanha(), "teste");
        assertEquals(Campanha.Status.FALHOU, campanhas.buscar(c.getId()).getStatus());
        assertTrue(campanhas.envios(c.getId()).get(0).getErro().contains("401"));
    }

    @Test
    void falhaDeRede() {
        Config.usarCanais(new Brevo((m, u, h, b) -> { throw new IOException("Connection timed out"); },
                "xkeysib-chave-de-teste", "comunicacao@hum.local", "HUM"), whatsapp);
        Campanha c = campanhas.enviarAgora(campanha(), "teste");
        assertEquals(Campanha.Status.FALHOU, campanhas.buscar(c.getId()).getStatus());
        assertTrue(campanhas.envios(c.getId()).get(0).getErro().contains("Falha de comunicação com o Brevo"));
    }

    private static String cpfValido(int base) {
        for (int dv = 0; dv < 100; dv++) {
            String cpf = String.format("%09d%02d", base, dv);
            if (com.empresa.humcomunicacao.util.Util.cpfValido(cpf)) {
                return cpf;
            }
        }
        throw new IllegalStateException("Sem dígito verificador para " + base);
    }

    @Test
    void cinquentaEUmDestinatariosViramDoisLotes() throws Exception {
        limparTabelas();
        for (int i = 0; i < 51; i++) {
            contatos.cadastrar(cpfValido(900000000 + i), "Contato " + i, null, "contato" + i + "@exemplo.com", null);
        }
        http.responder = url -> {
            String corpo = http.pedidos.get(http.pedidos.size() - 1)[2];
            int n = corpo.split("\"to\"").length - 1;
            StringBuilder ids = new StringBuilder("{\"messageIds\":[");
            for (int i = 0; i < n; i++) {
                ids.append(i == 0 ? "" : ",").append("\"<m").append(http.pedidos.size()).append('-').append(i).append("@brevo>\"");
            }
            return new CanalEnvio.Resposta(201, ids.append("]}").toString());
        };
        Campanha c = campanhas.enviarAgora(campanha(), "teste");

        assertEquals(2, http.pedidos.size());
        assertEquals(50, json.readTree(http.pedidos.get(0)[2]).path("messageVersions").size());
        assertEquals(1, json.readTree(http.pedidos.get(1)[2]).path("messageVersions").size());
        List<Envio> envios = campanhas.envios(c.getId());
        assertEquals(51, envios.size());
        assertTrue(envios.stream().allMatch(e -> e.getStatus() == Envio.Status.ENVIADO && e.getMessageId() != null));
    }

    @Test
    void umEmailMalFormadoNaoDerrubaOsOutros() {
        // o cadastro já recusa esse endereço; simula um contato antigo, gravado antes da validação
        com.empresa.humcomunicacao.model.Contato carla = new com.empresa.humcomunicacao.model.Contato();
        carla.setCPF("39053344705");
        carla.setNome("Carla Teste");
        carla.adicionarEmail("carla..teste@exemplo.com");
        com.empresa.humcomunicacao.dao.ContatoDAO.salvar(carla);
        // a API do Brevo recusa a requisição inteira quando um endereço é inválido
        http.responder = url -> {
            String corpo = http.pedidos.get(http.pedidos.size() - 1)[2];
            return corpo.contains("carla..teste")
                    ? new CanalEnvio.Resposta(400, "{\"code\":\"invalid_parameter\",\"message\":\"email is not valid in to\"}")
                    : new CanalEnvio.Resposta(201, "{\"messageIds\":[\"<a@brevo>\",\"<b@brevo>\"]}");
        };
        Campanha c = campanhas.enviarAgora(campanha(), "teste");

        long enviados = campanhas.envios(c.getId()).stream().filter(e -> e.getStatus() == Envio.Status.ENVIADO).count();
        assertEquals(2, enviados, "Maria e João têm e-mails válidos e deveriam receber");
    }
}
