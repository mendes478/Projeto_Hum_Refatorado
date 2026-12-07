package com.empresa.humcomunicacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Envio;
import com.empresa.humcomunicacao.util.Util;

public class CampanhaService {

    public Campanha buscar(Long id) {
        return CampanhaDAO.buscar(id);
    }

    public List<Campanha> listar(String texto, Campanha.Status status) {
        return CampanhaDAO.listar(texto, status);
    }

    public List<Envio> envios(Long idCampanha) {
        return CampanhaDAO.envios(idCampanha);
    }

    public Campanha salvarRascunho(Campanha c, String usuario) {
        validarEditavel(c);
        if (Util.vazio(c.getTitulo())) {
            throw new RegraNegocioException("Dê um título à campanha.");
        }
        if (!Util.vazio(c.getLinkNoticia()) && !Util.linkValido(c.getLinkNoticia())) {
            throw new RegraNegocioException("O link da notícia deve começar com http:// ou https://.");
        }
        normalizar(c, usuario);
        c.setStatus(Campanha.Status.RASCUNHO);
        c.setDataAgendamento(null);
        return CampanhaDAO.salvar(c);
    }

    public Campanha agendar(Campanha c, LocalDateTime quando, String usuario) {
        if (quando == null) {
            throw new RegraNegocioException("Informe a data e a hora do envio.");
        }
        if (!quando.isAfter(LocalDateTime.now())) {
            throw new RegraNegocioException("A data do agendamento precisa estar no futuro.");
        }
        validarParaEnvio(c);
        normalizar(c, usuario);
        c.setStatus(Campanha.Status.AGENDADA);
        c.setDataAgendamento(quando);
        return CampanhaDAO.salvar(c);
    }

    public Campanha enviarAgora(Campanha c, String usuario) {
        validarParaEnvio(c);
        normalizar(c, usuario);
        c.setStatus(Campanha.Status.AGENDADA);
        c.setDataAgendamento(LocalDateTime.now());
        Campanha salva = CampanhaDAO.salvar(c);
        Agendador.dispararAgora(salva.getId());
        return salva;
    }

    public void definirLayoutEmail(Campanha c, String html, String projeto) {
        LayoutEmail.validar(html, projeto);
        c.setEmailHtml(html.trim());
        c.setEmailProjeto(projeto);
        if (Util.vazio(c.getImagemWhatsapp())) {
            c.setImagemWhatsapp(LayoutEmail.primeiraArte(html));
        }
    }

    public void removerLayoutEmail(Campanha c) {
        c.setEmailHtml(null);
        c.setEmailProjeto(null);
    }

    public Campanha cancelarAgendamento(Long id) {
        Campanha c = CampanhaDAO.buscar(id);
        if (c == null || c.getStatus() != Campanha.Status.AGENDADA) {
            throw new RegraNegocioException("Só é possível cancelar campanhas agendadas que ainda não saíram.");
        }
        c.setStatus(Campanha.Status.RASCUNHO);
        c.setDataAgendamento(null);
        return CampanhaDAO.salvar(c);
    }

    public Campanha clonar(Long id, String usuario) {
        Campanha original = CampanhaDAO.buscar(id);
        Campanha copia = new Campanha();
        copia.setTitulo(original.getTitulo());
        copia.setAssunto(original.getAssunto());
        copia.setConteudo(original.getConteudo());
        copia.setEmailHtml(original.getEmailHtml());
        copia.setEmailProjeto(original.getEmailProjeto());
        copia.setImagemWhatsapp(original.getImagemWhatsapp());
        copia.setLinkNoticia(original.getLinkNoticia());
        copia.setCanalEmail(original.getCanalEmail());
        copia.setCanalWhatsapp(original.getCanalWhatsapp());
        copia.setCanalPrioritario(original.getCanalPrioritario());
        copia.setTodosSegmentos(original.getTodosSegmentos());
        copia.setSegmentos(new LinkedHashSet<>(original.getSegmentos()));
        copia.setCpfsSelecionados(new LinkedHashSet<>(original.getCpfsSelecionados()));
        copia.setCriadoPor(usuario);
        return CampanhaDAO.salvar(copia);
    }

    public void excluir(Long id) {
        Campanha c = CampanhaDAO.buscar(id);
        if (c != null && !c.getStatus().isEditavel()) {
            throw new RegraNegocioException("Campanhas já enviadas não podem ser excluídas (o histórico alimenta as métricas).");
        }
        CampanhaDAO.removerComHistorico(id);
    }

