package com.empresa.humcomunicacao.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.empresa.humcomunicacao.util.Util;

public class Planilha {

    public static class Linha {
        public final String chave;
        public final String nome;
        public final String telefone;
        public final String email;
        public final Set<String> segmentos;

        Linha(String chave, String nome, String telefone, String email, Set<String> segmentos) {
            this.chave = chave;
            this.nome = nome;
            this.telefone = telefone;
            this.email = email;
            this.segmentos = segmentos;
        }
    }

    private final List<Linha> linhas = new ArrayList<>();
    private final List<String> avisos = new ArrayList<>();
    private final List<String> cabecalho = new ArrayList<>();
    private final List<Recusada> recusadas = new ArrayList<>();

    public static class Recusada {
        public final int numero;
        public final List<String> celulas;
        public final String erro;

        Recusada(int numero, List<String> celulas, String erro) {
            this.numero = numero;
            this.celulas = celulas;
            this.erro = erro;
        }
    }

    private static final Map<String, String> COLUNAS = new LinkedHashMap<>();

    static {
        colunas("cpf", "cpf", "documento");
        colunas("nome", "nome", "nome completo", "colaborador", "servidor", "funcionario", "aluno", "docente", "discente");
        colunas("telefone", "telefone", "celular", "fone", "whatsapp", "telefone celular", "numero");
        colunas("email", "email", "e-mail", "e mail", "email institucional", "e-mail institucional");
        colunas("segmento", "segmento", "segmentos", "diretoria", "departamento", "setor", "cargo", "funcao", "tipo",
                "tipo do contato", "vinculo", "categoria", "curso", "centro", "lotacao", "unidade", "grupo");
    }

    private static void colunas(String campo, String... nomes) {
        for (String n : nomes) {
            COLUNAS.put(n, campo);
        }
    }

    public static Planilha ler(byte[] conteudo, String nomeArquivo) {
        if (conteudo == null || conteudo.length == 0) {
            throw new RegraNegocioException("O arquivo está vazio.");
        }
        String nome = nomeArquivo == null ? "" : nomeArquivo.toLowerCase(Locale.ROOT);
        boolean excel = nome.endsWith(".xlsx") || nome.endsWith(".xls") || (conteudo[0] == 'P' && conteudo[1] == 'K');
        Planilha p = new Planilha();
        p.interpretar(excel ? lerExcel(conteudo) : lerCsv(conteudo));
        return p;
    }

    public List<Linha> getLinhas() { return linhas; }
    public List<String> getAvisos() { return avisos; }
    public List<Recusada> getRecusadas() { return recusadas; }
    public int getIgnoradas() { return recusadas.size(); }

