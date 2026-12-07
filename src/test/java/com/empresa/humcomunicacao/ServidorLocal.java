package com.empresa.humcomunicacao;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.catalina.startup.Tomcat;

import com.empresa.humcomunicacao.dao.Dao;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.util.Config;

public final class ServidorLocal {

    private ServidorLocal() {
    }

    public static void main(String[] args) throws Exception {
        lerEnv(Path.of(".env"));
        int porta = Config.lerInteiro("HUM_PORTA", 8080);
        System.setProperty("HUM_DB_URL", "jdbc:h2:file:./.hum-local/banco;MODE=DB2");
        System.setProperty("HUM_DB_DRIVER", "org.h2.Driver");
        System.setProperty("HUM_DB_DIALETO", "org.hibernate.dialect.H2Dialect");
        System.setProperty("HUM_DB_USUARIO", "sa");
        System.setProperty("HUM_DB_SENHA", "sa");
        System.setProperty("HUM_DB_DDL", "update");
        System.setProperty("HUM_URL_BASE", Config.ler("HUM_URL_BASE", "http://localhost:" + porta));
        System.setProperty("HUM_AGENDADOR_ATIVO", "true");

        new ContaService().garantirContaInicial();
        ContatoService contatos = new ContatoService();
        Path planilha = Path.of("contatos.csv");
        if (Files.exists(planilha) && contatos.contar(null, null, null) == 0) {
            System.out.println(contatos.importar(Files.readAllBytes(planilha), "contatos.csv", false).getMensagem());
        }

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(Files.createTempDirectory("hum-tomcat").toFile().getAbsolutePath());
        tomcat.setPort(porta);
        ClassLoader carregador = ServidorLocal.class.getClassLoader();
        Thread.currentThread().setContextClassLoader(carregador);
        tomcat.getEngine().setParentClassLoader(carregador);
        tomcat.addWebapp("", new File("src/main/webapp").getAbsolutePath()).setParentClassLoader(carregador);
        tomcat.getConnector();
        tomcat.start();
        System.out.println("\n=== HUM Comunicação em http://localhost:" + porta + "  (admin@hum.local / hum@2026)");
        System.out.println("=== E-mail: " + Config.canalEmail().getNome() + " | WhatsApp: " + Config.canalWhatsapp().getNome() + "\n");
        tomcat.getServer().await();
        Dao.fechar();
    }

    private static void lerEnv(Path arquivo) throws Exception {
        if (!Files.exists(arquivo)) {
            return;
        }
        for (String linha : Files.readAllLines(arquivo, StandardCharsets.UTF_8)) {
            int i = linha.indexOf('=');
            if (linha.trim().startsWith("#") || i <= 0) {
                continue;
            }
            String chave = linha.substring(0, i).trim();
            String valor = linha.substring(i + 1).trim();
            if (!chave.startsWith("HUM_DB") && !valor.isEmpty() && System.getProperty(chave) == null) {
                System.setProperty(chave, valor);
            }
        }
    }
}
