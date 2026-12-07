package com.empresa.humcomunicacao.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.empresa.humcomunicacao.dao.ContaDAO;
import com.empresa.humcomunicacao.integracao.CanalEnvio;
import com.empresa.humcomunicacao.model.Conta;
import com.empresa.humcomunicacao.model.Notificacao;
import com.empresa.humcomunicacao.util.Config;
import com.empresa.humcomunicacao.util.Util;

public class ContaService {

    private static final Logger LOG = Logger.getLogger(ContaService.class.getName());
    public static final int TAMANHO_MINIMO_SENHA = 8;
    private static final Object TRAVA_CONTA_INICIAL = new Object();

    public Conta autenticar(String email, String senha) {
        if (Util.vazio(email) || senha == null || senha.isEmpty()) {
            return null;
        }
        Conta conta = ContaDAO.buscarPorEmail(email);
        if (conta == null) {
            Util.hashSenha(senha, Util.gerarSal());
            return null;
        }
        if (!Util.senhaConfere(senha, conta.getSenhaSal(), conta.getSenhaHash())) {
            return null;
        }
        conta.setDataUltimoAcesso(LocalDateTime.now());
        return ContaDAO.salvar(conta);
    }

    // A inicialização do app e a abertura do login podem chegar aqui ao mesmo tempo: só uma pode criar a conta.
    // A primeira checagem fica fora da trava para o login não esperar depois que a conta já existe.
    public boolean garantirContaInicial() {
        if (existeConta()) {
            return false;
        }
        synchronized (TRAVA_CONTA_INICIAL) {
            if (existeConta()) {
                return false;
            }
            String email = Config.ler("HUM_ADMIN_EMAIL", "admin@hum.local");
            boolean senhaPadrao = Config.ler("HUM_ADMIN_SENHA").isEmpty();
            String senha = Config.ler("HUM_ADMIN_SENHA", "hum@2026");
            criar("Administrador", email, senha);
            LOG.info("Conta inicial criada: " + email);
            if (senhaPadrao) {
                LOG.warning("HUM_ADMIN_SENHA não definida: a conta inicial usa a senha padrão. Troque-a pelo menu da conta.");
                notificar("A conta inicial está com a senha padrão. Troque-a pelo menu da conta.");
            }
            return true;
        }
    }

    private boolean existeConta() {
        return ContaDAO.contar("select count(c) from Conta c") > 0;
    }

    public List<Conta> listar() {
        return ContaDAO.listar();
    }

    public Conta buscar(Long id) {
        return ContaDAO.buscar(id);
    }

