package com.empresa.humcomunicacao.service.importacao;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/** Colunas que o sistema entende e os nomes que elas costumam ter nas listas do hospital e da universidade. */
enum ColunaPlanilha {
    CPF("cpf", "documento"),
    NOME("nome", "nome completo", "colaborador", "servidor", "funcionario", "aluno", "docente", "discente"),
    TELEFONE("telefone", "celular", "fone", "whatsapp", "telefone celular", "numero"),
    EMAIL("email", "e-mail", "e mail", "email institucional", "e-mail institucional"),
    SEGMENTO("segmento", "segmentos", "diretoria", "departamento", "setor", "cargo", "funcao", "tipo",
            "tipo do contato", "vinculo", "categoria", "curso", "centro", "lotacao", "unidade", "grupo");

    private final Set<String> titulos;

    ColunaPlanilha(String... titulos) {
        this.titulos = Set.of(titulos);
    }

    static ColunaPlanilha doTitulo(String titulo) {
        String normalizado = normalizar(titulo);
        for (ColunaPlanilha coluna : values()) {
            if (coluna.titulos.contains(normalizado)) {
                return coluna;
            }
        }
        return null;
    }

    private static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.trim().toLowerCase(Locale.ROOT).replace('_', ' ').replaceAll("\\s+", " ");
    }
}
