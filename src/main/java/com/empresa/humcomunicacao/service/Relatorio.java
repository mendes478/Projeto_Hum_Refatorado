package com.empresa.humcomunicacao.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.util.Util;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

public final class Relatorio {

    private static final Color VERDE = new Color(0x33, 0xa2, 0x6b);

    private Relatorio() {
    }

    public static String nomeArquivo(Campanha c, String extensao) {
        return "relatorio-hum-" + (c == null ? "periodo" : "campanha-" + c.getId()) + "." + extensao;
    }

    static List<String[]> indicadores(Campanha c, Metricas.Resumo r) {
        List<String[]> l = new ArrayList<>();
        if (c != null) {
            l.add(new String[]{"Campanha", c.getTitulo()});
            l.add(new String[]{"Canais", c.getDescricaoCanais()});
            l.add(new String[]{"Público", c.getDescricaoPublico()});
            l.add(new String[]{"Situação", c.getStatus().getDescricao()});
            l.add(new String[]{"Enviada em", Util.dataHora(c.getDataEnvio())});
        } else {
            l.add(new String[]{"Campanhas no período", String.valueOf(r.getCampanhas())});
        }
        l.add(new String[]{"Contatos alcançados", String.valueOf(r.getContatosAlcancados())});
        l.add(new String[]{"E-mails enviados", String.valueOf(r.getEnviadosEmail())});
        l.add(new String[]{"WhatsApps enviados", String.valueOf(r.getEnviadosWhatsapp())});
        l.add(new String[]{"Falhas de envio", String.valueOf(r.getFalhas())});
        l.add(new String[]{"E-mails entregues", String.valueOf(r.getEntregues())});
        l.add(new String[]{"Aberturas únicas de e-mail", String.valueOf(r.getAberturasUnicas())});
        l.add(new String[]{"Taxa de abertura", r.getTaxaAberturaFormatada()});
        l.add(new String[]{"Cliques", String.valueOf(r.getCliques())});
        l.add(new String[]{"Cliques vindos do WhatsApp", String.valueOf(r.getCliquesWhatsapp())});
        l.add(new String[]{"Taxa de cliques", r.getTaxaCliquesFormatada()});
        l.add(new String[]{"Horário de maior engajamento", r.getHoraPicoFormatada()});
        l.add(new String[]{"Relatório gerado em", Util.dataHora(LocalDateTime.now())});
        return l;
    }

    public static byte[] excel(Campanha c, Metricas.Resumo r) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            CellStyle titulo = wb.createCellStyle();
            Font negrito = wb.createFont();
            negrito.setBold(true);
            negrito.setColor(IndexedColors.WHITE.getIndex());
            titulo.setFont(negrito);
            titulo.setFillForegroundColor(IndexedColors.SEA_GREEN.getIndex());
            titulo.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Sheet resumo = wb.createSheet("Resumo");
            linha(resumo, 0, titulo, "Indicador", "Valor");
            int i = 1;
            for (String[] l : indicadores(c, r)) {
                linha(resumo, i++, null, l[0], l[1]);
            }
            resumo.setColumnWidth(0, 40 * 256);
            resumo.setColumnWidth(1, 50 * 256);

            Sheet horas = wb.createSheet("Engajamento por hora");
            linha(horas, 0, titulo, "Hora", "Aberturas + cliques");
            i = 1;
            for (Metricas.Barra b : r.getFaixasHorarias()) {
                Row row = horas.createRow(i++);
                row.createCell(0).setCellValue(b.getRotulo());
                row.createCell(1).setCellValue(b.getValor());
            }

