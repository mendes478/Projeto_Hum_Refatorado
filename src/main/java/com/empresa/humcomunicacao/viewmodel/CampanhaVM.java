package com.empresa.humcomunicacao.viewmodel;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.zkoss.bind.BindUtils;
import org.zkoss.bind.annotation.BindingParam;
import org.zkoss.bind.annotation.Command;
import org.zkoss.bind.annotation.Init;
import org.zkoss.bind.annotation.NotifyChange;
import org.zkoss.bind.annotation.ToServerCommand;
import org.zkoss.util.media.Media;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zk.ui.event.UploadEvent;
import org.zkoss.zk.ui.util.Clients;
import org.zkoss.zul.Messagebox;

import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.integracao.InChats;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.model.ImagemEmail;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.service.CampanhaService;
import com.empresa.humcomunicacao.service.ContatoService;
import com.empresa.humcomunicacao.service.EnvioTeste;
import com.empresa.humcomunicacao.service.ImagemEmailService;
import com.empresa.humcomunicacao.service.LayoutEmail;
import com.empresa.humcomunicacao.service.RegraNegocioException;
import com.empresa.humcomunicacao.service.mensagem.ConteudoCampanha;
import com.empresa.humcomunicacao.service.mensagem.LinksPublicos;
import com.empresa.humcomunicacao.service.mensagem.MontadorWhatsapp;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Sessao;
import com.empresa.humcomunicacao.util.Util;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

// "salvarLayoutEmail" é chamado pelo editor visual, no navegador (js/editor-email.js).
@ToServerCommand("salvarLayoutEmail")
public class CampanhaVM {

    private static final Segmento DICA = new Segmento(-1L, "Adicionar segmento…");
    private static final Segmento TODOS = new Segmento(0L, "Todos os contatos");
    private static final String TOKEN_EXEMPLO = "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d";

    private final CampanhaService service = new CampanhaService();

    private Campanha campanha;
    private List<Segmento> segmentos = new ArrayList<>();
    private Segmento escolha = DICA;
    private Date dataAgendamento;
    private CampanhaService.Plano previa;
    private boolean editandoConteudo;
    private String emailTeste = Sessao.emailUsuario();
    private String telefoneTeste;

    @Init
    @SuppressWarnings("unchecked")
    public void init() {
        String id = Executions.getCurrent().getParameter("id");
        if (id != null && id.matches("\\d+")) {
            campanha = service.buscar(Long.valueOf(id));
        }
        if (campanha != null && !campanha.getStatus().isEditavel()) {
            Executions.sendRedirect("/zul/relatorios.zul?campanha=" + campanha.getId());
            return;
        }
        if (campanha == null) {
            campanha = new Campanha();
            Object cpfs = Sessions.getCurrent().getAttribute(ContatosVM.ENVIO_RAPIDO);
            if (cpfs instanceof Collection && "1".equals(Executions.getCurrent().getParameter("rapido"))) {
                campanha.setCpfsSelecionados(new LinkedHashSet<>((Collection<String>) cpfs));
                campanha.setTitulo("Envio para contatos selecionados");
            }
            Sessions.getCurrent().removeAttribute(ContatosVM.ENVIO_RAPIDO);
        }
        dataAgendamento = Util.paraDate(campanha.getDataAgendamento());
        segmentos = new ContatoService().segmentos();
        atualizarPrevia();
    }

    private void atualizarPrevia() {
        try {
            previa = service.previa(campanha);
        } catch (RuntimeException e) {
            previa = null;
        }
    }

    public List<Segmento> getOpcoesSegmento() {
        List<Segmento> opcoes = new ArrayList<>();
        opcoes.add(DICA);
        opcoes.add(TODOS);
        opcoes.addAll(segmentos.stream().filter(s -> !campanha.getSegmentos().contains(s)).collect(Collectors.toList()));
        return opcoes;
    }

    @Command
    @NotifyChange({"campanha", "opcoesSegmento", "escolha", "previa", "escolhidos"})
    public void escolherSegmento() {
        if (escolha == TODOS) {
            campanha.setTodosSegmentos(true);
            campanha.getSegmentos().clear();
        } else if (escolha != DICA && escolha != null) {
            campanha.setTodosSegmentos(false);
            campanha.getSegmentos().add(escolha);
        }
        escolha = DICA;
        atualizarPrevia();
    }

