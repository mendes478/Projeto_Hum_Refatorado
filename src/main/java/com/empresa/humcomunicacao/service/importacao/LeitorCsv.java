package com.empresa.humcomunicacao.service.importacao;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

class LeitorCsv implements LeitorTabela {

    private static final char[] SEPARADORES = {';', ',', '\t'};
    private static final String BOM = "\uFEFF";

    @Override
    public List<List<String>> ler(byte[] conteudo) {
        String[] linhas = decodificar(conteudo).split("\\r?\\n|\\r");
        char separador = separadorDe(linhas.length > 0 ? linhas[0] : "");
        List<List<String>> tabela = new ArrayList<>();
        for (String linha : linhas) {
            tabela.add(dividir(linha, separador));
        }
        return tabela;
    }

    private static String decodificar(byte[] conteudo) {
        String texto;
        try {
            texto = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(conteudo)).toString();
        } catch (CharacterCodingException e) {
            texto = new String(conteudo, Charset.forName("windows-1252"));
        }
        return texto.startsWith(BOM) ? texto.substring(1) : texto;
    }

    private static char separadorDe(String cabecalho) {
        char separador = SEPARADORES[0];
        long maior = -1;
        for (char candidato : SEPARADORES) {
            long quantidade = cabecalho.chars().filter(c -> c == candidato).count();
            if (quantidade > maior) {
                maior = quantidade;
                separador = candidato;
            }
        }
        return separador;
    }

    private static List<String> dividir(String linha, char separador) {
        List<String> celulas = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean aspas = false;
        for (int i = 0; i < linha.length(); i++) {
            char c = linha.charAt(i);
            if (c == '"' && aspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                atual.append('"');
                i++;
            } else if (c == '"') {
                aspas = !aspas;
            } else if (c == separador && !aspas) {
                celulas.add(atual.toString().trim());
                atual.setLength(0);
            } else {
                atual.append(c);
            }
        }
        celulas.add(atual.toString().trim());
        return celulas;
    }
}