    private static List<List<String>> lerExcel(byte[] conteudo) {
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

    private static List<List<String>> lerCsv(byte[] conteudo) {
        String texto;
        try {
            texto = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(conteudo)).toString();
        } catch (CharacterCodingException e) {
            texto = new String(conteudo, Charset.forName("windows-1252"));
        }
        if (texto.startsWith("﻿")) {
            texto = texto.substring(1);
        }
        String[] linhas = texto.split("\\r?\\n|\\r");
        String cabecalho = linhas.length > 0 ? linhas[0] : "";
        char separador = ';';
        long maior = -1;
        for (char c : new char[]{';', ',', '\t'}) {
            long qtd = cabecalho.chars().filter(ch -> ch == c).count();
            if (qtd > maior) {
                maior = qtd;
                separador = c;
            }
        }
        List<List<String>> tabela = new ArrayList<>();
        for (String linha : linhas) {
            tabela.add(dividir(linha, separador));
        }
        return tabela;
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

    private void interpretar(List<List<String>> tabela) {
        int inicio = 0;
        while (inicio < tabela.size() && tabela.get(inicio).stream().allMatch(String::isBlank)) {
            inicio++;
        }
        if (inicio == tabela.size()) {
            throw new RegraNegocioException("O arquivo não tem nenhuma linha preenchida.");
        }
        Map<Integer, String> colunas = new LinkedHashMap<>();
        cabecalho.addAll(tabela.get(inicio));
        for (int i = 0; i < cabecalho.size(); i++) {
            String campo = COLUNAS.get(normalizar(cabecalho.get(i)));
            if (campo != null) {
                colunas.put(i, campo);
            }
        }
        if (!colunas.containsValue("cpf") || (!colunas.containsValue("email") && !colunas.containsValue("telefone"))) {
            throw new RegraNegocioException("Formato inválido: a primeira linha deve ser um cabeçalho com a coluna \"cpf\" e "
                    + "uma coluna \"email\" ou \"telefone\" (ex.: cpf;nome;telefone;email;segmento). Nenhum contato foi alterado.");
        }

        Map<String, Linha> porChave = new LinkedHashMap<>();
        for (int i = inicio + 1; i < tabela.size(); i++) {
            List<String> celulas = tabela.get(i);
            if (celulas.stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, String> valores = new LinkedHashMap<>();
            Set<String> segmentos = new LinkedHashSet<>();
            for (Map.Entry<Integer, String> col : colunas.entrySet()) {
                String valor = col.getKey() < celulas.size() ? celulas.get(col.getKey()).trim() : "";
                if (col.getValue().equals("segmento")) {
                    for (String s : valor.split("[|/]")) {
                        if (!s.isBlank() && !s.trim().equals("-")) {
                            segmentos.add(Util.limitar(s.trim(), 100));
                        }
                    }
                } else {
                    valores.putIfAbsent(col.getValue(), valor);
                }
            }
            adicionar(i + 1, celulas, valores, segmentos, porChave);
        }
        linhas.addAll(porChave.values());
    }

    private void adicionar(int numero, List<String> celulas, Map<String, String> v, Set<String> segmentos,
            Map<String, Linha> porChave) {
        String cpf = v.getOrDefault("cpf", "");
        String email = v.getOrDefault("email", "");
        String telefone = v.getOrDefault("telefone", "");
        boolean emailOk = Util.emailValido(email);
        boolean telefoneOk = Util.telefoneValido(telefone);

        List<String> erros = new ArrayList<>();
        if (cpf.isEmpty()) {
            erros.add("CPF não informado");
        } else if (!Util.cpfValido(cpf)) {
            erros.add("CPF inválido (" + cpf + ")");
        }
        if (!emailOk && !telefoneOk) {
            erros.add(email.isEmpty() && telefone.isEmpty()
                    ? "sem e-mail e sem celular (informe pelo menos um)"
                    : "e-mail e celular inválidos (informe pelo menos um válido)");
        }
        if (!erros.isEmpty()) {
            recusadas.add(new Recusada(numero, celulas, String.join("; ", erros)));
            return;
        }
        if (!email.isEmpty() && !emailOk) {
            aviso("Linha " + numero + ": e-mail inválido descartado (o celular foi mantido).");
        }
        if (!telefone.isEmpty() && !telefoneOk) {
            aviso("Linha " + numero + ": telefone inválido descartado (o e-mail foi mantido).");
        }
        String emailFinal = emailOk ? Util.normalizarEmail(email) : null;
        String telefoneFinal = telefoneOk ? Util.formatarTelefone(telefone) : null;
        String chave = Util.somenteDigitos(cpf);
        String nome = v.getOrDefault("nome", "");
        nome = Util.limitar(nome.isBlank() ? (emailFinal != null ? emailFinal : telefoneFinal) : nome, 200);

        Linha anterior = porChave.get(chave);
        if (anterior != null) {
            segmentos.addAll(anterior.segmentos);
            emailFinal = emailFinal != null ? emailFinal : anterior.email;
            telefoneFinal = telefoneFinal != null ? telefoneFinal : anterior.telefone;
        }
        porChave.put(chave, new Linha(chave, nome, telefoneFinal, emailFinal, segmentos));
    }

    private void aviso(String texto) {
        if (avisos.size() < 20) {
            avisos.add(texto);
        }
    }

    public byte[] recusadasExcel() {
        if (recusadas.isEmpty()) {
            return null;
        }
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            CellStyle titulo = wb.createCellStyle();
            Font negrito = wb.createFont();
            negrito.setBold(true);
            titulo.setFont(negrito);
            CellStyle texto = wb.createCellStyle();
            texto.setDataFormat(wb.createDataFormat().getFormat("@"));
            CellStyle erro = wb.createCellStyle();
            erro.setFillForegroundColor(IndexedColors.ROSE.getIndex());
            erro.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            int largura = cabecalho.size();
            for (Recusada r : recusadas) {
                largura = Math.max(largura, r.celulas.size());
            }
            Sheet aba = wb.createSheet("Linhas recusadas");
            Row topo = aba.createRow(0);
            for (int i = 0; i <= largura; i++) {
                Cell c = topo.createCell(i);
                c.setCellValue(i == largura ? "Erro" : i < cabecalho.size() ? cabecalho.get(i) : "");
                c.setCellStyle(titulo);
            }
            int indice = 1;
            for (Recusada r : recusadas) {
                Row row = aba.createRow(indice++);
                for (int i = 0; i < r.celulas.size(); i++) {
                    Cell c = row.createCell(i);
                    c.setCellValue(r.celulas.get(i));
                    c.setCellStyle(texto);
                }
                Cell c = row.createCell(largura);
                c.setCellValue("Linha " + r.numero + ": " + r.erro);
                c.setCellStyle(erro);
            }
            for (int i = 0; i < largura; i++) {
                aba.setColumnWidth(i, 22 * 256);
            }
            aba.setColumnWidth(largura, 70 * 256);
            aba.createFreezePane(0, 1);
            wb.write(saida);
            return saida.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gerar a planilha de linhas recusadas", e);
        }
    }

    static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.trim().toLowerCase(Locale.ROOT).replace('_', ' ').replaceAll("\\s+", " ");
    }
}
