package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.empresa.humcomunicacao.dao.ContaDAO;
import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.service.ContaService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Sessao;
import com.empresa.humcomunicacao.web.FiltroAutenticacao;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@DisplayName("CT_002 - Componentes: autenticação (ContaService + ContaDAO + FiltroAutenticacao)")
class TrabalhoCsComponenteTest extends BancoDeTeste {

    private static final String EMAIL = "comunicacao@hum.local";
    private static final String SENHA = "Senha@2026";

    private final ContaService service = new ContaService();

    @BeforeEach
    void preparar() {
        limparTabelas();
        service.criar("Setor de Comunicação", EMAIL, SENHA);
    }

    @ParameterizedTest(name = "R{index}: e-mail=\"{0}\" senha=\"{1}\" -> autentica? {2}")
    @CsvSource(nullValues = "NULO", value = {
            "comunicacao@hum.local,       Senha@2026,  true",
            "'  COMUNICACAO@HUM.LOCAL ',  Senha@2026,  true",
            "comunicacao@hum.local,       senha@2026,  false",
            "comunicacao@hum.local,       errada123,   false",
            "outra@hum.local,             Senha@2026,  false",
            "'',                          Senha@2026,  false",
            "comunicacao@hum.local,       '',          false",
            "NULO,                        NULO,        false"
    })
    void tabelaDeDecisaoDoLogin(String email, String senha, boolean autentica) {
        Conta conta = service.autenticar(email, senha);
        assertEquals(autentica, conta != null);
        if (autentica) {
            assertEquals(EMAIL, conta.getEmail());
            assertNotNull(conta.getDataUltimoAcesso(), "login bem-sucedido registra o último acesso");
        }
    }

    @Test
    void senhaFicaSoComoHashComSal() {
        Conta salva = ContaDAO.buscarPorEmail(EMAIL);
        assertEquals(32, salva.getSenhaHash().length, "PBKDF2 de 256 bits");
        assertEquals(16, salva.getSenhaSal().length);
        assertFalse(new String(salva.getSenhaHash()).contains(SENHA));

        Conta outra = service.criar("Outra pessoa", "outra@hum.local", SENHA);
        assertFalse(Arrays.equals(salva.getSenhaHash(), outra.getSenhaHash()), "mesma senha, sal diferente, hash diferente");
    }

    @Test
    void tamanhoMinimoDaSenha() {
        assertThrows(RegraNegocioException.class, () -> service.criar("Limite", "limite7@hum.local", "1234567"));
        assertNotNull(service.criar("Limite", "limite8@hum.local", "12345678"));
        assertNotNull(service.autenticar("limite8@hum.local", "12345678"));
    }

    @Test
    void naoCriaContaDuplicadaIgnorandoCaixa() {
        assertThrows(RegraNegocioException.class, () -> service.criar("Duplicada", "Comunicacao@HUM.local", "outraSenha1"));
    }

    @ParameterizedTest(name = "F{index}: {0} logado={1} -> {2}")
    @CsvSource({
            "/index.zul,          false, /login.zul",
            "/zul/campanhas.zul,  false, /login.zul",
            "/zul/contatos.zul,   false, /login.zul",
            "/login.zul,          false, LIBERADO",
            "/descadastro.zul,    false, LIBERADO",
            "/redefinirSenha.zul, false, LIBERADO",
            "/index.zul,          true,  LIBERADO",
            "/zul/campanhas.zul,  true,  LIBERADO"
    })
    void filtroDeAutenticacao(String caminho, boolean logado, String esperado) throws Exception {
        List<String> redirecionamentos = new ArrayList<>();
        boolean[] liberado = {false};

        Map<String, Object> atributos = new HashMap<>();
        if (logado) {
            atributos.put(Sessao.ATRIBUTO_USUARIO, new Sessao.Usuario(service.autenticar(EMAIL, SENHA)));
        }
        HttpSession sessao = dubles(HttpSession.class, (nome, args) ->
                "getAttribute".equals(nome) ? atributos.get(args[0]) : null);
        HttpServletRequest request = dubles(HttpServletRequest.class, (nome, args) -> {
            switch (nome) {
                case "getRequestURI": return caminho;
                case "getContextPath": return "";
                case "getSession": return logado ? sessao : null;
                default: return null;
            }
        });
        HttpServletResponse response = dubles(HttpServletResponse.class, (nome, args) -> {
            if ("sendRedirect".equals(nome)) {
                redirecionamentos.add((String) args[0]);
            }
            return null;
        });
        FilterChain chain = (req, resp) -> liberado[0] = true;

        new FiltroAutenticacao().doFilter(request, response, chain);

        if ("LIBERADO".equals(esperado)) {
            assertTrue(liberado[0]);
            assertTrue(redirecionamentos.isEmpty());
        } else {
            assertFalse(liberado[0]);
            assertEquals(List.of(esperado), redirecionamentos);
        }
    }

    interface Resposta {
        Object responder(String metodo, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T dubles(Class<T> tipo, Resposta resposta) {
        return (T) Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo},
                (proxy, metodo, args) -> {
                    Object r = resposta.responder(metodo.getName(), args == null ? new Object[0] : args);
                    if (r == null && metodo.getReturnType() == boolean.class) {
                        return false;
                    }
                    if (r == null && metodo.getReturnType() == int.class) {
                        return 0;
                    }
                    if (r == null && metodo.getReturnType() == long.class) {
                        return 0L;
                    }
                    return r;
                });
    }
}
