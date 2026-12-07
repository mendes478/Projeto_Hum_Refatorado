package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_CONTATO")
public class Contato implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "ID_CPF", length = 11)
    private String id;

    @Column(name = "NM_CONTATO", nullable = false, length = 200)
    private String nome;

    @Column(name = "NR_TELEFONE", length = 20)
    private String telefone;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "TB_CONTATO_EMAIL", joinColumns = @JoinColumn(name = "ID_CPF"))
    @OrderColumn(name = "NR_ORDEM")
    @Column(name = "DS_EMAIL")
    private List<String> emails = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "TB_CONTATO_EMAIL_ATIVO", joinColumns = @JoinColumn(name = "ID_CPF"))
    @OrderColumn(name = "NR_ORDEM")
    @Column(name = "FL_ATIVO")
    private List<Boolean> emailsAtivos = new ArrayList<>();

    @ManyToMany
    @JoinTable(name = "TB_CONTATO_SEGMENTO",
            joinColumns = @JoinColumn(name = "ID_CPF"),
            inverseJoinColumns = @JoinColumn(name = "ID_SEGMENTO"))
    private List<Segmento> segmentos = new ArrayList<>();

    @Column(name = "FL_OPT_OUT")
    private Boolean optOut = Boolean.FALSE;

    @Column(name = "DT_OPT_OUT")
    private LocalDateTime dataOptOut;

    @Column(name = "DS_TOKEN_DESCADASTRO", length = 36)
    private String tokenDescadastro;

    @Transient
    private boolean selecionado;

    @PrePersist
    @PreUpdate
    void antesDeGravar() {
        if (tokenDescadastro == null || tokenDescadastro.isBlank()) {
            tokenDescadastro = UUID.randomUUID().toString();
        }
        if (optOut == null) {
            optOut = Boolean.FALSE;
        }
    }

    public boolean isDescadastrado() {
        return Boolean.TRUE.equals(optOut);
    }

    public void descadastrar() {
        optOut = Boolean.TRUE;
        dataOptOut = LocalDateTime.now();
    }

    public void reativar() {
        optOut = Boolean.FALSE;
        dataOptOut = null;
    }

    public boolean isEmailAtivo(int i) {
        return emailsAtivos == null || i >= emailsAtivos.size() || !Boolean.FALSE.equals(emailsAtivos.get(i));
    }

    public List<String> getEmailsParaEnvio() {
        List<String> resultado = new ArrayList<>();
        for (int i = 0; emails != null && i < emails.size(); i++) {
            String email = emails.get(i);
            if (isEmailAtivo(i) && email != null && !email.isBlank() && !resultado.contains(email.trim())) {
                resultado.add(email.trim());
            }
        }
        return resultado;
    }

    public void adicionarEmail(String email) {
        if (email != null && !email.isBlank() && !emails.contains(email.trim())) {
            emails.add(email.trim());
            while (emailsAtivos.size() < emails.size()) {
                emailsAtivos.add(true);
            }
        }
    }

    public void removerEmail(String email) {
        int i = emails.indexOf(email);
        if (i >= 0) {
            emails.remove(i);
            if (i < emailsAtivos.size()) {
                emailsAtivos.remove(i);
            }
        }
    }

    public void alternarEmail(String email) {
        int i = emails.indexOf(email);
        if (i < 0) {
            return;
        }
        while (emailsAtivos.size() < emails.size()) {
            emailsAtivos.add(true);
        }
        emailsAtivos.set(i, !isEmailAtivo(i));
    }

    public void adicionarSegmento(Segmento segmento) {
        if (segmento != null && segmento.getId() != null && !segmentos.contains(segmento)) {
            segmentos.add(segmento);
        }
    }

    public String getCPF() { return id; }
    public void setCPF(String id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public List<String> getEmails() { return emails; }
    public void setEmails(List<String> emails) { this.emails = emails; }
    public List<Boolean> getEmailsAtivos() { return emailsAtivos; }
    public void setEmailsAtivos(List<Boolean> emailsAtivos) { this.emailsAtivos = emailsAtivos; }
    public List<Segmento> getSegmentos() { return segmentos; }
    public void setSegmentos(List<Segmento> segmentos) { this.segmentos = segmentos; }
    public Boolean getOptOut() { return optOut; }
    public void setOptOut(Boolean optOut) { this.optOut = optOut; }
    public LocalDateTime getDataOptOut() { return dataOptOut; }
    public void setDataOptOut(LocalDateTime dataOptOut) { this.dataOptOut = dataOptOut; }
    public String getTokenDescadastro() { return tokenDescadastro; }
    public void setTokenDescadastro(String tokenDescadastro) { this.tokenDescadastro = tokenDescadastro; }
    public boolean isSelecionado() { return selecionado; }
    public void setSelecionado(boolean selecionado) { this.selecionado = selecionado; }
}
