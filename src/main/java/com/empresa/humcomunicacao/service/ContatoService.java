package com.empresa.humcomunicacao.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.empresa.humcomunicacao.dao.CampanhaDAO;
import com.empresa.humcomunicacao.dao.ContatoDAO;
import com.empresa.humcomunicacao.model.Campanha;
import com.empresa.humcomunicacao.model.Contato;
import com.empresa.humcomunicacao.model.Segmento;
import com.empresa.humcomunicacao.util.Util;

public class ContatoService {

    public static final List<String> SEGMENTOS_PADRAO = List.of("Superintendência", "Enfermagem", "Análise", "Suporte");

    public List<Contato> buscar(String texto, Long idSegmento, Boolean descadastrados, int pagina, int tamanho) {
        return ContatoDAO.buscar(texto, idSegmento, descadastrados, pagina, tamanho);
    }

    public long contar(String texto, Long idSegmento, Boolean descadastrados) {
        return ContatoDAO.contar(texto, idSegmento, descadastrados);
    }

    public Contato buscarPorCpf(String cpf) {
        return ContatoDAO.buscarPorCpf(cpf);
    }

    public Contato cadastrar(String cpf, String nome, String telefone, String email, Segmento segmento) {
        String digitos = Util.somenteDigitos(cpf);
        if (!Util.cpfValido(digitos)) {
            throw new RegraNegocioException("Informe um CPF válido.");
        }
        Contato contato = ContatoDAO.buscarPorCpf(digitos);
        boolean novo = contato == null;
        if (novo) {
            contato = new Contato();
            contato.setCPF(digitos);
        }
        validar(nome, telefone, email, !novo && !contato.getEmailsParaEnvio().isEmpty());
        contato.setNome(nome.trim());
        if (!Util.vazio(telefone)) {
            contato.setTelefone(Util.formatarTelefone(telefone));
        }
        if (!Util.vazio(email)) {
            contato.adicionarEmail(Util.normalizarEmail(email));
        }
        contato.adicionarSegmento(segmento);
        contato.reativar();
        Contato salvo = ContatoDAO.salvar(contato);
        ContaService.notificar(novo ? "Adição do contato realizada com sucesso" : "Atualização do contato realizada com sucesso");
        return salvo;
    }

    public Contato atualizar(String cpf, String nome, String telefone) {
        Contato contato = existente(cpf);
        validar(nome, telefone, null, !contato.getEmailsParaEnvio().isEmpty());
        contato.setNome(nome.trim());
        contato.setTelefone(Util.vazio(telefone) ? null : Util.formatarTelefone(telefone));
        Contato salvo = ContatoDAO.salvar(contato);
        ContaService.notificar("Atualização do contato realizada com sucesso");
        return salvo;
    }

    private void validar(String nome, String telefone, String email, boolean jaTemEmail) {
        if (Util.vazio(nome)) {
            throw new RegraNegocioException("Informe o nome.");
        }
        if (!Util.vazio(email) && !Util.emailValido(email)) {
            throw new RegraNegocioException("O e-mail informado não é válido.");
        }
        if (!Util.vazio(telefone) && !Util.telefoneValido(telefone)) {
            throw new RegraNegocioException("O telefone deve ter DDD e número (ex.: (44) 99999-1234).");
        }
        if (Util.vazio(telefone) && Util.vazio(email) && !jaTemEmail) {
            throw new RegraNegocioException("Informe pelo menos um e-mail ou um celular.");
        }
    }

    public Contato adicionarEmail(String cpf, String email) {
        if (!Util.emailValido(email)) {
            throw new RegraNegocioException("Informe um e-mail válido.");
        }
        Contato contato = existente(cpf);
        if (contato.getEmails().contains(Util.normalizarEmail(email))) {
            throw new RegraNegocioException("Este e-mail já está no contato.");
        }
        contato.adicionarEmail(Util.normalizarEmail(email));
        return ContatoDAO.salvar(contato);
    }

    public Contato removerEmail(String cpf, String email) {
        Contato contato = existente(cpf);
        contato.removerEmail(email);
        return ContatoDAO.salvar(contato);
    }

