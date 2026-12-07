package com.empresa.humcomunicacao;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.empresa.humcomunicacao.integracao.FonteEventos;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.Metricas;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.empresa.humcomunicacao.service.SincronizacaoEventos;
import com.empresa.humcomunicacao.service.importacao.Planilha;
import com.empresa.humcomunicacao.service.relatorio.DadosRelatorio;
import com.empresa.humcomunicacao.service.relatorio.ExportadorRelatorio;
import com.empresa.humcomunicacao.service.relatorio.RelatorioExcel;
import com.empresa.humcomunicacao.service.relatorio.RelatorioPdf;

@DisplayName("Refatoração: contratos das abstrações criadas")
class TrabalhoCsRefatoracaoTest extends BancoDeTeste {

    /** Provedor de e-mail em memória: a sincronização não precisa conhecer o Brevo nem HTTP. */
    private static class FonteEmMemoria implements FonteEventos {
        private final String tag;
        private final boolean configurada;
        private final OffsetDateTime abertura = OffsetDateTime.now();

        FonteEmMemoria(String tag, boolean configurada) {
            this.tag = tag;
            this.configurada = configurada;
        }

        @Override
        public boolean isConfigurado() { return configurada; }

        @Override
        public List<Evento> eventos(TipoEvento tipo, LocalDate inicio, LocalDate fim) {
            return tipo == TipoEvento.ABERTURA
                    ? List.of(new Evento("ana@uem.br", abertura, "<1@x>", tag, null)) : List.of();
        }
    }

    @BeforeEach
    void preparar() {
        limparTabelas();
    }

    private Campanha enviarCampanha() {
        new ContatoService().cadastrar("52998224725", "Ana", null, "ana@uem.br", null);
        Campanha c = new Campanha();
        c.setTitulo("Boletim");
        c.setAssunto("Boletim");
        c.setConteudo("Notícias");
        c.setTodosSegmentos(true);
        return new CampanhaService().enviarAgora(c, "t");
    }

    @Test
    void sincronizacaoAceitaQualquerFonteDeEventos() throws Exception {
        Campanha c = enviarCampanha();
        SincronizacaoEventos sincronizacao = new SincronizacaoEventos(new FonteEmMemoria(c.getTag(), true));
        assertEquals(1, sincronizacao.sincronizar());
        assertEquals(0, sincronizacao.sincronizar(), "o mesmo evento não entra duas vezes");
        assertEquals(1, new Metricas().resumoDaCampanha(c.getId()).getAberturasUnicas());
    }

    @Test
    void fonteNaoConfiguradaNaoMudaNada() throws Exception {
        Campanha c = enviarCampanha();
        assertEquals(0, new SincronizacaoEventos(new FonteEmMemoria(c.getTag(), false)).sincronizar());
        assertEquals(0, new Metricas().resumoDaCampanha(c.getId()).getAberturasUnicas());
    }

    static Stream<ExportadorRelatorio> exportadores() {
        return Stream.of(new RelatorioPdf(), new RelatorioExcel());
    }

    @ParameterizedTest
    @MethodSource("exportadores")
    void todoExportadorCumpreOMesmoContrato(ExportadorRelatorio exportador) {
        Campanha c = enviarCampanha();
        DadosRelatorio daCampanha = new DadosRelatorio(c, new Metricas().resumoDaCampanha(c.getId()));
        DadosRelatorio periodoVazio = new DadosRelatorio(null, new ResumoMetricas());
        assertTrue(exportador.gerar(daCampanha).length > 0);
        assertTrue(exportador.gerar(periodoVazio).length > 0);
        assertFalse(exportador.getTipoConteudo().isBlank());
        assertEquals("relatorio-hum-campanha-" + c.getId() + "." + exportador.getExtensao(), exportador.nomeArquivo(daCampanha));
        assertEquals("relatorio-hum-periodo." + exportador.getExtensao(), exportador.nomeArquivo(periodoVazio));
    }

    @Test
    void csvEExcelProduzemAsMesmasLinhas() throws Exception {
        Planilha csv = Planilha.ler("cpf;nome;e-mail;setor\n529.982.247-25;Ana;ana@uem.br;Enfermagem".getBytes(StandardCharsets.UTF_8), "lista.csv");
        // extensão trocada de propósito: o conteúdo é que define o leitor
        Planilha excel = Planilha.ler(excel(), "lista.csv");
        for (Planilha p : List.of(csv, excel)) {
            assertEquals(1, p.getLinhas().size());
            Planilha.Linha linha = p.getLinhas().get(0);
            assertEquals("52998224725", linha.cpf);
            assertEquals("ana@uem.br", linha.email);
            assertTrue(linha.segmentos.contains("Enfermagem"));
        }
    }

    private static byte[] excel() throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            Sheet aba = wb.createSheet();
            String[][] celulas = {{"cpf", "nome", "e-mail", "setor"}, {"529.982.247-25", "Ana", "ana@uem.br", "Enfermagem"}};
            for (int i = 0; i < celulas.length; i++) {
                Row linha = aba.createRow(i);
                for (int j = 0; j < celulas[i].length; j++) {
                    linha.createCell(j).setCellValue(celulas[i][j]);
                }
            }
            wb.write(saida);
            return saida.toByteArray();
        }
    }

    @Test
    void arquivoDeUmByteERecusadoComMensagem() {
        assertThrows(RegraNegocioException.class, () -> Planilha.ler(new byte[]{'P'}, "lista.csv"));
    }
}
