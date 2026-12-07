package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_IMAGEM_EMAIL")
public class ImagemEmail implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int TAMANHO_MAXIMO = 5 * 1024 * 1024;

    @Id
    @Column(name = "ID_IMAGEM", length = 36)
    private String id;

    @Column(name = "NM_ARQUIVO", length = 200)
    private String nome;

    @Column(name = "DS_TIPO", nullable = false, length = 20)
    private String tipo;

    // Com "length" o Hibernate cria só "BLOB", que no DB2 tem no máximo 1 MB: o tamanho precisa vir escrito no tipo.
    @Lob
    @Column(name = "DS_CONTEUDO", nullable = false, columnDefinition = "BLOB(5M)")
    private byte[] conteudo;

    @Column(name = "DT_CRIACAO")
    private LocalDateTime dataCriacao;

    @Column(name = "NM_CRIADO_POR", length = 150)
    private String criadoPor;

    public ImagemEmail() {
    }

    public ImagemEmail(String id, String nome, String tipo) {
        this.id = id;
        this.nome = nome;
        this.tipo = tipo;
    }

    @PrePersist
    void antesDeInserir() {
        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }
    }

    public String getEndereco() {
        String extensao = "image/png".equals(tipo) ? ".png" : "image/gif".equals(tipo) ? ".gif" : ".jpg";
        return "/imagens-email/" + id + extensao;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public byte[] getConteudo() { return conteudo; }
    public void setConteudo(byte[] conteudo) { this.conteudo = conteudo; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public String getCriadoPor() { return criadoPor; }
    public void setCriadoPor(String criadoPor) { this.criadoPor = criadoPor; }
}