    public Contato alternarEmail(String cpf, String email) {
        Contato contato = existente(cpf);
        contato.alternarEmail(email);
        return ContatoDAO.salvar(contato);
    }

    public Contato adicionarSegmento(String cpf, Segmento segmento) {
        if (segmento == null || segmento.getId() == null) {
            throw new RegraNegocioException("Escolha um segmento.");
        }
        Contato contato = existente(cpf);
        contato.adicionarSegmento(segmento);
        return ContatoDAO.salvar(contato);
    }

    public Contato removerSegmento(String cpf, Segmento segmento) {
        Contato contato = existente(cpf);
        contato.getSegmentos().remove(segmento);
        return ContatoDAO.salvar(contato);
    }

    public void remover(List<Contato> contatos) {
        if (contatos.isEmpty()) {
            return;
        }
        ContatoDAO.remover(contatos);
        ContaService.notificar("Remoção de " + contatos.size() + " contato(s) realizada com sucesso");
    }

    private Contato existente(String cpf) {
        Contato contato = ContatoDAO.buscarPorCpf(cpf);
        if (contato == null) {
            throw new RegraNegocioException("Contato não encontrado.");
        }
        return contato;
    }

    public void descadastrar(String cpf) {
        Contato contato = existente(cpf);
        if (!contato.isDescadastrado()) {
            contato.descadastrar();
            ContatoDAO.salvar(contato);
            ContaService.notificar("Desativamento de recebimento das newsletters feito pelo gestor");
        }
    }

    public void reativar(String cpf) {
        Contato contato = existente(cpf);
        contato.reativar();
        ContatoDAO.salvar(contato);
    }

    public Contato buscarPorToken(String token) {
        return ContatoDAO.buscarPorToken(token);
    }

    public boolean descadastrarPorToken(String token) {
        Contato contato = ContatoDAO.buscarPorToken(token);
        if (contato == null) {
            return false;
        }
        if (!contato.isDescadastrado()) {
            Contato completo = existente(contato.getCPF());
            completo.descadastrar();
            ContatoDAO.salvar(completo);
            ContaService.notificar("Desativamento de recebimento das newsletters solicitado por um contato");
        }
        return true;
    }

    public static class Importacao {
        public int novos;
        public int atualizados;
        public int ignorados;
        public int segmentosCriados;
        public int descadastradosMantidos;
        public List<String> avisos = new ArrayList<>();
        public byte[] recusadas;

        public String getMensagem() {
            String m = (novos + atualizados) + " contato(s) importado(s): " + novos + " novo(s), " + atualizados + " atualizado(s)";
            if (ignorados > 0) {
                m += ", " + ignorados + " linha(s) recusada(s)";
            }
            if (segmentosCriados > 0) {
                m += ", " + segmentosCriados + " segmento(s) criado(s)";
            }
            if (descadastradosMantidos > 0) {
                m += ". " + descadastradosMantidos + " contato(s) descadastrado(s) continuam sem receber mensagens";
            }
            return m + ".";
        }
    }

