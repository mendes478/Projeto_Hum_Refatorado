package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_NOTIFICACAO")
public class Notificacao implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_NOTIFICACAO")
    private Long id;

    @Column(name = "DS_MENSAGEM", nullable = false, length = 300)
    private String mensagem;

    @Column(name = "DT_CRIACAO")
    private LocalDateTime data;

    @Column(name = "FL_LIDA")
    private Boolean lida = Boolean.FALSE;

    public Notificacao() {
    }

    public Notificacao(String mensagem) {
        this.mensagem = mensagem.length() > 300 ? mensagem.substring(0, 300) : mensagem;
    }

    @PrePersist
    void antesDeInserir() {
        if (data == null) {
            data = LocalDateTime.now();
        }
        if (lida == null) {
            lida = Boolean.FALSE;
        }
    }

    public boolean isNaoLida() { return !Boolean.TRUE.equals(lida); }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMensagem() { return mensagem; }
    public void setMensagem(String mensagem) { this.mensagem = mensagem; }
    public LocalDateTime getData() { return data; }
    public void setData(LocalDateTime data) { this.data = data; }
    public Boolean getLida() { return lida; }
    public void setLida(Boolean lida) { this.lida = lida; }
}
