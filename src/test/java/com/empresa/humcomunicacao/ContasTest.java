package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Config;

class ContasTest extends BancoDeTeste {

    private final ContaService service = new ContaService();

    @BeforeEach
    void limpar() {
        limparTabelas();
    }

    @Test
    void criaContaInicialUmaVez() {
        assertTrue(service.garantirContaInicial());
        assertFalse(service.garantirContaInicial());
        assertNotNull(service.autenticar("admin@hum.local", "hum@2026"));
        assertNull(service.autenticar("admin@hum.local", "errada"));
        assertTrue(ContaService.notificacoes().stream().anyMatch(n -> n.getMensagem().contains("senha padrão")));
    }

    @Test
    void chamadasSimultaneasCriamUmaContaInicialSo() throws Exception {
        int chamadas = 8;
        ExecutorService threads = Executors.newFixedThreadPool(chamadas);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (int i = 0; i < chamadas; i++) {
                resultados.add(threads.submit(() -> {
                    largada.await();
                    return new ContaService().garantirContaInicial();
                }));
            }
            largada.countDown();
            int criadas = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(2, TimeUnit.MINUTES)) {
                    criadas++;
                }
            }
            assertEquals(1, criadas);
            assertEquals(1, service.listar().size());
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    void alteraDadosDaConta() {
        Conta c = service.criar("Ana", "ana@uem.br", "senhaForte1");
        assertThrows(RegraNegocioException.class, () -> service.criar("Outra", "ANA@uem.br", "senhaForte1"));
        service.alterarNome(c.getId(), "Ana Paula");
        service.alterarEmail(c.getId(), "anapaula@uem.br");
        assertThrows(RegraNegocioException.class, () -> service.alterarSenha(c.getId(), "errada", "novaSenha1", "novaSenha1"));
        service.alterarSenha(c.getId(), "senhaForte1", "novaSenha1", "novaSenha1");
        assertEquals("Ana Paula", service.autenticar("anapaula@uem.br", "novaSenha1").getNome());
        assertThrows(RegraNegocioException.class, () -> service.remover(c.getId(), c.getId()));
    }

    @Test
    void recuperaSenhaPeloLinkEnviado() {
        CanalFalso email = new CanalFalso();
        Config.usarCanais(email, null);
        service.criar("Ana", "ana@uem.br", "senhaForte1");
        service.solicitarRecuperacao("ana@uem.br");
        String texto = email.recebidas.get(0).getTexto();
        String token = texto.substring(texto.indexOf("t=") + 2).trim();
        assertTrue(service.tokenRecuperacaoValido(token));
        service.redefinirSenha(token, "outraSenha9", "outraSenha9");
        assertFalse(service.tokenRecuperacaoValido(token));
        assertNotNull(service.autenticar("ana@uem.br", "outraSenha9"));
    }

    @Test
    void notificacoes() {
        ContaService.notificar("Olá");
        assertEquals(1, ContaService.notificacoesNaoLidas());
        ContaService.marcarNotificacoesLidas();
        assertEquals(0, ContaService.notificacoesNaoLidas());
        assertEquals(1, ContaService.notificacoes().size());
    }
}
