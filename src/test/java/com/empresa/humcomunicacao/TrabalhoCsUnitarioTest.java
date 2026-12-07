package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.empresa.humcomunicacao.util.Util;

@DisplayName("CT_001 - Unitário: validação de e-mail, celular e CPF (Util)")
class TrabalhoCsUnitarioTest {

    @ParameterizedTest(name = "[{index}] e-mail válido: \"{0}\"")
    @ValueSource(strings = {"ana@uem.br", "ana.paula+hum@hospital.uem.br", "  ANA@UEM.BR  ", "o'neil@uem.br", "a@b.co"})
    void emailValido(String email) {
        assertTrue(Util.emailValido(email));
    }

    @ParameterizedTest(name = "[{index}] e-mail inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"ana", "ana@", "@uem.br", "ana@uem", "ana@uem.b", "ana@@uem.br", "ana paula@uem.br"})
    void emailInvalido(String email) {
        assertFalse(Util.emailValido(email));
    }

    @ParameterizedTest(name = "[{index}] e-mail com ponto inválido: \"{0}\"")
    @ValueSource(strings = {"ana..paula@uem.br", ".ana@uem.br", "ana.@uem.br"})
    void emailComPontoForaDeLugarEInvalido(String email) {
        assertFalse(Util.emailValido(email), "endereço fora da RFC aceito pelo sistema: " + email);
    }

    @Test
    void normalizaEmail() {
        assertEquals("ana@uem.br", Util.normalizarEmail("  Ana@UEM.br "));
        assertNull(Util.normalizarEmail(null));
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource({
            "'(44) 99999-1234',     5544999991234",
            "'44999991234',         5544999991234",
            "'+55 44 99999-1234',   5544999991234",
            "'0055 44 99999 1234',  5544999991234",
            "'+55 44 9998-1318',    554499981318",
            "'(11) 98765-4321',     5511987654321"
    })
    void normalizaCelular(String entrada, String esperado) {
        assertEquals(esperado, Util.normalizarTelefone(entrada));
        assertTrue(Util.telefoneValido(entrada));
    }

    @ParameterizedTest(name = "[{index}] telefone inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"999991234", "123", "abc", "(04) 99999-1234", "554499999123456"})
    void telefoneInvalido(String telefone) {
        assertFalse(Util.telefoneValido(telefone));
    }

    @Test
    void dddInexistenteEInvalido() {
        assertTrue(Util.telefoneValido("(11) 99999-1234"), "DDD 11 existe");
        assertFalse(Util.telefoneValido("(10) 99999-1234"), "DDD 10 não existe no Brasil");
    }

    @Test
    void numeroEstrangeiroNaoViraNumeroBrasileiro() {
        String eua = "+1 415 555 2671";
        String normalizado = Util.normalizarTelefone(eua);
        assertNotEquals("5514155552671", normalizado,
                "número dos EUA foi convertido em um celular de Bauru (DDD 14)");
    }

    @Test
    void formataTelefone() {
        assertEquals("(44) 99999-1234", Util.formatarTelefone("5544999991234"));
        assertEquals("(44) 9998-1318", Util.formatarTelefone("+55 44 9998-1318"));
        assertNull(Util.formatarTelefone("123"));
    }

    @ParameterizedTest(name = "[{index}] CPF \"{0}\" válido? {1}")
    @CsvSource({
            "'529.982.247-25', true",
            "'52998224725',    true",
            "'529.982.247-24', false",
            "'111.111.111-11', false",
            "'5299822472',     false",
            "'529982247251',   false"
    })
    void validaCpf(String cpf, boolean valido) {
        assertEquals(valido, Util.cpfValido(cpf));
    }
}
