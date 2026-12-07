package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.importacao.Planilha;
import com.empresa.humcomunicacao.service.importacao.ResultadoImportacao;
import com.empresa.humcomunicacao.util.Util;

class ContatosTest extends BancoDeTeste {

    private final ContatoService service = new ContatoService();

    @BeforeEach
    void limpar() {
        limparTabelas();
    }

    @Test
    void validaCpfTelefoneEEmail() {
        assertTrue(Util.cpfValido("529.982.247-25"));
        assertFalse(Util.cpfValido("111.111.111-11"));
        assertEquals("5544999990001", Util.normalizarTelefone("(44) 99999-0001"));
        assertEquals("(44) 99999-0001", Util.formatarTelefone("44999990001"));
        assertNull(Util.normalizarTelefone("123"));
        assertTrue(Util.emailValido("ana@uem.br"));
        assertFalse(Util.emailValido("ana@"));
        assertEquals("não informado", Util.formatarCpf(Util.chaveSintetica("a@b.com", null)));
    }

    @Test
    void cadastraEditaEDescadastra() {
        Segmento s = service.salvarSegmento(null, "Enfermagem");
        service.cadastrar("529.982.247-25", "Ana", "(44) 99999-0001", "Ana@UEM.br", s);
        Contato c = service.buscarPorCpf("52998224725");
        assertEquals("ana@uem.br", c.getEmails().get(0));
        assertEquals(1, service.contatosNoSegmento(s));

        service.adicionarEmail("52998224725", "ana2@uem.br");
        service.alternarEmail("52998224725", "ana@uem.br");
        assertEquals(List.of("ana2@uem.br"), service.buscarPorCpf("52998224725").getEmailsParaEnvio());

        service.descadastrar("52998224725");
        assertTrue(service.buscarPorCpf("52998224725").isDescadastrado());
        assertEquals(1, service.contar(null, null, true));
        assertTrue(service.descadastrarPorToken(c.getTokenDescadastro()));
        service.reativar("52998224725");
        assertEquals(1, service.contar("ana", null, false));
    }

    @Test
    void recusaContatoSemMeioDeContato() {
        assertThrows(RegraNegocioException.class, () -> service.cadastrar("52998224725", "Ana", "", "", null));
        assertThrows(RegraNegocioException.class, () -> service.cadastrar("123", "Ana", "", "a@b.com", null));
    }

    @Test
    void cadastroManualRecusaCpfInvalido() {
        assertThrows(RegraNegocioException.class, () -> service.cadastrar("123.456.789-00", "Ana", "", "a@b.com", null));
        assertThrows(RegraNegocioException.class, () -> service.cadastrar("11111111111", "Ana", "", "a@b.com", null));
        assertNull(service.buscarPorCpf("12345678900"));
    }

    @Test
    void importaCsvECriaSegmentos() {
        String csv = "CPF;Nome Completo;Celular;E-mail;Setor\n"
                + "529.982.247-25;Ana;(44) 99999-0001;ana@uem.br;Enfermagem\n"
                + "111.444.777-35;Bruno;;bruno@uem.br;Farmácia\n"
                + ";;;;\n";
        ResultadoImportacao r = service.importar(csv.getBytes(StandardCharsets.UTF_8), "contatos.csv", false);
        assertEquals(2, r.getNovos());
        assertEquals(2, r.getSegmentosCriados());
        assertEquals(2, service.contar(null, null, null));
        assertNull(r.getPlanilhaRecusadas());

        service.descadastrar("52998224725");
        r = service.importar(csv.getBytes(StandardCharsets.UTF_8), "contatos.csv", true);
        assertEquals(1, r.getDescadastradosMantidos());
        assertTrue(service.buscarPorCpf("52998224725").isDescadastrado());
    }

