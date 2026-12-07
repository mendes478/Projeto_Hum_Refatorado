import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

/**
 * Mede cada arquivo .java de uma pasta. Uso: java MedirCodigo.java src/main/java
 *
 * loc: linhas que não são vazias nem só comentário (sem package e import).
 * metodos: métodos e construtores com corpo, incluindo os de classes internas.
 * maiorMetodo: linhas do método mais longo, da assinatura à chave final.
 * cc: complexidade ciclomática do método mais complexo (1 + if, for, while, do, case, catch, &&, || e ?:).
 * wmc: soma da complexidade de todos os métodos.
 * acoplamento: quantas outras classes do projeto o arquivo cita.
 */
public class MedirCodigo {

    static class Complexidade extends TreeScanner<Void, Void> {
        int total = 1;

        @Override public Void visitIf(IfTree t, Void v) { total++; return super.visitIf(t, v); }
        @Override public Void visitForLoop(ForLoopTree t, Void v) { total++; return super.visitForLoop(t, v); }
        @Override public Void visitEnhancedForLoop(EnhancedForLoopTree t, Void v) { total++; return super.visitEnhancedForLoop(t, v); }
        @Override public Void visitWhileLoop(WhileLoopTree t, Void v) { total++; return super.visitWhileLoop(t, v); }
        @Override public Void visitDoWhileLoop(DoWhileLoopTree t, Void v) { total++; return super.visitDoWhileLoop(t, v); }
        @Override public Void visitCatch(CatchTree t, Void v) { total++; return super.visitCatch(t, v); }
        @Override public Void visitConditionalExpression(ConditionalExpressionTree t, Void v) { total++; return super.visitConditionalExpression(t, v); }
        @Override public Void visitCase(CaseTree t, Void v) { total += t.getExpressions().isEmpty() ? 0 : 1; return super.visitCase(t, v); }
        @Override public Void visitBinary(BinaryTree t, Void v) {
            total += t.getKind() == Tree.Kind.CONDITIONAL_AND || t.getKind() == Tree.Kind.CONDITIONAL_OR ? 1 : 0;
            return super.visitBinary(t, v);
        }
    }

    public static void main(String[] args) throws IOException {
        List<Path> arquivos;
        try (Stream<Path> s = Files.walk(Path.of(args[0]))) {
            arquivos = s.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
        Set<String> classes = arquivos.stream().map(MedirCodigo::nome).collect(Collectors.toSet());
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        StandardJavaFileManager fm = javac.getStandardFileManager(null, null, java.nio.charset.StandardCharsets.UTF_8);
        Iterable<? extends JavaFileObject> fontes = fm.getJavaFileObjectsFromPaths(arquivos);
        JavacTask tarefa = (JavacTask) javac.getTask(null, fm, d -> { }, null, null, fontes);
        SourcePositions posicoes = Trees.instance(tarefa).getSourcePositions();

        System.out.println("classe;loc;metodos;maiorMetodo;nomeMaiorMetodo;cc;nomeMaisComplexo;wmc;acoplamento");
        for (CompilationUnitTree unidade : tarefa.parse()) {
            String nome = nome(Path.of(unidade.getSourceFile().toUri()));
            List<String> longo = new ArrayList<>(List.of("0", "-"));
            List<String> complexo = new ArrayList<>(List.of("0", "-"));
            int[] soma = new int[2];
            Set<String> usadas = new TreeSet<>();
            new TreeScanner<Void, Void>() {
                @Override public Void visitImport(ImportTree t, Void v) { return null; }

                @Override public Void visitIdentifier(IdentifierTree t, Void v) {
                    String id = t.getName().toString();
                    if (classes.contains(id) && !id.equals(nome)) {
                        usadas.add(id);
                    }
                    return super.visitIdentifier(t, v);
                }

                @Override public Void visitMethod(MethodTree t, Void v) {
                    if (t.getBody() != null && posicoes.getStartPosition(unidade, t.getBody()) >= 0) {
                        Complexidade c = new Complexidade();
                        c.scan(t.getBody(), null);
                        long linhas = unidade.getLineMap().getLineNumber(posicoes.getEndPosition(unidade, t))
                                - unidade.getLineMap().getLineNumber(posicoes.getStartPosition(unidade, t)) + 1;
                        soma[0]++;
                        soma[1] += c.total;
                        maior(longo, linhas, t);
                        maior(complexo, c.total, t);
                        if (System.getProperty("metodos") != null) {
                            System.err.println(nome + ";" + t.getName() + ";" + linhas + ";" + c.total);
                        }
                    }
                    return super.visitMethod(t, v);
                }
            }.scan(unidade, null);
            System.out.println(String.join(";", nome, String.valueOf(loc(Path.of(unidade.getSourceFile().toUri()))),
                    String.valueOf(soma[0]), longo.get(0), longo.get(1), complexo.get(0), complexo.get(1),
                    String.valueOf(soma[1]), String.valueOf(usadas.size())));
        }
    }

    private static void maior(List<String> atual, long valor, MethodTree metodo) {
        if (valor > Long.parseLong(atual.get(0))) {
            atual.set(0, String.valueOf(valor));
            atual.set(1, metodo.getName().toString());
        }
    }

    private static String nome(Path p) {
        return p.getFileName().toString().replace(".java", "");
    }

    private static long loc(Path p) throws IOException {
        return Files.readAllLines(p).stream().map(String::trim)
                .filter(l -> !l.isEmpty() && !l.startsWith("//") && !l.startsWith("/*") && !l.startsWith("*")
                        && !l.startsWith("import ") && !l.startsWith("package ")).count();
    }
}
