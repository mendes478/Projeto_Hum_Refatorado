package com.empresa.humcomunicacao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import com.empresa.humcomunicacao.dao.Dao;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.util.Config;

public abstract class BancoDeTeste {

    @BeforeAll
    static void criarBanco() {
        Dao.fechar();
        System.setProperty("HUM_DB_URL", "jdbc:h2:mem:hum-" + UUID.randomUUID() + ";MODE=DB2;DB_CLOSE_DELAY=-1");
        System.setProperty("HUM_DB_DRIVER", "org.h2.Driver");
        System.setProperty("HUM_DB_DIALETO", "org.hibernate.dialect.H2Dialect");
        System.setProperty("HUM_DB_USUARIO", "sa");
        System.setProperty("HUM_DB_SENHA", "sa");
        System.setProperty("HUM_DB_DDL", "create-drop");
    }

    @BeforeEach
    void canaisSimulados() {
        Config.usarCanais(new CanalEnvio.Simulado("E-mail"), new CanalEnvio.Simulado("WhatsApp"));
        Config.usarBrevo(null);
    }

    @AfterAll
    static void fecharBanco() {
        Dao.fechar();
        Config.usarCanais(null, null);
        Config.usarBrevo(null);
    }

    protected static void limparTabelas() {
        Dao.gravar(em -> {
            for (String t : new String[]{"Notificacao", "EventoEnvio", "Envio"}) {
                em.createQuery("delete from " + t).executeUpdate();
            }
            for (String t : new String[]{"TB_CAMPANHA_SEGMENTO", "TB_CAMPANHA_CONTATO"}) {
                em.createNativeQuery("delete from " + t).executeUpdate();
            }
            em.createQuery("delete from Campanha").executeUpdate();
            for (String t : new String[]{"TB_CONTATO_SEGMENTO", "TB_CONTATO_EMAIL", "TB_CONTATO_EMAIL_ATIVO"}) {
                em.createNativeQuery("delete from " + t).executeUpdate();
            }
            for (String t : new String[]{"Contato", "Segmento", "Conta", "ImagemEmail"}) {
                em.createQuery("delete from " + t).executeUpdate();
            }
            return null;
        });
    }

    public static class HttpFalso implements CanalEnvio.Http {
        public final List<String[]> pedidos = new ArrayList<>();
        public Function<String, CanalEnvio.Resposta> responder = url -> new CanalEnvio.Resposta(201, "{\"messageIds\":[\"<a@brevo>\",\"<b@brevo>\"]}");

        @Override
        public CanalEnvio.Resposta enviar(String metodo, String url, Map<String, String> cabecalhos, String corpo) {
            pedidos.add(new String[]{metodo, url, corpo, String.valueOf(cabecalhos)});
            return responder.apply(url);
        }
    }

    public static class CanalFalso implements CanalEnvio {
        public final List<Mensagem> recebidas = new ArrayList<>();
        public boolean falhar;

        @Override
        public String getNome() { return "Falso"; }

        @Override
        public boolean isReal() { return true; }

        @Override
        public List<Resultado> enviar(List<Mensagem> mensagens, String tag) {
            List<Resultado> r = new ArrayList<>();
            for (Mensagem m : mensagens) {
                recebidas.add(m);
                r.add(falhar ? Resultado.falha(m.getReferencia(), "recusado") : Resultado.enviado(m.getReferencia(), "id-" + m.getReferencia()));
            }
            return r;
        }
    }
}
