package com.empresa.humcomunicacao.service.importacao;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import com.empresa.humcomunicacao.service.RegraNegocioException;

class LeitorExcel implements LeitorTabela {

    @Override
    public List<List<String>> ler(byte[] conteudo) {
        try (Workbook planilha = WorkbookFactory.create(new ByteArrayInputStream(conteudo))) {
            DataFormatter formato = new DataFormatter(new Locale("pt", "BR"));
            List<List<String>> tabela = new ArrayList<>();
            for (Row linha : planilha.getSheetAt(0)) {
                while (tabela.size() < linha.getRowNum()) {
                    tabela.add(new ArrayList<>()); // linhas totalmente vazias não vêm do POI; mantém a numeração do Excel
                }
                List<String> celulas = new ArrayList<>();
                for (int i = 0; i < Math.max(linha.getLastCellNum(), 0); i++) {
                    Cell c = linha.getCell(i, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    celulas.add(c == null ? "" : formato.formatCellValue(c).trim());
                }
                tabela.add(celulas);
            }
            return tabela;
        } catch (IOException | RuntimeException e) {
            throw new RegraNegocioException("Não foi possível ler a planilha. Verifique se o arquivo é um Excel válido.", e);
        }
    }
}
