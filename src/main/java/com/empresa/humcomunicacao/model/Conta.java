package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_CONTA")
public class Conta implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_CONTA")
    private Long id;

    @Column(name = "NM_CONTA", nullable = false, length = 100)
    private String nome;

    @Column(name = "DS_EMAIL", length = 150)
    private String email;

    @Column(name = "SENHA_HASH_CONTA", nullable = false)
    private byte[] senhaHash;

    @Column(name = "SENHA_SAL_CONTA", nullable = false)
    private byte[] senhaSal;

    @Column(name = "DT_CRIACAO")
    private LocalDateTime dataCriacao;

    @Column(name = "DT_ULTIMO_ACESSO")
    private LocalDateTime dataUltimoAcesso;

    @Column(name = "DS_HASH_RECUPERACAO", length = 64)
    private String hashRecuperacao;

    @Column(name = "DT_VALIDADE_RECUPERACAO")
    private LocalDateTime validadeRecuperacao;

    @PrePersist
    void antesDeInserir() {
        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public byte[] getSenhaHash() { return senhaHash; }
    public void setSenhaHash(byte[] senhaHash) { this.senhaHash = senhaHash; }
    public byte[] getSenhaSal() { return senhaSal; }
    public void setSenhaSal(byte[] senhaSal) { this.senhaSal = senhaSal; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDateTime dataCriacao) { this.dataCriacao = dataCriacao; }
    public LocalDateTime getDataUltimoAcesso() { return dataUltimoAcesso; }
    public void setDataUltimoAcesso(LocalDateTime dataUltimoAcesso) { this.dataUltimoAcesso = dataUltimoAcesso; }
    public String getHashRecuperacao() { return hashRecuperacao; }
    public void setHashRecuperacao(String hashRecuperacao) { this.hashRecuperacao = hashRecuperacao; }
    public LocalDateTime getValidadeRecuperacao() { return validadeRecuperacao; }
    public void setValidadeRecuperacao(LocalDateTime validadeRecuperacao) { this.validadeRecuperacao = validadeRecuperacao; }
}