    @Command
    @NotifyChange({"campanha", "opcoesSegmento", "previa", "escolhidos"})
    public void removerSegmento(@BindingParam("s") Segmento s) {
        if (s == TODOS) {
            campanha.setTodosSegmentos(false);
        } else {
            campanha.getSegmentos().remove(s);
        }
        atualizarPrevia();
    }

    @Command
    @NotifyChange({"campanha", "previa", "envioRapido", "escolhidos"})
    public void usarSegmentos() {
        campanha.getCpfsSelecionados().clear();
        atualizarPrevia();
    }

    public List<Segmento> getEscolhidos() {
        List<Segmento> lista = new ArrayList<>();
        if (campanha.isTodosSegmentos()) {
            lista.add(TODOS);
        }
        lista.addAll(campanha.getSegmentos());
        return lista;
    }

    @Command
    @NotifyChange({"editandoConteudo", "previaWhatsapp", "legendaSeparada"})
    public void editarConteudo() {
        editandoConteudo = true;
    }

    @Command
    @NotifyChange({"editandoConteudo", "campanha", "previaTexto", "previa", "ambosCanais", "layoutEmUso", "previaEmail",
            "rotuloMensagem", "dicaMensagem", "dicaLink", "semEnderecoPublico", "previaWhatsapp", "legendaSeparada"})
    public void fecharConteudo() {
        editandoConteudo = false;
        atualizarPrevia();
    }

    @Command
    @NotifyChange({"campanha", "previa", "ambosCanais", "layoutEmUso", "previaEmail", "rotuloMensagem", "dicaMensagem",
            "dicaLink", "semEnderecoPublico", "previaWhatsapp", "legendaSeparada"})
    public void canaisAlterados() {
        atualizarPrevia();
    }

    public String getPreviaTexto() {
        if (Util.vazio(campanha.getConteudo())) {
            return null;
        }
        String c = campanha.getConteudo().trim().replaceAll("\\s+", " ");
        return c.length() > 160 ? c.substring(0, 159) + "…" : c;
    }

    @Command
    public void abrirEditorEmail() {
        Map<String, Object> dados = new HashMap<>();
        dados.put("projeto", campanha.getEmailProjeto());
        dados.put("assunto", ConteudoCampanha.assunto(campanha));
        dados.put("texto", campanha.getConteudo());
        dados.put("link", Util.linkValido(campanha.getLinkNoticia()) ? campanha.getLinkNoticia().trim() : null);
        dados.put("rodape", LayoutEmail.rodape("#"));
        chamarEditor("abrir", dados);
    }

    @Command
    @NotifyChange({"campanha", "layoutEmUso", "previaEmail", "rotuloMensagem", "dicaMensagem", "dicaLink", "semEnderecoPublico",
            "previaWhatsapp", "legendaSeparada"})
    public void salvarLayoutEmail(@BindingParam("html") String html, @BindingParam("projeto") String projeto) {
        try {
            service.definirLayoutEmail(campanha, html, projeto);
        } catch (RegraNegocioException e) {
            // O editor fica por cima da tela: o aviso precisa aparecer dentro dele.
            chamarEditor("erro", e.getMessage());
            return;
        }
        chamarEditor("fechar", null);
        if (LayoutEmail.grandeParaGmail(html)) {
            Util.atencao("O e-mail passou de 100 KB: o Gmail pode esconder o final da mensagem, inclusive o link de descadastro.");
        } else {
            Util.sucesso("Layout aplicado. Ele só fica guardado ao salvar ou enviar a campanha.");
        }
    }

