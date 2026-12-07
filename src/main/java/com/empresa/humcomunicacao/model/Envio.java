package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_ENVIO", indexes = {
    @Index(name = "IX_ENVIO_CAMPANHA", columnList = "ID_CAMPANHA"),
    @Index(name = "IX_ENVIO_TOKEN", columnList = "DS_TOKEN_RASTREIO")
})
public class Envio implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Canal {
        EMAIL("E-mail"),
        WHATSAPP("WhatsApp");

        private final String descricao;

        Canal(String descricao) {
            this.descricao = descricao;
        }

        public String getDescricao() { return descricao; }
    }

    public enum Status {
        PENDENTE("Pendente"),
        ENVIADO("Enviado"),
        SIMULADO("Simulado"),
        FALHOU("Falhou");

        private final String descricao;

        Status(String descricao) {
            this.descricao = descricao;
        }

        public String getDescricao() { return descricao; }
        public boolean isSaiu() { return this == ENVIADO || this == SIMULADO; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_ENVIO")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ID_CAMPANHA", nullable = false)
    private Campanha campanha;

    @Column(name = "ID_CPF", length = 11)
    private String cpf;

    @Column(name = "NM_DESTINATARIO", length = 200)
    private String nomeDestinatario;

    @Enumerated(EnumType.STRING)
    @Column(name = "CD_CANAL", length = 20, nullable = false)
    private Canal canal;

    @Column(name = "DS_DESTINO", length = 150)
    private String destino;

    @Enumerated(EnumType.STRING)
    @Column(name = "ST_ENVIO", length = 20)
    private Status status = Status.PENDENTE;

    @Column(name = "DS_MESSAGE_ID", length = 200)
    private String messageId;

    @Column(name = "DS_ERRO", length = 500)
    private String erro;

    @Column(name = "DT_ENVIO")
    private LocalDateTime dataEnvio;

    @Column(name = "DS_TOKEN_RASTREIO", length = 36)
    private String tokenRastreio;

    @PrePersist
    void antesDeInserir() {
        if (tokenRastreio == null) {
            tokenRastreio = UUID.randomUUID().toString();
        }
        if (status == null) {
            status = Status.PENDENTE;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Campanha getCampanha() { return campanha; }
    public void setCampanha(Campanha campanha) { this.campanha = campanha; }
    public String getCpf() { return cpf; }
    public void setCpf(String cpf) { this.cpf = cpf; }
    public String getNomeDestinatario() { return nomeDestinatario; }
    public void setNomeDestinatario(String nomeDestinatario) { this.nomeDestinatario = nomeDestinatario; }
    public Canal getCanal() { return canal; }
    public void setCanal(Canal canal) { this.canal = canal; }
    public String getDestino() { return destino; }
    public void setDestino(String destino) { this.destino = destino; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }
    public String getErro() { return erro; }
    public void setErro(String erro) { this.erro = erro; }
    public LocalDateTime getDataEnvio() { return dataEnvio; }
    public void setDataEnvio(LocalDateTime dataEnvio) { this.dataEnvio = dataEnvio; }
    public String getTokenRastreio() { return tokenRastreio; }

    // o provedor aceitou a mensagem (tem messageId), mas depois avisou que não conseguiu entregar (ex.: bounce)
    public boolean isNaoEntregue() {
        return status == Status.FALHOU && messageId != null;
    }

    public String getSituacao() {
        return isNaoEntregue() ? "Não entregue" : status == null ? "" : status.getDescricao();
    }
    public void setTokenRastreio(String tokenRastreio) { this.tokenRastreio = tokenRastreio; }
}
