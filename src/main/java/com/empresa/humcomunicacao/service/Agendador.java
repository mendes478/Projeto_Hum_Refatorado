package com.empresa.humcomunicacao.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.model.Campanha;

/** Decide quando as tarefas rodam. O envio em si é responsabilidade de {@link Disparo}. */
public final class Agendador {

    private static final Logger LOG = Logger.getLogger(Agendador.class.getName());
    private static ScheduledExecutorService executor;

    private Agendador() {
    }

    public static synchronized void iniciar() {
        if (executor != null) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "hum-agendador");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleWithFixedDelay(Agendador::verificarAgendadas, 20, 60, TimeUnit.SECONDS);
        executor.scheduleWithFixedDelay(Agendador::buscarMetricas, 1, 10, TimeUnit.MINUTES);
    }

    public static synchronized void parar() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public static synchronized void dispararAgora(Long idCampanha) {
        if (executor != null) {
            executor.execute(() -> Disparo.disparar(idCampanha));
        } else {
            Disparo.disparar(idCampanha);
        }
    }

    private static void verificarAgendadas() {
        try {
            for (Campanha c : CampanhaDAO.agendadasVencidas()) {
                Disparo.disparar(c.getId());
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Falha ao verificar campanhas agendadas", e);
        }
    }

    private static void buscarMetricas() {
        try {
            new SincronizacaoEventos().sincronizar();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Falha ao buscar métricas do Brevo", e);
        }
    }
}