    @Command
    public void removerLayoutEmail() {
        Messagebox.show("O layout personalizado será descartado e o e-mail volta ao layout padrão, com o texto da mensagem.",
                "Voltar ao layout padrão", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
                    if (Messagebox.ON_YES.equals(evento.getName())) {
                        service.removerLayoutEmail(campanha);
                        BindUtils.postNotifyChange(this, "*");
                    }
                });
    }

    @Command
    public void enviarTesteEmail() {
        try {
            CanalEnvio.Resultado r = EnvioTeste.porEmail(campanha, emailTeste);
            if (!r.isSucesso()) {
                Util.erro("O provedor recusou a mensagem: " + r.getErro());
            } else if (r.isSimulado()) {
                Util.atencao("Envio simulado: sem a chave do Brevo no .env, nada foi entregue.");
            } else {
                Util.sucesso("Teste enviado para " + emailTeste.trim() + ".");
            }
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    private void chamarEditor(String funcao, Object argumento) {
        try {
            Clients.evalJavaScript("humEditorEmail." + funcao + "(" + new ObjectMapper().writeValueAsString(argumento) + ")");
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean isLayoutEmUso() {
        return campanha.isUsaEmail() && campanha.isTemLayoutEmail();
    }

    public String getPreviaEmail() {
        if (!isLayoutEmUso()) {
            return "";
        }
        return "<iframe sandbox=\"\" tabindex=\"-1\" title=\"Prévia do e-mail\" srcdoc=\""
                + Util.escaparHtml(LayoutEmail.previa(campanha.getEmailHtml(), ConteudoCampanha.assunto(campanha))) + "\"></iframe>";
    }

    public String getRotuloMensagem() {
        if (!campanha.isTemLayoutEmail()) {
            return "Mensagem";
        }
        return campanha.isUsaWhatsapp() ? "Texto para o WhatsApp" : "Versão em texto do e-mail (opcional)";
    }

    public String getDicaMensagem() {
        if (!campanha.isTemLayoutEmail()) {
            return "No WhatsApp vai como texto: prefira um resumo curto e o link da notícia.";
        }
        return campanha.isUsaWhatsapp()
                ? "O WhatsApp não mostra o layout: prefira um resumo curto. A mensagem já leva o link para a versão completa."
                : "Só aparece em programas de e-mail que não abrem HTML. Em branco, o texto é tirado do layout.";
    }

    public String getDicaLink() {
        return campanha.isTemLayoutEmail()
                ? "No e-mail valem os botões e links do layout. Este link vai no WhatsApp e na versão em texto."
                : "Os cliques neste link entram nas métricas, inclusive pelo WhatsApp.";
    }

    public boolean isSemEnderecoPublico() {
        boolean whatsappDepende = campanha.isUsaWhatsapp() && (campanha.isTemLayoutEmail() || !Util.vazio(campanha.getImagemWhatsapp()));
        return !Config.urlBasePublica() && (isLayoutEmUso() || whatsappDepende);
    }

    public String getAvisoEndereco() {
        return "As imagens e a versão web só funcionam para quem recebe quando o sistema está em um endereço público. "
                + "Ajuste HUM_URL_BASE (hoje: " + Config.urlBase() + "). Até lá, o WhatsApp sai só com texto.";
    }

    public String getEmailTeste() { return emailTeste; }
    public void setEmailTeste(String emailTeste) { this.emailTeste = emailTeste; }

    @Command
    @NotifyChange({"campanha", "previaWhatsapp", "legendaSeparada", "semEnderecoPublico"})
    public void receberImagemWhatsapp(@BindingParam("evento") UploadEvent evento) {
        Media midia = evento.getMedia();
        try {
            if (midia == null || !midia.isBinary()) {
                throw new RegraNegocioException("Envie uma imagem PNG ou JPG.");
            }
            byte[] arquivo = midia.inMemory() ? midia.getByteData() : midia.getStreamData().readAllBytes();
            ImagemEmail imagem = new ImagemEmailService().salvarParaWhatsapp(midia.getName(), arquivo, Sessao.emailUsuario());
            campanha.setImagemWhatsapp(imagem.getEndereco());
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        } catch (IOException e) {
            Util.erro("Não foi possível ler o arquivo. Tente de novo.");
        }
    }

    @Command
    @NotifyChange({"campanha", "previaWhatsapp", "legendaSeparada", "semEnderecoPublico"})
    public void removerImagemWhatsapp() {
        campanha.setImagemWhatsapp(null);
    }

    @Command
    @NotifyChange({"previaWhatsapp", "legendaSeparada", "previaTexto"})
    public void textoAlterado() {
        // Só avisa a tela: o texto já foi gravado na campanha pelo @bind.
    }

    @Command
    public void enviarTesteWhatsapp() {
        try {
            CanalEnvio.Resultado r = EnvioTeste.porWhatsapp(campanha, telefoneTeste);
            if (!r.isSucesso()) {
                Util.erro("O provedor recusou a mensagem: " + r.getErro());
            } else if (r.isSimulado()) {
                Util.atencao("Envio simulado: sem o token da InChats no .env, nada foi entregue.");
            } else {
                Util.sucesso("Teste enviado para " + telefoneTeste.trim() + ".");
            }
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    private String mensagemWhatsapp() {
        return MontadorWhatsapp.texto(campanha, LinksPublicos.rastreado(TOKEN_EXEMPLO), LinksPublicos.newsletter(TOKEN_EXEMPLO),
                LinksPublicos.descadastro(Util.sha256("exemplo")));
    }

    public String getPreviaWhatsapp() {
        if (!campanha.isUsaWhatsapp()) {
            return "";
        }
        String mensagem = mensagemWhatsapp();
        String texto = "<div class=\"texto\">" + MontadorWhatsapp.emHtml(mensagem) + "</div>";
        if (Util.vazio(campanha.getImagemWhatsapp())) {
            return balao(texto);
        }
        String imagem = "<img alt=\"\" src=\"" + Util.escaparHtml(campanha.getImagemWhatsapp()) + "\"/>";
        return InChats.cabeNaLegenda(mensagem) ? balao(imagem + texto) : balao(imagem) + balao(texto);
    }

    private static String balao(String conteudo) {
        return "<div class=\"balao\">" + conteudo + "</div>";
    }

    public boolean isLegendaSeparada() {
        return campanha.isUsaWhatsapp() && !Util.vazio(campanha.getImagemWhatsapp()) && !InChats.cabeNaLegenda(mensagemWhatsapp());
    }

    public String getTelefoneTeste() { return telefoneTeste; }
    public void setTelefoneTeste(String telefoneTeste) { this.telefoneTeste = telefoneTeste; }

    @Command
    public void criarCampanha() {
        if (dataAgendamento != null) {
            try {
                campanha = service.agendar(campanha, Util.paraLocalDateTime(dataAgendamento), Sessao.emailUsuario());
                Messagebox.show("Campanha criada com sucesso!\nEnvio agendado para " + Util.dataHora(campanha.getDataAgendamento()) + ".",
                        "Novo Envio", Messagebox.OK, Messagebox.NONE, e -> Executions.sendRedirect("/zul/campanhas.zul"));
            } catch (RegraNegocioException e) {
                Util.erro(e.getMessage());
            }
            return;
        }
        String resumo = previa == null ? "" : "\n\n" + previa.getResumo() + ".";
        Messagebox.show("Sem data agendada: a campanha será enviada agora." + resumo, "Confirmar envio",
                Messagebox.YES | Messagebox.NO, Messagebox.QUESTION, evento -> {
                    if (!Messagebox.ON_YES.equals(evento.getName())) {
                        return;
                    }
                    try {
                        Campanha enviada = service.enviarAgora(campanha, Sessao.emailUsuario());
                        Messagebox.show("Campanha criada com sucesso! O envio já começou.", "Novo Envio", Messagebox.OK, Messagebox.NONE,
                                e -> Executions.sendRedirect("/zul/relatorios.zul?campanha=" + enviada.getId()));
                    } catch (RegraNegocioException e) {
                        Util.erro(e.getMessage());
                    }
                });
    }

    @Command
    @NotifyChange("*")
    public void salvarRascunho() {
        try {
            campanha = service.salvarRascunho(campanha, Sessao.emailUsuario());
            dataAgendamento = null;
            Util.sucesso("Rascunho salvo.");
        } catch (RegraNegocioException e) {
            Util.erro(e.getMessage());
        }
    }

    @Command
    @NotifyChange("*")
    public void cancelarAgendamento() {
        campanha = service.cancelarAgendamento(campanha.getId());
        dataAgendamento = null;
        Util.sucesso("Agendamento cancelado; a campanha voltou a ser rascunho.");
    }

    public Campanha getCampanha() { return campanha; }
    public Segmento getEscolha() { return escolha; }
    public void setEscolha(Segmento escolha) { this.escolha = escolha; }
    public Date getDataAgendamento() { return dataAgendamento; }
    public void setDataAgendamento(Date dataAgendamento) { this.dataAgendamento = dataAgendamento; }
    public CampanhaService.Plano getPrevia() { return previa; }
    public boolean isEditandoConteudo() { return editandoConteudo; }
    public boolean isEnvioRapido() { return campanha.isEnvioRapido(); }
    public boolean isAgendada() { return campanha.getStatus() == Campanha.Status.AGENDADA; }
    public boolean isAmbosCanais() { return campanha.isUsaEmail() && campanha.isUsaWhatsapp(); }
    public String getAgendadaPara() { return "Agendada para " + Util.dataHora(campanha.getDataAgendamento()) + "."; }

    public int getPrioridade() { return campanha.getCanalPrioritario() == Envio.Canal.EMAIL ? 1 : 0; }
    public void setPrioridade(int i) { campanha.setCanalPrioritario(i == 1 ? Envio.Canal.EMAIL : Envio.Canal.WHATSAPP); }
}
