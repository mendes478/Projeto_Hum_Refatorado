package com.empresa.humcomunicacao.service.relatorio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.empresa.humcomunicacao.service.ResumoMetricas;

public class RelatorioExcel implements ExportadorRelatorio {

    @Override
    public String getTipoConteudo() { return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; }

    @Override
    public String getExtensao() { return "xlsx"; }

    @Override
    public byte[] gerar(DadosRelatorio dados) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            CellStyle titulo = estiloTitulo(wb);
            escreverIndicadores(wb.createSheet("Resumo"), titulo, dados.getIndicadores());
            escreverHoras(wb.createSheet("Engajamento por hora"), titulo, dados.getResumo().getFaixasHorarias());
            escreverLinks(wb.createSheet("Links mais clicados"), titulo, dados.getResumo().getLinks());
            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gerar o Excel", e);
        }
    }

    private static void escreverIndicadores(Sheet aba, CellStyle titulo, List<Indicador> indicadores) {
        escreverTitulos(aba, titulo, "Indicador", "Valor");
        int i = 1;
        for (Indicador indicador : indicadores) {
            Row linha = aba.createRow(i++);
            linha.createCell(0).setCellValue(indicador.getNome());
            linha.createCell(1).setCellValue(indicador.getValor());
        }
        aba.setColumnWidth(0, 40 * 256);
        aba.setColumnWidth(1, 50 * 256);
    }

    private static void escreverHoras(Sheet aba, CellStyle titulo, List<ResumoMetricas.Barra> horas) {
        escreverTitulos(aba, titulo, "Hora", "Aberturas + cliques");
        int i = 1;
        for (ResumoMetricas.Barra hora : horas) {
            Row linha = aba.createRow(i++);
            linha.createCell(0).setCellValue(hora.getRotulo());
            linha.createCell(1).setCellValue(hora.getValor());
        }
    }

    private static void escreverLinks(Sheet aba, CellStyle titulo, List<ResumoMetricas.LinkClicado> links) {
        escreverTitulos(aba, titulo, "Link", "Cliques", "% dos cliques");
        int i = 1;
        for (ResumoMetricas.LinkClicado link : links) {
            Row linha = aba.createRow(i++);
            linha.createCell(0).setCellValue(link.getLink());
            linha.createCell(1).setCellValue(link.getCliques());
            linha.createCell(2).setCellValue(Math.round(link.getPercentual() * 10) / 10.0);
        }
        aba.setColumnWidth(0, 70 * 256);
    }

    private static void escreverTitulos(Sheet aba, CellStyle estilo, String... titulos) {
        Row linha = aba.createRow(0);
        for (int i = 0; i < titulos.length; i++) {
            linha.createCell(i).setCellValue(titulos[i]);
            linha.getCell(i).setCellStyle(estilo);
        }
    }

    private static CellStyle estiloTitulo(Workbook wb) {
        Font negrito = wb.createFont();
        negrito.setBold(true);
        negrito.setColor(IndexedColors.WHITE.getIndex());
        CellStyle estilo = wb.createCellStyle();
        estilo.setFont(negrito);
        estilo.setFillForegroundColor(IndexedColors.SEA_GREEN.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return estilo;
    }
}