    public Conta criar(String nome, String email, String senha) {
        if (Util.vazio(nome)) {
            throw new RegraNegocioException("Informe o nome.");
        }
        if (!Util.emailValido(email)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        validarSenha(senha);
        if (ContaDAO.buscarPorEmail(email) != null) {
            throw new RegraNegocioException("Já existe uma conta com este e-mail.");
        }
        Conta conta = new Conta();
        conta.setNome(nome.trim());
        conta.setEmail(Util.normalizarEmail(email));
        definirSenha(conta, senha);
        return ContaDAO.salvar(conta);
    }

    public Conta alterarNome(Long id, String nome) {
        if (Util.vazio(nome)) {
            throw new RegraNegocioException("Informe o nome.");
        }
        Conta conta = existente(id);
        conta.setNome(nome.trim());
        return ContaDAO.salvar(conta);
    }

    public Conta alterarEmail(Long id, String email) {
        if (!Util.emailValido(email)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        Conta outra = ContaDAO.buscarPorEmail(email);
        if (outra != null && !outra.getId().equals(id)) {
            throw new RegraNegocioException("Já existe uma conta com este e-mail.");
        }
        Conta conta = existente(id);
        conta.setEmail(Util.normalizarEmail(email));
        return ContaDAO.salvar(conta);
    }

    public void alterarSenha(Long id, String senhaAtual, String novaSenha, String confirmacao) {
        Conta conta = existente(id);
        if (!Util.senhaConfere(senhaAtual, conta.getSenhaSal(), conta.getSenhaHash())) {
            throw new RegraNegocioException("A senha atual não confere.");
        }
        if (novaSenha == null || !novaSenha.equals(confirmacao)) {
            throw new RegraNegocioException("As senhas digitadas não são iguais.");
        }
        validarSenha(novaSenha);
        definirSenha(conta, novaSenha);
        ContaDAO.salvar(conta);
    }

    public void remover(Long id, Long idLogado) {
        if (id.equals(idLogado)) {
            throw new RegraNegocioException("Você não pode excluir a própria conta.");
        }
        ContaDAO.remover(Conta.class, id);
    }

    private Conta existente(Long id) {
        Conta conta = ContaDAO.buscar(id);
        if (conta == null) {
            throw new RegraNegocioException("Conta não encontrada.");
        }
        return conta;
    }

    private void validarSenha(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new RegraNegocioException("A senha deve ter pelo menos " + TAMANHO_MINIMO_SENHA + " caracteres.");
        }
    }

    private void definirSenha(Conta conta, String senha) {
        byte[] sal = Util.gerarSal();
        conta.setSenhaSal(sal);
        conta.setSenhaHash(Util.hashSenha(senha, sal));
    }

    public void solicitarRecuperacao(String email) {
        if (!Util.emailValido(email)) {
            throw new RegraNegocioException("Informe o e-mail da conta.");
        }
        Conta conta = ContaDAO.buscarPorEmail(email);
        if (conta == null) {
            return;
        }
        String token = Util.tokenAleatorio();
        conta.setHashRecuperacao(Util.sha256(token));
        conta.setValidadeRecuperacao(LocalDateTime.now().plusHours(1));
        ContaDAO.salvar(conta);

        String link = Config.urlBase() + "/redefinirSenha.zul?t=" + token;
        String html = "<p>Olá, " + Util.escaparHtml(conta.getNome()) + ".</p>"
                + "<p>Para criar uma nova senha no Painel de Comunicação do HUM, acesse o link abaixo (válido por 1 hora):</p>"
                + "<p><a href=\"" + link + "\">Criar nova senha</a></p>"
                + "<p>Se você não pediu a recuperação, ignore este e-mail.</p>";
        String texto = "Para criar uma nova senha acesse (válido por 1 hora): " + link;
        CanalEnvio canal = Config.canalEmail();
        CanalEnvio.Resultado r = canal.enviar(List.of(new CanalEnvio.Mensagem(conta.getId(), conta.getEmail(),
                conta.getNome(), "Recuperação de senha - HUM Comunicação", html, texto)), "hum-recuperacao").get(0);
        if (!canal.isReal()) {
            LOG.info("E-mail simulado. Link de recuperação: " + link);
        } else if (!r.isSucesso()) {
            LOG.warning("Falha ao enviar o e-mail de recuperação: " + r.getErro());
        }
    }

    public boolean tokenRecuperacaoValido(String token) {
        return contaPorToken(token) != null;
    }

    public void redefinirSenha(String token, String novaSenha, String confirmacao) {
        Conta conta = contaPorToken(token);
        if (conta == null) {
            throw new RegraNegocioException("Este link de recuperação é inválido ou expirou. Peça um novo na tela de login.");
        }
        if (novaSenha == null || !novaSenha.equals(confirmacao)) {
            throw new RegraNegocioException("As senhas digitadas não são iguais.");
        }
        validarSenha(novaSenha);
        definirSenha(conta, novaSenha);
        conta.setHashRecuperacao(null);
        conta.setValidadeRecuperacao(null);
        ContaDAO.salvar(conta);
    }

    private Conta contaPorToken(String token) {
        if (token == null || !token.matches("[0-9a-f]{64}")) {
            return null;
        }
        Conta conta = ContaDAO.buscarPorHashRecuperacao(Util.sha256(token));
        if (conta == null || conta.getValidadeRecuperacao() == null
                || conta.getValidadeRecuperacao().isBefore(LocalDateTime.now())) {
            return null;
        }
        return conta;
    }

    public static void notificar(String mensagem) {
        try {
            ContaDAO.salvar(new Notificacao(mensagem));
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Não foi possível registrar a notificação", e);
        }
    }

    public static List<Notificacao> notificacoes() {
        return ContaDAO.notificacoes(15);
    }

    public static long notificacoesNaoLidas() {
        return ContaDAO.notificacoesNaoLidas();
    }

    public static void marcarNotificacoesLidas() {
        ContaDAO.marcarNotificacoesLidas();
    }
}