            Sheet links = wb.createSheet("Links mais clicados");
            linha(links, 0, titulo, "Link", "Cliques", "% dos cliques");
            i = 1;
            for (Metricas.LinkClicado l : r.getLinks()) {
                Row row = links.createRow(i++);
                row.createCell(0).setCellValue(l.getLink());
                row.createCell(1).setCellValue(l.getCliques());
                row.createCell(2).setCellValue(Math.round(l.getPercentual() * 10) / 10.0);
            }
            links.setColumnWidth(0, 70 * 256);

            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gerar o Excel", e);
        }
    }

    private static void linha(Sheet aba, int indice, CellStyle estilo, String... valores) {
        Row row = aba.createRow(indice);
        for (int i = 0; i < valores.length; i++) {
            row.createCell(i).setCellValue(valores[i]);
            if (estilo != null) {
                row.getCell(i).setCellStyle(estilo);
            }
        }
    }

    public static byte[] pdf(Campanha c, Metricas.Resumo r) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, saida);
            doc.open();
            com.lowagie.text.Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
            com.lowagie.text.Font branco = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            com.lowagie.text.Font subtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            doc.add(new Paragraph("HUM Comunicação — Relatório de impacto", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, VERDE)));
            doc.add(new Paragraph(c != null ? c.getTitulo() : "Visão geral do período", subtitulo));
            doc.add(new Paragraph(" "));

            PdfPTable tabela = new PdfPTable(new float[]{3, 2});
            tabela.setWidthPercentage(100);
            celula(tabela, "Indicador", branco, VERDE);
            celula(tabela, "Valor", branco, VERDE);
            for (String[] l : indicadores(c, r)) {
                celula(tabela, l[0], normal, null);
                celula(tabela, l[1], normal, null);
            }
            doc.add(tabela);

            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Engajamento por hora (aberturas + cliques)", subtitulo));
            PdfPTable horas = new PdfPTable(new float[]{1, 1, 4});
            horas.setWidthPercentage(100);
            for (Metricas.Barra b : r.getFaixasHorarias()) {
                if (b.getValor() > 0) {
                    celula(horas, b.getRotulo(), normal, null);
                    celula(horas, String.valueOf(b.getValor()), normal, null);
                    horas.addCell(barra(b.getAltura()));
                }
            }
            if (!r.isTemEngajamento()) {
                PdfPCell vazio = new PdfPCell(new Phrase("Ainda não há aberturas ou cliques registrados.", normal));
                vazio.setColspan(3);
                horas.addCell(vazio);
            }
            doc.add(horas);

            if (!r.getLinks().isEmpty()) {
                doc.add(new Paragraph(" "));
                doc.add(new Paragraph("Links mais clicados", subtitulo));
                PdfPTable links = new PdfPTable(new float[]{5, 1, 1});
                links.setWidthPercentage(100);
                celula(links, "Link", branco, VERDE);
                celula(links, "Cliques", branco, VERDE);
                celula(links, "%", branco, VERDE);
                for (Metricas.LinkClicado l : r.getLinks()) {
                    float alfa = (float) Math.min(1.0, 0.15 + l.getPercentual() / 100.0);
                    Color calor = new Color(1f - 0.6f * alfa, 1f - 0.2f * alfa, 1f - 0.5f * alfa);
                    celula(links, l.getLink(), normal, calor);
                    celula(links, String.valueOf(l.getCliques()), normal, calor);
                    celula(links, String.format("%.1f", l.getPercentual()), normal, calor);
                }
                doc.add(links);
            }
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Relatório sem dados pessoais de receptores (LGPD).",
                    FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY)));
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar o PDF", e);
        } finally {
            doc.close();
        }
        return saida.toByteArray();
    }

    private static PdfPCell barra(int percentual) {
        int p = Math.max(1, Math.min(99, percentual));
        PdfPTable interna = new PdfPTable(new float[]{p, 100 - p});
        interna.setWidthPercentage(100);
        PdfPCell cheia = new PdfPCell(new Phrase(" "));
        cheia.setBackgroundColor(VERDE);
        cheia.setBorder(0);
        PdfPCell vazia = new PdfPCell(new Phrase(" "));
        vazia.setBorder(0);
        interna.addCell(cheia);
        interna.addCell(vazia);
        PdfPCell externa = new PdfPCell(interna);
        externa.setPadding(4);
        return externa;
    }

    private static void celula(PdfPTable tabela, String texto, com.lowagie.text.Font fonte, Color fundo) {
        PdfPCell cell = new PdfPCell(new Phrase(texto == null ? "" : texto, fonte));
        cell.setPadding(5);
        if (fundo != null) {
            cell.setBackgroundColor(fundo);
        }
        tabela.addCell(cell);
    }
}
