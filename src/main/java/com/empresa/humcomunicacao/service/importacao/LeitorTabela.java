package com.empresa.humcomunicacao.service.importacao;

import java.util.List;
import java.util.Locale;

/** Lê um arquivo e devolve as linhas e células como texto, sem interpretar o significado das colunas. */
interface LeitorTabela {

    List<List<String>> ler(byte[] conteudo);

    static LeitorTabela para(byte[] conteudo, String nomeArquivo) {
        String nome = nomeArquivo == null ? "" : nomeArquivo.toLowerCase(Locale.ROOT);
        boolean excel = nome.endsWith(".xlsx") || nome.endsWith(".xls") || comecaComoZip(conteudo);
        return excel ? new LeitorExcel() : new LeitorCsv();
    }

    // Um .xlsx é um arquivo zip: reconhece a planilha mesmo com a extensão trocada.
    private static boolean comecaComoZip(byte[] conteudo) {
        return conteudo.length > 1 && conteudo[0] == 'P' && conteudo[1] == 'K';
    }
}
