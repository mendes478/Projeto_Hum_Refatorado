package com.empresa.humcomunicacao.model;

import java.io.Serializable;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_SEGMENTO")
public class Segmento implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_SEGMENTO")
    private Long id;

    @Column(name = "NM_SEGMENTO", nullable = false, length = 100)
    private String nome;

    @Column(name = "DS_CRITERIOS", length = 500)
    private String criterios;

    public Segmento() {
    }

    public Segmento(Long id, String nome) {
        this.id = id;
        this.nome = nome;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getCriterios() { return criterios; }
    public void setCriterios(String criterios) { this.criterios = criterios; }

    @Override
    public String toString() {
        return nome;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Segmento && id != null && id.equals(((Segmento) o).id);
    }

    @Override
    public int hashCode() {
        return Segmento.class.hashCode();
    }
}
