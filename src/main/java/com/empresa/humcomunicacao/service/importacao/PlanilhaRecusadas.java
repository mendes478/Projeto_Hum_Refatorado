package com.empresa.humcomunicacao.service.importacao;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Gera o Excel que o gestor baixa para corrigir as linhas que não entraram. */
class PlanilhaRecusadas {

    private static final int LARGURA_COLUNA = 22 * 256;
    private static final int LARGURA_ERRO = 70 * 256;

    private final List<String> cabecalho;
    private final List<Planilha.Recusada> recusadas;
    private final int colunaErro;

    PlanilhaRecusadas(List<String> cabecalho, List<Planilha.Recusada> recusadas) {
        this.cabecalho = cabecalho;
        this.recusadas = recusadas;
        this.colunaErro = Math.max(cabecalho.size(), recusadas.stream().mapToInt(r -> r.celulas.size()).max().orElse(0));
    }

    byte[] gerar() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            Sheet aba = wb.createSheet("Linhas recusadas");
            escreverCabecalho(aba.createRow(0), estiloTitulo(wb));
            escreverLinhas(aba, estiloTexto(wb), estiloErro(wb));
            ajustarColunas(aba);
            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gerar a planilha de linhas recusadas", e);
        }
    }

    private void escreverCabecalho(Row linha, CellStyle estilo) {
        for (int i = 0; i < colunaErro; i++) {
            escrever(linha, i, i < cabecalho.size() ? cabecalho.get(i) : "", estilo);
        }
        escrever(linha, colunaErro, "Erro", estilo);
    }

    private void escreverLinhas(Sheet aba, CellStyle texto, CellStyle erro) {
        int indice = 1;
        for (Planilha.Recusada r : recusadas) {
            Row linha = aba.createRow(indice++);
            for (int i = 0; i < r.celulas.size(); i++) {
                escrever(linha, i, r.celulas.get(i), texto);
            }
            escrever(linha, colunaErro, "Linha " + r.numero + ": " + r.erro, erro);
        }
    }

    private void ajustarColunas(Sheet aba) {
        for (int i = 0; i < colunaErro; i++) {
            aba.setColumnWidth(i, LARGURA_COLUNA);
        }
        aba.setColumnWidth(colunaErro, LARGURA_ERRO);
        aba.createFreezePane(0, 1);
    }

    private static void escrever(Row linha, int coluna, String valor, CellStyle estilo) {
        Cell celula = linha.createCell(coluna);
        celula.setCellValue(valor);
        celula.setCellStyle(estilo);
    }

    private static CellStyle estiloTitulo(Workbook wb) {
        Font negrito = wb.createFont();
        negrito.setBold(true);
        CellStyle estilo = wb.createCellStyle();
        estilo.setFont(negrito);
        return estilo;
    }

    // Formato de texto: o Excel não pode transformar CPF e telefone em número.
    private static CellStyle estiloTexto(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        estilo.setDataFormat(wb.createDataFormat().getFormat("@"));
        return estilo;
    }

    private static CellStyle estiloErro(Workbook wb) {
        CellStyle estilo = wb.createCellStyle();
        estilo.setFillForegroundColor(IndexedColors.ROSE.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return estilo;
    }
}
