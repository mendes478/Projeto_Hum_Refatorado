package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_EVENTO_ENVIO",
       uniqueConstraints = @UniqueConstraint(name = "UK_EVENTO_CHAVE", columnNames = "DS_CHAVE"),
       indexes = @Index(name = "IX_EVENTO_CAMPANHA", columnList = "ID_CAMPANHA"))
public class EventoEnvio implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Tipo { ENTREGUE, ABERTURA, CLIQUE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_EVENTO")
    private Long id;

    @Column(name = "ID_CAMPANHA", nullable = false)
    private Long idCampanha;

    @Enumerated(EnumType.STRING)
    @Column(name = "CD_CANAL", length = 20, nullable = false)
    private Envio.Canal canal;

    @Enumerated(EnumType.STRING)
    @Column(name = "CD_TIPO", length = 20, nullable = false)
    private Tipo tipo;

    @Column(name = "DS_DESTINO", length = 150)
    private String destino;

    @Column(name = "DT_EVENTO", nullable = false)
    private LocalDateTime data;

    @Column(name = "DS_LINK", length = 1000)
    private String link;

    @Column(name = "DS_CHAVE", length = 120, nullable = false)
    private String chave;

    public EventoEnvio() {
    }

    public EventoEnvio(Long idCampanha, Envio.Canal canal, Tipo tipo, String destino, LocalDateTime data,
                       String link, String chave) {
        this.idCampanha = idCampanha;
        this.canal = canal;
        this.tipo = tipo;
        this.destino = destino;
        this.data = data;
        this.link = link;
        this.chave = chave;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getIdCampanha() { return idCampanha; }
    public void setIdCampanha(Long idCampanha) { this.idCampanha = idCampanha; }
    public Envio.Canal getCanal() { return canal; }
    public void setCanal(Envio.Canal canal) { this.canal = canal; }
    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }
    public String getDestino() { return destino; }
    public void setDestino(String destino) { this.destino = destino; }
    public LocalDateTime getData() { return data; }
    public void setData(LocalDateTime data) { this.data = data; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
    public String getChave() { return chave; }
    public void setChave(String chave) { this.chave = chave; }
}