    public Importacao importar(byte[] arquivo, String nomeArquivo, boolean substituir) {
        Planilha planilha = Planilha.ler(arquivo, nomeArquivo);
        if (substituir && planilha.getLinhas().isEmpty()) {
            throw new RegraNegocioException("Nenhuma linha do arquivo pode ser importada (todas precisam de CPF válido e de "
                    + "e-mail ou celular). Os contatos atuais não foram substituídos.");
        }
        Importacao r = new Importacao();
        r.ignorados = planilha.getIgnoradas();
        r.avisos.addAll(planilha.getAvisos());
        r.recusadas = planilha.recusadasExcel();
        ContatoDAO.gravar(em -> {
            Set<String> descadastrados = new HashSet<>();
            if (substituir) {
                descadastrados.addAll(ContatoDAO.cpfsDescadastrados(em));
                ContatoDAO.removerTodos(em);
                em.flush();
                em.clear();
            }
            Map<String, Segmento> segmentos = new HashMap<>();
            for (Segmento s : em.createQuery("from Segmento", Segmento.class).getResultList()) {
                segmentos.put(s.getNome().trim().toLowerCase(Locale.ROOT), s);
            }
            for (Planilha.Linha linha : planilha.getLinhas()) {
                Contato contato = em.find(Contato.class, linha.chave);
                boolean novo = contato == null;
                if (novo) {
                    contato = new Contato();
                    contato.setCPF(linha.chave);
                }
                contato.setNome(linha.nome);
                if (linha.telefone != null) {
                    contato.setTelefone(linha.telefone);
                }
                contato.adicionarEmail(linha.email);
                for (String nome : linha.segmentos) {
                    Segmento s = segmentos.get(nome.toLowerCase(Locale.ROOT));
                    if (s == null) {
                        s = new Segmento(null, nome);
                        em.persist(s);
                        segmentos.put(nome.toLowerCase(Locale.ROOT), s);
                        r.segmentosCriados++;
                    }
                    contato.adicionarSegmento(s);
                }
                if (descadastrados.contains(linha.chave)) {
                    contato.descadastrar();
                }
                if (contato.isDescadastrado()) {
                    r.descadastradosMantidos++;
                }
                if (novo) {
                    em.persist(contato);
                    r.novos++;
                } else {
                    r.atualizados++;
                }
            }
            return null;
        });
        ContaService.notificar("Atualização dos contatos realizada com sucesso (" + (r.novos + r.atualizados) + " importado(s))");
        return r;
    }

    public List<Segmento> segmentos() {
        return ContatoDAO.segmentos();
    }

    public long contatosNoSegmento(Segmento s) {
        return ContatoDAO.contatosNoSegmento(s.getId());
    }

    public Segmento salvarSegmento(Segmento segmento, String nome) {
        return salvarSegmento(segmento, nome, segmento == null ? null : segmento.getCriterios());
    }

    public Segmento salvarSegmento(Segmento segmento, String nome, String criterios) {
        if (Util.vazio(nome)) {
            throw new RegraNegocioException("Informe o nome do segmento.");
        }
        Segmento existente = ContatoDAO.segmentoPorNome(nome);
        if (existente != null && (segmento == null || !existente.getId().equals(segmento.getId()))) {
            throw new RegraNegocioException("Já existe um segmento com este nome.");
        }
        Segmento s = segmento == null ? new Segmento() : segmento;
        s.setNome(Util.limitar(nome.trim(), 100));
        s.setCriterios(Util.vazio(criterios) ? null : Util.limitar(criterios.trim(), 500));
        Segmento salvo = ContatoDAO.salvar(s);
        if (segmento == null) {
            ContaService.notificar("Criação do segmento \"" + salvo.getNome() + "\" realizada com sucesso");
        }
        return salvo;
    }

    public List<Campanha> campanhasComSegmento(Segmento s) {
        return CampanhaDAO.comSegmento(s.getId());
    }

    // separado por ; e com BOM para o Excel abrir os acentos
    public byte[] membrosCsv(Segmento s) {
        StringBuilder csv = new StringBuilder("﻿cpf;nome;telefone;emails;situacao\r\n");
        for (Contato c : ContatoDAO.buscar(null, s.getId(), null, 0, Integer.MAX_VALUE)) {
            csv.append(campoCsv(Util.isChaveSintetica(c.getCPF()) ? "" : Util.formatarCpf(c.getCPF()))).append(';')
                    .append(campoCsv(c.getNome())).append(';')
                    .append(campoCsv(c.getTelefone())).append(';')
                    .append(campoCsv(String.join(", ", c.getEmails()))).append(';')
                    .append(c.isDescadastrado() ? "Descadastrado" : "Recebendo").append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String campoCsv(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.contains(";") || valor.contains("\"") || valor.contains("\n") ? "\"" + valor.replace("\"", "\"\"") + "\"" : valor;
    }

    public void removerSegmento(Segmento segmento) {
        ContatoDAO.removerSegmento(segmento.getId());
    }

    public void criarSegmentosPadrao() {
        if (ContatoDAO.segmentos().isEmpty()) {
            for (String nome : SEGMENTOS_PADRAO) {
                ContatoDAO.salvar(new Segmento(null, nome));
            }
        }
    }
}
