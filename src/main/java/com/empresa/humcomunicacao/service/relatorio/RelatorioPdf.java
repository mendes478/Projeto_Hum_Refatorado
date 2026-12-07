package com.empresa.humcomunicacao.service.relatorio;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;

import com.empresa.humcomunicacao.service.ResumoMetricas;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

public class RelatorioPdf implements ExportadorRelatorio {

    private static final Color VERDE = new Color(0x33, 0xa2, 0x6b);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 10);
    private static final Font CABECALHO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
    private static final Font SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, VERDE);
    private static final Font RODAPE = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY);

    @Override
    public String getTipoConteudo() { return "application/pdf"; }

    @Override
    public String getExtensao() { return "pdf"; }

    @Override
    public byte[] gerar(DadosRelatorio dados) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try {
            PdfWriter.getInstance(doc, saida);
            doc.open();
            doc.add(new Paragraph("HUM Comunicação — Relatório de impacto", TITULO));
            doc.add(new Paragraph(dados.getTitulo(), SUBTITULO));
            doc.add(new Paragraph(" "));
            doc.add(tabelaIndicadores(dados.getIndicadores()));
            adicionarSecao(doc, "Engajamento por hora (aberturas + cliques)", tabelaHoras(dados.getResumo()));
            if (!dados.getResumo().getLinks().isEmpty()) {
                adicionarSecao(doc, "Links mais clicados", tabelaLinks(dados.getResumo().getLinks()));
            }
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Relatório sem dados pessoais de receptores (LGPD).", RODAPE));
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar o PDF", e);
        } finally {
            doc.close();
        }
        return saida.toByteArray();
    }

    private static void adicionarSecao(Document doc, String titulo, PdfPTable tabela) {
        doc.add(new Paragraph(" "));
        doc.add(new Paragraph(titulo, SUBTITULO));
        doc.add(tabela);
    }

    private static PdfPTable tabelaIndicadores(List<Indicador> indicadores) {
        PdfPTable tabela = tabela(3, 2);
        adicionarCabecalho(tabela, "Indicador", "Valor");
        for (Indicador indicador : indicadores) {
            adicionarCelula(tabela, indicador.getNome(), NORMAL, null);
            adicionarCelula(tabela, indicador.getValor(), NORMAL, null);
        }
        return tabela;
    }

    private static PdfPTable tabelaHoras(ResumoMetricas resumo) {
        PdfPTable tabela = tabela(1, 1, 4);
        for (ResumoMetricas.Barra hora : resumo.getFaixasHorarias()) {
            if (hora.getValor() > 0) {
                adicionarCelula(tabela, hora.getRotulo(), NORMAL, null);
                adicionarCelula(tabela, String.valueOf(hora.getValor()), NORMAL, null);
                tabela.addCell(barra(hora.getAltura()));
            }
        }
        if (!resumo.isTemEngajamento()) {
            PdfPCell vazio = new PdfPCell(new Phrase("Ainda não há aberturas ou cliques registrados.", NORMAL));
            vazio.setColspan(3);
            tabela.addCell(vazio);
        }
        return tabela;
    }

    private static PdfPTable tabelaLinks(List<ResumoMetricas.LinkClicado> links) {
        PdfPTable tabela = tabela(5, 1, 1);
        adicionarCabecalho(tabela, "Link", "Cliques", "%");
        for (ResumoMetricas.LinkClicado link : links) {
            Color calor = corDeCalor(link.getPercentual());
            adicionarCelula(tabela, link.getLink(), NORMAL, calor);
            adicionarCelula(tabela, String.valueOf(link.getCliques()), NORMAL, calor);
            adicionarCelula(tabela, String.format("%.1f", link.getPercentual()), NORMAL, calor);
        }
        return tabela;
    }

    private static Color corDeCalor(double percentual) {
        float alfa = (float) Math.min(1.0, 0.15 + percentual / 100.0);
        return new Color(1f - 0.6f * alfa, 1f - 0.2f * alfa, 1f - 0.5f * alfa);
    }

    private static PdfPCell barra(int percentual) {
        int p = Math.max(1, Math.min(99, percentual));
        PdfPTable interna = tabela(p, 100 - p);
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

    private static PdfPTable tabela(float... larguras) {
        PdfPTable tabela = new PdfPTable(larguras);
        tabela.setWidthPercentage(100);
        return tabela;
    }

    private static void adicionarCabecalho(PdfPTable tabela, String... titulos) {
        for (String titulo : titulos) {
            adicionarCelula(tabela, titulo, CABECALHO, VERDE);
        }
    }

    private static void adicionarCelula(PdfPTable tabela, String texto, Font fonte, Color fundo) {
        PdfPCell celula = new PdfPCell(new Phrase(texto == null ? "" : texto, fonte));
        celula.setPadding(5);
        if (fundo != null) {
            celula.setBackgroundColor(fundo);
        }
        tabela.addCell(celula);
    }
}