    @Test
    void importacaoExigeCpfEUmContatoEGeraPlanilhaDasRecusadas() throws Exception {
        String csv = "CPF;Nome;Celular;E-mail;Setor\n"
                + "529.982.247-25;Ana;;ana@uem.br;Enfermagem\n"
                + "111.444.777-35;Bruno;(44) 99999-0002;;Farmácia\n"
                + ";Carla;(44) 99999-0003;carla@uem.br;Médicos\n"
                + "123.456.789-00;Diego;;diego@uem.br;Médicos\n"
                + "390.533.447-05;Eva;;;Médicos\n"
                + ";Fábio;123;fabio@;Médicos\n";
        ResultadoImportacao r = service.importar(csv.getBytes(StandardCharsets.UTF_8), "contatos.csv", false);
        assertEquals(2, r.getNovos());
        assertEquals(4, r.getRecusados());
        assertEquals(2, service.contar(null, null, null));
        assertEquals(List.of("ana@uem.br"), service.buscarPorCpf("52998224725").getEmails());
        assertEquals("(44) 99999-0002", service.buscarPorCpf("11144477735").getTelefone());

        assertNotNull(r.getPlanilhaRecusadas());
        try (org.apache.poi.ss.usermodel.Workbook wb = org.apache.poi.ss.usermodel.WorkbookFactory
                .create(new java.io.ByteArrayInputStream(r.getPlanilhaRecusadas()))) {
            org.apache.poi.ss.usermodel.Sheet aba = wb.getSheetAt(0);
            assertEquals(4, aba.getLastRowNum());
            assertEquals("CPF", aba.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Erro", aba.getRow(0).getCell(5).getStringCellValue());
            assertEquals("Carla", aba.getRow(1).getCell(1).getStringCellValue());
            assertEquals("Linha 4: CPF não informado", aba.getRow(1).getCell(5).getStringCellValue());
            assertEquals("Linha 5: CPF inválido (123.456.789-00)", aba.getRow(2).getCell(5).getStringCellValue());
            assertEquals("Linha 6: sem e-mail e sem celular (informe pelo menos um)", aba.getRow(3).getCell(5).getStringCellValue());
            assertEquals("Linha 7: CPF não informado; e-mail e celular inválidos (informe pelo menos um válido)",
                    aba.getRow(4).getCell(5).getStringCellValue());
        }
    }

    @Test
    void planilhaSemColunaCpfERecusada() {
        String csv = "nome;email\nAna;ana@uem.br\n";
        assertThrows(RegraNegocioException.class, () -> service.importar(csv.getBytes(StandardCharsets.UTF_8), "x.csv", false));
        assertEquals(0, service.contar(null, null, null));
    }

    @Test
    void substituirSemNenhumaLinhaValidaNaoApagaContatos() {
        service.importar("cpf;email\n529.982.247-25;ana@uem.br\n".getBytes(StandardCharsets.UTF_8), "a.csv", false);
        assertThrows(RegraNegocioException.class,
                () -> service.importar("cpf;email\n;bruno@uem.br\n".getBytes(StandardCharsets.UTF_8), "b.csv", true));
        assertEquals(1, service.contar(null, null, null));
    }

    @Test
    void planilhaVaziaDaErroClaro() {
        assertThrows(RegraNegocioException.class, () -> Planilha.ler(new byte[0], "x.csv"));
    }

    @Test
    void criaSegmentoComCriteriosEAdicionaPessoa() {
        Segmento s = service.salvarSegmento(null, "Enfermagem CC", "Enfermeiros do Centro Cirúrgico");
        assertEquals("Enfermeiros do Centro Cirúrgico", service.segmentos().get(0).getCriterios());
        assertThrows(RegraNegocioException.class, () -> service.salvarSegmento(null, "enfermagem cc", null));

        s = service.salvarSegmento(s, "Enfermagem do CC");
        assertEquals("Enfermeiros do Centro Cirúrgico", service.segmentos().get(0).getCriterios());

        service.cadastrar("52998224725", "Ana; Souza", "(44) 99999-0001", "ana@uem.br", null);
        service.adicionarSegmento("52998224725", s);
        assertEquals(1, service.contatosNoSegmento(s));

        String csv = new String(service.membrosCsv(s), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿cpf;nome;telefone;emails;situacao"));
        assertTrue(csv.contains("529.982.247-25;\"Ana; Souza\";(44) 99999-0001;ana@uem.br;Recebendo"));
        assertTrue(service.campanhasComSegmento(s).isEmpty());
    }

    @Test
    void removeSegmentoEContatos() {
        Segmento s = service.salvarSegmento(null, "Farmácia");
        service.cadastrar("52998224725", "Ana", null, "ana@uem.br", s);
        service.removerSegmento(s);
        assertTrue(service.buscarPorCpf("52998224725").getSegmentos().isEmpty());
        service.remover(List.of(service.buscarPorCpf("52998224725")));
        assertEquals(0, service.contar(null, null, null));
    }
}
