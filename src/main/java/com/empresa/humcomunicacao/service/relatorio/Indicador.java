package com.empresa.humcomunicacao.service.relatorio;

public class Indicador {

    private final String nome;
    private final String valor;

    Indicador(String nome, String valor) {
        this.nome = nome;
        this.valor = valor;
    }

    Indicador(String nome, long valor) {
        this(nome, String.valueOf(valor));
    }

    public String getNome() { return nome; }
    public String getValor() { return valor; }
}
