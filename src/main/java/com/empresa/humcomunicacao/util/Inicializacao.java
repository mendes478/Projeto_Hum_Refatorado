package com.empresa.humcomunicacao.util;

import java.util.logging.Logger;

import com.empresa.humcomunicacao.dao.Dao;
import com.empresa.humcomunicacao.service.Agendador;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.ContatoService;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

public class Inicializacao implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(Inicializacao.class.getName());

    private Thread tarefa;

    @Override
    public void contextInitialized(ServletContextEvent evento) {
        tarefa = new Thread(this::esperarBanco, "hum-inicializacao");
        tarefa.setDaemon(true);
        tarefa.start();
    }

    private void esperarBanco() {
        for (int tentativa = 1; tentativa <= 60; tentativa++) {
            try {
                new ContatoService().criarSegmentosPadrao();
                new ContaService().garantirContaInicial();
                if (Config.lerBooleano("HUM_AGENDADOR_ATIVO", true)) {
                    Agendador.iniciar();
                }
                LOG.info("Banco conectado; aplicação pronta.");
                return;
            } catch (Throwable e) {
                LOG.warning("Banco ainda indisponível (tentativa " + tentativa + "): " + e.getMessage());
                Dao.fechar();
                try {
                    Thread.sleep(15_000);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent evento) {
        if (tarefa != null) {
            tarefa.interrupt();
        }
        Agendador.parar();
        Dao.fechar();
    }
}
