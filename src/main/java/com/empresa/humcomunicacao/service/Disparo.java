package com.empresa.humcomunicacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.service.mensagem.MontadorEmail;
import com.empresa.humcomunicacao.service.mensagem.MontadorMensagem;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

/** Envia uma campanha: monta as mensagens, entrega aos canais e registra o que aconteceu. */
public final class Disparo {

    private static final Logger LOG = Logger.getLogger(Disparo.class.getName());

    private static final Map<Envio.Canal, MontadorMensagem> MONTADORES = new EnumMap<>(Map.of(
            Envio.Canal.EMAIL, new MontadorEmail(),
            Envio.Canal.WHATSAPP, new MontadorWhatsapp()));

    private Disparo() {
    }

    public static boolean disparar(Long id) {
        if (!CampanhaDAO.reservarParaEnvio(id)) {
            return false;
        }
        Campanha campanha = CampanhaDAO.buscar(id);
        try {
            executar(campanha);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Falha no disparo da campanha " + id, e);
            concluir(id, Campanha.Status.FALHOU, "Erro inesperado no disparo: " + e.getMessage());
        }
        return true;
    }

    private static void executar(Campanha campanha) {
        List<Contato> contatos = ContatoDAO.destinatarios(campanha);
        ContatoDAO.garantirTokens(contatos);
        CampanhaService.Plano plano = CampanhaService.planejar(campanha, contatos);
        if (plano.getEnvios().isEmpty()) {
            concluir(campanha.getId(), Campanha.Status.FALHOU, "Nenhum destinatário com meio de contato compatível com os canais escolhidos.");
            ContaService.notificar("O envio de \"" + campanha.getTitulo() + "\" falhou: nenhum destinatário compatível");
            return;
        }
        List<Envio> envios = CampanhaDAO.salvarEnvios(plano.getEnvios());
        List<CanalEnvio.Resultado> resultados = enviar(montarMensagens(campanha, envios, contatos), campanha.getTag());
        registrarResultados(envios, resultados);
        CampanhaDAO.salvarEnvios(envios);
        encerrar(campanha, resultados);
    }

    private static Map<Envio.Canal, List<CanalEnvio.Mensagem>> montarMensagens(Campanha campanha, List<Envio> envios, List<Contato> contatos) {
        Map<String, Contato> porCpf = new HashMap<>();
        contatos.forEach(c -> porCpf.put(c.getCPF(), c));
        Map<Envio.Canal, List<CanalEnvio.Mensagem>> porCanal = new EnumMap<>(Envio.Canal.class);
        for (Envio envio : envios) {
            CanalEnvio.Mensagem mensagem = MONTADORES.get(envio.getCanal()).montar(campanha, envio, porCpf.get(envio.getCpf()));
            porCanal.computeIfAbsent(envio.getCanal(), k -> new ArrayList<>()).add(mensagem);
        }
        return porCanal;
    }

    private static List<CanalEnvio.Resultado> enviar(Map<Envio.Canal, List<CanalEnvio.Mensagem>> porCanal, String tag) {
        List<CanalEnvio.Resultado> resultados = new ArrayList<>();
        porCanal.forEach((canal, mensagens) -> resultados.addAll(Config.canal(canal).enviar(mensagens, tag)));
        return resultados;
    }

    private static void registrarResultados(List<Envio> envios, List<CanalEnvio.Resultado> resultados) {
        Map<Long, Envio> porId = new HashMap<>();
        envios.forEach(e -> porId.put(e.getId(), e));
        LocalDateTime agora = LocalDateTime.now();
        for (CanalEnvio.Resultado r : resultados) {
            Envio envio = porId.get(r.getReferencia());
            envio.setDataEnvio(agora);
            if (r.isSucesso()) {
                envio.setStatus(r.isSimulado() ? Envio.Status.SIMULADO : Envio.Status.ENVIADO);
                envio.setMessageId(Util.limitar(r.getMessageId(), 200));
            } else {
                envio.setStatus(Envio.Status.FALHOU);
                envio.setErro(Util.limitar(r.getErro(), 500));
            }
        }
    }

    private static void encerrar(Campanha campanha, List<CanalEnvio.Resultado> resultados) {
        long sucessos = resultados.stream().filter(CanalEnvio.Resultado::isSucesso).count();
        long falhas = resultados.size() - sucessos;
        if (falhas == 0) {
            concluir(campanha.getId(), Campanha.Status.ENVIADA, null);
            ContaService.notificar("Envio realizado com sucesso: \"" + campanha.getTitulo() + "\" (" + sucessos + " mensagens)");
        } else if (sucessos > 0) {
            concluir(campanha.getId(), Campanha.Status.ENVIADA_COM_FALHAS, falhas + " mensagem(ns) falharam. Ex.: " + primeiroErro(resultados));
            ContaService.notificar("Envio de \"" + campanha.getTitulo() + "\" concluído com " + falhas + " falha(s)");
        } else {
            concluir(campanha.getId(), Campanha.Status.FALHOU, "Nenhuma mensagem saiu. " + primeiroErro(resultados));
            ContaService.notificar("O envio de \"" + campanha.getTitulo() + "\" falhou");
        }
    }

    private static String primeiroErro(List<CanalEnvio.Resultado> resultados) {
        for (CanalEnvio.Resultado r : resultados) {
            if (!r.isSucesso() && r.getErro() != null) {
                return r.getErro();
            }
        }
        return null;
    }

    private static void concluir(Long id, Campanha.Status status, String erro) {
        Campanha c = CampanhaDAO.buscar(id);
        c.setPublicoEnviado(Util.limitar(c.getDescricaoPublico(), 500));
        c.setStatus(status);
        c.setDataEnvio(LocalDateTime.now());
        c.setErro(Util.limitar(erro, 1000));
        CampanhaDAO.salvar(c);
    }
}
