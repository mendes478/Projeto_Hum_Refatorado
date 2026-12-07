package com.empresa.humcomunicacao.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.*;

@Entity
@Table(name = "TB_CAMPANHA")
public class Campanha implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Status {
        RASCUNHO("Rascunho", true),
        AGENDADA("Agendada", true),
        ENVIANDO("Enviando", false),
        ENVIADA("Enviada", false),
        ENVIADA_COM_FALHAS("Enviada com falhas", false),
        FALHOU("Falhou", false);

        private final String descricao;
        private final boolean editavel;

        Status(String descricao, boolean editavel) {
            this.descricao = descricao;
            this.editavel = editavel;
        }

        public String getDescricao() { return descricao; }
        public boolean isEditavel() { return editavel; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID_CAMPANHA")
    private Long id;

    @Column(name = "NM_TITULO", nullable = false, length = 200)
    private String titulo;

    @Column(name = "DS_ASSUNTO", length = 200)
    private String assunto;

    @Lob
    @Column(name = "DS_CONTEUDO")
    private String conteudo;

    // O tamanho fica no tipo porque, só com "length", o Hibernate cria um "CLOB" de 1 MB no DB2.
    @Lob
    @Column(name = "DS_EMAIL_HTML", columnDefinition = "CLOB(10M)")
    private String emailHtml;

    @Lob
    @Column(name = "DS_EMAIL_PROJETO", columnDefinition = "CLOB(10M)")
    private String emailProjeto;

    @Column(name = "DS_IMAGEM_WHATSAPP", length = 1000)
    private String imagemWhatsapp;

    @Column(name = "DS_LINK_NOTICIA", length = 1000)
    private String linkNoticia;

    @Column(name = "FL_EMAIL")
    private Boolean canalEmail = Boolean.TRUE;

    @Column(name = "FL_WHATSAPP")
    private Boolean canalWhatsapp = Boolean.FALSE;

    @Enumerated(EnumType.STRING)
    @Column(name = "CD_CANAL_PRIORITARIO", length = 20)
    private Envio.Canal canalPrioritario = Envio.Canal.WHATSAPP;

    @Column(name = "DS_PUBLICO_ENVIADO", length = 500)
    private String publicoEnviado;

    @Column(name = "FL_TODOS_SEGMENTOS")
    private Boolean todosSegmentos = Boolean.FALSE;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "TB_CAMPANHA_SEGMENTO",
            joinColumns = @JoinColumn(name = "ID_CAMPANHA"),
            inverseJoinColumns = @JoinColumn(name = "ID_SEGMENTO"))
    private Set<Segmento> segmentos = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "TB_CAMPANHA_CONTATO", joinColumns = @JoinColumn(name = "ID_CAMPANHA"))
    @Column(name = "ID_CPF", length = 11)
    private Set<String> cpfsSelecionados = new LinkedHashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "ST_CAMPANHA", length = 30)
    private Status status = Status.RASCUNHO;

    @Column(name = "DT_CRIACAO")
    private LocalDateTime dataCriacao;

    @Column(name = "DT_AGENDAMENTO")
    private LocalDateTime dataAgendamento;

    @Column(name = "DT_ENVIO")
    private LocalDateTime dataEnvio;

    @Column(name = "DT_METRICAS")
    private LocalDateTime dataUltimaSincronizacao;

    @Column(name = "NM_CRIADO_POR", length = 150)
    private String criadoPor;

    @Column(name = "DS_ERRO", length = 1000)
    private String erro;

    @PrePersist
    void antesDeInserir() {
        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }
        if (status == null) {
            status = Status.RASCUNHO;
        }
    }

    public String getTag() {
        return id == null ? null : "hum-campanha-" + id;
    }

    public boolean isUsaEmail() { return Boolean.TRUE.equals(canalEmail); }
    public boolean isUsaWhatsapp() { return Boolean.TRUE.equals(canalWhatsapp); }
    public boolean isTodosSegmentos() { return Boolean.TRUE.equals(todosSegmentos); }
    public boolean isEnvioRapido() { return cpfsSelecionados != null && !cpfsSelecionados.isEmpty(); }
    public boolean isEmAndamento() { return status == Status.AGENDADA || status == Status.ENVIANDO; }
    public boolean isTemLayoutEmail() { return emailHtml != null && !emailHtml.isBlank(); }

    public String getDescricaoCanais() {
        List<String> canais = new ArrayList<>();
        if (isUsaEmail()) {
            canais.add("E-mail");
        }
        if (isUsaWhatsapp()) {
            canais.add("WhatsApp");
        }
        return canais.isEmpty() ? "-" : String.join(" + ", canais);
    }

    public String getDescricaoPublico() {
        if (publicoEnviado != null) {
            return publicoEnviado;
        }
        if (isEnvioRapido()) {
            return cpfsSelecionados.size() + " contato(s) selecionado(s)";
        }
        if (isTodosSegmentos()) {
            return "Todos os contatos";
        }
        if (segmentos == null || segmentos.isEmpty()) {
            return "Nenhum segmento";
        }
        List<String> nomes = new ArrayList<>();
        for (Segmento s : segmentos) {
            nomes.add(s.getNome());
        }
        return String.join(", ", nomes);
    }

    public String getPublicoEnviado() { return publicoEnviado; }
    public void setPublicoEnviado(String publicoEnviado) { this.publicoEnviado = publicoEnviado; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getAssunto() { return assunto; }
    public void setAssunto(String assunto) { this.assunto = assunto; }
    public String getConteudo() { return conteudo; }
    public void setConteudo(String conteudo) { this.conteudo = conteudo; }
    public String getEmailHtml() { return emailHtml; }
    public void setEmailHtml(String emailHtml) { this.emailHtml = emailHtml; }
    public String getEmailProjeto() { return emailProjeto; }
    public void setEmailProjeto(String emailProjeto) { this.emailProjeto = emailProjeto; }
    public String getImagemWhatsapp() { return imagemWhatsapp; }
    public void setImagemWhatsapp(String imagemWhatsapp) { this.imagemWhatsapp = imagemWhatsapp; }
    public String getLinkNoticia() { return linkNoticia; }
    public void setLinkNoticia(String linkNoticia) { this.linkNoticia = linkNoticia; }
    public Boolean getCanalEmail() { return canalEmail; }
    public void setCanalEmail(Boolean canalEmail) { this.canalEmail = canalEmail; }
    public Boolean getCanalWhatsapp() { return canalWhatsapp; }
    public void setCanalWhatsapp(Boolean canalWhatsapp) { this.canalWhatsapp = canalWhatsapp; }
    public Envio.Canal getCanalPrioritario() { return canalPrioritario; }
    public void setCanalPrioritario(Envio.Canal canalPrioritario) { this.canalPrioritario = canalPrioritario; }
    public Boolean getTodosSegmentos() { return todosSegmentos; }
    public void setTodosSegmentos(Boolean todosSegmentos) { this.todosSegmentos = todosSegmentos; }
    public Set<Segmento> getSegmentos() { return segmentos; }
    public void setSegmentos(Set<Segmento> segmentos) { this.segmentos = segmentos; }
    public Set<String> getCpfsSelecionados() { return cpfsSelecionados; }
    public void setCpfsSelecionados(Set<String> cpfsSelecionados) { this.cpfsSelecionados = cpfsSelecionados; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDateTime dataCriacao) { this.dataCriacao = dataCriacao; }
    public LocalDateTime getDataAgendamento() { return dataAgendamento; }
    public void setDataAgendamento(LocalDateTime dataAgendamento) { this.dataAgendamento = dataAgendamento; }
    public LocalDateTime getDataEnvio() { return dataEnvio; }
    public void setDataEnvio(LocalDateTime dataEnvio) { this.dataEnvio = dataEnvio; }
    public LocalDateTime getDataUltimaSincronizacao() { return dataUltimaSincronizacao; }
    public void setDataUltimaSincronizacao(LocalDateTime d) { this.dataUltimaSincronizacao = d; }
    public String getCriadoPor() { return criadoPor; }
    public void setCriadoPor(String criadoPor) { this.criadoPor = criadoPor; }
    public String getErro() { return erro; }
    public void setErro(String erro) { this.erro = erro; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Campanha && id != null && id.equals(((Campanha) o).id);
    }

    @Override
    public int hashCode() {
        return Campanha.class.hashCode();
    }
}