    void validarParaEnvio(Campanha c) {
        validarEditavel(c);
        List<String> erros = new ArrayList<>();
        if (Util.vazio(c.getTitulo())) {
            erros.add("Dê um título à campanha.");
        }
        if (Util.vazio(c.getConteudo()) && c.isUsaWhatsapp()) {
            erros.add("Escreva o texto da mensagem: é ele que vai pelo WhatsApp.");
        } else if (Util.vazio(c.getConteudo()) && !c.isTemLayoutEmail()) {
            erros.add("Escreva o conteúdo da mensagem.");
        }
        if (!c.isUsaEmail() && !c.isUsaWhatsapp()) {
            erros.add("Escolha pelo menos um canal (e-mail e/ou WhatsApp).");
        }
        if (c.isUsaEmail() && Util.vazio(c.getAssunto())) {
            erros.add("Informe o assunto do e-mail.");
        }
        if (!c.isEnvioRapido() && !c.isTodosSegmentos() && c.getSegmentos().isEmpty()) {
            erros.add("Escolha o público: um ou mais segmentos, ou \"Todos\".");
        }
        if (!Util.vazio(c.getLinkNoticia()) && !Util.linkValido(c.getLinkNoticia())) {
            erros.add("O link da notícia deve começar com http:// ou https://.");
        }
        if (!erros.isEmpty()) {
            throw new RegraNegocioException("• " + String.join("\n• ", erros));
        }
        if (previa(c).getEnvios().isEmpty()) {
            throw new RegraNegocioException("Nenhum contato do público escolhido pode receber por estes canais "
                    + "(sem e-mail/celular válido ou descadastrados).");
        }
    }

    private void validarEditavel(Campanha c) {
        Campanha atual = c.getId() == null ? null : CampanhaDAO.buscar(c.getId());
        if (atual != null && !atual.getStatus().isEditavel()) {
            throw new RegraNegocioException("Esta campanha já foi enviada e não pode mais ser alterada. Use \"Clonar\".");
        }
    }

    private void normalizar(Campanha c, String usuario) {
        if (c.isTodosSegmentos()) {
            c.getSegmentos().clear();
        }
        c.setLinkNoticia(Util.vazio(c.getLinkNoticia()) ? null : c.getLinkNoticia().trim());
        if (c.getCanalPrioritario() == null) {
            c.setCanalPrioritario(Envio.Canal.WHATSAPP);
        }
        if (c.getId() == null) {
            c.setCriadoPor(usuario);
        }
    }

    public static class Plano {
        private final List<Envio> envios = new ArrayList<>();
        private int porEmail;
        private int porWhatsapp;
        private int semMeio;

        public List<Envio> getEnvios() { return envios; }
        public int getContatosAlcancados() { return porEmail + porWhatsapp; }
        public int getSemMeio() { return semMeio; }
        public long getMensagensEmail() { return envios.stream().filter(e -> e.getCanal() == Envio.Canal.EMAIL).count(); }
        public long getMensagensWhatsapp() { return envios.stream().filter(e -> e.getCanal() == Envio.Canal.WHATSAPP).count(); }

        public String getResumo() {
            return getContatosAlcancados() + " contato(s) receberão · " + getMensagensEmail() + " e-mail(s) · "
                    + getMensagensWhatsapp() + " WhatsApp(s)";
        }
    }

    public Plano previa(Campanha c) {
        return planejar(c, ContatoDAO.destinatarios(c));
    }

    public static Plano planejar(Campanha c, List<Contato> contatos) {
        Plano plano = new Plano();
        Envio.Canal prioritario = c.getCanalPrioritario() == null ? Envio.Canal.WHATSAPP : c.getCanalPrioritario();
        for (Contato contato : contatos) {
            if (contato.isDescadastrado()) {
                continue;
            }
            List<String> emails = new ArrayList<>();
            for (String e : contato.getEmailsParaEnvio()) {
                if (Util.emailValido(e)) {
                    emails.add(e);
                }
            }
            boolean temEmail = c.isUsaEmail() && !emails.isEmpty();
            boolean temWhatsapp = c.isUsaWhatsapp() && Util.telefoneValido(contato.getTelefone());
            if (!temEmail && !temWhatsapp) {
                plano.semMeio++;
                continue;
            }
            boolean porEmail = temEmail && (!temWhatsapp || prioritario == Envio.Canal.EMAIL);
            if (porEmail) {
                plano.porEmail++;
                String email = emails.get(0);
                plano.envios.add(novoEnvio(c, contato, Envio.Canal.EMAIL, email));
            } else {
                plano.porWhatsapp++;
                plano.envios.add(novoEnvio(c, contato, Envio.Canal.WHATSAPP, contato.getTelefone()));
            }
        }
        return plano;
    }

    private static Envio novoEnvio(Campanha c, Contato contato, Envio.Canal canal, String destino) {
        Envio envio = new Envio();
        envio.setCampanha(c);
        envio.setCpf(contato.getCPF());
        envio.setNomeDestinatario(contato.getNome());
        envio.setCanal(canal);
        envio.setDestino(destino);
        return envio;
    }
}
