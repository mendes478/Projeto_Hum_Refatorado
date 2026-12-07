package com.empresa.humcomunicacao.service.importacao;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.util.Util;

/** Interpreta a lista enviada pelo gestor e separa as linhas aceitas das recusadas. */
public class Planilha {

    private static final int MAXIMO_AVISOS = 20;

    public static class Linha {
        public final String cpf;
        public final String nome;
        public final String telefone;
        public final String email;
        public final Set<String> segmentos;

        Linha(String cpf, String nome, String telefone, String email, Set<String> segmentos) {
            this.cpf = cpf;
            this.nome = nome;
            this.telefone = telefone;
            this.email = email;
            this.segmentos = segmentos;
        }

        // CPF repetido no arquivo: vale o dado mais recente, completado pelo anterior.
        Linha completadaCom(Linha anterior) {
            Set<String> todos = new LinkedHashSet<>(segmentos);
            todos.addAll(anterior.segmentos);
            return new Linha(cpf, nome, telefone != null ? telefone : anterior.telefone, email != null ? email : anterior.email, todos);
        }
    }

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

    private final Map<String, Linha> linhasPorCpf = new LinkedHashMap<>();
    private final List<String> avisos = new ArrayList<>();
    private final List<Recusada> recusadas = new ArrayList<>();
    private List<String> cabecalho = List.of();

    private Planilha() {
    }

    public static Planilha ler(byte[] conteudo, String nomeArquivo) {
        if (conteudo == null || conteudo.length == 0) {
            throw new RegraNegocioException("O arquivo está vazio.");
        }
        Planilha p = new Planilha();
        p.interpretar(LeitorTabela.para(conteudo, nomeArquivo).ler(conteudo));
        return p;
    }

    public List<Linha> getLinhas() { return new ArrayList<>(linhasPorCpf.values()); }
    public List<String> getAvisos() { return avisos; }
    public List<Recusada> getRecusadas() { return recusadas; }

    public byte[] recusadasExcel() {
        return recusadas.isEmpty() ? null : new PlanilhaRecusadas(cabecalho, recusadas).gerar();
    }

    private void interpretar(List<List<String>> tabela) {
        int inicio = primeiraLinhaPreenchida(tabela);
        cabecalho = tabela.get(inicio);
        Map<Integer, ColunaPlanilha> colunas = reconhecerColunas(cabecalho);
        for (int i = inicio + 1; i < tabela.size(); i++) {
            if (!emBranco(tabela.get(i))) {
                interpretarLinha(i + 1, tabela.get(i), colunas);
            }
        }
    }

    private static int primeiraLinhaPreenchida(List<List<String>> tabela) {
        for (int i = 0; i < tabela.size(); i++) {
            if (!emBranco(tabela.get(i))) {
                return i;
            }
        }
        throw new RegraNegocioException("O arquivo não tem nenhuma linha preenchida.");
    }

    private static boolean emBranco(List<String> celulas) {
        return celulas.stream().allMatch(String::isBlank);
    }

    private static Map<Integer, ColunaPlanilha> reconhecerColunas(List<String> cabecalho) {
        Map<Integer, ColunaPlanilha> colunas = new LinkedHashMap<>();
        for (int i = 0; i < cabecalho.size(); i++) {
            ColunaPlanilha coluna = ColunaPlanilha.doTitulo(cabecalho.get(i));
            if (coluna != null) {
                colunas.put(i, coluna);
            }
        }
        boolean temContato = colunas.containsValue(ColunaPlanilha.EMAIL) || colunas.containsValue(ColunaPlanilha.TELEFONE);
        if (!colunas.containsValue(ColunaPlanilha.CPF) || !temContato) {
            throw new RegraNegocioException("Formato inválido: a primeira linha deve ser um cabeçalho com a coluna \"cpf\" e "
                    + "uma coluna \"email\" ou \"telefone\" (ex.: cpf;nome;telefone;email;segmento). Nenhum contato foi alterado.");
        }
        return colunas;
    }

    private void interpretarLinha(int numero, List<String> celulas, Map<Integer, ColunaPlanilha> colunas) {
        Map<ColunaPlanilha, String> valores = new EnumMap<>(ColunaPlanilha.class);
        Set<String> segmentos = new LinkedHashSet<>();
        colunas.forEach((posicao, coluna) -> {
            String valor = posicao < celulas.size() ? celulas.get(posicao).trim() : "";
            if (coluna == ColunaPlanilha.SEGMENTO) {
                segmentos.addAll(separarSegmentos(valor));
            } else {
                valores.putIfAbsent(coluna, valor);
            }
        });
        List<String> erros = validar(valores);
        if (erros.isEmpty()) {
            aceitar(numero, valores, segmentos);
        } else {
            recusadas.add(new Recusada(numero, celulas, String.join("; ", erros)));
        }
    }

    private static List<String> separarSegmentos(String valor) {
        List<String> segmentos = new ArrayList<>();
        for (String s : valor.split("[|/]")) {
            if (!s.isBlank() && !s.trim().equals("-")) {
                segmentos.add(Util.limitar(s.trim(), 100));
            }
        }
        return segmentos;
    }

    private static List<String> validar(Map<ColunaPlanilha, String> valores) {
        String cpf = valores.getOrDefault(ColunaPlanilha.CPF, "");
        String email = valores.getOrDefault(ColunaPlanilha.EMAIL, "");
        String telefone = valores.getOrDefault(ColunaPlanilha.TELEFONE, "");
        List<String> erros = new ArrayList<>();
        if (cpf.isEmpty()) {
            erros.add("CPF não informado");
        } else if (!Util.cpfValido(cpf)) {
            erros.add("CPF inválido (" + cpf + ")");
        }
        if (!Util.emailValido(email) && !Util.telefoneValido(telefone)) {
            erros.add(email.isEmpty() && telefone.isEmpty()
                    ? "sem e-mail e sem celular (informe pelo menos um)"
                    : "e-mail e celular inválidos (informe pelo menos um válido)");
        }
        return erros;
    }

    private void aceitar(int numero, Map<ColunaPlanilha, String> valores, Set<String> segmentos) {
        String email = emailAceito(numero, valores.getOrDefault(ColunaPlanilha.EMAIL, ""));
        String telefone = telefoneAceito(numero, valores.getOrDefault(ColunaPlanilha.TELEFONE, ""));
        String nome = valores.getOrDefault(ColunaPlanilha.NOME, "");
        if (nome.isBlank()) {
            nome = email != null ? email : telefone;
        }
        Linha linha = new Linha(Util.somenteDigitos(valores.get(ColunaPlanilha.CPF)), Util.limitar(nome, 200), telefone, email, segmentos);
        linhasPorCpf.merge(linha.cpf, linha, (anterior, nova) -> nova.completadaCom(anterior));
    }

    private String emailAceito(int numero, String email) {
        if (Util.emailValido(email)) {
            return Util.normalizarEmail(email);
        }
        if (!email.isEmpty()) {
            avisar("Linha " + numero + ": e-mail inválido descartado (o celular foi mantido).");
        }
        return null;
    }

    private String telefoneAceito(int numero, String telefone) {
        if (Util.telefoneValido(telefone)) {
            return Util.formatarTelefone(telefone);
        }
        if (!telefone.isEmpty()) {
            avisar("Linha " + numero + ": telefone inválido descartado (o e-mail foi mantido).");
        }
        return null;
    }

    private void avisar(String texto) {
        if (avisos.size() < MAXIMO_AVISOS) {
            avisos.add(texto);
        }
    }
}
